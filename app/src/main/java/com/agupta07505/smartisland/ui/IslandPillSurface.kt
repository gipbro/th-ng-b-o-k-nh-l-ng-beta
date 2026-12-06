        .islandShellSurface(
            radius = { layout.safeRadius },
            squareTop = squareTop,
            brush = expandedGradientBrush(settings, palette)?.takeIf { cb.currentExpanded }
                ?: Brush.linearGradient(
                    colors = if (palette.isLight) {
                        listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color(0xFFE0F2FE).copy(alpha = 0.16f),
                            Color(0xFFF3E8FF).copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.24f)
                        )
                    } else {
                        listOf(
                            Color(0xFF1E293B).copy(alpha = 0.24f),
                            Color(0xFF090D16).copy(alpha = 0.14f),
                            Color(0xFF172033).copy(alpha = 0.22f)
                        )
                    },
                    start = Offset(0f, 0f),
                    end = Offset(size.width.coerceAtLeast(300f), size.height.coerceAtLeast(120f))
                ),
            color = if (palette.isLight) Color.White.copy(alpha = 0.18f) else Color(0xFF0A0F18).copy(alpha = 0.18f),
            expandedColor = if (palette.isLight) Color.White.copy(alpha = 0.34f) else Color(0xFF0B101B).copy(alpha = 0.38f),
            expandedFraction = { layout.expandProgress },
            alpha = {
                val baseAlpha = (shellOpacity() * 0.45f).coerceIn(0.18f, 0.52f)
                val expandedBoost = 0.14f * layout.expandProgress
                (baseAlpha + expandedBoost).coerceIn(0.18f, 0.65f) * layout.singleSurfaceAlpha
            }
        )
        .drawWithContent {
            val rPx = layout.safeRadius.toPx()
            val corner = CornerRadius(rPx, rPx)
            val touchGlow = (ui.pillArm.value * 0.14f + ui.swipeDownPull.coerceIn(0f, 1f) * 0.10f)

            // 1. Lớp vòm bóng gương (Specular Dome) ở nửa trên khối kính
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = (if (palette.isLight) 0.62f else 0.42f) + touchGlow),
                    0.35f to Color.White.copy(alpha = if (palette.isLight) 0.14f else 0.08f),
                    0.65f to Color.Transparent,
                    1.0f to Color(0xFF7DD3FC).copy(alpha = if (palette.isLight) 0.28f else 0.16f)
                ),
                cornerRadius = corner
            )

            // 2. Viền phản chiếu sáng lùi vào trong tạo độ dày khối pha lê (Inner Glass Thickness)
            val insetPx = 1.2.dp.toPx()
            val innerCorner = CornerRadius((rPx - insetPx).coerceAtLeast(0f), (rPx - insetPx).coerceAtLeast(0f))
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isLight) 0.55f else 0.32f),
                        Color.Transparent,
                        Color(0xFFC084FC).copy(alpha = if (palette.isLight) 0.25f else 0.15f)
                    )
                ),
                topLeft = Offset(insetPx, insetPx),
                size = androidx.compose.ui.geometry.Size(
                    (size.width - insetPx * 2f).coerceAtLeast(0f),
                    (size.height - insetPx * 2f).coerceAtLeast(0f)
                ),
                cornerRadius = innerCorner,
                style = Stroke(width = 0.8.dp.toPx())
            )

            // Nội dung icon, sóng nhạc, chữ thông báo bên trong
            drawContent()

            // 3. Viền ngoài khúc xạ tán sắc 3D (Chromatic Dispersion Rim)
            drawRoundRect(
                brush = Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = (if (palette.isLight) 0.98f else 0.88f) + touchGlow.coerceAtMost(0.12f)),
                    0.30f to Color(0xFFBAE6FD).copy(alpha = if (palette.isLight) 0.65f else 0.45f),
                    0.55f to Color.White.copy(alpha = 0.14f),
                    0.80f to Color(0xFFD8B4FE).copy(alpha = if (palette.isLight) 0.68f else 0.48f),
                    1.0f to Color.White.copy(alpha = if (palette.isLight) 0.92f else 0.72f),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                cornerRadius = corner,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
