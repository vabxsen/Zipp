package com.linktoqr.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val model: QrViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val paper = android.graphics.Color.rgb(255, 249, 239)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(paper, paper),
            navigationBarStyle = SystemBarStyle.light(paper, paper),
        )
        setContent {
            LinkToQrTheme {
                QrApp(this, model)
            }
        }
    }
}

@Composable
private fun QrApp(activity: ComponentActivity, model: QrViewModel) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val createScroll = rememberScrollState()
    val scanScroll = rememberScrollState()
    val clipboard = remember(activity) { activity.getSystemService(ClipboardManager::class.java) }
    val motion = LocalMotionAllowed.current
    var sharingImage by remember { mutableStateOf(false) }

    LaunchedEffect(model.scanMatch?.id) {
        if (model.scanMatch != null) {
            val haptic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(haptic)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            BrandHeader()
            AnimatedContent(
                targetState = model.selectedTab,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    if (!motion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        val direction = if (targetState == QrTab.Scan) 1 else -1
                        (fadeIn(tween(230)) + slideInHorizontally(tween(240)) { direction * it / 12 }) togetherWith
                            fadeOut(tween(140))
                    }
                },
                label = "page transition",
            ) { tab ->
                when (tab) {
                    QrTab.Create -> CreateScreen(
                        model = model,
                        scroll = createScroll,
                        onPaste = {
                            val text = clipboard?.primaryClip?.let { clip ->
                                if (clip.itemCount > 0) clip.getItemAt(0).coerceToText(activity)?.toString() else null
                            }
                            if (text.isNullOrBlank()) scope.launch { snackbar.showSnackbar("Clipboard is empty") }
                            else model.updateLink(text)
                        },
                        onGenerate = {
                            keyboard?.hide()
                            focus.clearFocus()
                            model.generate()
                        },
                        sharing = sharingImage,
                        onShare = { image ->
                            if (!sharingImage) {
                                sharingImage = true
                                scope.launch {
                                    try {
                                        val intent = withContext(Dispatchers.IO) {
                                            makeImageShareIntent(activity.applicationContext, image)
                                        }
                                        activity.startActivity(Intent.createChooser(intent, "Share QR code"))
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        snackbar.showSnackbar("Couldn’t share the QR image. Try again.")
                                    } finally {
                                        sharingImage = false
                                    }
                                }
                            }
                        },
                    )
                    QrTab.Scan -> ScanScreen(
                        activity = activity,
                        model = model,
                        selected = model.selectedTab == tab,
                        scroll = scanScroll,
                    )
                }
            }
            TabBar(model.selectedTab) {
                keyboard?.hide()
                focus.clearFocus()
                model.selectedTab = it
            }
        }

        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(start = 16.dp, end = 16.dp, bottom = 73.dp),
        )
    }

    val match = model.scanMatch
    if (model.selectedTab == QrTab.Scan && match != null) {
        ResultSheet(
            result = match.qr,
            onDismiss = model::scanAgain,
            onCopy = { value ->
                clipboard?.setPrimaryClip(ClipData.newPlainText("QR content", value))
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    android.widget.Toast.makeText(activity, "Copied to clipboard", android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            onShare = { value ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, value)
                }
                activity.launchWithFeedback(Intent.createChooser(intent, "Share QR content"), "Sharing is unavailable.")
            },
            onOpen = { value ->
                val uri = value.toUri().normalizeScheme()
                activity.launchWithFeedback(Intent(Intent.ACTION_VIEW, uri), "No app is available to open this link.")
            },
        )
    }
}

private fun Context.launchWithFeedback(intent: Intent, message: String) {
    try {
        startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun BrandHeader() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 23.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(37.dp).clip(RoundedCornerShape(12.dp)).background(Grape), contentAlignment = Alignment.Center) {
            QrIcon(Glyph.Qr, White, Modifier.size(22.dp))
        }
        Text(
            stringResource(R.string.app_name),
            color = Ink,
            fontSize = 19.sp,
            letterSpacing = (-0.5).sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun TabBar(tab: QrTab, onChange: (QrTab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Paper)) {
        Spacer(Modifier.fillMaxWidth().size(1.dp).background(Border))
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 22.dp, vertical = 9.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            QrTab.entries.forEach { option ->
                val active = tab == option
                val shape = RoundedCornerShape(15.dp)
                val color = if (active) Grape else MutedInk
                Row(
                    Modifier.weight(1f)
                        .clip(shape)
                        .background(if (active) Lilac else Paper)
                        .then(if (active) Modifier.border(1.dp, LilacLine, shape) else Modifier)
                        .selectable(selected = active, role = Role.Tab, onClick = { onChange(option) })
                        .heightIn(min = 46.dp)
                        .padding(vertical = 8.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QrIcon(if (option == QrTab.Create) Glyph.Qr else Glyph.Scan, color, Modifier.size(20.dp))
                    Text(option.name, color = color, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
