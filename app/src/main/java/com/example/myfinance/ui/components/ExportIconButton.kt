package com.example.myfinance.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinance.BuildConfig

@Composable
fun ExportIconButton(
    onShareCsv: () -> Unit,
    onSaveCsv: () -> Unit,
    modifier: Modifier = Modifier,
    onImportCsv: (() -> Unit)? = null,
    onScanSms: (() -> Unit)? = null,
    isScanningSms: Boolean = false,
    onOpenThemeDialog: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        FilledTonalIconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Options Menu"
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Share CSV") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null
                    )
                },
                onClick = {
                    expanded = false
                    onShareCsv()
                }
            )
            DropdownMenuItem(
                text = { Text("Save CSV to Device") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = null
                    )
                },
                onClick = {
                    expanded = false
                    onSaveCsv()
                }
            )
            if (onImportCsv != null) {
                DropdownMenuItem(
                    text = { Text("Import CSV") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        expanded = false
                        onImportCsv()
                    }
                )
            }
            if (onScanSms != null) {
                DropdownMenuItem(
                    text = { Text(if (isScanningSms) "Scanning SMS..." else "Scan Past SMS") },
                    leadingIcon = {
                        if (isScanningSms) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = null
                            )
                        }
                    },
                    enabled = !isScanningSms,
                    onClick = {
                        expanded = false
                        onScanSms()
                    }
                )
            }
            if (onOpenThemeDialog != null) {
                DropdownMenuItem(
                    text = { Text("Choose Theme") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        expanded = false
                        onOpenThemeDialog()
                    }
                )
            }
            if (onOpenSettings != null) {
                DropdownMenuItem(
                    text = { Text("Settings & Privacy") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        expanded = false
                        onOpenSettings()
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                enabled = false,
                onClick = {}
            )
        }
    }
}
