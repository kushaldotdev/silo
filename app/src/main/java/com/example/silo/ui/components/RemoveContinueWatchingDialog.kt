package com.example.silo.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.silo.ui.theme.SiloColors
import com.example.silo.ui.theme.SiloShapes

/**
 * Confirmation dialog shown when removing an item from Continue Watching
 * on Home or Collections, with an optional toggle to also clear its watch history.
 */
@Composable
fun RemoveContinueWatchingDialog(
    videoTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (alsoRemoveFromHistory: Boolean) -> Unit
) {
    var alsoRemoveFromHistory by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SiloColors.Card,
        titleContentColor = SiloColors.TextPrimary,
        textContentColor = SiloColors.TextSecondary,
        shape = SiloShapes.Hero,
        title = { Text("Remove from Continue Watching") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Remove \"$videoTitle\" from Continue Watching?")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { alsoRemoveFromHistory = !alsoRemoveFromHistory }
                ) {
                    Checkbox(
                        checked = alsoRemoveFromHistory,
                        onCheckedChange = { alsoRemoveFromHistory = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = SiloColors.Accent,
                            checkmarkColor = SiloColors.OnAccent,
                            uncheckedColor = SiloColors.Border
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Also remove from watch history",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SiloColors.TextPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(alsoRemoveFromHistory) }) {
                Text("Remove", color = SiloColors.Destructive, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SiloColors.TextSecondary)
            }
        }
    )
}
