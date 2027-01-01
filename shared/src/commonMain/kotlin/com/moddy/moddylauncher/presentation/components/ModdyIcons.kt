package com.moddy.moddylauncher.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object ModdyIcons {

    val Play: ImageVector by lazy {
        icon("play") {
            moveTo(8f, 5f)
            verticalLineTo(19f)
            lineTo(19f, 12f)
            close()
        }
    }

    val Add: ImageVector by lazy {
        icon("add") {
            moveTo(11f, 20f)
            verticalLineTo(13f)
            horizontalLineTo(4f)
            verticalLineTo(11f)
            horizontalLineTo(11f)
            verticalLineTo(4f)
            horizontalLineTo(13f)
            verticalLineTo(11f)
            horizontalLineTo(20f)
            verticalLineTo(13f)
            horizontalLineTo(13f)
            verticalLineTo(20f)
            close()
        }
    }

    val Edit: ImageVector by lazy {
        icon("edit") {
            moveTo(3f, 17.25f)
            verticalLineTo(21f)
            horizontalLineTo(6.75f)
            lineTo(17.81f, 9.94f)
            lineTo(14.06f, 6.19f)
            close()
            moveTo(20.71f, 7.04f)
            curveTo(21.1f, 6.65f, 21.1f, 6.02f, 20.71f, 5.63f)
            lineTo(18.37f, 3.29f)
            curveTo(17.98f, 2.9f, 17.35f, 2.9f, 16.96f, 3.29f)
            lineTo(15.13f, 5.12f)
            lineTo(18.88f, 8.87f)
            close()
        }
    }

    val Delete: ImageVector by lazy {
        icon("delete") {
            moveTo(6f, 19f)
            curveTo(6f, 20.1f, 6.9f, 21f, 8f, 21f)
            horizontalLineTo(16f)
            curveTo(17.1f, 21f, 18f, 20.1f, 18f, 19f)
            verticalLineTo(7f)
            horizontalLineTo(6f)
            close()
            moveTo(19f, 4f)
            horizontalLineTo(15.5f)
            lineTo(14.5f, 3f)
            horizontalLineTo(9.5f)
            lineTo(8.5f, 4f)
            horizontalLineTo(5f)
            verticalLineTo(6f)
            horizontalLineTo(19f)
            close()
        }
    }

    val Close: ImageVector by lazy {
        icon("close") {
            moveTo(19f, 6.41f)
            lineTo(17.59f, 5f)
            lineTo(12f, 10.59f)
            lineTo(6.41f, 5f)
            lineTo(5f, 6.41f)
            lineTo(10.59f, 12f)
            lineTo(5f, 17.59f)
            lineTo(6.41f, 19f)
            lineTo(12f, 13.41f)
            lineTo(17.59f, 19f)
            lineTo(19f, 17.59f)
            lineTo(13.41f, 12f)
            close()
        }
    }

    val ChevronDown: ImageVector by lazy {
        icon("chevron_down") {
            moveTo(7.41f, 8.59f)
            lineTo(12f, 13.17f)
            lineTo(16.59f, 8.59f)
            lineTo(18f, 10f)
            lineTo(12f, 16f)
            lineTo(6f, 10f)
            close()
        }
    }

    val ChevronUp: ImageVector by lazy {
        icon("chevron_up") {
            moveTo(7.41f, 15.41f)
            lineTo(12f, 10.83f)
            lineTo(16.59f, 15.41f)
            lineTo(18f, 14f)
            lineTo(12f, 8f)
            lineTo(6f, 14f)
            close()
        }
    }

    val ChevronLeft: ImageVector by lazy {
        icon("chevron_left") {
            moveTo(15.41f, 7.41f)
            lineTo(14f, 6f)
            lineTo(8f, 12f)
            lineTo(14f, 18f)
            lineTo(15.41f, 16.59f)
            lineTo(10.83f, 12f)
            close()
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("chevron_right") {
            moveTo(10f, 6f)
            lineTo(8.59f, 7.41f)
            lineTo(13.17f, 12f)
            lineTo(8.59f, 16.59f)
            lineTo(10f, 18f)
            lineTo(16f, 12f)
            close()
        }
    }

    val Terminal: ImageVector by lazy {
        icon("terminal") {
            moveTo(4f, 4f)
            horizontalLineTo(20f)
            curveTo(21.1f, 4f, 22f, 4.9f, 22f, 6f)
            verticalLineTo(18f)
            curveTo(22f, 19.1f, 21.1f, 20f, 20f, 20f)
            horizontalLineTo(4f)
            curveTo(2.9f, 20f, 2f, 19.1f, 2f, 18f)
            verticalLineTo(6f)
            curveTo(2f, 4.9f, 2.9f, 4f, 4f, 4f)
            close()
            moveTo(4f, 8f)
            verticalLineTo(18f)
            horizontalLineTo(20f)
            verticalLineTo(8f)
            close()
            moveTo(6f, 10.5f)
            lineTo(9.5f, 13.5f)
            lineTo(6f, 16.5f)
            lineTo(7.3f, 17.7f)
            lineTo(12f, 13.5f)
            lineTo(7.3f, 9.3f)
            close()
            moveTo(12f, 15.5f)
            horizontalLineTo(18f)
            verticalLineTo(17f)
            horizontalLineTo(12f)
            close()
        }
    }

    val Download: ImageVector by lazy {
        icon("download") {
            moveTo(12f, 16f)
            lineTo(7f, 11f)
            lineTo(8.4f, 9.55f)
            lineTo(11f, 12.15f)
            verticalLineTo(4f)
            horizontalLineTo(13f)
            verticalLineTo(12.15f)
            lineTo(15.6f, 9.55f)
            lineTo(17f, 11f)
            close()
            moveTo(5f, 19f)
            verticalLineTo(15f)
            horizontalLineTo(7f)
            verticalLineTo(17f)
            horizontalLineTo(17f)
            verticalLineTo(15f)
            horizontalLineTo(19f)
            verticalLineTo(19f)
            close()
        }
    }

    val Check: ImageVector by lazy {
        icon("check") {
            moveTo(9f, 16.2f)
            lineTo(4.8f, 12f)
            lineTo(3.4f, 13.4f)
            lineTo(9f, 19f)
            lineTo(21f, 7f)
            lineTo(19.6f, 5.6f)
            close()
        }
    }

    val Refresh: ImageVector by lazy {
        icon("refresh") {
            moveTo(17.65f, 6.35f)
            curveTo(16.2f, 4.9f, 14.21f, 4f, 12f, 4f)
            curveTo(7.58f, 4f, 4.01f, 7.58f, 4.01f, 12f)
            curveTo(4.01f, 16.42f, 7.58f, 20f, 12f, 20f)
            curveTo(15.73f, 20f, 18.84f, 17.45f, 19.73f, 14f)
            horizontalLineTo(17.65f)
            curveTo(16.83f, 16.33f, 14.61f, 18f, 12f, 18f)
            curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
            curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
            curveTo(13.66f, 6f, 15.14f, 6.69f, 16.22f, 7.78f)
            lineTo(13f, 11f)
            horizontalLineTo(20f)
            verticalLineTo(4f)
            close()
        }
    }

    val ArrowBack: ImageVector by lazy {
        icon("arrow_back") {
            moveTo(20f, 11f)
            horizontalLineTo(7.83f)
            lineTo(13.42f, 5.41f)
            lineTo(12f, 4f)
            lineTo(4f, 12f)
            lineTo(12f, 20f)
            lineTo(13.41f, 18.59f)
            lineTo(7.83f, 13f)
            horizontalLineTo(20f)
            close()
        }
    }

    val Folder: ImageVector by lazy {
        icon("folder") {
            moveTo(10f, 4f)
            horizontalLineTo(4f)
            curveTo(2.9f, 4f, 2f, 4.9f, 2f, 6f)
            verticalLineTo(18f)
            curveTo(2f, 19.1f, 2.9f, 20f, 4f, 20f)
            horizontalLineTo(20f)
            curveTo(21.1f, 20f, 22f, 19.1f, 22f, 18f)
            verticalLineTo(8f)
            curveTo(22f, 6.9f, 21.1f, 6f, 20f, 6f)
            horizontalLineTo(12f)
            close()
        }
    }

    val ViewList: ImageVector by lazy {
        icon("view_list") {
            moveTo(3f, 5f)
            horizontalLineTo(7f)
            verticalLineTo(9f)
            horizontalLineTo(3f)
            close()
            moveTo(9f, 5f)
            horizontalLineTo(21f)
            verticalLineTo(9f)
            horizontalLineTo(9f)
            close()
            moveTo(3f, 10f)
            horizontalLineTo(7f)
            verticalLineTo(14f)
            horizontalLineTo(3f)
            close()
            moveTo(9f, 10f)
            horizontalLineTo(21f)
            verticalLineTo(14f)
            horizontalLineTo(9f)
            close()
            moveTo(3f, 15f)
            horizontalLineTo(7f)
            verticalLineTo(19f)
            horizontalLineTo(3f)
            close()
            moveTo(9f, 15f)
            horizontalLineTo(21f)
            verticalLineTo(19f)
            horizontalLineTo(9f)
            close()
        }
    }

    val ViewGrid: ImageVector by lazy {
        icon("view_grid") {
            moveTo(3f, 3f)
            horizontalLineTo(11f)
            verticalLineTo(11f)
            horizontalLineTo(3f)
            close()
            moveTo(13f, 3f)
            horizontalLineTo(21f)
            verticalLineTo(11f)
            horizontalLineTo(13f)
            close()
            moveTo(3f, 13f)
            horizontalLineTo(11f)
            verticalLineTo(21f)
            horizontalLineTo(3f)
            close()
            moveTo(13f, 13f)
            horizontalLineTo(21f)
            verticalLineTo(21f)
            horizontalLineTo(13f)
            close()
        }
    }

    val Copy: ImageVector by lazy {
        icon("copy") {
            moveTo(16f, 1f)
            horizontalLineTo(4f)
            curveTo(2.9f, 1f, 2f, 1.9f, 2f, 3f)
            verticalLineTo(17f)
            horizontalLineTo(4f)
            verticalLineTo(3f)
            horizontalLineTo(16f)
            close()
            moveTo(19f, 5f)
            horizontalLineTo(8f)
            curveTo(6.9f, 5f, 6f, 5.9f, 6f, 7f)
            verticalLineTo(21f)
            curveTo(6f, 22.1f, 6.9f, 23f, 8f, 23f)
            horizontalLineTo(19f)
            curveTo(20.1f, 23f, 21f, 22.1f, 21f, 21f)
            verticalLineTo(7f)
            curveTo(21f, 5.9f, 20.1f, 5f, 19f, 5f)
            close()
            moveTo(19f, 21f)
            horizontalLineTo(8f)
            verticalLineTo(7f)
            horizontalLineTo(19f)
            close()
        }
    }

    val Upload: ImageVector by lazy {
        icon("upload") {
            moveTo(9f, 16f)
            horizontalLineTo(15f)
            verticalLineTo(10f)
            horizontalLineTo(19f)
            lineTo(12f, 3f)
            lineTo(5f, 10f)
            horizontalLineTo(9f)
            close()
            moveTo(5f, 18f)
            horizontalLineTo(19f)
            verticalLineTo(20f)
            horizontalLineTo(5f)
            close()
        }
    }

    val Account: ImageVector by lazy {
        icon("account") {
            moveTo(12f, 12f)
            curveTo(14.21f, 12f, 16f, 10.21f, 16f, 8f)
            curveTo(16f, 5.79f, 14.21f, 4f, 12f, 4f)
            curveTo(9.79f, 4f, 8f, 5.79f, 8f, 8f)
            curveTo(8f, 10.21f, 9.79f, 12f, 12f, 12f)
            close()
            moveTo(12f, 14f)
            curveTo(9.33f, 14f, 4f, 15.34f, 4f, 18f)
            verticalLineTo(20f)
            horizontalLineTo(20f)
            verticalLineTo(18f)
            curveTo(20f, 15.34f, 14.67f, 14f, 12f, 14f)
            close()
        }
    }

    val Screenshot: ImageVector by lazy {
        icon("screenshot") {
            moveTo(21f, 19f)
            verticalLineTo(5f)
            curveTo(21f, 3.9f, 20.1f, 3f, 19f, 3f)
            horizontalLineTo(5f)
            curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f)
            verticalLineTo(19f)
            curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f)
            horizontalLineTo(19f)
            curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f)
            close()
            moveTo(8.5f, 13.5f)
            lineTo(11f, 16.51f)
            lineTo(14.5f, 12f)
            lineTo(19f, 18f)
            horizontalLineTo(5f)
            close()
        }
    }

    val Settings: ImageVector by lazy {
        icon("settings") {
            moveTo(19.14f, 12.94f)
            curveTo(19.18f, 12.64f, 19.2f, 12.33f, 19.2f, 12f)
            curveTo(19.2f, 11.68f, 19.18f, 11.36f, 19.13f, 11.06f)
            lineTo(21.16f, 9.48f)
            curveTo(21.34f, 9.34f, 21.39f, 9.07f, 21.28f, 8.87f)
            lineTo(19.36f, 5.55f)
            curveTo(19.24f, 5.33f, 18.99f, 5.26f, 18.77f, 5.33f)
            lineTo(16.38f, 6.29f)
            curveTo(15.88f, 5.91f, 15.35f, 5.59f, 14.76f, 5.35f)
            lineTo(14.4f, 2.81f)
            curveTo(14.36f, 2.57f, 14.16f, 2.4f, 13.92f, 2.4f)
            horizontalLineTo(10.08f)
            curveTo(9.84f, 2.4f, 9.65f, 2.57f, 9.61f, 2.81f)
            lineTo(9.25f, 5.35f)
            curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
            lineTo(5.24f, 5.33f)
            curveTo(5.02f, 5.25f, 4.77f, 5.33f, 4.65f, 5.55f)
            lineTo(2.74f, 8.87f)
            curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
            lineTo(4.89f, 11.06f)
            curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12f)
            curveTo(4.8f, 12.31f, 4.82f, 12.64f, 4.87f, 12.94f)
            lineTo(2.84f, 14.52f)
            curveTo(2.66f, 14.66f, 2.61f, 14.93f, 2.72f, 15.13f)
            lineTo(4.64f, 18.45f)
            curveTo(4.76f, 18.67f, 5.01f, 18.74f, 5.23f, 18.67f)
            lineTo(7.62f, 17.71f)
            curveTo(8.12f, 18.09f, 8.65f, 18.41f, 9.24f, 18.65f)
            lineTo(9.6f, 21.19f)
            curveTo(9.65f, 21.43f, 9.84f, 21.6f, 10.08f, 21.6f)
            horizontalLineTo(13.92f)
            curveTo(14.16f, 21.6f, 14.36f, 21.43f, 14.39f, 21.19f)
            lineTo(14.75f, 18.65f)
            curveTo(15.34f, 18.41f, 15.88f, 18.09f, 16.37f, 17.71f)
            lineTo(18.76f, 18.67f)
            curveTo(18.98f, 18.75f, 19.23f, 18.67f, 19.35f, 18.45f)
            lineTo(21.27f, 15.13f)
            curveTo(21.39f, 14.91f, 21.34f, 14.66f, 21.15f, 14.52f)
            lineTo(19.14f, 12.94f)
            close()
            moveTo(12f, 15.6f)
            curveTo(10.02f, 15.6f, 8.4f, 13.98f, 8.4f, 12f)
            curveTo(8.4f, 10.02f, 10.02f, 8.4f, 12f, 8.4f)
            curveTo(13.98f, 8.4f, 15.6f, 10.02f, 15.6f, 12f)
            curveTo(15.6f, 13.98f, 13.98f, 15.6f, 12f, 15.6f)
            close()
        }
    }

    val Search: ImageVector by lazy {
        icon("search") {
            moveTo(15.5f, 14f)
            horizontalLineTo(14.71f)
            lineTo(14.43f, 13.73f)
            curveTo(15.41f, 12.59f, 16f, 11.11f, 16f, 9.5f)
            curveTo(16f, 5.91f, 13.09f, 3f, 9.5f, 3f)
            curveTo(5.91f, 3f, 3f, 5.91f, 3f, 9.5f)
            curveTo(3f, 13.09f, 5.91f, 16f, 9.5f, 16f)
            curveTo(11.11f, 16f, 12.59f, 15.41f, 13.73f, 14.43f)
            lineTo(14f, 14.71f)
            verticalLineTo(15.5f)
            lineTo(19f, 20.49f)
            lineTo(20.49f, 19f)
            lineTo(15.5f, 14f)
            close()
            moveTo(9.5f, 14f)
            curveTo(7.01f, 14f, 5f, 11.99f, 5f, 9.5f)
            curveTo(5f, 7.01f, 7.01f, 5f, 9.5f, 5f)
            curveTo(11.99f, 5f, 14f, 7.01f, 14f, 9.5f)
            curveTo(14f, 11.99f, 11.99f, 14f, 9.5f, 14f)
            close()
        }
    }

    val Explore: ImageVector by lazy {
        icon("explore") {
            moveTo(12f, 10.9f)
            curveTo(11.39f, 10.9f, 10.9f, 11.39f, 10.9f, 12f)
            curveTo(10.9f, 12.61f, 11.39f, 13.1f, 12f, 13.1f)
            curveTo(12.61f, 13.1f, 13.1f, 12.61f, 13.1f, 12f)
            curveTo(13.1f, 11.39f, 12.61f, 10.9f, 12f, 10.9f)
            close()
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
            close()
            moveTo(14.19f, 14.19f)
            lineTo(6f, 18f)
            lineTo(9.81f, 9.81f)
            lineTo(18f, 6f)
            lineTo(14.19f, 14.19f)
            close()
        }
    }

    val Warning: ImageVector by lazy {
        icon("warning") {
            moveTo(1f, 21f)
            horizontalLineTo(23f)
            lineTo(12f, 2f)
            lineTo(1f, 21f)
            close()
            moveTo(13f, 18f)
            horizontalLineTo(11f)
            verticalLineTo(16f)
            horizontalLineTo(13f)
            verticalLineTo(18f)
            close()
            moveTo(13f, 14f)
            horizontalLineTo(11f)
            verticalLineTo(10f)
            horizontalLineTo(13f)
            verticalLineTo(14f)
            close()
        }
    }

    val Shield: ImageVector by lazy {
        icon("shield") {
            moveTo(12f, 2f)
            lineTo(4f, 5f)
            verticalLineTo(11.09f)
            curveTo(4f, 16.14f, 7.41f, 20.85f, 12f, 22f)
            curveTo(16.59f, 20.85f, 20f, 16.14f, 20f, 11.09f)
            verticalLineTo(5f)
            lineTo(12f, 2f)
            close()
            moveTo(12f, 11.99f)
            horizontalLineTo(18f)
            curveTo(17.47f, 15.69f, 15.08f, 19.01f, 12f, 20f)
            verticalLineTo(12f)
            horizontalLineTo(6f)
            verticalLineTo(6.3f)
            lineTo(12f, 4.05f)
            verticalLineTo(11.99f)
            close()
        }
    }

    val Stop: ImageVector by lazy {
        icon("stop") {
            moveTo(6f, 6f)
            horizontalLineTo(18f)
            verticalLineTo(18f)
            horizontalLineTo(6f)
            close()
        }
    }

    val Home: ImageVector by lazy {
        icon("home") {
            moveTo(10f, 20f)
            verticalLineTo(14f)
            horizontalLineTo(14f)
            verticalLineTo(20f)
            horizontalLineTo(19f)
            verticalLineTo(12f)
            horizontalLineTo(22f)
            lineTo(12f, 3f)
            lineTo(2f, 12f)
            horizontalLineTo(5f)
            verticalLineTo(20f)
            close()
        }
    }

    val Library: ImageVector by lazy {
        icon("library") {
            moveTo(4f, 4f)
            horizontalLineTo(10f)
            verticalLineTo(10f)
            horizontalLineTo(4f)
            close()
            moveTo(14f, 4f)
            horizontalLineTo(20f)
            verticalLineTo(10f)
            horizontalLineTo(14f)
            close()
            moveTo(4f, 14f)
            horizontalLineTo(10f)
            verticalLineTo(20f)
            horizontalLineTo(4f)
            close()
            moveTo(14f, 14f)
            horizontalLineTo(20f)
            verticalLineTo(20f)
            horizontalLineTo(14f)
            close()
        }
    }

    val Minimize: ImageVector by lazy {
        icon("minimize") {
            moveTo(5f, 13f)
            horizontalLineTo(19f)
            verticalLineTo(11f)
            horizontalLineTo(5f)
            close()
        }
    }

    val Maximize: ImageVector by lazy {
        icon("maximize") {
            moveTo(5f, 5f)
            horizontalLineTo(19f)
            verticalLineTo(19f)
            horizontalLineTo(5f)
            close()
            moveTo(7f, 7f)
            verticalLineTo(17f)
            horizontalLineTo(17f)
            verticalLineTo(7f)
            close()
        }
    }

    val Fullscreen: ImageVector by lazy {
        icon("fullscreen") {
            // Top-left bracket
            moveTo(4f, 4f)
            horizontalLineTo(10f)
            verticalLineTo(6f)
            horizontalLineTo(6f)
            verticalLineTo(10f)
            horizontalLineTo(4f)
            close()
            // Top-right bracket
            moveTo(14f, 4f)
            horizontalLineTo(20f)
            verticalLineTo(10f)
            horizontalLineTo(18f)
            verticalLineTo(6f)
            horizontalLineTo(14f)
            close()
            // Bottom-left bracket
            moveTo(4f, 14f)
            horizontalLineTo(6f)
            verticalLineTo(18f)
            horizontalLineTo(10f)
            verticalLineTo(20f)
            horizontalLineTo(4f)
            close()
            // Bottom-right bracket
            moveTo(18f, 14f)
            horizontalLineTo(20f)
            verticalLineTo(20f)
            horizontalLineTo(14f)
            verticalLineTo(18f)
            horizontalLineTo(18f)
            close()
        }
    }

    val RestoreWindow: ImageVector by lazy {
        icon("restore_window") {
            // Back square (top-right offset)
            moveTo(8f, 4f)
            horizontalLineTo(20f)
            verticalLineTo(16f)
            horizontalLineTo(18f)
            verticalLineTo(6f)
            horizontalLineTo(8f)
            close()
            // Front square (bottom-left)
            moveTo(4f, 8f)
            horizontalLineTo(16f)
            verticalLineTo(20f)
            horizontalLineTo(4f)
            close()
            moveTo(6f, 10f)
            verticalLineTo(18f)
            horizontalLineTo(14f)
            verticalLineTo(10f)
            close()
        }
    }

    val MoreVert: ImageVector by lazy {
        icon("more_vert") {
            moveTo(12f, 8f)
            curveTo(13.1f, 8f, 14f, 7.1f, 14f, 6f)
            curveTo(14f, 4.9f, 13.1f, 4f, 12f, 4f)
            curveTo(10.9f, 4f, 10f, 4.9f, 10f, 6f)
            curveTo(10f, 7.1f, 10.9f, 8f, 12f, 8f)
            close()
            moveTo(12f, 10f)
            curveTo(10.9f, 10f, 10f, 10.9f, 10f, 12f)
            curveTo(10f, 13.1f, 10.9f, 14f, 12f, 14f)
            curveTo(13.1f, 14f, 14f, 13.1f, 14f, 12f)
            curveTo(14f, 10.9f, 13.1f, 10f, 12f, 10f)
            close()
            moveTo(12f, 16f)
            curveTo(10.9f, 16f, 10f, 16.9f, 10f, 18f)
            curveTo(10f, 19.1f, 10.9f, 20f, 12f, 20f)
            curveTo(13.1f, 20f, 14f, 19.1f, 14f, 18f)
            curveTo(14f, 16.9f, 13.1f, 16f, 12f, 16f)
            close()
        }
    }

    val Sparkle: ImageVector by lazy {
        icon("sparkle") {
            moveTo(12f, 2f)
            lineTo(14.5f, 9.5f)
            lineTo(22f, 12f)
            lineTo(14.5f, 14.5f)
            lineTo(12f, 22f)
            lineTo(9.5f, 14.5f)
            lineTo(2f, 12f)
            lineTo(9.5f, 9.5f)
            close()
        }
    }

    val Skin: ImageVector by lazy {
        icon("skin") {
            moveTo(12f, 2f)
            curveTo(13.66f, 2f, 15f, 3.34f, 15f, 5f)
            curveTo(15f, 6.66f, 13.66f, 8f, 12f, 8f)
            curveTo(10.34f, 8f, 9f, 6.66f, 9f, 5f)
            curveTo(9f, 3.34f, 10.34f, 2f, 12f, 2f)
            close()
            moveTo(7f, 9f)
            horizontalLineTo(17f)
            curveTo(18.1f, 9f, 19f, 9.9f, 19f, 11f)
            verticalLineTo(16f)
            horizontalLineTo(16.5f)
            verticalLineTo(22f)
            horizontalLineTo(13f)
            verticalLineTo(16.5f)
            horizontalLineTo(11f)
            verticalLineTo(22f)
            horizontalLineTo(7.5f)
            verticalLineTo(16f)
            horizontalLineTo(5f)
            verticalLineTo(11f)
            curveTo(5f, 9.9f, 5.9f, 9f, 7f, 9f)
            close()
        }
    }

    /** Vanilla grass/cube block emblem */
    val LoaderVanilla: ImageVector by lazy {
        icon("loader_vanilla") {
            moveTo(12f, 2.5f)
            lineTo(20.5f, 7f)
            verticalLineTo(17f)
            lineTo(12f, 21.5f)
            lineTo(3.5f, 17f)
            verticalLineTo(7f)
            close()
            moveTo(12f, 4.7f)
            lineTo(5.8f, 8f)
            lineTo(12f, 11.3f)
            lineTo(18.2f, 8f)
            close()
            moveTo(5.5f, 10f)
            verticalLineTo(15.8f)
            lineTo(11f, 18.8f)
            verticalLineTo(13f)
            close()
            moveTo(18.5f, 10f)
            lineTo(13f, 13f)
            verticalLineTo(18.8f)
            lineTo(18.5f, 15.8f)
            close()
        }
    }

    /** Fabric scroll emblem */
    val LoaderFabric: ImageVector by lazy {
        icon("loader_fabric") {
            moveTo(6f, 4f)
            horizontalLineTo(18f)
            curveTo(19.1f, 4f, 20f, 4.9f, 20f, 6f)
            verticalLineTo(15.5f)
            curveTo(20f, 16.6f, 19.1f, 17.5f, 18f, 17.5f)
            horizontalLineTo(15f)
            verticalLineTo(20f)
            horizontalLineTo(6f)
            curveTo(4.9f, 20f, 4f, 19.1f, 4f, 18f)
            verticalLineTo(6f)
            curveTo(4f, 4.9f, 4.9f, 4f, 6f, 4f)
            close()
            moveTo(7f, 7.5f)
            verticalLineTo(9.5f)
            horizontalLineTo(16f)
            verticalLineTo(7.5f)
            close()
            moveTo(7f, 11.5f)
            verticalLineTo(13.5f)
            horizontalLineTo(13.5f)
            verticalLineTo(11.5f)
            close()
        }
    }

    /** Forge anvil emblem */
    val LoaderForge: ImageVector by lazy {
        icon("loader_forge") {
            moveTo(2f, 7f)
            horizontalLineTo(21f)
            lineTo(19f, 11f)
            horizontalLineTo(15.5f)
            lineTo(16.5f, 15f)
            horizontalLineTo(19.5f)
            verticalLineTo(18f)
            horizontalLineTo(4.5f)
            verticalLineTo(15f)
            horizontalLineTo(7.5f)
            lineTo(8.5f, 11f)
            horizontalLineTo(5f)
            curveTo(3.2f, 11f, 2f, 9.4f, 2f, 7f)
            close()
        }
    }

    /** NeoForge sharp geometric fox/spark emblem */
    val LoaderNeoForge: ImageVector by lazy {
        icon("loader_neoforge") {
            moveTo(4f, 4f)
            lineTo(9.5f, 7.5f)
            horizontalLineTo(14.5f)
            lineTo(20f, 4f)
            lineTo(19f, 13f)
            lineTo(12f, 20.5f)
            lineTo(5f, 13f)
            close()
            moveTo(8.5f, 11.5f)
            lineTo(12f, 15.5f)
            lineTo(15.5f, 11.5f)
            lineTo(12f, 9.5f)
            close()
        }
    }

    /** Quilt 2x2 stitched patch emblem */
    val LoaderQuilt: ImageVector by lazy {
        icon("loader_quilt") {
            moveTo(4f, 4f)
            horizontalLineTo(11f)
            verticalLineTo(11f)
            horizontalLineTo(4f)
            close()
            moveTo(13f, 4f)
            horizontalLineTo(20f)
            verticalLineTo(11f)
            horizontalLineTo(13f)
            close()
            moveTo(4f, 13f)
            horizontalLineTo(11f)
            verticalLineTo(20f)
            horizontalLineTo(4f)
            close()
            moveTo(13f, 13f)
            horizontalLineTo(17.5f)
            lineTo(20f, 15.5f)
            verticalLineTo(20f)
            horizontalLineTo(13f)
            close()
        }
    }

    /** Client desktop monitor icon */
    val ClientMonitor: ImageVector by lazy {
        icon("client_monitor") {
            moveTo(3f, 4f)
            horizontalLineTo(21f)
            curveTo(21.55f, 4f, 22f, 4.45f, 22f, 5f)
            verticalLineTo(16f)
            curveTo(22f, 16.55f, 21.55f, 17f, 21f, 17f)
            horizontalLineTo(14f)
            verticalLineTo(19f)
            horizontalLineTo(16.5f)
            verticalLineTo(21f)
            horizontalLineTo(7.5f)
            verticalLineTo(19f)
            horizontalLineTo(10f)
            verticalLineTo(17f)
            horizontalLineTo(3f)
            curveTo(2.45f, 17f, 2f, 16.55f, 2f, 16f)
            verticalLineTo(5f)
            curveTo(2f, 4.45f, 2.45f, 4f, 3f, 4f)
            close()
            moveTo(4f, 6f)
            verticalLineTo(15f)
            horizontalLineTo(20f)
            verticalLineTo(6f)
            close()
        }
    }

    /** Server rack stack icon */
    val ServerStack: ImageVector by lazy {
        icon("server_stack") {
            moveTo(3f, 4f)
            horizontalLineTo(21f)
            verticalLineTo(10f)
            horizontalLineTo(3f)
            close()
            moveTo(5f, 6f)
            verticalLineTo(8f)
            horizontalLineTo(7f)
            verticalLineTo(6f)
            close()
            moveTo(3f, 14f)
            horizontalLineTo(21f)
            verticalLineTo(20f)
            horizontalLineTo(3f)
            close()
            moveTo(5f, 16f)
            verticalLineTo(18f)
            horizontalLineTo(7f)
            verticalLineTo(16f)
            close()
        }
    }

    /** Exclude circle-slash icon (⊘) */
    val Exclude: ImageVector by lazy {
        icon("exclude") {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
            close()
            moveTo(4f, 12f)
            curveTo(4f, 7.58f, 7.58f, 4f, 12f, 4f)
            curveTo(13.85f, 4f, 15.55f, 4.63f, 16.9f, 5.69f)
            lineTo(5.69f, 16.9f)
            curveTo(4.63f, 15.55f, 4f, 13.85f, 4f, 12f)
            close()
            moveTo(12f, 20f)
            curveTo(10.15f, 20f, 8.45f, 19.37f, 7.1f, 18.31f)
            lineTo(18.31f, 7.1f)
            curveTo(19.37f, 8.45f, 20f, 10.15f, 20f, 12f)
            curveTo(20f, 16.42f, 16.42f, 20f, 12f, 20f)
            close()
        }
    }

    fun forLoader(loader: com.moddy.moddylauncher.domain.model.ClientType): ImageVector = when (loader) {
        com.moddy.moddylauncher.domain.model.ClientType.fabric -> LoaderFabric
        com.moddy.moddylauncher.domain.model.ClientType.forge -> LoaderForge
        com.moddy.moddylauncher.domain.model.ClientType.neo_forge -> LoaderNeoForge
        com.moddy.moddylauncher.domain.model.ClientType.quilt -> LoaderQuilt
        else -> LoaderVanilla
    }

    private fun icon(
        name: String,
        pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.White),
            fillAlpha = 1f,
            stroke = null,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            pathFillType = PathFillType.NonZero,
            pathBuilder = pathBuilder,
        )
    }.build()
}
