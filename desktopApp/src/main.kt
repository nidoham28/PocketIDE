package com.nidoham.pocketide

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import java.io.File

fun main() = application {
    val workspaceDirectory = File("C:\\storage\\PocketIDEProjects")
    val workspaceError = ensureWorkspaceDirectory(workspaceDirectory)

    Window(onCloseRequest = ::exitApplication, title = "PocketIDE") {
        App(
            workspaceDirectory = workspaceDirectory.absolutePath.takeIf { workspaceError == null },
            workspaceError = workspaceError,
        )
    }
}

private fun ensureWorkspaceDirectory(directory: File): String? {
    return try {
        if (directory.isDirectory || directory.mkdirs()) {
            null
        } else {
            "Unable to create workspace directory: ${directory.absolutePath}"
        }
    } catch (_: SecurityException) {
        "Unable to access workspace directory: ${directory.absolutePath}"
    }
}
