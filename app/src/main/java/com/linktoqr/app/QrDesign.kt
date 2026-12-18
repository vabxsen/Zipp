package com.linktoqr.app

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Paper = Color(0xFFFFF9EF)
internal val Ink = Color(0xFF232039)
internal val MutedInk = Color(0xFF5F5872)
internal val Grape = Color(0xFF5B3ED0)
internal val Lilac = Color(0xFFEAE1FF)
internal val LilacLine = Color(0xFFD8C8F9)
internal val Marigold = Color(0xFFFFE286)
internal val Peach = Color(0xFFFF9273)
internal val Mint = Color(0xFFBDEDD7)
internal val White = Color(0xFFFFFFFF)
internal val Border = Color(0xFFE5DCD4)
internal val CameraInk = Color(0xFF25223B)

internal val LocalMotionAllowed = staticCompositionLocalOf { true }

@Composable
internal fun LinkToQrTheme(content: @Composable () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val setting = Settings.Global.ANIMATOR_DURATION_SCALE
    var motion by remember(resolver) { mutableStateOf(Settings.Global.getFloat(resolver, setting, 1f) > 0f) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                motion = Settings.Global.getFloat(resolver, setting, 1f) > 0f
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(setting), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    CompositionLocalProvider(LocalMotionAllowed provides motion) {
        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = Grape,
                onPrimary = White,
                primaryContainer = Lilac,
                onPrimaryContainer = Ink,
                secondary = Color(0xFF3D6556),
                secondaryContainer = Mint,
                background = Paper,
                onBackground = Ink,
                surface = Paper,
                onSurface = Ink,
                onSurfaceVariant = MutedInk,
                outline = Border,
                error = Color(0xFFA72943),
                surfaceContainerHigh = Lilac,
            ),
            typography = Typography(
                displayLarge = TextStyle(
                    fontSize = 45.sp, lineHeight = 47.sp, fontWeight = FontWeight.Black, letterSpacing = (-2.4).sp,
                ),
                headlineSmall = TextStyle(
                    fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp,
                ),
                titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
                bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
                bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
                labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
            ),
            content = content,
        )
    }
}

internal enum class Glyph { Qr, Scan, Link, Paste, Clear, Arrow, Share, Photo, Camera, Flash, Copy, Tick }

