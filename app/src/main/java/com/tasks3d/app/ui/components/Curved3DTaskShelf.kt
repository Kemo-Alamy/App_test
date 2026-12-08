package com.tasks3d.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.tasks3d.app.data.TaskEntity
import com.tasks3d.app.ui.TaskWithSubtasks
import com.tasks3d.app.ui.formatDueDate
import com.tasks3d.app.ui.theme.LocalStrings
import com.tasks3d.app.ui.theme.PriorityAmber
import com.tasks3d.app.ui.theme.PriorityCrimson
import com.tasks3d.app.ui.theme.StarGold
import kotlin.math.*

private fun smoothstep01(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
private fun bumpB(r: Float): Float = if (abs(r) < 1f) (r + sin(PI.toFloat() * r) / PI.toFloat()) / 2f else sign(r) * 0.5f
private fun integrateScreenX(uAbs: Float, uScale: Float): Float {
    val steps = (uAbs / 6f).toInt().coerceAtLeast(1).coerceAtMost(120)
    val du = uAbs / steps; var sum = 0f
    for (i in 0 until steps) { val u = (i + 0.5f) * du; sum += du / (1f + (u / uScale).pow(1.55f)) }
    return sum
}

@Composable
fun Curved3DTaskShelf(
    tasks: List<TaskWithSubtasks>, darkTheme: Boolean,
    onToggleTask: (TaskEntity) -> Unit, onToggleStar: (TaskEntity) -> Unit,
    onToggleSubtask: (TaskEntity) -> Unit, onOpenTask: (TaskWithSubtasks) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tasks.isEmpty()) return
    val strings = LocalStrings.current
    var targetIndex by remember { mutableIntStateOf(0) }
    val clampedTarget = targetIndex.coerceIn(0, tasks.lastIndex)
    if (clampedTarget != targetIndex) targetIndex = clampedTarget

    var targetFloat by remember { mutableFloatStateOf(clampedTarget.toFloat()) }
    var currentPos by remember { mutableFloatStateOf(clampedTarget.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(clampedTarget, isDragging) { if (!isDragging) targetFloat = clampedTarget.toFloat() }
    LaunchedEffect(tasks.size) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    val k = if (isDragging) 18f else 6.2f
                    currentPos += (targetFloat - currentPos) * (1f - exp(-k * dt))
                }
                lastNanos = nanos
            }
        }
    }

    val density = LocalDensity.current
    val activeIdx = currentPos.roundToInt().coerceIn(0, tasks.lastIndex)
    val activeBundle = tasks[activeIdx]

    Column(modifier = modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f).pointerInput(tasks.size) {
                val stepPx = 110f
                detectHorizontalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false; val snapped = targetFloat.roundToInt().coerceIn(0, tasks.lastIndex); targetIndex = snapped; targetFloat = snapped.toFloat() },
                    onDragCancel = { isDragging = false; val snapped = targetFloat.roundToInt().coerceIn(0, tasks.lastIndex); targetIndex = snapped; targetFloat = snapped.toFloat() },
                    onHorizontalDrag = { _, dragAmount -> targetFloat = (targetFloat - dragAmount / stepPx).coerceIn(-0.3f, (tasks.lastIndex + 0.3f)) }
                )
            },
            contentAlignment = Alignment.Center
        ) {
            val widthPx = constraints.maxWidth.toFloat(); val heightPx = constraints.maxHeight.toFloat()
            val cardH = (heightPx * 0.76f).coerceAtLeast(200f); val cardW = (cardH * 0.72f).coerceAtMost(widthPx * 0.68f)
            val spineW = cardW * 0.34f; val gap = cardH * 0.035f; val uDepth = widthPx * 0.42f

            Canvas(Modifier.fillMaxWidth().height(56.dp).align(Alignment.BottomCenter).padding(bottom = 6.dp)) {
                drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = if (darkTheme) 0.40f else 0.16f), Color.Transparent)))
            }

            tasks.forEachIndexed { idx, bundle ->
                val r = idx - currentPos
                val u = r * (spineW + gap) + (cardW - spineW + 1.25f * gap) * bumpB(r)
                if (abs(u) <= uDepth * 2.15f) {
                    val o = smoothstep01(1f - abs(r)); val sc = 1f / (1f + (abs(u) / uDepth).pow(1.55f))
                    val screenX = sign(u) * integrateScreenX(abs(u), uDepth)
                    val screenY = heightPx * 0.16f * (1f - sc) - o * 14f
                    val rotY = sign(u) * min(1f, abs(u) / uDepth) * 44f * (1f - o)
                    val shadeAlpha = min(0.45f, (1f - sc) * 0.55f)
                    val cardZ = 1000f - abs(r) * 10f + o * 120f

                    ShelfTaskCard3D(
                        bundle = bundle, isCenter = o > 0.75f, openFactor = o, shadeAlpha = shadeAlpha,
                        onToggleTask = { onToggleTask(bundle.task) }, onToggleStar = { onToggleStar(bundle.task) },
                        onToggleSubtask = onToggleSubtask,
                        onClick = { if (abs(r) < 0.35f) onOpenTask(bundle) else { targetIndex = idx; targetFloat = idx.toFloat() } },
                        modifier = Modifier.size(with(density) { cardW.toDp() }, with(density) { cardH.toDp() }).zIndex(cardZ)
                            .offset { IntOffset(screenX.roundToInt(), screenY.roundToInt()) }
                            .graphicsLayer { scaleX = sc; scaleY = sc; rotationY = rotY; cameraDistance = 16f * density.density }
                    )
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(enabled = activeIdx > 0, onClick = { val prev = (activeIdx - 1).coerceAtLeast(0); targetIndex = prev; targetFloat = prev.toFloat() }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(30.dp))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(activeBundle.task.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(strings.tapToOpen, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(enabled = activeIdx < tasks.lastIndex, onClick = { val next = (activeIdx + 1).coerceAtMost(tasks.lastIndex); targetIndex = next; targetFloat = next.toFloat() }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                tasks.forEachIndexed { idx, _ ->
                    val isSelected = idx == activeIdx
                    Box(Modifier.size(width = if (isSelected) 22.dp else 8.dp, height = 8.dp).clip(CircleShape).background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)).clickable { targetIndex = idx; targetFloat = idx.toFloat() })
                }
            }
        }
    }
}

