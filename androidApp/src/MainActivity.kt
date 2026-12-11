package com.nidoham.pocketide

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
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
    private val storagePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshWorkspaceAccess()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        refreshWorkspaceAccess()

        setContent {
            App(
                workspaceDirectory = workspacePathState.value,
                workspaceError = workspaceErrorState.value,
                storageAccessRequired = storageAccessRequiredState.value,
                onRequestStorageAccess = ::requestStorageAccess,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshWorkspaceAccess()
    }

    @Suppress("DEPRECATION")
    private fun refreshWorkspaceAccess() {
        if (!hasStorageAccess()) {
            workspacePathState.value = null
            workspaceErrorState.value =
                "Allow PocketIDE storage access to use ${workspaceDirectory.absolutePath}."
            storageAccessRequiredState.value = true
            return
        }

        workspaceErrorState.value = ensureWorkspaceDirectory(workspaceDirectory)
        workspacePathState.value =
            workspaceDirectory.absolutePath.takeIf { workspaceErrorState.value == null }
        storageAccessRequiredState.value = false
    }

    private fun hasStorageAccess(): Boolean {
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun requestStorageAccess() {
        storagePermissionLauncher.launch(
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ),
        )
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
