package com.nidoham.pocketide.presentation.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nidoham.pocketide.presentation.terminal.TerminalScreen
import com.nidoham.pocketide.presentation.ui.theme.PocketBreakpoints
import com.nidoham.pocketide.presentation.ui.theme.PocketSpacing

@Composable
fun AppNavHost(
    workspaceDirectory: String?,
    workspaceError: String?,
    storageAccessRequired: Boolean,
    onRequestStorageAccess: () -> Unit,
) {
    var route by remember { mutableStateOf(PocketRoute.Projects) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        when {
            maxWidth < PocketBreakpoints.compactMax -> {
                CompactApp(
                    route = route,
                    onNavigate = { route = it },
                    workspaceDirectory = workspaceDirectory,
                    workspaceError = workspaceError,
                    storageAccessRequired = storageAccessRequired,
                    onRequestStorageAccess = onRequestStorageAccess,
                )
            }

            maxWidth < PocketBreakpoints.mediumMax -> {
                MediumApp(
                    route = route,
                    onNavigate = { route = it },
                    workspaceDirectory = workspaceDirectory,
                    workspaceError = workspaceError,
                    storageAccessRequired = storageAccessRequired,
                    onRequestStorageAccess = onRequestStorageAccess,
                )
            }

            else -> {
                ExpandedApp(
                    route = route,
                    onNavigate = { route = it },
                    workspaceDirectory = workspaceDirectory,
                    workspaceError = workspaceError,
                    storageAccessRequired = storageAccessRequired,
                    onRequestStorageAccess = onRequestStorageAccess,
                )
            }
        }
    }
}

@Composable
private fun CompactApp(
    route: PocketRoute,
    onNavigate: (PocketRoute) -> Unit,
    workspaceDirectory: String?,
    workspaceError: String?,
    storageAccessRequired: Boolean,
    onRequestStorageAccess: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth()) {
                    PocketRoutes.forEach { destination ->
                        BottomNavigationItem(
                            destination = destination,
                            selected = route == destination,
                            onClick = { onNavigate(destination) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
    ) { contentPadding ->
        RouteContent(
            route = route,
            workspaceDirectory = workspaceDirectory,
            workspaceError = workspaceError,
            storageAccessRequired = storageAccessRequired,
            onRequestStorageAccess = onRequestStorageAccess,
            compact = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        )
    }
}

@Composable
private fun MediumApp(
    route: PocketRoute,
    onNavigate: (PocketRoute) -> Unit,
    workspaceDirectory: String?,
    workspaceError: String?,
    storageAccessRequired: Boolean,
    onRequestStorageAccess: () -> Unit,
) {
    Row(Modifier.fillMaxSize()) {
        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
            ) {
                Spacer(Modifier.height(PocketSpacing.medium))
                PocketRoutes.forEach { destination ->
                    NavigationRailItem(
                        selected = route == destination,
                        onClick = { onNavigate(destination) },
                        icon = { RouteGlyph(destination) },
                        label = { Text(destination.label) },
                        alwaysShowLabel = true,
                    )
                }
            }
        }
        RouteContent(
            route = route,
            workspaceDirectory = workspaceDirectory,
            workspaceError = workspaceError,
            storageAccessRequired = storageAccessRequired,
            onRequestStorageAccess = onRequestStorageAccess,
            compact = false,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = PocketSpacing.large),
        )
    }
}

@Composable
private fun ExpandedApp(
    route: PocketRoute,
    onNavigate: (PocketRoute) -> Unit,
    workspaceDirectory: String?,
    workspaceError: String?,
    storageAccessRequired: Boolean,
    onRequestStorageAccess: () -> Unit,
) {
    Row(Modifier.fillMaxSize()) {
        ExpandedNavigation(
            route = route,
            onNavigate = onNavigate,
        )
        Box(
            Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        )
        RouteContent(
            route = route,
            workspaceDirectory = workspaceDirectory,
            workspaceError = workspaceError,
            storageAccessRequired = storageAccessRequired,
            onRequestStorageAccess = onRequestStorageAccess,
            compact = false,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = PocketSpacing.xLarge),
        )
    }
}

@Composable
private fun ExpandedNavigation(
    route: PocketRoute,
    onNavigate: (PocketRoute) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(PocketBreakpoints.sidebarWidth)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(PocketSpacing.medium),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PocketSpacing.small),
            modifier = Modifier.padding(
                start = PocketSpacing.small,
                top = PocketSpacing.small,
                bottom = PocketSpacing.xLarge,
            ),
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "P",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                text = "PocketIDE",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        PocketRoutes.forEach { destination ->
            val selected = route == destination
            val contentColor = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = PocketSpacing.xSmall)
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surface,
                    )
                    .clickable { onNavigate(destination) }
                    .padding(horizontal = PocketSpacing.medium, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PocketSpacing.medium),
            ) {
                RouteGlyph(destination, tint = contentColor)
                Text(
                    text = destination.label,
                    color = contentColor,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun RouteContent(
    route: PocketRoute,
    workspaceDirectory: String?,
    workspaceError: String?,
    storageAccessRequired: Boolean,
    onRequestStorageAccess: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    if (route == PocketRoute.Terminal) {
        TerminalScreen(
            workspaceDirectory = workspaceDirectory,
            modifier = modifier,
        )
        return
    }

    Box(modifier.verticalScroll(rememberScrollState())) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = PocketBreakpoints.contentMax)
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) PocketSpacing.medium else PocketSpacing.large,
                    vertical = if (compact) PocketSpacing.large else PocketSpacing.xLarge,
                ),
            verticalArrangement = Arrangement.spacedBy(PocketSpacing.large),
        ) {
            Text(
                text = route.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (route == PocketRoute.Projects) {
                ProjectsContent(
                    workspaceDirectory = workspaceDirectory,
                    workspaceError = workspaceError,
                    storageAccessRequired = storageAccessRequired,
                    onRequestStorageAccess = onRequestStorageAccess,
                )
            }
        }
    }
}

