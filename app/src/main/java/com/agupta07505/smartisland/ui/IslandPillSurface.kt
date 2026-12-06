/*
 * Smart Island (2026)
 * © Animesh Gupta — https://github.com
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.ui.expanded.IslandPalette
import com.agupta07505.smartisland.ui.expanded.expandedGradientBrush

internal fun Modifier.islandPillSurface(
    settings: SmartIslandSettings,
    layout: IslandLayout,
    secondary: IslandSecondary,
    pillExit: PillExitState,
    switchScaleAnim: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    cb: IslandCallbacks,
    ui: IslandInteractionState,
    squareTop: Boolean,
    pickerSideBySide: Boolean,
    twoIslandsDrawn: Boolean = pickerSideBySide,
    shellOpacity: () -> Float = { settings.opacity },
    reportBounds: Boolean = true,
    shellHidden: () -> Boolean = { false },
    palette: IslandPalette = IslandPalette.Dark
): Modifier = composed {
    val fluidExpand by animateFloatAsState(
        targetValue = if (cb.currentExpanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessLow
        ),
        label = "fluidGlassExpand"
    )

    val touchSquish by animateFloatAsState(
        targetValue = if (ui.pillArm.value > 0f || ui.dragOffset != 0f) 1.035f else 1f,
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquidTouchSquish"
    )

    this
        .islandAnimatedSize({
            val splitW = ui.stepDrag.splitShellWidthDp(
                splitNow = pickerSideBySide,
                expanded = cb.currentExpanded,
                single = layout.singleExpandedWidth.value,
                total = layout.expandedWidth.value,
                own = layout.safeWidth.value
            )
            if (splitW >= 0f) splitW.dp else layout.safeWidth
        }, {
            val own = layout.safeHeight
            ui.stepDrag.shellHeightDp = own.value
            val dragged = ui.stepDrag.heightDp
            if (dragged >= 0f) {
                dragged.dp
            } else {
                val splitH = ui.stepDrag.splitShellHeightDp(
                    splitNow = pickerSideBySide,
                    expanded = cb.currentExpanded,
                    own = own.value
                )
                if (splitH >= 0f) splitH.dp else own
            }
        })
        .graphicsLayer {
            val splitW = ui.stepDrag.splitShellWidthDp(
                splitNow = pickerSideBySide,
                expanded = cb.currentExpanded,
                single = layout.singleExpandedWidth.value,
                total = layout.expandedWidth.value,
                own = layout.safeWidth.value
            )
            val baseX = if (splitW >= 0f) 0f else layout.animatedXOffset.toPx()
            translationX = baseX + (if (!cb.currentExpanded) ui.pillDragOffsetX else 0f) +
                pillExit.slideXDp().dp.toPx()
            translationY = layout.yOffset.toPx() + ui.dragOffset + pillExit.slideYDp().dp.toPx()

            val mergeNow = secondary.secondaryMergeAnim.value
            val contactNow = mergeContactFraction(
                (layout.animatedXOffset - secondary.secondaryOffset).value,
                layout.safeWidth.value,
                secondary.secondaryBubbleWidth.value
            )
            if (!cb.currentExpanded && settings.mergeStyleKind() == com.agupta07505.smartisland.util.MergeStyle.BUBBLE) {
                scaleX = switchScaleAnim.value * mergePillScaleX(mergeNow, contactNow, layout.safeWidth.value) * touchSquish
                scaleY = switchScaleAnim.value * mergePillScaleY(mergeNow, contactNow, layout.safeHeight.value) * touchSquish
            } else {
                val swell = 1f + 0.06f * mergeSwell(mergeNow, contactNow)
                scaleX = switchScaleAnim.value * swell * touchSquish
                scaleY = switchScaleAnim.value * swell * touchSquish
            }

            val pull = ui.swipeDownPull
            val deadWeight = com.agupta07505.smartisland.util.SwipeDownPull.deadShrinkWeight(pull)
            val pullScaleY: Float
            if (!cb.currentExpanded) {
                val armSwell = 1f + 0.035f * ui.pillArm.value - PILL_DEAD_SHRINK * ui.deadZone.value * deadWeight
                scaleX *= armSwell * com.agupta07505.smartisland.util.SwipeDownPull.pillScaleX(pull)
                pullScaleY = com.agupta07505.smartisland.util.SwipeDownPull.pillScaleY(pull)
                scaleY *= armSwell * pullScaleY
            } else {
                val deadShrink = 1f - EXPANDED_DEAD_SHRINK * ui.deadZone.value * deadWeight
                val handle = ui.handlePull
                scaleX *= deadShrink * com.agupta07505.smartisland.util.SwipeDownPull.expandedScaleX(pull) *
                    com.agupta07505.smartisland.util.SwipeDownPull.handleScaleX(handle)
                pullScaleY = com.agupta07505.smartisland.util.SwipeDownPull.expandedScaleY(pull) *
                    com.agupta07505.smartisland.util.SwipeDownPull.handleScaleY(handle)
                scaleY *= deadShrink * pullScaleY
                val lean = com.agupta07505.smartisland.util.SwipeSideways.totalLeanPx(ui.cardDragX, ui.cardLeanFromPx, ui.cardPop.value)
                if (lean != 0f) {
                    val leanProgress = com.agupta07505.smartisland.util.SwipeSideways.progress(lean, ui.cardSlideMaxPx)
                    val stretchX = com.agupta07505.smartisland.util.SwipeSideways.scaleX(leanProgress)
                    scaleX *= stretchX
                    scaleY *= com.agupta07505.smartisland.util.SwipeSideways.scaleY(leanProgress)
                    translationX += lean + com.agupta07505.smartisland.util.SwipeSideways.edgeAnchorShiftPx(stretchX, size.width, lean)
                }
            }
            translationY += com.agupta07505.smartisland.util.SwipeDownPull.topAnchorShiftPx(pullScaleY, size.height)
            alpha = if (shellHidden()) 0f else (pillExit.shellAlpha() * layout.hidingAlpha)
        }
        .then(
            if (settings.enableShadow && settings.shadowElevation > 0f && !layout.isHiding && !twoIslandsDrawn) {
                val activeMainShadow = if (cb.currentExpanded) {
                    (settings.shadowElevation * 1.6f * palette.shadowScale).dp
                } else {
                    (settings.shadowElevation * 1.2f).dp
                }
                Modifier.islandShellShadow({ layout.safeRadius }, squareTop, activeMainShadow, { layout.singleShadowAlpha * 0.75f })
            } else Modifier
        )
        .then(if (twoIslandsDrawn) Modifier else Modifier.islandShellClip({ layout.safeRadius }, squareTop))
        .then(
            if (cb.currentExpanded && !pickerSideBySide && reportBounds) {
                Modifier.onGloballyPositioned { coords ->
                    val b = coords.boundsInWindow()
                    cb.currentOnExpandedSurfaceBounds(
                        android.graphics.Rect(
                            b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()
                        )
                    )
                }
            } else Modifier
        )
        .islandShellSurface(
            radius = { layout.safeRadius },
            squareTop = squareTop,
            brush = expandedGradientBrush(settings, palette)?.takeIf { cb.currentExpanded }
                ?: Brush.linearGradient(
                    colors = if (palette.isLight) {
                        listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color(0xFFDFF2FF).copy(alpha = 0.16f),
                            Color.White.copy(alpha = 0.24f)
                        )
                    } else {
                        listOf(
                            Color(0xFF141B29).copy(alpha = 0.26f),
                            Color(0xFF0A0E17).copy(alpha = 0.18f),
                            Color(0xFF1C273B).copy(alpha = 0.24f)
                        )
                    },
                    start = Offset(0f, 0f),
                    end = Offset(500f, 500f)
                ),
            color = if (palette.isLight) Color.White.copy(alpha = 0.22f) else Color(0xFF0E131D).copy(alpha = 0.22f),
            expandedColor = if (palette.isLight) Color.White.copy(alpha = 0.30f) else null,
            expandedFraction = { fluidExpand },
            alpha = { (shellOpacity() * 0.55f).coerceIn(0.20f, 0.58f) * layout.singleSurfaceAlpha }
        )
        .drawWithContent {
            val rPx = layout.safeRadius.toPx()
            val corner = CornerRadius(rPx, rPx)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isLight) 0.55f else 0.32f),
                        Color.White.copy(alpha = 0.04f),
                        Color.Transparent,
                        Color(0xFF99D6FF).copy(alpha = if (palette.isLight) 0.22f else 0.12f)
                    )
