package com.example.silo.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.silo.R
import com.example.silo.ui.theme.SiloIconSize
import com.example.silo.ui.theme.SiloSpacing
import com.example.silo.ui.theme.tabular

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
                verticalArrangement = Arrangement.spacedBy(SiloSpacing.md)
            ) {
                Text(
                    text = videoTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SiloSpacing.lg),
                    modifier = Modifier.padding(vertical = SiloSpacing.sm)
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
                            modifier = Modifier.size(SiloIconSize.Action)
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
                            modifier = Modifier.size(SiloIconSize.Action)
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
