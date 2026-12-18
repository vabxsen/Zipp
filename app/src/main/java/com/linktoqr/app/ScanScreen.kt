package com.linktoqr.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@Composable
internal fun ScanScreen(
    activity: ComponentActivity,
    model: QrViewModel,
    selected: Boolean,
    scroll: ScrollState,
) {
    val permission = Manifest.permission.CAMERA
    fun cameraAllowed() = ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(cameraAllowed()) }
    var permissionPending by rememberSaveable { mutableStateOf(false) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    var torchAvailable by remember { mutableStateOf(false) }
    var torch by remember { mutableStateOf(false) }

    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) allowed = cameraAllowed()
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    val askForCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        permissionPending = false
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        pickerOpen = false
        if (uri != null) model.readPhoto(activity, uri)
    }

    val live = selected && model.cameraEnabled && allowed && !pickerOpen &&
        !model.scanningPhoto && model.scanMatch == null
    LaunchedEffect(live) {
        if (!live) {
            torchAvailable = false
            torch = false
        }
    }
    val denied = model.cameraRequested && !allowed && !permissionPending
    val settingsNeeded = denied && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    val cameraButton = when {
        live -> "Pause camera"
        settingsNeeded -> "Open settings"
        denied -> "Allow camera"
        else -> "Start camera"
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = 23.dp, end = 23.dp, top = 16.dp, bottom = 19.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PageHeadline(
            first = "Spot it.",
            second = "Scan it.",
            detail = "Point your camera at a QR code or choose a photo.",
        )
        Box(
            Modifier.fillMaxWidth().height(262.dp).clip(RoundedCornerShape(24.dp)).background(CameraInk),
            contentAlignment = Alignment.Center,
        ) {
            if (live) {
                QrCamera(
                    modifier = Modifier.fillMaxSize(),
                    onDecoded = model::showResult,
                    onFailure = {
                        model.cameraEnabled = false
                        cameraFailed = true
                    },
                    onTorchAvailable = { torchAvailable = it },
                    torch = torch,
                )
            }
            CameraArt(live)
            if (!live) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Lilac), contentAlignment = Alignment.Center) {
                        QrIcon(if (model.scanMatch != null) Glyph.Tick else Glyph.Camera, Grape, Modifier.size(25.dp))
                    }
                    Text(
                        when {
                            model.scanningPhoto -> "Reading photo…"
                            model.scanMatch != null -> "QR code found"
                            else -> "Camera is off"
                        },
                        color = White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Row(
                    Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CameraInk.copy(alpha = 0.92f))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(7.dp).clip(RoundedCornerShape(7.dp)).background(Mint))
                    Text("Live camera", style = MaterialTheme.typography.labelMedium, color = White)
                }
                if (torchAvailable) {
                    IconToggleButton(
                        checked = torch,
                        onCheckedChange = { torch = it },
                        modifier = Modifier.align(Alignment.TopEnd).padding(9.dp)
                            .clip(RoundedCornerShape(15.dp)).background(if (torch) Marigold else CameraInk)
                            .semantics { contentDescription = "Flashlight" },
                    ) {
                        QrIcon(Glyph.Flash, if (torch) Ink else White, Modifier.size(21.dp))
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            ActionButton(
                cameraButton,
                Glyph.Camera,
                onClick = {
                    cameraFailed = false
                    model.clearPhotoError()
                    if (live) {
                        model.cameraEnabled = false
                    } else {
                        model.cameraEnabled = true
                        if (!allowed) {
                            if (settingsNeeded) {
                                activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)))
                            } else {
                                model.cameraRequested = true
                                permissionPending = true
                                askForCamera.launch(permission)
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                busy = permissionPending,
            )
            ActionButton(
                if (model.scanningPhoto) "Reading…" else "Pick a photo",
                Glyph.Photo,
                onClick = {
                    pickerOpen = true
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f),
                busy = pickerOpen || model.scanningPhoto,
                background = Lilac,
                foreground = Grape,
            )
        }

        val info = model.photoError ?: when {
            cameraFailed -> "Camera unavailable. You can still pick a photo."
            denied -> "Give camera access to scan live, or pick a photo."
            live -> "Fit the whole QR code inside the frame."
            else -> null
        }
        if (info != null) {
            val error = model.photoError != null
            Text(
                info,
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (error) Color(0xFFFFE5E7) else White)
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = if (error) MaterialTheme.colorScheme.error else MutedInk,
            )
        }
    }
}

