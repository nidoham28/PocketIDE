package com.nidoham.pocketide.presentation.terminal

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun TerminalScreen(
    workspaceDirectory: String?,
    modifier: Modifier = Modifier,
)
