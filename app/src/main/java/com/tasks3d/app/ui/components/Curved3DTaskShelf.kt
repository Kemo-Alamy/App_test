package com.tasks3d.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.tasks3d.app.R
import com.tasks3d.app.data.TaskEntity
import com.tasks3d.app.ui.TaskWithSubtasks
import com.tasks3d.app.ui.formatDueDate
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
    onOpenTask: (TaskWithSubtasks) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tasks.isEmpty()) return

    var targetIndex by remember { mutableIntStateOf(0) }
    val clampedTarget = targetIndex.coerceIn(0, tasks.lastIndex)
    if (clampedTarget != targetIndex) {
        targetIndex = clampedTarget
    }

    var targetFloat by remember { mutableFloatStateOf(clampedTarget.toFloat()) }
    var currentPos by remember { mutableFloatStateOf(clampedTarget.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(clampedTarget, isDragging) {
        if (!isDragging) {
            targetFloat = clampedTarget.toFloat()
        }
    }

    // Single rAF-style spring physics loop inspired by Leon Vasari Curved Archive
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

            // Soft 3D floor shadow under the curved arc
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (darkTheme) 0.50f else 0.22f),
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
                    val shadeAlpha = min(0.55f, (1f - sc) * 0.68f)
                    val cardZ = 1000f - abs(r) * 10f + o * 120f

                    val cardWidthDp = with(density) { cardW.toDp() }
                    val cardHeightDp = with(density) { cardH.toDp() }

                    ShelfTaskCard3D(
                        bundle = bundle,
                        isCenter = o > 0.75f,
                        openFactor = o,
                        shadeAlpha = shadeAlpha,
                        darkTheme = darkTheme,
                        onToggleTask = { onToggleTask(bundle.task) },
                        onToggleStar = { onToggleStar(bundle.task) },
                        onToggleSubtask = onToggleSubtask,
                        onClick = {
                            if (abs(r) < 0.35f) {
                                onOpenTask(bundle)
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

        // Caption + Left/Right Navigation Arrows + Timeline Dots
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
                        text = stringResource(R.string.tap_to_open),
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
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Interactive Timeline / Ruler Dots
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

@Composable
private fun ShelfTaskCard3D(
    bundle: TaskWithSubtasks,
    isCenter: Boolean,
    openFactor: Float,
    shadeAlpha: Float,
    darkTheme: Boolean,
    onToggleTask: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleSubtask: (TaskEntity) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val task = bundle.task
    val shape = RoundedCornerShape(24.dp)
    val isOverdue = task.dueDateMillis != null && task.dueDateMillis < System.currentTimeMillis()

    val bgBrush = if (darkTheme) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF202D57),
                Color(0xFF111936),
                Color(0xFF0A0F22)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color(0xFFF2F6FF),
                Color(0xFFE3ECFA)
            )
        )
    }

    val borderBrush = if (task.isStarred || isCenter) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF38BDF8).copy(alpha = 0.9f),
                Color(0xFFA855F7).copy(alpha = 0.75f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (darkTheme) 0.25f else 0.9f),
                Color.White.copy(alpha = 0.05f)
            )
        )
    }

    Surface(
        modifier = modifier
            .shadow(
                elevation = if (isCenter) 26.dp else 10.dp,
                shape = shape,
                ambientColor = Color(0xFF38BDF8),
                spotColor = Color(0xFFA855F7)
            )
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(if (isCenter) 1.6.dp else 1.dp, borderBrush)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(bgBrush)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header: Checkbox + Priority + Star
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
                            tint = if (task.isStarred) StarGold else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Body: Title, Notes, Subtasks
                Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = if (openFactor > 0.5f) 3 else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.notes.isNotBlank() && openFactor > 0.4f) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = task.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Footer: Due Date/Time AM/PM + Alarm/Repeat Badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.dueDateMillis != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isOverdue) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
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
                            tint = MaterialTheme.colorScheme.secondary,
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

            // Depth darkening overlay for outer arc cards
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
