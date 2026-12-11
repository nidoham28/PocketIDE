package com.nidoham.pocketide.presentation.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets

@Composable
actual fun TerminalScreen(
    workspaceDirectory: String?,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val terminalView = remember(context) {
        TerminalView(context, null).apply {
            isFocusable = true
            isFocusableInTouchMode = true
        }
    }
    val viewClient = remember(terminalView) { TermuxViewClient(terminalView) }
    var session by remember { mutableStateOf<TerminalSession?>(null) }
    var status by remember { mutableStateOf("Preparing the Termux environment...") }
    var error by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableStateOf(0) }

    LaunchedEffect(retryKey, terminalView) {
        error = null
        status = "Preparing the Termux environment..."
        terminalView.setBackgroundColor(Color.BLACK)
        terminalView.setTextSize(14)
        terminalView.setTerminalViewClient(viewClient)

        try {
            val filesDirectory = context.filesDir
            status = "Installing the official Termux bootstrap on first launch..."
            val prefix = withContext(Dispatchers.IO) {
                TermuxBootstrapInstaller.ensureInstalled(filesDirectory)
            }
            val home = File(filesDirectory, "home")
            val shellPath = File(prefix, "bin/bash").absolutePath
            val termuxSession = TerminalSession(
                shellPath,
                TermuxBootstrapInstaller.defaultWorkingDirectory(filesDirectory, workspaceDirectory),
                arrayOf("-bash", "-l"),
                TermuxBootstrapInstaller.environment(context, prefix),
                5000,
                TermuxSessionClient(context, terminalView) {
                    status = "Termux shell exited."
                },
            )
            terminalView.attachSession(termuxSession)
            session = termuxSession
            requestTerminalKeyboard(terminalView)
            status = "Termux ${TermuxBootstrapInstaller.version}  |  ${home.absolutePath}"
        } catch (failure: IOException) {
            error = failure.message ?: "Unable to initialize Termux."
            status = "Termux setup failed."
        } catch (failure: SecurityException) {
            error = failure.message ?: "PocketIDE cannot access the Termux environment."
            status = "Termux setup failed."
        } catch (failure: UnsatisfiedLinkError) {
            error = "The Termux terminal native library could not be loaded."
            status = "Termux setup failed."
        }
    }

    DisposableEffect(session) {
        val activeSession = session
        onDispose {
            activeSession?.finishIfRunning()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black),
    ) {
        AndroidView(
            factory = { terminalView },
            modifier = Modifier.fillMaxSize(),
        )
        if (session == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color(0xE6000000)),
                contentAlignment = Alignment.Center,
            ) {
                if (error == null) {
                    Text(status, color = androidx.compose.ui.graphics.Color.White)
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = error.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = { retryKey++ }) {
                            Text("Retry Termux setup")
                        }
                    }
                }
            }
        }
    }
}

private class TermuxSessionClient(
    private val context: Context,
    private val terminalView: TerminalView,
    private val onSessionFinished: () -> Unit,
) : TerminalSessionClient {
    override fun onTextChanged(changedSession: TerminalSession) {
        terminalView.onScreenUpdated()
    }

    override fun onTitleChanged(changedSession: TerminalSession) = Unit

    override fun onSessionFinished(finishedSession: TerminalSession) {
        onSessionFinished()
    }

    override fun onCopyTextToClipboard(session: TerminalSession, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Termux terminal", text))
    }

    override fun onPasteTextFromClipboard(session: TerminalSession?) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            ?: return
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        session?.write(bytes, 0, bytes.size)
    }

    override fun onBell(session: TerminalSession) = Unit

    override fun onColorsChanged(changedSession: TerminalSession) {
        terminalView.invalidate()
    }

    override fun onTerminalCursorStateChange(state: Boolean) {
        terminalView.invalidate()
    }

    override fun getTerminalCursorStyle(): Int? = null

    override fun logError(tag: String, message: String) {
        Log.e(tag, message)
    }

    override fun logWarn(tag: String, message: String) {
        Log.w(tag, message)
    }

    override fun logInfo(tag: String, message: String) {
        Log.i(tag, message)
    }

    override fun logDebug(tag: String, message: String) {
        Log.d(tag, message)
    }

    override fun logVerbose(tag: String, message: String) {
        Log.v(tag, message)
    }

    override fun logStackTraceWithMessage(tag: String, message: String, error: Exception) {
        Log.e(tag, message, error)
    }

    override fun logStackTrace(tag: String, error: Exception) {
        Log.e(tag, error.message, error)
    }
}

private class TermuxViewClient(
    private val terminalView: TerminalView,
) : TerminalViewClient {
    override fun onScale(scale: Float): Float = scale

    override fun onSingleTapUp(event: MotionEvent) {
        requestTerminalKeyboard(terminalView)
    }

    override fun shouldBackButtonBeMappedToEscape(): Boolean = false

    override fun shouldEnforceCharBasedInput(): Boolean = true

    override fun shouldUseCtrlSpaceWorkaround(): Boolean = false

    override fun isTerminalViewSelected(): Boolean = true

    override fun copyModeChanged(copyMode: Boolean) = Unit

    override fun onKeyDown(keyCode: Int, event: KeyEvent, session: TerminalSession): Boolean = false

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = false

    override fun onLongPress(event: MotionEvent): Boolean = false

    override fun readControlKey(): Boolean = false

    override fun readAltKey(): Boolean = false

    override fun readShiftKey(): Boolean = false

    override fun readFnKey(): Boolean = false

    override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession): Boolean = false

    override fun onEmulatorSet() {
        terminalView.setTerminalCursorBlinkerState(true, true)
    }

    override fun logError(tag: String, message: String) {
        Log.e(tag, message)
    }

    override fun logWarn(tag: String, message: String) {
        Log.w(tag, message)
    }

    override fun logInfo(tag: String, message: String) {
        Log.i(tag, message)
    }

    override fun logDebug(tag: String, message: String) {
        Log.d(tag, message)
    }

    override fun logVerbose(tag: String, message: String) {
        Log.v(tag, message)
    }

    override fun logStackTraceWithMessage(tag: String, message: String, error: Exception) {
        Log.e(tag, message, error)
    }

    override fun logStackTrace(tag: String, error: Exception) {
        Log.e(tag, error.message, error)
    }
}

private fun requestTerminalKeyboard(terminalView: TerminalView) {
    terminalView.post {
        terminalView.requestFocus()
        val inputMethodManager =
            terminalView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.showSoftInput(terminalView, InputMethodManager.SHOW_IMPLICIT)
    }
}
