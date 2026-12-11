package com.nidoham.pocketide

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import java.io.File
import javax.swing.JFileChooser

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "PocketIDE") {
        var selectedWorkspace by remember { mutableStateOf<String?>(null) }
        var workspaceError by remember { mutableStateOf<String?>(null) }

        App(
            onOpenWorkspace = {
                val chooser = JFileChooser().apply {
                    dialogTitle = "Choose a project folder"
                    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                    isAcceptAllFileFilterUsed = false
                    selectedWorkspace?.let { current ->
                        File(current)
                            .takeIf { it.isDirectory }
                            ?.let { setCurrentDirectory(it) }
                    }
                }
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                    selectedWorkspace = chooser.selectedFile.absolutePath
                    workspaceError = null
                }
            },
            selectedWorkspace = selectedWorkspace,
            workspaceError = workspaceError,
        )
    }
}
