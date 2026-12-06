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
                val swell = 1f + 0.08f * mergeSwell(mergeNow, contactNow)
                scaleX = switchScaleAnim.value * swell
                scaleY = switchScaleAnim.value * swell
            }
            val pull = ui.swipeDownPull
            val deadWeight = com.agupta07505.smartisland.util.SwipeDownPull.deadShrinkWeight(pull)
            val pullScaleY: Float
            if (!cb.currentExpanded) {
                val armSwell = 1f + 0.045f * ui.pillArm.value - PILL_DEAD_SHRINK * ui.deadZone.value * deadWeight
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
                Modifier.islandShellShadow({ layout.safeRadius }, squareTop, activeMainShadow, { layout.singleShadowAlpha * 0.7f })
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
                    colors = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        listOf(
                            Color.White.copy(alpha = if (palette.isLight) 0.24f else 0.15f),
                            Color.White.copy(alpha = if (palette.isLight) 0.08f else 0.04f),
                            Color.White.copy(alpha = if (palette.isLight) 0.18f else 0.12f)
                        )
                    } else {
                        listOf(
                            Color(0xFF222730).copy(alpha = if (palette.isLight) 0.24f else 0.30f),
                            Color(0xFF14171F).copy(alpha = if (palette.isLight) 0.14f else 0.20f),
                            Color(0xFF262C36).copy(alpha = if (palette.isLight) 0.22f else 0.28f)
                        )
                    },
                    start = Offset(0f, 0f),
                    end = Offset(500f, 500f)
                ),
            color = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Color.White.copy(alpha = if (palette.isLight) 0.14f else 0.08f)
            } else {
                Color(0xFF181C24).copy(alpha = if (palette.isLight) 0.20f else 0.26f)
            },
            expandedColor = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Color.White.copy(alpha = if (palette.isLight) 0.20f else 0.12f)
            } else {
                Color(0xFF161A22).copy(alpha = if (palette.isLight) 0.26f else 0.34f)
            },
            expandedFraction = { layout.expandProgress },
            alpha = {
                val minA = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) 0.12f else 0.22f
                val baseAlpha = (shellOpacity() * 0.30f).coerceIn(minA, 0.38f)
                (baseAlpha + 0.04f * layout.expandProgress) * layout.singleSurfaceAlpha
            }
        )
        .drawWithContent {
            val rPx = layout.safeRadius.toPx()
            val corner = CornerRadius(rPx, rPx)
            val touchGlow = (ui.pillArm.value * 0.10f + ui.swipeDownPull.coerceIn(0f, 1f) * 0.08f)

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.34f + touchGlow).coerceAtMost(0.60f)),
                        Color.White.copy(alpha = 0.06f),
                        Color.Transparent,
                        Color.White.copy(alpha = 0.16f)
                    )
                ),
                cornerRadius = corner
            )

            val insetPx = 1.6.dp.toPx()
            val innerCorner = CornerRadius((rPx - insetPx).coerceAtLeast(0f), (rPx - insetPx).coerceAtLeast(0f))
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.32f),
                        Color.Transparent,
                        Color.Transparent,
                        Color.White.copy(alpha = 0.22f)
                    )
                ),
                topLeft = Offset(insetPx, insetPx),
                size = androidx.compose.ui.geometry.Size(
                    (size.width - insetPx * 2f).coerceAtLeast(0f),
                    (size.height - insetPx * 2f).coerceAtLeast(0f)
                ),
                cornerRadius = innerCorner,
                style = Stroke(width = 1.8.dp.toPx())
            )

            drawContent()

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.94f + touchGlow).coerceAtMost(1.0f)),
                        Color.White.copy(alpha = 0.30f),
                        Color.White.copy(alpha = 0.18f),
                        Color.White.copy(alpha = 0.80f)
                    )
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
