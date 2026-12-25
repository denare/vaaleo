package tz.vaaleo

import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import tz.vaaleo.R.string.*

@Composable
internal fun OutfitStudio(studio: Studio, session: LookSession, add: (Int) -> Unit,
                          edit: (Piece) -> Unit, blocked: () -> Unit) {
    val labels = words(kinds)
    val height = with(LocalDensity.current) {
        ((LocalWindowInfo.current.containerSize.height.toDp() - if (studio.canSwitch) 492.dp else 438.dp) / studio.tracks.size)
            .coerceIn(126.dp, 216.dp) * fontScale.coerceAtLeast(1f)
    }
    Column(Modifier.clip(RoundedCornerShape(22.dp)).background(palette.surfaceVariant)) {
        studio.tracks.forEachIndexed { index, kind ->
            if (index > 0) DividerLine()
            val p = studio.pieces.find { it.kind == kind }
            if (p == null) {
                Box(Modifier.fillMaxWidth().heightIn(min = 88.dp), contentAlignment = Alignment.Center) {
                    Action(words(studioAdd)[kind], icon = Symbol.Plus, click = { add(kind) })
                }
            } else key(kind) {
                val locked = p.id in studio.pins
                Track(labels[kind], studio.groups.getValue(kind), p, height, locked,
                    { next -> session.selection = studio.replace(next) },
                    {
                        session.selection = studio.ids
                        session.pins = if (locked) session.pins - p.id else session.pins + p.id
                    }, { edit(p) })
            }
        }
    }
    if (studio.canSwitch) {
        TextButton({
            val next = studio.switch()
            if (next == null) blocked() else {
                session.onePiece = !studio.single
                session.selection = next
            }
        }) {
            Glyph(if (studio.single) Symbol.Shirt else Symbol.Dress, 20)
            Spacer(Modifier.width(6.dp))
            Text(if (studio.single) s(studioMode) else labels[2])
        }
    }
}

@Composable
private fun Track(label: String, choices: List<Piece>, piece: Piece, height: Dp, locked: Boolean,
                  pick: (Piece) -> Unit, toggle: () -> Unit, edit: () -> Unit) {
    val count = choices.size
    val index = choices.indexOf(piece)
    val movable = count > 1 && !locked
    val scope = rememberCoroutineScope()
    val position = LocalStrings.current.getString(studioPosition, index + 1, count)
    val previous = s(studioPrevious) + " · " + label
    val next = s(studioNext) + " · " + label
    // A centered window lets a two-piece track move in either direction.
    key(choices, locked) {
        val pager = rememberPagerState(initialPage = if (movable) count * 500 + index else 0) {
            if (movable) count * 1001 else 1
        }
        val commit by rememberUpdatedState(pick)
        LaunchedEffect(pager, index) {
            if (!movable) return@LaunchedEffect
            if (pager.settledPage % count != index) pager.scrollToPage(count * 500 + index)
            val start = pager.settledPage
            snapshotFlow { pager.settledPage }.drop(1).collect { page ->
                // A full-width drag can span two narrow pages and wrap to the same garment.
                val target = start + (page - start).coerceIn(-1, 1)
                if (page != target) pager.scrollToPage(target)
                commit(choices[target % count])
            }
        }
        fun step(delta: Int): Boolean {
            scope.launch { pager.animateScrollToPage(pager.currentPage + delta, animationSpec = tween(205)) }
            return true
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(height).testTag("track-${piece.kind}")) {
            val gutter = maxWidth * .235f
            val margin = maxWidth * .05f
            val raised = LocalDensity.current.fontScale > 1.15f || maxWidth < 320.dp
            HorizontalPager(pager, Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = gutter),
                userScrollEnabled = movable, key = { if (movable) "${it/count}:${choices[it%count].id}" else piece.id }
            ) { page ->
                val item = if (movable) choices[page % count] else piece
                val active = item.id == piece.id && page == pager.settledPage
                val semantics = if (active) Modifier.clickable(onClick = edit).semantics {
                    contentDescription = "$label, ${item.name}, $position"
                    liveRegion = LiveRegionMode.Polite
                    if (movable) customActions = listOf(
                        CustomAccessibilityAction(previous) { step(-1) },
                        CustomAccessibilityAction(next) { step(1) })
                } else Modifier.clearAndSetSemantics {}
                Photo(item, Modifier.fillMaxSize().padding(start = margin, end = margin, top = if (raised) 48.dp else 12.dp, bottom = 12.dp).then(semantics).graphicsLayer {
                    val distance = abs(pager.currentPage - page + pager.currentPageOffsetFraction).coerceAtMost(1f)
                    scaleX = 1f - distance * .08f
                    scaleY = scaleX
                    alpha = 1f - distance * .48f
                }, caption = active, describe = false)
            }
            Text(label, Modifier.widthIn(max = maxWidth - 50.dp).padding(start = 12.dp, top = 8.dp).background(palette.surfaceVariant, corner)
                .padding(2.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = bold)
            FilledTonalIconToggleButton(locked, { toggle() }, Modifier.align(Alignment.TopEnd).size(48.dp),
                colors = IconButtonDefaults.filledTonalIconToggleButtonColors(containerColor = palette.surface,
                    contentColor = palette.primary, checkedContainerColor = palette.primary,
                    checkedContentColor = palette.onPrimary)) {
                Glyph(if (locked) Symbol.Lock else Symbol.OpenLock, 20,
                    label = s(if (locked) unlock else pin) + " · " + label)
            }
            if (movable) {
                Row(Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = (gutter - 30.dp).coerceAtLeast(0.dp)),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Arrow(Symbol.Previous, previous) { step(-1) }
                    Arrow(Symbol.Next, next) { step(1) }
                }
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val n = minOf(count, 5)
                    repeat(n) {
                        val selected = it == index * (n - 1) / (count - 1)
                        Spacer(Modifier.size(if (selected) 12.dp else 5.dp, 5.dp)
                            .background(if (selected) palette.primary else palette.outlineVariant, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable private fun Arrow(icon: Symbol, label: String, click: () -> Unit) {
    IconButton(click, Modifier.size(48.dp)) {
        Box(Modifier.size(34.dp).background(palette.surface, CircleShape),
            contentAlignment = Alignment.Center) { Glyph(icon, 19, label = label) }
    }
}
