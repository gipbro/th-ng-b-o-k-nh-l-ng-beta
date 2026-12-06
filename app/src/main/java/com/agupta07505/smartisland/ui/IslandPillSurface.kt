        .islandShellSurface(
            radius = { layout.safeRadius },
            squareTop = squareTop,
            brush = expandedGradientBrush(settings, palette)?.takeIf { cb.currentExpanded }
                ?: Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isLight) 0.22f else 0.14f),
                        Color.White.copy(alpha = if (palette.isLight) 0.10f else 0.05f),
                        Color.White.copy(alpha = if (palette.isLight) 0.18f else 0.11f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(500f, 500f)
                ),
            color = Color.White.copy(alpha = if (palette.isLight) 0.14f else 0.08f),
            expandedColor = Color.White.copy(alpha = if (palette.isLight) 0.20f else 0.12f),
            expandedFraction = { layout.expandProgress },
            alpha = {
                val baseAlpha = (shellOpacity() * 0.28f).coerceIn(0.10f, 0.30f)
                (baseAlpha + 0.04f * layout.expandProgress) * layout.singleSurfaceAlpha
            }
        )
        .drawWithContent {
            val rPx = layout.safeRadius.toPx()
            val corner = CornerRadius(rPx, rPx)
            val touchGlow = (ui.pillArm.value * 0.12f + ui.swipeDownPull.coerceIn(0f, 1f) * 0.08f)

            val nowMs = android.os.SystemClock.uptimeMillis()
            val phase = ((nowMs % 3200L) / 3200f) * (2f * Math.PI.toFloat())
            val wave = kotlin.math.sin(phase)
            val sweepX = size.width * (0.5f + 0.40f * wave)

            // 1. Ánh phản chiếu bóng gương mỏng ở cạnh trên và đáy giọt kính (giống ảnh 1 & 2)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.36f + touchGlow).coerceAtMost(0.65f)),
                        Color.White.copy(alpha = 0.04f),
                        Color.Transparent,
                        Color.White.copy(alpha = 0.16f)
                    )
                ),
                cornerRadius = corner
            )

            // 2. Vệt sáng pha lê trôi nhẹ khi mở nhạc / chạm
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.24f + touchGlow).coerceAtMost(0.50f)),
                        Color.White.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(sweepX, size.height * 0.18f),
                    radius = (size.width * 0.48f).coerceAtLeast(60f)
                ),
                cornerRadius = corner
            )

            // Nội dung bên trong (ảnh bìa, chữ, nút điều khiển)
            drawContent()

            // 3. Viền sáng sắc nét kiểu giọt nước thủy tinh dày (Specular Glass Edge)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.88f + touchGlow).coerceAtMost(1.0f)),
                        Color.White.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.72f)
                    )
                ),
                cornerRadius = corner,
                style = Stroke(width = 1.25.dp.toPx())
            )
        }