@Composable
private fun ProjectsContent(
    workspaceDirectory: String?,
    workspaceError: String?,
    storageAccessRequired: Boolean,
    onRequestStorageAccess: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(PocketSpacing.medium)) {
        if (workspaceDirectory != null) {
            Text(
                text = workspaceDirectory,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (workspaceError != null) {
            Text(
                text = workspaceError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (storageAccessRequired) {
            Button(onClick = onRequestStorageAccess) {
                Text("Allow storage access")
            }
        }
    }
}

@Composable
private fun BottomNavigationItem(
    destination: PocketRoute,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .height(72.dp)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surface,
                )
                .padding(horizontal = 14.dp, vertical = 5.dp),
        ) {
            RouteGlyph(
                route = destination,
                tint = contentColor,
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = destination.bottomLabel,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RouteGlyph(
    route: PocketRoute,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier = modifier) {
        val unit = size.minDimension
        val stroke = Stroke(
            width = unit * 0.085f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val left = unit * 0.18f
        val right = unit * 0.82f
        val top = unit * 0.18f
        val bottom = unit * 0.82f
        val middle = unit * 0.5f

        when (route) {
            PocketRoute.Projects -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(left, top),
                    size = Size(right - left, bottom - top),
                    cornerRadius = CornerRadius(unit * 0.1f),
                    style = stroke,
                )
                drawLine(tint, Offset(unit * 0.34f, unit * 0.4f), Offset(unit * 0.68f, unit * 0.4f))
                drawLine(tint, Offset(unit * 0.34f, middle), Offset(unit * 0.68f, middle))
                drawLine(tint, Offset(unit * 0.34f, unit * 0.6f), Offset(unit * 0.58f, unit * 0.6f))
            }

            PocketRoute.Terminal -> {
                drawLine(tint, Offset(unit * 0.3f, unit * 0.27f), Offset(unit * 0.52f, middle))
                drawLine(tint, Offset(unit * 0.52f, middle), Offset(unit * 0.3f, unit * 0.73f))
                drawLine(tint, Offset(unit * 0.58f, unit * 0.73f), Offset(unit * 0.8f, unit * 0.73f))
            }

            PocketRoute.AiAgent -> {
                val sparkle = Path().apply {
                    moveTo(middle, top)
                    lineTo(unit * 0.59f, unit * 0.42f)
                    lineTo(right, middle)
                    lineTo(unit * 0.59f, unit * 0.58f)
                    lineTo(middle, bottom)
                    lineTo(unit * 0.41f, unit * 0.58f)
                    lineTo(left, middle)
                    lineTo(unit * 0.41f, unit * 0.42f)
                    close()
                }
                drawPath(sparkle, tint, style = stroke)
                drawCircle(tint, radius = unit * 0.06f, center = Offset(unit * 0.76f, unit * 0.25f))
            }

            PocketRoute.Plugins -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(left, top),
                    size = Size(right - left, bottom - top),
                    cornerRadius = CornerRadius(unit * 0.12f),
                    style = stroke,
                )
                drawLine(tint, Offset(middle, unit * 0.3f), Offset(middle, unit * 0.7f))
                drawLine(tint, Offset(unit * 0.3f, middle), Offset(unit * 0.7f, middle))
            }

            PocketRoute.Learn -> {
                val book = Path().apply {
                    moveTo(middle, unit * 0.3f)
                    cubicTo(unit * 0.35f, unit * 0.2f, left, unit * 0.22f, left, unit * 0.32f)
                    lineTo(left, bottom)
                    cubicTo(unit * 0.3f, unit * 0.73f, unit * 0.42f, unit * 0.76f, middle, bottom)
                    cubicTo(unit * 0.58f, unit * 0.76f, unit * 0.7f, unit * 0.73f, right, bottom)
                    lineTo(right, unit * 0.32f)
                    cubicTo(right, unit * 0.22f, unit * 0.65f, unit * 0.2f, middle, unit * 0.3f)
                }
                drawPath(book, tint, style = stroke)
                drawLine(
                    tint,
                    Offset(middle, unit * 0.3f),
                    Offset(middle, bottom),
                    stroke.width,
                    StrokeCap.Round,
                )
            }
        }
    }
}