@Composable
private fun CameraArt(live: Boolean) {
    val motion = LocalMotionAllowed.current
    val position = if (live && motion) {
        val transition = rememberInfiniteTransition(label = "scanner light")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse),
            label = "scan sweep",
        )
    } else {
        null
    }
    Canvas(Modifier.fillMaxSize()) {
        val side = minOf(size.width - 75.dp.toPx(), size.height - 56.dp.toPx()).coerceAtLeast(32.dp.toPx())
        val left = (size.width - side) / 2
        val top = (size.height - side) / 2
        val right = left + side
        val bottom = top + side
        val corner = 23.dp.toPx()
        if (live) {
            val shade = CameraInk.copy(alpha = 0.50f)
            drawRect(shade, size = androidx.compose.ui.geometry.Size(size.width, top))
            drawRect(shade, Offset(0f, bottom), androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
            drawRect(shade, Offset(0f, top), androidx.compose.ui.geometry.Size(left, side))
            drawRect(shade, Offset(right, top), androidx.compose.ui.geometry.Size(size.width - right, side))
        } else {
            drawRect(Brush.radialGradient(listOf(Color(0xFF4F4077), CameraInk), radius = size.width * 0.64f))
            val step = 19.dp.toPx()
            var y = step
            while (y < size.height) {
                var x = step
                while (x < size.width) {
                    drawCircle(Lilac.copy(alpha = 0.16f), 1.dp.toPx(), Offset(x, y))
                    x += step
                }
                y += step
            }
            sparkle(Marigold, Offset(left - 13.dp.toPx(), top + corner), 9.dp.toPx())
            sparkle(Peach, Offset(right + 17.dp.toPx(), bottom - corner), 12.dp.toPx())
        }

        drawPath(Path().apply {
            moveTo(left, top + corner); lineTo(left, top); lineTo(left + corner, top)
            moveTo(right - corner, top); lineTo(right, top); lineTo(right, top + corner)
            moveTo(right, bottom - corner); lineTo(right, bottom); lineTo(right - corner, bottom)
            moveTo(left + corner, bottom); lineTo(left, bottom); lineTo(left, bottom - corner)
        }, if (live) Mint else Lilac, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        if (live) {
            val y = top + side * (0.10f + 0.80f * (position?.value ?: 0.5f))
            val start = Offset(left + 6.dp.toPx(), y)
            val end = Offset(right - 6.dp.toPx(), y)
            drawLine(Brush.horizontalGradient(listOf(Color.Transparent, Mint.copy(alpha = 0.25f), Color.Transparent), start.x, end.x), start, end, 8.dp.toPx())
            drawLine(Brush.horizontalGradient(listOf(Mint.copy(alpha = 0.18f), Mint, Mint.copy(alpha = 0.18f)), start.x, end.x), start, end, 2.dp.toPx())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResultSheet(
    result: DecodedQr,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onOpen: (String) -> Unit,
) {
    val text = result.text
    val link = text != null && isWebLink(text)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = Paper,
        contentColor = Ink,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 23.dp, end = 23.dp, bottom = 21.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Mint), contentAlignment = Alignment.Center) {
                    QrIcon(Glyph.Tick, Ink, Modifier.size(21.dp))
                }
                Text("QR code found!", Modifier.semantics { heading() }, color = Ink, style = MaterialTheme.typography.headlineSmall)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(White).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(if (link) "Web link" else "QR content", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                SelectionContainer {
                    Text(
                        text ?: result.byteCount?.let { "Binary QR code · $it bytes" } ?: "No readable text in this QR code.",
                        Modifier.fillMaxWidth().heightIn(max = 131.dp).verticalScroll(rememberScrollState()),
                        color = MutedInk,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (text != null) {
                if (link) ActionButton("Open link", Glyph.Arrow, { onOpen(text) }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ActionButton("Copy", Glyph.Copy, { onCopy(text) }, Modifier.weight(1f), Lilac, Grape)
                    ActionButton("Share", Glyph.Share, { onShare(text) }, Modifier.weight(1f), Lilac, Grape)
                }
            }
            ActionButton(
                "Scan again", Glyph.Scan, onDismiss, Modifier.fillMaxWidth(),
                background = if (link) Ink else Grape,
            )
        }
    }
}
