package com.linktoqr.app

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun CreateScreen(
    model: QrViewModel,
    scroll: ScrollState,
    onPaste: () -> Unit,
    onGenerate: () -> Unit,
    sharing: Boolean,
    onShare: (Bitmap) -> Unit,
) {
    val previewFocus = remember { BringIntoViewRequester() }
    val generated = model.generated
    LaunchedEffect(generated) {
        if (generated != null) previewFocus.bringIntoView()
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = 23.dp, end = 23.dp, top = 16.dp, bottom = 19.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        PageHeadline(
            first = "Your links.",
            second = "In a QR.",
            detail = "Make a QR code from any web link and share it as an image.",
        )

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Website link", style = MaterialTheme.typography.titleMedium, color = Ink)
            OutlinedTextField(
                value = model.linkInput,
                onValueChange = model::updateLink,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Website link" },
                placeholder = { Text("https://example.com", fontSize = 15.sp, color = MutedInk) },
                singleLine = true,
                isError = model.linkError != null,
                supportingText = model.linkError?.let { error -> { Text(error) } },
                leadingIcon = { QrIcon(Glyph.Link, Grape, Modifier.size(20.dp)) },
                trailingIcon = {
                    val glyph = if (model.linkInput.isEmpty()) Glyph.Paste else Glyph.Clear
                    val title = if (model.linkInput.isEmpty()) "Paste link" else "Clear link"
                    IconButton(
                        onClick = { if (model.linkInput.isEmpty()) onPaste() else model.updateLink("") },
                        modifier = Modifier.semantics { contentDescription = title },
                    ) { QrIcon(glyph, Grape, Modifier.size(20.dp)) }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGenerate() }),
                shape = RoundedCornerShape(17.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = White,
                    unfocusedContainerColor = White,
                    errorContainerColor = White,
                    unfocusedBorderColor = Border,
                ),
            )
            ActionButton(
                if (model.generating) "Making your QR…" else "Generate QR",
                Glyph.Qr,
                onGenerate,
                Modifier.fillMaxWidth(),
                busy = model.generating,
            )
        }

        PreviewCard(generated, sharing, onShare, Modifier.bringIntoViewRequester(previewFocus))
    }
}

@Composable
internal fun PageHeadline(first: String, second: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
            Text(first, style = MaterialTheme.typography.displayLarge, color = Ink)
            Text(second, style = MaterialTheme.typography.displayLarge, color = Grape)
        }
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
    }
}

@Composable
private fun PreviewCard(generated: GeneratedQr?, sharing: Boolean, onShare: (Bitmap) -> Unit, modifier: Modifier) {
    val motion = LocalMotionAllowed.current
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(generated, motion) {
        if (generated == null || !motion) {
            reveal.snapTo(1f)
        } else {
            reveal.snapTo(0f)
            reveal.animateTo(1f, spring(dampingRatio = 0.47f, stiffness = 235f))
        }
    }
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(Lilac).border(1.dp, LilacLine, shape),
    ) {
        Box(Modifier.fillMaxWidth().height(171.dp), contentAlignment = Alignment.Center) {
            PreviewDecoration(reveal.value, generated != null)
            Box(
                Modifier.graphicsLayer {
                    rotationZ = if (generated == null) -8f else (1f - reveal.value) * -9f
                    val zoom = if (generated == null) 1f else 0.73f + reveal.value * 0.27f
                    scaleX = zoom
                    scaleY = zoom
                },
                contentAlignment = Alignment.Center,
            ) {
                val sticker = RoundedCornerShape(16.dp)
                Box(Modifier.size(124.dp).graphicsLayer { translationX = 4.dp.toPx(); translationY = 6.dp.toPx() }
                    .background(ColorForStickerShadow, sticker))
                Box(
                    Modifier.size(124.dp).clip(sticker).background(White).border(1.dp, LilacLine, sticker).padding(5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (generated == null) PlaceholderQr()
                    else Image(generated.bitmap.asImageBitmap(), contentDescription = "Generated QR code", Modifier.size(113.dp))
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 17.dp, end = 17.dp, bottom = 15.dp)) {
            Text(
                if (generated == null) "QR preview" else "Ready to share!",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
            if (generated == null) {
                Text("Your code will appear here.", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
            } else {
                ActionButton(
                    if (sharing) "Preparing image…" else "Share PNG",
                    Glyph.Share,
                    { onShare(generated.bitmap) },
                    Modifier.fillMaxWidth().padding(top = 9.dp),
                    background = Ink,
                    busy = sharing,
                )
            }
        }
    }
}

private val ColorForStickerShadow = androidx.compose.ui.graphics.Color(0xFFBBA6EF)

@Composable
private fun PreviewDecoration(reveal: Float, ready: Boolean) {
    Canvas(Modifier.fillMaxWidth().height(171.dp)) {
        val width = size.width
        val height = size.height
        drawCircle(LilacLine, 65.dp.toPx(), center, style = Stroke(1.dp.toPx()))
        drawCircle(LilacLine, 79.dp.toPx(), center, style = Stroke(1.dp.toPx()))
        drawCircle(LilacLine.copy(alpha = 0.55f), 95.dp.toPx(), center, style = Stroke(1.dp.toPx()))
        rotate(-12f, pivot = Offset(width * .18f, height * .66f)) {
            drawRoundRect(Marigold, Offset(width * .13f, height * .57f), Size(38.dp.toPx(), 31.dp.toPx()), CornerRadius(10.dp.toPx()))
            sparkle(Ink, Offset(width * .13f + 19.dp.toPx(), height * .57f + 15.dp.toPx()), 8.dp.toPx())
        }
        val burst = if (ready) 1.05f + (1f - reveal).coerceIn(0f, 1f) * 0.52f else 1f
        sparkle(Peach, Offset(width * .79f, height * .31f), 20.dp.toPx() * burst)
        sparkle(Grape, Offset(width * .84f, height * .58f), 8.dp.toPx() * burst)
        sparkle(Grape, Offset(width * .19f, height * .22f), 7.dp.toPx())
        drawCircle(Grape.copy(alpha = 0.45f), 2.dp.toPx(), Offset(width * .74f, height * .74f))
        drawCircle(Peach, 3.dp.toPx(), Offset(width * .25f, height * .40f))
        if (ready) {
            sparkle(White, Offset(width * .69f, height * .15f), 7.dp.toPx() * burst)
            sparkle(Grape, Offset(width * .30f, height * .80f), 5.dp.toPx() * burst)
        }
    }
}

@Composable
private fun PlaceholderQr() {
    Canvas(Modifier.size(77.dp)) {
        val unit = size.width / 8f
        fun block(x: Int, y: Int, width: Int = 1, height: Int = 1, color: androidx.compose.ui.graphics.Color = Grape) {
            drawRoundRect(color, Offset(x * unit, y * unit), Size(unit * width, unit * height), CornerRadius(unit * 0.18f))
        }
        listOf(0 to 0, 5 to 0, 0 to 5).forEach { (x, y) ->
            block(x, y, 3, 3)
            block(x + 1, y + 1, color = White)
        }
        block(4, 3, 2, 1)
        block(2, 4)
        block(6, 4, color = Peach)
        block(5, 5, 1, 2)
        block(7, 6, color = Peach)
        block(6, 7)
        block(4, 7)
    }
}
