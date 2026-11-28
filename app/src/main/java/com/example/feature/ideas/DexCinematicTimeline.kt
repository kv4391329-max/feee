package com.example.feature.ideas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.tr
import com.example.data.local.IdeaEntity
import com.example.data.local.LocalMediaStorage
import com.example.data.local.MediaKind
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private class TimelineNodePhysics(
    val id: Long,
    var x: Float,
    var y: Float,
    var anchorX: Float,
    var anchorY: Float,
    var vx: Float = 0f,
    var vy: Float = 0f
)

@Composable
fun DexCinematicTimeline(
    entries: List<IdeaEntity>,
    onEdit: (IdeaEntity) -> Unit,
    onDeleteRequest: (IdeaEntity) -> Unit,
    onShareTelegram: (IdeaEntity) -> Unit,
    onPhotoClick: (List<String>, Int) -> Unit,
    onOpenAttachment: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val context = LocalContext.current
    val density = LocalDensity.current

    // Always render chronological dates left-to-right
    val chronological = remember(entries) {
        entries.sortedWith(
            compareBy<IdeaEntity> { resolveIdeaEpochDay(it) }
                .thenBy { it.createdAtMillis }
        )
    }

    val nodeStates = remember { mutableStateMapOf<Long, TimelineNodePhysics>() }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var draggedNodeId by remember { mutableStateOf<Long?>(null) }
    var hoveredNodeId by remember { mutableStateOf<Long?>(null) }
    var frameTick by remember { mutableIntStateOf(0) }

    val cardWidthDp = 240.dp
    val cardWidthPx = with(density) { cardWidthDp.toPx() }
    val stepBasePx = with(density) { 290.dp.toPx() }
    val startMarginPx = with(density) { 170.dp.toPx() }
    val waveAmpPx = with(density) { 24.dp.toPx() }
    val tetherOffsetPx = with(density) { 36.dp.toPx() }
    val minRepelPx = with(density) { 165.dp.toPx() }
    val nodeRadiusPx = with(density) { 11.dp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 470.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(tokens.cardSurface.copy(alpha = 0.42f))
            .clipToBounds()
            .testTag("dex_cinematic_timeline")
    ) {
        val viewportW = constraints.maxWidth.toFloat().coerceAtLeast(320f)
        val viewportH = constraints.maxHeight.toFloat().coerceAtLeast(470f)
        val centerY = viewportH * 0.50f

        // Compute deterministic chronological anchors
        val anchors = remember(chronological, centerY, stepBasePx, startMarginPx, waveAmpPx) {
            val map = LinkedHashMap<Long, Pair<Float, Float>>(chronological.size)
            var curX = startMarginPx
            chronological.forEachIndexed { idx, entry ->
                if (idx > 0) {
                    val prevDay = resolveIdeaEpochDay(chronological[idx - 1])
                    val curDay = resolveIdeaEpochDay(entry)
                    val deltaDays = (curDay - prevDay).coerceIn(0L, 45L)
                    val extraGap = (deltaDays.toFloat() * with(density) { 3.2.dp.toPx() })
                        .coerceAtMost(with(density) { 96.dp.toPx() })
                    curX += stepBasePx + extraGap
                }
                val waveY = centerY + sin(idx * 0.92).toFloat() * waveAmpPx
                map[entry.id] = curX to waveY
            }
            map
        }

        // Sync physics state entries cleanly without losing momentum of existing nodes
        LaunchedEffect(anchors) {
            val validIds = anchors.keys
            nodeStates.keys.filter { it !in validIds }.forEach { nodeStates.remove(it) }
            anchors.forEach { (id, pos) ->
                val existing = nodeStates[id]
                if (existing == null) {
                    nodeStates[id] = TimelineNodePhysics(
                        id = id,
                        x = pos.first,
                        y = pos.second,
                        anchorX = pos.first,
                        anchorY = pos.second
                    )
                } else {
                    existing.anchorX = pos.first
                    existing.anchorY = pos.second
                }
            }
        }

        // Obsidian-style elastic timeline physics (fixed node radius, no text-size inflation)
        val chronoIds = remember(chronological) { chronological.map { it.id } }
        LaunchedEffect(chronoIds, anchors) {
            while (true) {
                withFrameNanos {
                    val nodes = chronoIds.mapNotNull { nodeStates[it] }
                    val n = nodes.size
                    if (n > 0) {
                        val fx = FloatArray(n)
                        val fy = FloatArray(n)

                        // 1. Anchor spring keeps chronology ordered left-to-right
                        for (i in 0 until n) {
                            val node = nodes[i]
                            fx[i] += (node.anchorX - node.x) * 0.036f
                            fy[i] += (node.anchorY - node.y) * 0.028f
                        }

                        // 2. Adjacent spline tether along the timeline curve
                        for (i in 0 until n - 1) {
                            val a = nodes[i]
                            val b = nodes[i + 1]
                            val dx = b.x - a.x
                            val dy = b.y - a.y
                            val dist = hypot(dx, dy).coerceAtLeast(1f)
                            val targetDist = (b.anchorX - a.anchorX).coerceAtLeast(minRepelPx)
                            val diff = (dist - targetDist) * 0.018f
                            val nx = dx / dist
                            val ny = dy / dist
                            fx[i] += nx * diff
                            fy[i] += ny * diff
                            fx[i + 1] -= nx * diff
                            fy[i + 1] -= ny * diff
                        }

                        // 3. Pairwise node repulsion so dragged/dense nodes push cleanly apart
                        for (i in 0 until n) {
                            for (j in i + 1 until n) {
                                val a = nodes[i]
                                val b = nodes[j]
                                val dx = b.x - a.x
                                val dy = b.y - a.y
                                val distSq = dx * dx + dy * dy
                                if (distSq < minRepelPx * minRepelPx) {
                                    val dist = sqrt(distSq.coerceAtLeast(1f))
                                    val push = ((minRepelPx - dist) / minRepelPx) * 1.45f
                                    val nx = if (dist > 0.5f) dx / dist else 1f
                                    val ny = if (dist > 0.5f) dy / dist else 0f
                                    fx[i] -= nx * push
                                    fy[i] -= ny * push
                                    fx[j] += nx * push
                                    fy[j] += ny * push
                                }
                            }
                        }

                        for (i in 0 until n) {
                            val node = nodes[i]
                            if (draggedNodeId == node.id) {
                                node.vx = 0f
                                node.vy = 0f
                                continue
                            }
                            node.vx = (node.vx + fx[i]) * 0.84f
                            node.vy = (node.vy + fy[i]) * 0.84f
                            val maxV = 18f
                            node.vx = node.vx.coerceIn(-maxV, maxV)
                            node.vy = node.vy.coerceIn(-maxV, maxV)
                            node.x += node.vx
                            node.y = (node.y + node.vy).coerceIn(centerY - 90f, centerY + 90f)
                        }
                    }
                    frameTick++
                }
            }
        }

        val totalWidthPx = remember(anchors, startMarginPx) {
            (anchors.values.maxOfOrNull { it.first } ?: startMarginPx) + startMarginPx
        }
        val minPanX = remember(viewportW, totalWidthPx, zoom) {
            -(totalWidthPx * zoom - viewportW * 0.72f).coerceAtLeast(0f)
        }
        val maxPanX = viewportW * 0.35f

        fun toScreen(wx: Float, wy: Float): Offset {
            val sx = wx * zoom + panX
            val sy = (wy - centerY) * zoom + centerY + panY
            return Offset(sx, sy)
        }

        // Canvas background: mouse-wheel horizontal scroll + pan/drag + smooth spline & fixed nodes
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(chronoIds, zoom) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll) {
                                val delta = event.changes.firstOrNull()?.scrollDelta ?: Offset.Zero
                                val shift = (delta.y + delta.x) * 68f
                                panX = (panX - shift).coerceIn(minPanX, maxPanX)
                            }
                        }
                    }
                }
                .pointerInput(chronoIds, minPanX, maxPanX) {
                    detectDragGestures(
                        onDragStart = { startPos ->
                            val hit = chronoIds.mapNotNull { nodeStates[it] }.firstOrNull { node ->
                                val sp = toScreen(node.x, node.y)
                                hypot(sp.x - startPos.x, sp.y - startPos.y) <= nodeRadiusPx * 2.8f
                            }
                            draggedNodeId = hit?.id
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val activeId = draggedNodeId
                            if (activeId != null) {
                                nodeStates[activeId]?.let { node ->
                                    node.x += dragAmount.x / zoom
                                    node.y = (node.y + dragAmount.y / zoom).coerceIn(centerY - 90f, centerY + 90f)
                                }
                            } else {
                                panX = (panX + dragAmount.x).coerceIn(minPanX, maxPanX)
                                panY = (panY + dragAmount.y).coerceIn(-90f, 90f)
                            }
                        },
                        onDragEnd = { draggedNodeId = null },
                        onDragCancel = { draggedNodeId = null }
                    )
                }
        ) {
            // Read tick cleanly in draw scope
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick

            val points = chronoIds.mapNotNull { id ->
                nodeStates[id]?.let { id to toScreen(it.x, it.y) }
            }
            if (points.isEmpty()) return@Canvas

            // Faint horizon axis line
            val axisY = centerY + panY
            drawLine(
                color = tokens.cardBorder.copy(alpha = 0.25f),
                start = Offset(0f, axisY),
                end = Offset(size.width, axisY),
                strokeWidth = 1.dp.toPx()
            )

            // Build single smooth cubic Bezier curve connecting all nodes left -> right
            val curvePath = Path().apply {
                moveTo(points.first().second.x, points.first().second.y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i].second
                    val p1 = points[i + 1].second
                    val ctrlDx = (p1.x - p0.x) * 0.45f
                    cubicTo(
                        p0.x + ctrlDx, p0.y,
                        p1.x - ctrlDx, p1.y,
                        p1.x, p1.y
                    )
                }
            }

            // Atmospheric glow stroke + crisp luminous core curve
            drawPath(
                path = curvePath,
                color = tokens.accent.copy(alpha = 0.16f),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = curvePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        tokens.accent.copy(alpha = 0.55f),
                        tokens.accent,
                        tokens.accent.copy(alpha = 0.72f)
                    )
                ),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Draw connector tethers & fixed-size luminous nodes
            points.forEachIndexed { idx, (id, pt) ->
                val isTop = idx % 2 == 0
                val cardEdgeY = if (isTop) pt.y - tetherOffsetPx * zoom else pt.y + tetherOffsetPx * zoom
                val isActive = hoveredNodeId == id || draggedNodeId == id

                // Vertical connector line from node to compact card
                drawLine(
                    color = if (isActive) tokens.accent.copy(alpha = 0.85f) else tokens.cardBorder.copy(alpha = 0.7f),
                    start = pt,
                    end = Offset(pt.x, cardEdgeY),
                    strokeWidth = if (isActive) 2.dp.toPx() else 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Uniform fixed-size glowing node (never scales by text length)
                val haloR = if (isActive) nodeRadiusPx * 1.9f else nodeRadiusPx * 1.45f
                drawCircle(
                    color = tokens.accent.copy(alpha = if (isActive) 0.28f else 0.16f),
                    radius = haloR,
                    center = pt
                )
                drawCircle(
                    color = tokens.cardSurfaceElevated,
                    radius = nodeRadiusPx,
                    center = pt
                )
                drawCircle(
                    color = tokens.accent,
                    radius = nodeRadiusPx,
                    center = pt,
                    style = Stroke(width = if (isActive) 3.dp.toPx() else 2.2.dp.toPx())
                )
                drawCircle(
                    color = if (isActive) Color.White else tokens.accent,
                    radius = nodeRadiusPx * 0.42f,
                    center = pt
                )
            }
        }

        // Compact alternating cards positioned above and below the spline
        chronological.forEachIndexed { idx, entry ->
            val isTop = idx % 2 == 0
            val node = nodeStates[entry.id]
            val estimatedCardH = with(density) { 142.dp.toPx() }
            val attachments = remember(entry.photoPathsJson, entry.imageUri) {
                LocalMediaStorage.parsePhotoRefs(entry.photoPathsJson, entry.imageUri)
            }
            val epochDay = remember(entry.eventEpochDay, entry.createdAtMillis) {
                resolveIdeaEpochDay(entry)
            }
            val dateLabel = remember(epochDay) { formatEpochDayFull(epochDay) }

            Box(
                modifier = Modifier
                    .offset {
                        @Suppress("UNUSED_VARIABLE")
                        val t = frameTick
                        val n = nodeStates[entry.id]
                        if (n == null) {
                            IntOffset(-2000, -2000)
                        } else {
                            val pt = toScreen(n.x, n.y)
                            val leftX = (pt.x - cardWidthPx * 0.5f).roundToInt()
                            val topY = if (isTop) {
                                (pt.y - tetherOffsetPx * zoom - estimatedCardH).roundToInt().coerceAtLeast(10)
                            } else {
                                (pt.y + tetherOffsetPx * zoom).roundToInt()
                            }
                            IntOffset(leftX, topY)
                        }
                    }
                    .width(cardWidthDp)
                    .pointerInput(entry.id) {
                        detectDragGestures(
                            onDragStart = {
                                draggedNodeId = entry.id
                                hoveredNodeId = entry.id
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                node?.let { n ->
                                    n.x += dragAmount.x / zoom
                                    n.y = (n.y + dragAmount.y / zoom).coerceIn(centerY - 90f, centerY + 90f)
                                }
                            },
                            onDragEnd = {
                                draggedNodeId = null
                                hoveredNodeId = null
                            },
                            onDragCancel = {
                                draggedNodeId = null
                                hoveredNodeId = null
                            }
                        )
                    }
            ) {
                CompactCinematicEventCard(
                    entry = entry,
                    dateLabel = dateLabel,
                    attachments = attachments,
                    isHighlighted = hoveredNodeId == entry.id || draggedNodeId == entry.id,
                    onClick = { onEdit(entry) },
                    onShareTelegram = { onShareTelegram(entry) },
                    onDeleteRequest = { onDeleteRequest(entry) },
                    onAttachmentClick = {
                        val firstRef = attachments.firstOrNull()
                        if (firstRef != null) {
                            val imgRefs = attachments.filter { LocalMediaStorage.isImageRef(it) }
                            if (LocalMediaStorage.isImageRef(firstRef) && imgRefs.isNotEmpty()) {
                                onPhotoClick(imgRefs, 0)
                            } else {
                                onOpenAttachment(firstRef)
                            }
                        }
                    }
                )
            }
        }

        // Bottom-left date span summary pill + Bottom-right zoom/reset HUD
        val firstDate = remember(chronological) { formatEpochDayFull(resolveIdeaEpochDay(chronological.first())) }
        val lastDate = remember(chronological) { formatEpochDayFull(resolveIdeaEpochDay(chronological.last())) }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = tokens.cardSurfaceElevated.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, tokens.cardBorder),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            Text(
                text = if (firstDate == lastDate) {
                    "$firstDate · ${chronological.size}"
                } else {
                    "$firstDate — $lastDate · ${chronological.size}"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                color = tokens.textSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = tokens.cardSurfaceElevated.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, tokens.cardBorder),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                IconButton(
                    onClick = { zoom = (zoom - 0.12f).coerceIn(0.65f, 1.35f) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = tr("Отдалить", "Zoom out"), tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = {
                        panX = 0f
                        panY = 0f
                        zoom = 1f
                        anchors.forEach { (id, pos) ->
                            nodeStates[id]?.let { n ->
                                n.anchorX = pos.first
                                n.anchorY = pos.second
                                n.x = pos.first
                                n.y = pos.second
                                n.vx = 0f
                                n.vy = 0f
                            }
                        }
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.CenterFocusStrong, contentDescription = tr("Сбросить вид", "Reset view"), tint = tokens.accent, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = { zoom = (zoom + 0.12f).coerceIn(0.65f, 1.35f) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = tr("Приблизить", "Zoom in"), tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CompactCinematicEventCard(
    entry: IdeaEntity,
    dateLabel: String,
    attachments: List<String>,
    isHighlighted: Boolean,
    onClick: () -> Unit,
    onShareTelegram: () -> Unit,
    onDeleteRequest: () -> Unit,
    onAttachmentClick: () -> Unit
) {
    val tokens = LocalMcTheme.current
    val context = LocalContext.current
    val firstAttachment = attachments.firstOrNull()
    val firstKind = remember(firstAttachment) {
        firstAttachment?.let { LocalMediaStorage.detectRefMediaKind(it) }
    }

    GlassCard(
        elevated = true,
        contentPadding = PaddingValues(11.dp),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dex_timeline_card_${entry.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.accent.copy(alpha = if (isHighlighted) 0.28f else 0.16f),
                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoTabularFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(onClick = onClick, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Редактировать", tint = tokens.textSecondary, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = onShareTelegram, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Telegram", tint = tokens.accent, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = onDeleteRequest, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted, modifier = Modifier.size(14.dp))
                    }
                }
            }

            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (entry.body.isNotBlank()) {
                Text(
                    text = entry.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (entry.location.isNotBlank()) "${entry.category} · ${entry.location}" else entry.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (firstAttachment != null && firstKind != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.cardSurface,
                        border = BorderStroke(1.dp, tokens.cardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onAttachmentClick)
                    ) {
                        when (firstKind) {
                            MediaKind.IMAGE -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(end = if (attachments.size > 1) 6.dp else 0.dp)
                                ) {
                                    AsyncImage(
                                        model = LocalMediaStorage.toCoilModel(context, firstAttachment),
                                        contentDescription = entry.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                    if (attachments.size > 1) {
                                        Text(
                                            text = "+${attachments.size - 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.accent
                                        )
                                    }
                                }
                            }
                            MediaKind.VIDEO -> {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayCircleOutline, contentDescription = "Видео", tint = tokens.accent, modifier = Modifier.size(14.dp))
                                    Text("${attachments.size}", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                }
                            }
                            MediaKind.AUDIO -> {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(McIcons.Music, contentDescription = "Аудио", tint = tokens.accent, modifier = Modifier.size(14.dp))
                                    Text("${attachments.size}", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                }
                            }
                            MediaKind.DOCUMENT -> {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = "Файл", tint = tokens.textSecondary, modifier = Modifier.size(14.dp))
                                    Text("${attachments.size}", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
