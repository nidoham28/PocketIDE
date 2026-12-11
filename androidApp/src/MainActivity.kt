package com.nidoham.pocketide

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.tooling.preview.Preview

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val preferences = getSharedPreferences("pocketide_workspace", MODE_PRIVATE)
        val selectedWorkspace = mutableStateOf(
            preferences.getString("tree_uri", null)?.let(::workspaceLabel),
        )
        val workspaceError = mutableStateOf<String?>(null)
        val openWorkspace = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                    preferences.edit().putString("tree_uri", uri.toString()).apply()
                    selectedWorkspace.value = workspaceLabel(uri)
                    workspaceError.value = null
                } catch (_: SecurityException) {
                    workspaceError.value = "Folder access could not be saved. Please choose the folder again."
                }
            }
        }

        setContent {
            App(
                onOpenWorkspace = { openWorkspace.launch(null) },
                selectedWorkspace = selectedWorkspace.value,
                workspaceError = workspaceError.value,
            )
        }
    }

    private fun workspaceLabel(uri: String): String = workspaceLabel(Uri.parse(uri))

    private fun workspaceLabel(uri: Uri): String {
        val documentId = DocumentsContract.getTreeDocumentId(uri)
        return documentId
            ?.substringAfter(':')
            ?.takeIf(String::isNotBlank)
            ?: uri.lastPathSegment
            ?: "Selected folder"
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
