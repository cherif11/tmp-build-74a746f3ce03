package com.example.game.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight bundled Material-style 24dp vector icons replacing the ~12 MB
 * material-icons-extended artifact (only the 9 non-core icons used by the game).
 */
internal object AppIcons {

    private fun icon(name: String, autoMirror: Boolean = false, build: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror
        ).path(fill = SolidColor(Color.Black), pathBuilder = build).build()

    val VolumeUp: ImageVector by lazy {
        icon("VolumeUp", autoMirror = true) {
            moveTo(3f, 9f); verticalLineToRelative(6f); horizontalLineToRelative(4f)
            lineToRelative(5f, 5f); verticalLineTo(4f); lineTo(7f, 9f); horizontalLineTo(3f); close()
            moveTo(16.5f, 12f)
            curveToRelative(0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f)
            verticalLineToRelative(8.05f)
            curveToRelative(1.48f, -0.73f, 2.5f, -2.25f, 2.5f, -4.02f); close()
            moveTo(14f, 3.23f); verticalLineToRelative(2.06f)
            curveToRelative(2.89f, 0.86f, 5f, 3.54f, 5f, 6.71f)
            reflectiveCurveToRelative(-2.11f, 5.85f, -5f, 6.71f)
            verticalLineToRelative(2.06f)
            curveToRelative(4.01f, -0.91f, 7f, -4.49f, 7f, -8.77f)
            reflectiveCurveToRelative(-2.99f, -7.86f, -7f, -8.77f); close()
        }
    }

    val VolumeOff: ImageVector by lazy {
        icon("VolumeOff", autoMirror = true) {
            moveTo(16.5f, 12f)
            curveToRelative(0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f)
            verticalLineToRelative(2.21f); lineToRelative(2.45f, 2.45f)
            curveToRelative(0.03f, -0.2f, 0.05f, -0.41f, 0.05f, -0.63f); close()
            moveTo(19f, 12f)
            curveToRelative(0f, 0.94f, -0.2f, 1.82f, -0.54f, 2.64f)
            lineToRelative(1.51f, 1.51f)
            curveTo(20.63f, 14.91f, 21f, 13.5f, 21f, 12f)
            curveToRelative(0f, -4.28f, -2.99f, -7.86f, -7f, -8.77f)
            verticalLineToRelative(2.06f)
            curveToRelative(2.89f, 0.86f, 5f, 3.54f, 5f, 6.71f); close()
            moveTo(4.27f, 3f); lineTo(3f, 4.27f); lineTo(7.73f, 9f); horizontalLineTo(3f)
            verticalLineToRelative(6f); horizontalLineToRelative(4f); lineToRelative(5f, 5f)
            verticalLineToRelative(-6.73f); lineToRelative(4.25f, 4.25f)
            curveToRelative(-0.67f, 0.52f, -1.42f, 0.93f, -2.25f, 1.18f)
            verticalLineToRelative(2.06f)
            curveToRelative(1.38f, -0.31f, 2.63f, -0.95f, 3.69f, -1.81f)
            lineTo(19.73f, 21f); lineTo(21f, 19.73f); lineToRelative(-9f, -9f); lineTo(4.27f, 3f); close()
            moveTo(12f, 4f); lineTo(9.91f, 6.09f); lineTo(12f, 8.18f); verticalLineTo(4f); close()
        }
    }