@Composable
internal fun QrIcon(glyph: Glyph, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(23.dp)) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun line(vararg points: Pair<Float, Float>) {
                drawPath(Path().apply {
                    moveTo(points.first().first, points.first().second)
                    points.drop(1).forEach { (x, y) -> lineTo(x, y) }
                }, tint, style = stroke)
            }
            fun rect(x: Float, y: Float, width: Float, height: Float, radius: Float = 1.7f) {
                drawRoundRect(tint, Offset(x, y), Size(width, height), CornerRadius(radius), style = stroke)
            }
            when (glyph) {
                Glyph.Qr -> {
                    rect(3.5f, 3.5f, 6.5f, 6.5f)
                    rect(14f, 3.5f, 6.5f, 6.5f)
                    rect(3.5f, 14f, 6.5f, 6.5f)
                    line(14f to 14f, 17f to 14f, 17f to 17f, 20.5f to 17f, 20.5f to 20.5f)
                    drawCircle(tint, 1f, Offset(14.5f, 20.3f))
                    drawCircle(tint, 0.8f, Offset(6.75f, 6.75f))
                    drawCircle(tint, 0.8f, Offset(17.25f, 6.75f))
                    drawCircle(tint, 0.8f, Offset(6.75f, 17.25f))
                }
                Glyph.Scan -> {
                    line(3.5f to 8f, 3.5f to 3.5f, 8f to 3.5f)
                    line(16f to 3.5f, 20.5f to 3.5f, 20.5f to 8f)
                    line(20.5f to 16f, 20.5f to 20.5f, 16f to 20.5f)
                    line(8f to 20.5f, 3.5f to 20.5f, 3.5f to 16f)
                    line(6f to 12f, 18f to 12f)
                }
                Glyph.Link -> {
                    drawPath(Path().apply {
                        moveTo(10f, 8.7f)
                        lineTo(13.4f, 5.3f)
                        cubicTo(17.2f, 1.5f, 22.5f, 6.8f, 18.7f, 10.6f)
                        lineTo(15.3f, 14f)
                        moveTo(8.7f, 10f)
                        lineTo(5.3f, 13.4f)
                        cubicTo(1.5f, 17.2f, 6.8f, 22.5f, 10.6f, 18.7f)
                        lineTo(14f, 15.3f)
                    }, tint, style = stroke)
                    line(8.8f to 15.2f, 15.2f to 8.8f)
                }
                Glyph.Paste -> {
                    line(8f to 5.5f, 4.5f to 5.5f, 4.5f to 20.5f, 19.5f to 20.5f, 19.5f to 5.5f, 16f to 5.5f)
                    rect(8f, 3.5f, 8f, 4f, 1f)
                    line(8.5f to 12f, 15.5f to 12f)
                    line(8.5f to 16f, 13f to 16f)
                }
                Glyph.Clear -> {
                    line(6f to 6f, 18f to 18f)
                    line(18f to 6f, 6f to 18f)
                }
                Glyph.Arrow -> {
                    line(4f to 12f, 19.5f to 12f)
                    line(14f to 6.5f, 19.5f to 12f, 14f to 17.5f)
                }
                Glyph.Share -> {
                    line(6.5f to 13f, 4.5f to 13f, 4.5f to 20.5f, 19.5f to 20.5f, 19.5f to 13f, 17.5f to 13f)
                    line(12f to 15.5f, 12f to 3.5f)
                    line(7.5f to 8f, 12f to 3.5f, 16.5f to 8f)
                }
                Glyph.Photo -> {
                    rect(3.5f, 4.5f, 17f, 15f)
                    drawCircle(tint, 1.65f, Offset(9f, 9.5f), style = stroke)
                    line(4f to 17f, 9f to 13f, 12f to 16f, 16.5f to 11.5f, 20f to 15f)
                }
                Glyph.Camera -> {
                    line(3f to 8f, 7.5f to 8f, 9f to 5.5f, 15f to 5.5f, 16.5f to 8f, 21f to 8f, 21f to 19f, 3f to 19f, 3f to 8f)
                    drawCircle(tint, 3.5f, Offset(12f, 13.5f), style = stroke)
                }
                Glyph.Flash ->
                    line(13.8f to 2.8f, 5.5f to 13.4f, 11f to 13.4f, 10.2f to 21.2f, 18.5f to 10.6f, 13f to 10.6f, 13.8f to 2.8f)
                Glyph.Copy -> {
                    line(8f to 16f, 4f to 16f, 4f to 4f, 16f to 4f, 16f to 8f)
                    rect(8f, 8f, 12f, 12f)
                }
                Glyph.Tick -> line(4.5f to 12f, 9.5f to 17f, 19.5f to 7f)
            }
        }
    }
}

internal fun DrawScope.sparkle(color: Color, center: Offset, radius: Float, narrow: Float = 0.22f) {
    val (x, y) = center
    val middle = radius * narrow
    drawPath(Path().apply {
        moveTo(x, y - radius)
        lineTo(x + middle, y - middle)
        lineTo(x + radius, y)
        lineTo(x + middle, y + middle)
        lineTo(x, y + radius)
        lineTo(x - middle, y + middle)
        lineTo(x - radius, y)
        lineTo(x - middle, y - middle)
        close()
    }, color)
}

@Composable
internal fun ActionButton(
    text: String,
    glyph: Glyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Grape,
    foreground: Color = White,
    busy: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val target = if (pressed && LocalMotionAllowed.current) 0.965f else 1f
    val scale by animateFloatAsState(target, spring(dampingRatio = 0.48f, stiffness = 580f), label = "button spring")
    val shape = RoundedCornerShape(17.dp)
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(background)
            .clickable(interactionSource = interaction, indication = ripple(), enabled = !busy, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 53.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(19.dp), color = foreground, strokeWidth = 2.dp)
            } else {
                QrIcon(glyph, foreground, Modifier.size(20.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = foreground)
        }
    }
}
