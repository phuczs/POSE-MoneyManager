package com.example.moneymanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.moneymanager.R
import com.example.moneymanager.ui.theme.MediumGreen
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class QuickActionOption(
    val angleDeg: Double,
    val icon: ImageVector,
    val color: Color,
    val labelResId: Int
) {
    MANUAL(
        angleDeg = 156.0,
        icon = Icons.Default.EditNote,
        color = Color(0xFF00897B),
        labelResId = R.string.quick_action_manual
    ),
    SCAN(
        angleDeg = 112.0,
        icon = Icons.Default.DocumentScanner,
        color = Color(0xFF1E88E5),
        labelResId = R.string.quick_action_scan
    ),
    IMAGE(
        angleDeg = 68.0,
        icon = Icons.Default.PhotoLibrary,
        color = Color(0xFFFB8C00),
        labelResId = R.string.quick_action_image
    ),
    VOICE(
        angleDeg = 24.0,
        icon = Icons.Default.Mic,
        color = Color(0xFF8E24AA),
        labelResId = R.string.quick_action_voice
    )
}

/**
 * Xác định section dựa theo vector kéo từ tâm nút `+`.
 * Trả về null nếu ngón tay còn ở vùng tâm (vùng hủy) hoặc kéo xuống dưới quá sâu.
 */
fun resolveQuickActionOption(
    dragOffset: Offset,
    deadzonePx: Float,
    cancelDownThresholdPx: Float
): QuickActionOption? {
    val distance = hypot(dragOffset.x.toDouble(), dragOffset.y.toDouble()).toFloat()
    if (distance < deadzonePx) return null
    if (dragOffset.y > cancelDownThresholdPx) return null

    // Hệ tọa độ chuẩn: 0° = phải, 90° = lên trên, 180° = trái
    val angleDeg = Math.toDegrees(atan2((-dragOffset.y).toDouble(), dragOffset.x.toDouble()))

    return when {
        angleDeg >= 134.0 || angleDeg <= -135.0 -> QuickActionOption.MANUAL
        angleDeg >= 90.0 && angleDeg < 134.0 -> QuickActionOption.SCAN
        angleDeg >= 46.0 && angleDeg < 90.0 -> QuickActionOption.IMAGE
        angleDeg >= -45.0 && angleDeg < 46.0 -> QuickActionOption.VOICE
        else -> null
    }
}

/**
 * Nút `+` ở giữa thanh điều hướng:
 * - Chạm nhanh -> gọi [onQuickTap]
 * - Nhấn giữ >= 240ms -> gọi [onLongPressStart], theo dõi vuốt [onDragOffsetChanged], thả tay [onRelease]
 */
@Composable
fun HoldToExpandAddButton(
    isMenuOpen: Boolean,
    onCenterPositioned: (Offset) -> Unit,
    onQuickTap: () -> Unit,
    onLongPressStart: () -> Unit,
    onDragOffsetChanged: (Offset) -> Unit,
    onRelease: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val buttonScale by animateFloatAsState(
        targetValue = if (isMenuOpen) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "addBtnScale"
    )

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                onCenterPositioned(coords.boundsInRoot().center)
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var longPressActivated = false
                    var finishedCleanly = false

                    try {
                        val quickRelease = withTimeoutOrNull(240L) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    return@withTimeoutOrNull change
                                }
                            }
                            null
                        }

                        if (quickRelease != null) {
                            quickRelease.consume()
                            finishedCleanly = true
                            onQuickTap()
                            return@awaitEachGesture
                        }

                        // Kích hoạt chế độ nhấn giữ bung 4 section
                        longPressActivated = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressStart()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val delta = change.position - startPos
                            if (change.pressed) {
                                change.consume()
                                onDragOffsetChanged(delta)
                            } else {
                                change.consume()
                                finishedCleanly = true
                                onRelease()
                                break
                            }
                        }
                    } finally {
                        if (longPressActivated && !finishedCleanly) {
                            onCancel()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .scale(buttonScale)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(if (isMenuOpen) Color(0xFF1B5E20) else MediumGreen),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.add_transaction),
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

/**
 * Lớp phủ 4 section hình quạt bung phía trên nút `+`.
 * Phải đặt ở tầng Box ngoài cùng phủ lên Scaffold để không bị NavigationBar cắt góc.
 */
@Composable
fun QuickActionRadialOverlay(
    isOpen: Boolean,
    anchorCenter: Offset,
    selectedOption: QuickActionOption?
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { 126.dp.toPx() }
    val itemHalfSizePx = with(density) { 36.dp.toPx() }

    AnimatedVisibility(
        visible = isOpen && anchorCenter != Offset.Zero,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
    ) {
        val expandProgress by animateFloatAsState(
            targetValue = if (isOpen) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "radialExpand"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
        ) {
            // Vẽ tia dẫn từ tâm nút + đến section đang được trỏ tới
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (selectedOption != null) {
                    val rad = Math.toRadians(selectedOption.angleDeg)
                    val target = Offset(
                        x = anchorCenter.x + (cos(rad) * radiusPx * expandProgress).toFloat(),
                        y = anchorCenter.y - (sin(rad) * radiusPx * expandProgress).toFloat()
                    )
                    drawLine(
                        color = selectedOption.color.copy(alpha = 0.85f),
                        start = anchorCenter,
                        end = target,
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Thanh gợi ý trạng thái nổi phía trên vòng cung
            val hintOffsetY = (anchorCenter.y - radiusPx - with(density) { 92.dp.toPx() })
                .roundToInt()
                .coerceAtLeast(with(density) { 48.dp.toPx() }.roundToInt())

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, hintOffsetY) }
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = selectedOption?.color ?: Color(0xFF263238),
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = if (selectedOption != null) {
                            stringResource(selectedOption.labelResId)
                        } else {
                            stringResource(R.string.quick_action_drag_hint)
                        },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }

            // 4 section hình tròn đặt theo vòng cung
            QuickActionOption.entries.forEach { option ->
                val isSelected = selectedOption == option
                val rad = Math.toRadians(option.angleDeg)
                val xPx = anchorCenter.x + (cos(rad) * radiusPx * expandProgress).toFloat() - itemHalfSizePx
                val yPx = anchorCenter.y - (sin(rad) * radiusPx * expandProgress).toFloat() - itemHalfSizePx

                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.24f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "optionScale_${option.name}"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                        .scale(scale)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) option.color else Color.White,
                        shadowElevation = if (isSelected) 12.dp else 4.dp,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = stringResource(option.labelResId),
                                tint = if (isSelected) Color.White else option.color,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(option.labelResId),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}