    val Language: ImageVector by lazy {
        icon("Language") {
            moveTo(11.99f, 2f)
            curveTo(6.47f, 2f, 2f, 6.48f, 2f, 12f)
            reflectiveCurveToRelative(4.47f, 10f, 9.99f, 10f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            reflectiveCurveTo(17.52f, 2f, 11.99f, 2f); close()
            moveTo(18.92f, 8f); horizontalLineToRelative(-2.95f)
            curveToRelative(-0.32f, -1.25f, -0.78f, -2.45f, -1.38f, -3.56f)
            curveToRelative(1.84f, 0.63f, 3.37f, 1.91f, 4.33f, 3.56f); close()
            moveTo(12f, 4.04f)
            curveToRelative(0.83f, 1.2f, 1.48f, 2.53f, 1.91f, 3.96f)
            horizontalLineToRelative(-3.82f)
            curveToRelative(0.43f, -1.43f, 1.08f, -2.76f, 1.91f, -3.96f); close()
            moveTo(4.26f, 14f)
            curveTo(4.1f, 13.36f, 4f, 12.69f, 4f, 12f)
            reflectiveCurveToRelative(0.1f, -1.36f, 0.26f, -2f)
            horizontalLineToRelative(3.38f)
            curveToRelative(-0.08f, 0.66f, -0.14f, 1.32f, -0.14f, 2f)
            reflectiveCurveToRelative(0.06f, 1.34f, 0.14f, 2f); horizontalLineTo(4.26f); close()
            moveTo(5.08f, 16f); horizontalLineToRelative(2.95f)
            curveToRelative(0.32f, 1.25f, 0.78f, 2.45f, 1.38f, 3.56f)
            curveToRelative(-1.84f, -0.63f, -3.37f, -1.9f, -4.33f, -3.56f); close()
            moveTo(8.03f, 8f); horizontalLineTo(5.08f)
            curveToRelative(0.96f, -1.66f, 2.49f, -2.93f, 4.33f, -3.56f)
            curveTo(8.81f, 5.55f, 8.35f, 6.75f, 8.03f, 8f); close()
            moveTo(12f, 19.96f)
            curveToRelative(-0.83f, -1.2f, -1.48f, -2.53f, -1.91f, -3.96f)
            horizontalLineToRelative(3.82f)
            curveToRelative(-0.43f, 1.43f, -1.08f, 2.76f, -1.91f, 3.96f); close()
            moveTo(14.34f, 14f); horizontalLineTo(9.66f)
            curveToRelative(-0.09f, -0.66f, -0.16f, -1.32f, -0.16f, -2f)
            reflectiveCurveToRelative(0.07f, -1.35f, 0.16f, -2f)
            horizontalLineToRelative(4.68f)
            curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2f)
            reflectiveCurveToRelative(-0.07f, 1.34f, -0.16f, 2f); close()
            moveTo(14.59f, 19.56f)
            curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f)
            horizontalLineToRelative(2.95f)
            curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f); close()
            moveTo(16.36f, 14f)
            curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2f)
            reflectiveCurveToRelative(-0.06f, -1.34f, -0.14f, -2f)
            horizontalLineToRelative(3.38f)
            curveToRelative(0.16f, 0.64f, 0.26f, 1.31f, 0.26f, 2f)
            reflectiveCurveToRelative(-0.1f, 1.36f, -0.26f, 2f); horizontalLineToRelative(-3.38f); close()
        }
    }

    val Vibration: ImageVector by lazy {
        icon("Vibration") {
            moveTo(1f, 9f); horizontalLineToRelative(2f); verticalLineToRelative(6f); horizontalLineTo(1f); close()
            moveTo(4f, 7f); horizontalLineToRelative(2f); verticalLineToRelative(10f); horizontalLineTo(4f); close()
            moveTo(21f, 9f); horizontalLineToRelative(2f); verticalLineToRelative(6f); horizontalLineToRelative(-2f); close()
            moveTo(18f, 7f); horizontalLineToRelative(2f); verticalLineToRelative(10f); horizontalLineToRelative(-2f); close()
            moveTo(15.5f, 3f); horizontalLineToRelative(-7f)
            curveTo(7.67f, 3f, 7f, 3.67f, 7f, 4.5f); verticalLineToRelative(15f)
            curveTo(7f, 20.33f, 7.67f, 21f, 8.5f, 21f); horizontalLineToRelative(7f)
            curveToRelative(0.83f, 0f, 1.5f, -0.67f, 1.5f, -1.5f); verticalLineToRelative(-15f)
            curveTo(17f, 3.67f, 16.33f, 3f, 15.5f, 3f); close()
            moveTo(15f, 19f); horizontalLineTo(9f); verticalLineTo(5f); horizontalLineToRelative(6f); verticalLineToRelative(14f); close()
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            moveTo(8f, 19f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(7f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            reflectiveCurveTo(6f, 5.9f, 6f, 7f); verticalLineToRelative(10f)
            curveTo(6f, 18.1f, 6.9f, 19f, 8f, 19f); close()
            moveTo(14f, 7f); verticalLineToRelative(10f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            reflectiveCurveToRelative(2f, -0.9f, 2f, -2f); verticalLineTo(7f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            reflectiveCurveTo(14f, 5.9f, 14f, 7f); close()
        }
    }

    val Bolt: ImageVector by lazy {
        icon("Bolt") {
            moveTo(11f, 21f); horizontalLineToRelative(-1f); lineToRelative(1f, -7f); horizontalLineTo(7.5f)
            curveToRelative(-0.88f, 0f, -0.33f, -0.75f, -0.31f, -0.78f)
            curveTo(8.48f, 10.94f, 10.42f, 7.54f, 13.01f, 3f); horizontalLineToRelative(1f)
            lineToRelative(-1f, 7f); horizontalLineToRelative(3.51f)
            curveToRelative(0.4f, 0f, 0.62f, 0.19f, 0.4f, 0.66f)
            curveTo(12.97f, 17.55f, 11f, 21f, 11f, 21f); close()
        }
    }

    val TouchApp: ImageVector by lazy {
        icon("TouchApp") {
            moveTo(9f, 11.24f); verticalLineTo(7.5f)
            curveTo(9f, 6.12f, 10.12f, 5f, 11.5f, 5f); reflectiveCurveTo(14f, 6.12f, 14f, 7.5f)
            verticalLineToRelative(3.74f)
            curveToRelative(1.21f, -0.81f, 2f, -2.18f, 2f, -3.74f)
            curveTo(16f, 5.01f, 13.99f, 3f, 11.5f, 3f); reflectiveCurveTo(7f, 5.01f, 7f, 7.5f)
            curveTo(7f, 9.06f, 7.79f, 10.43f, 9f, 11.24f); close()
            moveTo(18.84f, 15.87f); lineToRelative(-4.54f, -2.26f)
            curveToRelative(-0.17f, -0.07f, -0.35f, -0.11f, -0.54f, -0.11f)
            horizontalLineTo(13f); verticalLineToRelative(-6f)
            curveTo(13f, 6.67f, 12.33f, 6f, 11.5f, 6f)
            reflectiveCurveTo(10f, 6.67f, 10f, 7.5f); verticalLineToRelative(10.74f)
            lineToRelative(-3.43f, -0.72f)
            curveToRelative(-0.08f, -0.01f, -0.15f, -0.03f, -0.24f, -0.03f)
            curveToRelative(-0.31f, 0f, -0.59f, 0.13f, -0.79f, 0.33f)
            lineToRelative(-0.79f, 0.8f); lineToRelative(4.94f, 4.94f)
            curveTo(9.96f, 23.83f, 10.34f, 24f, 10.75f, 24f)
            horizontalLineToRelative(6.79f)
            curveToRelative(0.75f, 0f, 1.33f, -0.55f, 1.44f, -1.28f)
            lineToRelative(0.75f, -5.27f)
            curveToRelative(0.01f, -0.07f, 0.02f, -0.14f, 0.02f, -0.2f)
            curveTo(19.75f, 16.63f, 19.37f, 16.09f, 18.84f, 15.87f); close()
        }
    }

    val EmojiEvents: ImageVector by lazy {
        icon("EmojiEvents") {
            moveTo(19f, 5f); horizontalLineToRelative(-2f); verticalLineTo(3f); horizontalLineTo(7f)
            verticalLineToRelative(2f); horizontalLineTo(5f)
            curveTo(3.9f, 5f, 3f, 5.9f, 3f, 7f); verticalLineToRelative(1f)
            curveToRelative(0f, 2.55f, 1.92f, 4.63f, 4.39f, 4.94f)
            curveToRelative(0.63f, 1.5f, 1.98f, 2.63f, 3.61f, 2.96f)
            verticalLineTo(19f); horizontalLineTo(7f); verticalLineToRelative(2f)
            horizontalLineToRelative(10f); verticalLineToRelative(-2f); horizontalLineToRelative(-4f)
            verticalLineToRelative(-3.1f)
            curveToRelative(1.63f, -0.33f, 2.98f, -1.46f, 3.61f, -2.96f)
            curveTo(19.08f, 12.63f, 21f, 10.55f, 21f, 8f); verticalLineTo(7f)
            curveTo(21f, 5.9f, 20.1f, 5f, 19f, 5f); close()
            moveTo(5f, 8f); verticalLineTo(7f); horizontalLineToRelative(2f); verticalLineToRelative(3.82f)
            curveTo(5.84f, 10.4f, 5f, 9.3f, 5f, 8f); close()
            moveTo(19f, 8f)
            curveToRelative(0f, 1.3f, -0.84f, 2.4f, -2f, 2.82f)
            verticalLineTo(7f); horizontalLineToRelative(2f); verticalLineTo(8f); close()
        }
    }

    val Block: ImageVector by lazy {
        icon("Block") {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            reflectiveCurveToRelative(4.48f, 10f, 10f, 10f)
            reflectiveCurveToRelative(10f, -4.48f, 10f, -10f)
            reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
            moveTo(4f, 12f)
            curveToRelative(0f, -4.42f, 3.58f, -8f, 8f, -8f)
            curveToRelative(1.85f, 0f, 3.55f, 0.63f, 4.9f, 1.69f)
            lineTo(5.69f, 16.9f)
            curveTo(4.63f, 15.55f, 4f, 13.85f, 4f, 12f); close()
            moveTo(12f, 20f)
            curveToRelative(-1.85f, 0f, -3.55f, -0.63f, -4.9f, -1.69f)
            lineTo(18.31f, 7.1f)
            curveTo(19.37f, 8.45f, 20f, 10.15f, 20f, 12f)
            curveTo(20f, 16.42f, 16.42f, 20f, 12f, 20f); close()
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            moveTo(18f, 8f); horizontalLineToRelative(-1f); verticalLineTo(6f)
            curveToRelative(0f, -2.76f, -2.24f, -5f, -5f, -5f)
            reflectiveCurveTo(7f, 3.24f, 7f, 6f); verticalLineToRelative(2f)
            horizontalLineTo(6f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(10f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(10f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(12f, 17f)
            curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f)
            reflectiveCurveToRelative(0.9f, -2f, 2f, -2f)
            reflectiveCurveToRelative(2f, 0.9f, 2f, 2f)
            reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f); close()
            moveTo(15.1f, 8f); horizontalLineTo(8.9f); verticalLineTo(6f)
            curveToRelative(0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
            reflectiveCurveToRelative(3.1f, 1.39f, 3.1f, 3.1f); verticalLineToRelative(2f); close()
        }
    }
}
