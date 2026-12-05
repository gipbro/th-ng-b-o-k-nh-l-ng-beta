/*
 * Smart Island (2026)
 * © Animesh Gupta — https://github.com
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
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
): Modifier = this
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
                scaleX = switchScaleAnim.value * mergePillScaleX(mergeNow, contactNow, layout.safeWidth.value)
                scaleY = switchScaleAnim.value * mergePillScaleY(mergeNow, contactNow, layout.safeHeight.value)
            } else {
                val swell = 1f + 0.07f * mergeSwell(mergeNow, contactNow)
                scaleX = switchScaleAnim.value * swell
                scaleY = switchScaleAnim.value * swell
            }
            val pull = ui.swipeDownPull
            val deadWeight = com.agupta07505.smartisland.util.SwipeDownPull.deadShrinkWeight(pull)
            val pullScaleY: Float
            if (!cb.currentExpanded) {
                val armSwell = 1f + 0.04f * ui.pillArm.value - PILL_DEAD_SHRINK * ui.deadZone.value * deadWeight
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
                    (settings.shadowElevation * 1.5f * palette.shadowScale).dp
                } else {
                    settings.shadowElevation.dp
                }
                Modifier.islandShellShadow({ layout.safeRadius }, squareTop, activeMainShadow, { layout.singleShadowAlpha })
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
                            Color.White.copy(alpha = 0.65f),
                            Color(0xFFE8F4FF).copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.55f)
                        )
                    } else {
                        listOf(
                            Color(0xFF1E2430).copy(alpha = 0.62f),
                            Color(0xFF0F131A).copy(alpha = 0.48f),
                            Color(0xFF252D3D).copy(alpha = 0.58f)
                        )
                    },
                    start = Offset(0f, 0f),
                    end = Offset(400f, 400f)
                ),
            color = if (palette.isLight) Color.White.copy(alpha = 0.55f) else Color(0xFF141820).copy(alpha = 0.55f),
            expandedColor = if (palette.isLight) Color.White.copy(alpha = 0.65f) else null,
            expandedFraction = { layout.expandProgress },
            alpha = { (shellOpacity() * 0.85f).coerceIn(0.35f, 0.88f) * layout.singleSurfaceAlpha }
        )
        .drawWithContent {
            val rPx = layout.safeRadius.toPx()
            val corner = CornerRadius(rPx, rPx)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isLight) 0.45f else 0.22f),
                        Color.Transparent,
                        Color.White.copy(alpha = if (palette.isLight) 0.15f else 0.08f)
                    )
                ),
                cornerRadius = corner
            )
            drawContent()
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isLight) 0.85f else 0.55f),
                        Color.White.copy(alpha = 0.12f),
                        Color(0xFF88CCFF).copy(alpha = if (palette.isLight) 0.50f else 0.35f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                cornerRadius = corner,
                style = Stroke(width = 1.3.dp.toPx())
            )
        }
        .lockCueOutline(
            shape = { islandShellShape(layout.safeRadius.toPx(), squareTop) },
            cue = { ui.lockCue.value },
            color = if (palette.isLight) Color.Black else Color.White
        )