@Composable
private fun ShelfTaskCard3D(
    bundle: TaskWithSubtasks, isCenter: Boolean, openFactor: Float, shadeAlpha: Float,
    onToggleTask: () -> Unit, onToggleStar: () -> Unit, onToggleSubtask: (TaskEntity) -> Unit,
    onClick: () -> Unit, modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current; val task = bundle.task; val shape = RoundedCornerShape(24.dp)
    val isOverdue = task.dueDateMillis != null && task.dueDateMillis + 3L * 60 * 60 * 1000 < System.currentTimeMillis()
    val cardText = MaterialTheme.colorScheme.onSurface; val cardMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = when { isOverdue -> MaterialTheme.colorScheme.error; task.isStarred || isCenter -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f); else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f) }

    Surface(modifier = modifier.shadow(if (isCenter) 18.dp else 8.dp, shape).clip(shape).clickable(onClick = onClick), shape = shape, color = MaterialTheme.colorScheme.surface, contentColor = cardText, border = BorderStroke(if (isCenter || isOverdue) 1.6.dp else 1.dp, borderColor)) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Animated3DCheckbox(task.isCompleted, onToggleTask)
                        if (task.priority > 0) { Spacer(Modifier.width(6.dp)); Box(Modifier.size(9.dp).clip(CircleShape).background(if (task.priority == 2) PriorityCrimson else PriorityAmber)) }
                    }
                    IconButton(onClick = onToggleStar) { Icon(if (task.isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder, null, tint = if (task.isStarred) StarGold else cardMuted) }
                }
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(task.title, style = MaterialTheme.typography.headlineSmall, color = if (isOverdue) MaterialTheme.colorScheme.error else cardText, maxLines = if (openFactor > 0.5f) 3 else 4, overflow = TextOverflow.Ellipsis)
                    if (isOverdue) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.overdueBanner, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    if (task.notes.isNotBlank() && openFactor > 0.4f) { Spacer(Modifier.height(8.dp)); Text(task.notes, style = MaterialTheme.typography.bodyMedium, color = cardMuted, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                    if (bundle.subtasks.isNotEmpty() && openFactor > 0.5f) {
                        Spacer(Modifier.height(10.dp))
                        bundle.subtasks.take(3).forEach { sub ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Animated3DCheckbox(sub.isCompleted, { onToggleSubtask(sub) }, size = 16.dp); Spacer(Modifier.width(4.dp))
                                Text(sub.title, style = MaterialTheme.typography.bodyMedium, color = if (sub.isCompleted) cardMuted else cardText, textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (task.dueDateMillis != null) {
                        Surface(shape = RoundedCornerShape(10.dp), color = if (isOverdue) MaterialTheme.colorScheme.error.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Schedule, null, tint = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp)); Text(formatDueDate(task.dueDateMillis, task.hasTime), style = MaterialTheme.typography.labelMedium, color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (task.reminderMode > 0) Icon(if (task.reminderMode == 2) Icons.Rounded.Alarm else Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    if (task.repeatRule > 0) Icon(Icons.Rounded.Repeat, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
            }
            if (shadeAlpha > 0.01f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = shadeAlpha)))
        }
    }
}
