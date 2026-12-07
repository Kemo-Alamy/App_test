package com.tasks3d.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

private fun smoothstep01(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun bumpB(r: Float): Float {
    return if (abs(r) < 1f) {
        (r + sin(PI.toFloat() * r) / PI.toFloat()) / 2f
    } else {
        sign(r) * 0.5f
    }
}

private fun integrateScreenX(uAbs: Float, uScale: Float): Float {
    val steps = (uAbs / 6f).toInt().coerceAtLeast(1).coerceAtMost(120)
    val du = uAbs / steps
    var sum = 0f
    for (i in 0 until steps) {
        val u = (i + 0.5f) * du
        sum += du / (1f + (u / uScale).pow(1.55f))
    }
    return sum
}

@Composable
fun Curved3DTaskShelf(
    tasks: List<TaskWithSubtasks>,
    darkTheme: Boolean,
    onToggleTask: (TaskEntity) -> Unit,
    onToggleStar: (TaskEntity) -> Unit,
    onToggleSubtask: (TaskEntity) -> Unit,
    onSwapOrder: (TaskEntity, TaskEntity) -> Unit,
    onOpenTask: (TaskWithSubtasks) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tasks.isEmpty()) return

    val strings = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    var targetIndex by remember { mutableIntStateOf(0) }
    val clampedTarget = targetIndex.coerceIn(0, tasks.lastIndex)
    if (clampedTarget != targetIndex) {
        targetIndex = clampedTarget
    }

    var targetFloat by remember { mutableFloatStateOf(clampedTarget.toFloat()) }
    var currentPos by remember { mutableFloatStateOf(clampedTarget.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var isReorderMode by remember { mutableStateOf(false) }

    LaunchedEffect(clampedTarget, isDragging) {
        if (!isDragging) {
            targetFloat = clampedTarget.toFloat()
        }
    }

    LaunchedEffect(tasks.size) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    val k = if (isDragging) 18f else 6.2f
                    val alpha = 1f - exp(-k * dt)
                    currentPos += (targetFloat - currentPos) * alpha
                }
                lastNanos = nanos
            }
        }
    }

    val density = LocalDensity.current
    val activeIdx = currentPos.roundToInt().coerceIn(0, tasks.lastIndex)
    val activeBundle = tasks[activeIdx]

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isReorderMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        enabled = activeIdx > 0,
                        onClick = {
                            if (activeIdx > 0) {
                                onSwapOrder(tasks[activeIdx].task, tasks[activeIdx - 1].task)
                                targetIndex = activeIdx - 1
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null)
                    }
                    Text(
                        text = strings.reorderHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        enabled = activeIdx < tasks.lastIndex,
                        onClick = {
                            if (activeIdx < tasks.lastIndex) {
                                onSwapOrder(tasks[activeIdx].task, tasks[activeIdx + 1].task)
                                targetIndex = activeIdx + 1
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    }
                }
                Button(onClick = { isReorderMode = false }) {
                    Text(strings.reorderDone)
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(tasks.size) {
                    val stepPx = 110f
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            val snapped = targetFloat.roundToInt().coerceIn(0, tasks.lastIndex)
                            targetIndex = snapped
                            targetFloat = snapped.toFloat()
                        },
                        onDragCancel = {
                            isDragging = false
                            val snapped = targetFloat.roundToInt().coerceIn(0, tasks.lastIndex)
                            targetIndex = snapped
                            targetFloat = snapped.toFloat()
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            targetFloat = (targetFloat - dragAmount / stepPx)
                                .coerceIn(-0.3f, (tasks.lastIndex + 0.3f))
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()

            val cardH = (heightPx * 0.76f).coerceAtLeast(220f)
            val cardW = (cardH * 0.72f).coerceAtMost(widthPx * 0.68f)
            val spineW = cardW * 0.34f
            val gap = cardH * 0.035f
            val uDepth = widthPx * 0.42f

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (darkTheme) 0.40f else 0.16f),
                            Color.Transparent
                        )
                    )
                )
            }

            tasks.forEachIndexed { idx, bundle ->
                val r = idx - currentPos
                val u = r * (spineW + gap) + (cardW - spineW + 1.25f * gap) * bumpB(r)
                if (abs(u) <= uDepth * 2.15f) {
                    val o = smoothstep01(1f - abs(r))
                    val sc = 1f / (1f + (abs(u) / uDepth).pow(1.55f))
                    val screenX = sign(u) * integrateScreenX(abs(u), uDepth)
                    val screenY = heightPx * 0.16f * (1f - sc) - o * 14f
                    val rotY = sign(u) * min(1f, abs(u) / uDepth) * 44f * (1f - o)
                    val shadeAlpha = min(0.45f, (1f - sc) * 0.55f)
                    val cardZ = 1000f - abs(r) * 10f + o * 120f

                    val cardWidthDp = with(density) { cardW.toDp() }
                    val cardHeightDp = with(density) { cardH.toDp() }

                    ShelfTaskCard3D(
                        bundle = bundle,
                        isCenter = o > 0.75f,
                        isReordering = isReorderMode && o > 0.75f,
                        openFactor = o,
                        shadeAlpha = shadeAlpha,
                        onToggleTask = { onToggleTask(bundle.task) },
                        onToggleStar = { onToggleStar(bundle.task) },
                        onToggleSubtask = onToggleSubtask,
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            targetIndex = idx
                            targetFloat = idx.toFloat()
                            isReorderMode = true
                        },
                        onClick = {
                            if (abs(r) < 0.35f) {
                                if (!isReorderMode) onOpenTask(bundle)
                            } else {
                                targetIndex = idx
                                targetFloat = idx.toFloat()
                            }
                        },
                        modifier = Modifier
                            .size(width = cardWidthDp, height = cardHeightDp)
                            .zIndex(cardZ)
                            .offset { IntOffset(screenX.roundToInt(), screenY.roundToInt()) }
                            .graphicsLayer {
                                scaleX = sc
                                scaleY = sc
                                rotationY = rotY
                                cameraDistance = 16f * density.density
                            }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    enabled = activeIdx > 0,
                    onClick = {
                        val prev = (activeIdx - 1).coerceAtLeast(0)
                        targetIndex = prev
                        targetFloat = prev.toFloat()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = activeBundle.task.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.tapToOpen,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    enabled = activeIdx < tasks.lastIndex,
                    onClick = {
                        val next = (activeIdx + 1).coerceAtMost(tasks.lastIndex)
                        targetIndex = next
                        targetFloat = next.toFloat()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tasks.forEachIndexed { idx, _ ->
                    val isSelected = idx == activeIdx
                    Box(
                        modifier = Modifier
                            .size(width = if (isSelected) 22.dp else 8.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                }
                            )
                            .clickable {
                                targetIndex = idx
                                targetFloat = idx.toFloat()
                            }
                    )
                }
            }
            Spacer(modifier = Modifier.height(54.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfTaskCard3D(
    bundle: TaskWithSubtasks,
    isCenter: Boolean,
    isReordering: Boolean,
    openFactor: Float,
    shadeAlpha: Float,
    onToggleTask: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleSubtask: (TaskEntity) -> Unit,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val task = bundle.task
    val shape = RoundedCornerShape(24.dp)
    val isOverdue = task.dueDateMillis != null && task.dueDateMillis < System.currentTimeMillis()
    val cardBg = if (isOverdue) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardText = MaterialTheme.colorScheme.onSurface
    val cardMuted = MaterialTheme.colorScheme.onSurfaceVariant

    val borderColor = when {
        isReordering -> MaterialTheme.colorScheme.primary
        isOverdue -> MaterialTheme.colorScheme.error
        task.isStarred || isCenter -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Surface(
        modifier = modifier
            .shadow(
                elevation = if (isCenter) 18.dp else 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.28f)
            )
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress
            ),
        shape = shape,
        color = if (isOverdue) MaterialTheme.colorScheme.surface else cardBg,
        contentColor = cardText,
        border = BorderStroke(if (isCenter || isOverdue) 1.6.dp else 1.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Animated3DCheckbox(
                            checked = task.isCompleted,
                            onCheckedChange = onToggleTask
                        )
                        if (task.priority > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (task.priority == 2) PriorityCrimson else PriorityAmber)
                            )
                        }
                    }
                    IconButton(onClick = onToggleStar) {
                        Icon(
                            imageVector = if (task.isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            tint = if (task.isStarred) StarGold else cardMuted
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (isOverdue) MaterialTheme.colorScheme.error else cardText,
                        maxLines = if (openFactor > 0.5f) 3 else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isOverdue) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.overdueBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (task.notes.isNotBlank() && openFactor > 0.4f) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = task.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cardMuted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (bundle.subtasks.isNotEmpty() && openFactor > 0.5f) {
                        Spacer(modifier = Modifier.height(10.dp))
                        bundle.subtasks.take(3).forEach { sub ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Animated3DCheckbox(
                                    checked = sub.isCompleted,
                                    onCheckedChange = { onToggleSubtask(sub) },
                                    size = 16.dp
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = sub.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (sub.isCompleted) cardMuted else cardText,
                                    textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.dueDateMillis != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isOverdue) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = formatDueDate(task.dueDateMillis, task.hasTime),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (task.reminderMode > 0) {
                        Icon(
                            imageVector = if (task.reminderMode == 2) Icons.Rounded.Alarm else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (task.repeatRule > 0) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (shadeAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = shadeAlpha))
                )
            }
        }
    }
}
