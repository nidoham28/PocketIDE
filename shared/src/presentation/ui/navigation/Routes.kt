package com.nidoham.pocketide.presentation.ui.navigation

enum class PocketRoute(
    val path: String,
    val label: String,
    val bottomLabel: String,
    val title: String,
) {
    Projects(
        path = "/projects",
        label = "Project",
        bottomLabel = "Project",
        title = "Projects",
    ),
    Explore(
        path = "/explore",
        label = "Explore",
        bottomLabel = "Explore",
        title = "Explore",
    ),
    AiAgent(
        path = "/ai-agent",
        label = "AI Agent",
        bottomLabel = "AI Agent",
        title = "AI Agent",
    ),
    Plugins(
        path = "/plugins",
        label = "Plugins",
        bottomLabel = "Plugins",
        title = "Plugins",
    ),
    Learn(
        path = "/learn",
        label = "Learn",
        bottomLabel = "Learn",
        title = "Learn",
    ),
}

val PocketRoutes = listOf(
    PocketRoute.Projects,
    PocketRoute.Explore,
    PocketRoute.AiAgent,
    PocketRoute.Plugins,
    PocketRoute.Learn,
)
