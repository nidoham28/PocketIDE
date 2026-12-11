package com.nidoham.pocketide

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.tooling.preview.Preview
import java.io.File

class MainActivity : ComponentActivity() {
    private val workspaceDirectory = File(
        Environment.getExternalStorageDirectory(),
        "storage/PocketIDEProjects",
    )
    private val workspacePathState = mutableStateOf<String?>(null)
    private val workspaceErrorState = mutableStateOf<String?>(null)
    private val storageAccessRequiredState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        refreshWorkspaceAccess()

        setContent {
            App(
                workspaceDirectory = workspacePathState.value,
                workspaceError = workspaceErrorState.value,
                storageAccessRequired = storageAccessRequiredState.value,
                onRequestStorageAccess = ::openStorageAccessSettings,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            refreshWorkspaceAccess()
        }
    }

    @Suppress("DEPRECATION")
    private fun refreshWorkspaceAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            workspacePathState.value = null
            workspaceErrorState.value = "Shared workspace storage requires Android 11 or later."
            storageAccessRequiredState.value = false
            return
        }
        if (!Environment.isExternalStorageManager()) {
            workspacePathState.value = null
            workspaceErrorState.value =
                "Allow PocketIDE to manage files to use ${workspaceDirectory.absolutePath}."
            storageAccessRequiredState.value = true
            return
        }

        workspaceErrorState.value = ensureWorkspaceDirectory(workspaceDirectory)
        workspacePathState.value =
            workspaceDirectory.absolutePath.takeIf { workspaceErrorState.value == null }
        storageAccessRequiredState.value = false
    }

    private fun openStorageAccessSettings() {
        val appSettingsIntent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        try {
            startActivity(appSettingsIntent)
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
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
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
