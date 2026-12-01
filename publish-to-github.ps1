# publish-to-github.ps1
param(
    [string]$VersionArg = "",
    [string]$Notes = "",
    [string]$NotesFile = "",
    [switch]$Publish,
    [switch]$LocalBuild
)

$ErrorActionPreference = "Stop"

# Ensure we run from the repository root even if invoked from elsewhere
Set-Location $PSScriptRoot

# Overall stopwatch + publish log file (gitignored at repo root)
$global:Stopwatch = [System.Diagnostics.Stopwatch]::StartNew()
$PublishLog = Join-Path $PSScriptRoot "build-publish.log"

function Format-Duration([TimeSpan]$t) {
    "{0:00}:{1:00}:{2:00}" -f $t.Hours, $t.Minutes, $t.Seconds
}

function Write-Step([string]$Message) {
    $line = "[ {0} ] [ {1} ] {2}" -f (Get-Date -Format 'HH:mm:ss'), (Format-Duration $global:Stopwatch.Elapsed), $Message
    Add-Content -Path $PublishLog -Value $line -Encoding utf8
    Write-Host ""
    Write-Host $line -ForegroundColor Cyan
}

$apkDest = $null  # cleaned up / reported in finally

try {
    # Check for uncommitted changes before bumping version
    $gitStatus = git status --porcelain
    if ($gitStatus) {
        Write-Warning "You have uncommitted changes in your repository. These will be included in the release!"
    }

    # 1. Update version in app/build.gradle.kts
    Write-Step "Checking version configuration..."
    $file = "app/build.gradle.kts"
    if (-not (Test-Path $file)) {
        Write-Error "File not found: $file"
    }

    $content = Get-Content $file -Raw -Encoding UTF8

    $codeMatch = [regex]::Match($content, 'versionCode\s*=\s*(\d+)')
    $nameMatch = [regex]::Match($content, 'versionName\s*=\s*"([^"]+)"')

    if (-not $codeMatch.Success -or -not $nameMatch.Success) {
        Write-Error "Could not find versionCode or versionName in $file"
    }

    $oldCode = [int]$codeMatch.Groups[1].Value
    $oldName = $nameMatch.Groups[1].Value
    $newCode = $oldCode + 1

    if ($VersionArg -ne "") {
        $newName = $VersionArg -replace '^v', ''
    } else {
        if ($oldName -match '^(\d+)\.(\d+)(?:\.(\d+))?$') {
            $major = [int]$Matches[1]
            $minor = [int]$Matches[2] + 1
            $newName = "$major.$minor"
        } else {
            Write-Error "Invalid version format '$oldName' for auto-increment. Please provide a version argument (e.g., v2.3)."
        }
    }

    $versionTag = "v$newName"

    # Resolve release notes BEFORE mutating version or pushing to GitHub
    $versionChangelogPath = Join-Path $PSScriptRoot ("changelog\{0}.md" -f $versionTag)
    $releaseNotes = if ($NotesFile -ne "") {
        if (-not (Test-Path $NotesFile)) { Write-Error "NotesFile not found: $NotesFile" }
        Get-Content $NotesFile -Raw -Encoding UTF8
    } elseif ($Notes -ne "") {
        $Notes
    } elseif (Test-Path $versionChangelogPath) {
        $notesContent = (Get-Content $versionChangelogPath -Raw -Encoding UTF8).Trim()
        if ([string]::IsNullOrWhiteSpace($notesContent)) {
            Write-Error "Changelog file is empty: $versionChangelogPath"
        }
        Write-Host "Loaded release notes from $versionChangelogPath"
        $notesContent
    } else {
        Write-Error "No release notes found for $versionTag. Create $versionChangelogPath (or pass -Notes / -NotesFile)."
    }

    Write-Host "Updating version: $oldName (code: $oldCode) -> $newName (code: $newCode)"

    $content = $content -replace "versionCode\s*=\s*$oldCode", "versionCode = $newCode"
    $content = $content -replace "versionName\s*=\s*`"$oldName`"", "versionName = `"$newName`""

    # Write BOM-less UTF-8 (PS 5.1's Set-Content -Encoding UTF8 adds a BOM which can
    # break Kotlin .kts parsing; and default ANSI would corrupt non-ASCII chars).
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText((Resolve-Path $file).ProviderPath, $content, $utf8NoBom)

    # 2. Git commit and push version bump
    Write-Step "Committing version bump to Git..."
    git add $file
    git commit -m "chore(release): bump version to $versionTag"
    if ($LASTEXITCODE -ne 0) { Write-Error "git commit failed" }
    git push
    if ($LASTEXITCODE -ne 0) { Write-Error "git push failed" }

    # Create and push git tag
    if (git tag -l $versionTag) {
        Write-Warning "Tag $versionTag already exists. Skipping tag creation."
    } else {
        Write-Host "Creating and pushing git tag $versionTag..."
        git tag $versionTag
        if ($LASTEXITCODE -ne 0) { Write-Error "git tag $versionTag failed" }
        git push origin $versionTag
        if ($LASTEXITCODE -ne 0) { Write-Error "git push of tag $versionTag failed" }
    }

    if (-not $LocalBuild.IsPresent -and -not $Publish.IsPresent) {
        Write-Step "Tag $versionTag pushed — GitHub Actions will build the universal APK and create the DRAFT release."
        Write-Host "  Actions:  https://github.com/kushaldotdev/silo/actions" -ForegroundColor Green
        Write-Host "  Releases: https://github.com/kushaldotdev/silo/releases" -ForegroundColor Green
        return
    }

    # 3. Build Release APK (natively in WSL when running from a WSL UNC path)
    Write-Step "Building Release APK..."
    if ($PSScriptRoot -match '^\\\\wsl(?:\.localhost|\$)\\([^\\]+)\\(.+)$') {
        $wslDistro = $Matches[1]
        $wslPath = "/" + ($Matches[2] -replace '\\', '/')
        Write-Host "Detected WSL workspace ($wslDistro): $wslPath — building natively in WSL..."
        & wsl.exe -d $wslDistro -- bash -lc "cd '$wslPath' && export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 && ./gradlew clean assembleRelease"
        if ($LASTEXITCODE -ne 0) {
            Write-Error "WSL Gradle release build failed"
        }
    } else {
        & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "scripts\build.ps1") `
            -Task ":app:assembleRelease" -Clean -ScriptDir $PSScriptRoot `
            -LogPath (Join-Path $PSScriptRoot "build-release.log") `
            -ApkSource (Join-Path $PSScriptRoot "app\build\outputs\apk\release\app-release.apk") `
            -ApkDestination (Join-Path $PSScriptRoot "dist\release\app-release.apk")
        if ($LASTEXITCODE -ne 0) {
            Write-Error "Build failed"
        }
    }

    # 4. Copy APK into dist\publish and create GitHub release (draft by default)
    $isDraft = -not $Publish.IsPresent
    $releaseModeLabel = if ($isDraft) { "Creating DRAFT release" } else { "Publishing release" }
    Write-Step "$releaseModeLabel $versionTag on GitHub..."

    $apkSource = ".\app\build\outputs\apk\release\app-release.apk"
    if (-not (Test-Path $apkSource)) {
        Write-Error "No APK found at $apkSource"
    }
    Write-Host "APK: $((Resolve-Path $apkSource).Path) ($([math]::Round((Get-Item $apkSource).Length / 1MB, 1)) MB)"

    # Keep a copy in dist\publish for local reference (use absolute path for Start-Job)
    $publishDir = ".\dist\publish"
    $null = New-Item -ItemType Directory -Force -Path $publishDir -ErrorAction Stop
    $apkDest = Join-Path (Resolve-Path $publishDir).ProviderPath "silo-$versionTag.apk"
    Copy-Item $apkSource -Destination $apkDest -Force
    Write-Host "Kept local copy at $apkDest"

    # Check if gh CLI is authenticated
    & gh auth status
    if ($LASTEXITCODE -ne 0) {
        Write-Error "GitHub CLI is not authenticated. Please run 'gh auth login' first."
    }

    # 5. Upload with visible progress: gh shows only a silent spinner when stdout
    #    is not a TTY (as in this script). Run gh in a background job and animate a
    #    spinner + elapsed counter until it finishes.
    $apkSizeMB = [math]::Round((Get-Item $apkDest).Length / 1MB, 1)
    Write-Host ""
    Write-Host ("  Uploading {0} ({1} MB) to GitHub ({2})..." -f (Split-Path $apkDest -Leaf), $apkSizeMB, ($(if ($isDraft) { "draft" } else { "published" })))

    $repoRoot = (Get-Location).ProviderPath
    $uploadJob = Start-Job -ScriptBlock {
        param($repoDir, $tag, $asset, $title, $notesText, $draftFlag)
        Set-Location $repoDir
        [System.IO.Directory]::SetCurrentDirectory($repoDir)
        $ghArgs = @("release", "create", $tag, $asset, "--title", $title, "--notes", $notesText)
        if ($draftFlag) {
            $ghArgs += "--draft"
        }
        $output = & gh @ghArgs 2>&1
        [PSCustomObject]@{
            ExitCode = $LASTEXITCODE
            Output   = $output
        }
    } -ArgumentList $repoRoot, $versionTag, $apkDest, "Silo $versionTag", $releaseNotes, $isDraft

    $spinner = @('|', '/', '-', '\\')
    $spinIndex = 0
    $uploadSw = [System.Diagnostics.Stopwatch]::StartNew()
    $lastLine = ""
    while ($uploadJob.State -eq 'Running') {
        $elapsed = $uploadSw.Elapsed
        $line = ("  {0} uploading... [{1}]" -f $spinner[$spinIndex], (Format-Duration $elapsed))
        Write-Host ("`r" + $line) -NoNewline
        $lastLine = $line
        $spinIndex = ($spinIndex + 1) % 4
        Start-Sleep -Milliseconds 250
    }

    # Clear the spinner line
    if ($lastLine) { Write-Host ("`r" + (' ' * $lastLine.Length) + "`r") -NoNewline }

    $jobResult = Receive-Job $uploadJob -Wait
    Remove-Job $uploadJob -Force

    if ($jobResult -and $jobResult.Output) {
        $jobResult.Output | ForEach-Object { Write-Host $_ }
    }

    if ($jobResult -and $jobResult.ExitCode -eq 0) {
        $doneVerb = if ($isDraft) { "Draft release" } else { "Release" }
        Write-Host ("  ✓ {0} {1} created (took {2})" -f $doneVerb, $versionTag, (Format-Duration $uploadSw.Elapsed)) -ForegroundColor Green
    } else {
        Write-Error "Failed to create release $versionTag on GitHub"
    }
}
catch {
    Write-Host ""
    Write-Host ("[ ERROR ] {0}" -f $_.Exception.Message) -ForegroundColor Red
    exit 1
}
finally {
    # Report total runtime in the terminal AND the publish log (keep dist\publish copy)
    $doneLine = "[ DONE ] Total publish time: {0}" -f (Format-Duration $global:Stopwatch.Elapsed)
    Add-Content -Path $PublishLog -Value $doneLine -Encoding utf8
    Write-Host ""
    Write-Host $doneLine -ForegroundColor Cyan
    if ($apkDest -and (Test-Path $apkDest)) {
        $copyLine = "[ DONE ] Kept local copy at {0}" -f $apkDest
        Add-Content -Path $PublishLog -Value $copyLine -Encoding utf8
        Write-Host $copyLine -ForegroundColor Green
    }
}
