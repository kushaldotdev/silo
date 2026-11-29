package com.example.silo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the accessibility contract of [com.example.silo.ui.components.SiloSwitch]:
 * a raw material3 `Switch` dumps to uiautomator as `checkable=true text='' content-desc=''`,
 * so every screen switch must go through the Silo component and pass a `label`.
 */
class SwitchAccessibilityNamingTest {

    private val rawSwitchCall = Regex("""(?<![A-Za-z])Switch\(""")

    private fun screensDir(): File {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            for (candidate in listOf(
                File(dir, "app/src/main/java/com/example/silo/ui/screens"),
                File(dir, "src/main/java/com/example/silo/ui/screens")
            )) {
                if (candidate.isDirectory) return candidate
            }
            dir = dir.parentFile
        }
        throw IllegalStateException("cannot locate ui/screens from ${System.getProperty("user.dir")}")
    }

    private fun screenSources(): List<File> = screensDir()
        .walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .sortedBy { it.name }
        .toList()

    /** Argument text of every `SiloSwitch(...)` call, from the open paren to its match. */
    private fun siloSwitchCallArguments(source: String): List<String> {
        val marker = "SiloSwitch("
        val calls = mutableListOf<String>()
        var index = source.indexOf(marker)
        while (index >= 0) {
            var depth = 0
            var cursor = index + marker.length - 1
            while (cursor < source.length) {
                when (source[cursor]) {
                    '(' -> depth++
                    ')' -> {
                        depth--
                        if (depth == 0) break
                    }
                }
                cursor++
            }
            calls.add(source.substring(index + marker.length, cursor))
            index = source.indexOf(marker, cursor)
        }
        return calls
    }

    @Test
    fun noScreenCallsRawMaterial3Switch() {
        val offenders = screenSources().filter { rawSwitchCall.containsMatchIn(it.readText()) }
        assertEquals(
            "raw material3 Switch produces an unnamed checkbox in uiautomator; use SiloSwitch",
            emptyList<String>(),
            offenders.map { it.name }
        )
    }

    @Test
    fun everySiloSwitchCallPassesALabel() {
        val unnamed = screenSources().flatMap { file ->
            siloSwitchCallArguments(file.readText())
                .filterNot { it.contains("label =") }
                .map { "${file.name}: SiloSwitch($it)" }
        }
        assertTrue("SiloSwitch call without a label: $unnamed", unnamed.isEmpty())
    }
}
