package ir.kuchik.app.nav

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class ImageRoute(val uri: String? = null)

@Serializable
data class VideoRoute(val uri: String? = null)

@Serializable
data object QueueRoute

@Serializable
data object SettingsRoute

@Serializable
data class ResultRoute(val jobIds: String = "")

@Serializable
data object ToolsRoute

@Serializable
data object PresetsRoute

@Serializable
data object DashboardRoute
