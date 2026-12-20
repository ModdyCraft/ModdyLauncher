package com.moddy.moddylauncher.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object L4DIcons {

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
