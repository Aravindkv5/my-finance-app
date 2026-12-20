package com.example.myfinance.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ExportIconButton(
    onShareCsv: () -> Unit,
    onSaveCsv: () -> Unit,
    onImportCsv: (() -> Unit)? = null,
    onOpenThemeDialog: (() -> Unit)? = null,
    modifier: Modifier = Modifier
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
        }
    }
}
