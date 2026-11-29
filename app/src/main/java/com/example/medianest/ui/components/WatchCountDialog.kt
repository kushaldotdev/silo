package com.example.medianest.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.medianest.R
import com.example.medianest.ui.theme.MediaNestIconSize
import com.example.medianest.ui.theme.MediaNestSpacing
import com.example.medianest.ui.theme.tabular

@Composable
fun WatchCountDialog(
    videoTitle: String,
    initialCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var count by rememberSaveable { mutableStateOf(initialCount) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Watch Count") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MediaNestSpacing.md)
            ) {
                Text(
                    text = videoTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MediaNestSpacing.lg),
                    modifier = Modifier.padding(vertical = MediaNestSpacing.sm)
                ) {
                    IconButton(
                        onClick = { if (count > 0) count-- },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_chevron_down),
                            contentDescription = "Decrease count",
                            modifier = Modifier.size(MediaNestIconSize.Action)
                        )
                    }

                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.titleLarge.tabular()
                    )

                    IconButton(
                        onClick = { count++ },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mn_chevron_up),
                            contentDescription = "Increase count",
                            modifier = Modifier.size(MediaNestIconSize.Action)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(count)
                    onDismiss()
                }
            ) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
