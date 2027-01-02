package com.moddy.moddylauncher.presentation.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration.Companion.milliseconds

enum class LauncherToastKind {
    SUCCESS,
    INFO,
    WARNING,
    ERROR,
}

data class LauncherToast(
    val id: Long,
    val title: String,
    val message: String,
    val kind: LauncherToastKind = LauncherToastKind.SUCCESS,
)

/**
 * Lightweight, non-blocking floating toast notification bus shared across the launcher
 * so in-instance actions (enabling/disabling mods, updates, saves, etc.) surface in the
 * same floating HUD stack as [DownloadNotificationHud].
 */
object LauncherToastBus {
    private const val MAX_VISIBLE_TOASTS = 3
    private val nextId = AtomicLong(1L)
    private val _toasts = MutableStateFlow<List<LauncherToast>>(emptyList())
    val toasts: StateFlow<List<LauncherToast>> = _toasts.asStateFlow()

    fun show(
        title: String,
        message: String = "",
        kind: LauncherToastKind = LauncherToastKind.SUCCESS,
    ): Long {
        val id = nextId.getAndIncrement()
        val toast = LauncherToast(
            id = id,
            title = title.trim(),
            message = message.trim(),
            kind = kind,
        )
        _toasts.update { current ->
            (current + toast).takeLast(MAX_VISIBLE_TOASTS)
        }
        return id
    }

    fun dismiss(id: Long) {
        _toasts.update { current -> current.filterNot { it.id == id } }
    }

    fun clear() {
        _toasts.value = emptyList()
    }
}

@Composable
fun LauncherToastHost(
    modifier: Modifier = Modifier,
) {
    val toasts by LauncherToastBus.toasts.collectAsState()
    val style = ModdyTheme.style

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End,
        modifier = modifier,
    ) {
        toasts.forEach { toast ->
            key(toast.id) {
                LaunchedEffect(toast.id) {
                    val durationMs = if (toast.kind == LauncherToastKind.ERROR) 4200L else 2800L
                    delay(durationMs.milliseconds)
                    LauncherToastBus.dismiss(toast.id)
                }

                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(style.animMs(180))) +
                        slideInVertically(tween(style.animMs(180))) { it / 2 },
                    exit = fadeOut(tween(style.animMs(150))) +
                        slideOutVertically(tween(style.animMs(150))) { it / 2 },
                ) {
                    LauncherToastCard(
                        toast = toast,
                        onDismiss = { LauncherToastBus.dismiss(toast.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LauncherToastCard(
    toast: LauncherToast,
    onDismiss: () -> Unit,
) {
    val style = ModdyTheme.style
    val cardShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val accentColor = when (toast.kind) {
        LauncherToastKind.SUCCESS -> ModdyColors.StatusReady
        LauncherToastKind.INFO -> ModdyColors.Info
        LauncherToastKind.WARNING -> ModdyColors.AccentBright
        LauncherToastKind.ERROR -> ModdyColors.DangerBright
    }
    val icon = when (toast.kind) {
        LauncherToastKind.SUCCESS -> ModdyIcons.Check
        LauncherToastKind.INFO -> ModdyIcons.Check
        LauncherToastKind.WARNING -> ModdyIcons.Warning
        LauncherToastKind.ERROR -> ModdyIcons.Warning
    }

    Row(
        modifier = Modifier
            .width(360.dp)
            .clip(cardShape)
            .background(ModdyColors.SurfaceElevated)
            .then(
                if (style.showBorders) {
                    Modifier.border(style.borderWidthDp.dp, ModdyColors.BorderStrong, cardShape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onDismiss)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(if (toast.message.isNotBlank()) 64.dp else 46.dp)
                .background(accentColor),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = toast.title,
                        color = ModdyColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }

                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = ModdyIcons.Close,
                    contentDescription = tr("common.close"),
                    tint = ModdyColors.TextSecondary,
                    modifier = Modifier
                        .size(15.dp)
                        .clickable(onClick = onDismiss)
                        .pointerHoverIcon(PointerIcon.Hand),
                )
            }

            if (toast.message.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = toast.message,
                    color = ModdyColors.TextMenuIdle,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
