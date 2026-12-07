package com.example.moneymanager.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WindowWidthSize {
    COMPACT,  // < 600dp (phones in portrait)
    MEDIUM,   // 600dp..839dp (foldables, small tablets, landscape phones)
    EXPANDED  // >= 840dp (tablets, desktop windows)
}

@Composable
fun rememberWindowWidthSize(): WindowWidthSize {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp >= 840 -> WindowWidthSize.EXPANDED
        widthDp >= 600 -> WindowWidthSize.MEDIUM
        else -> WindowWidthSize.COMPACT
    }
}

/**
 * Centers content and caps its width cleanly on tablets/foldables (>= 600dp)
 * while filling 100% width on compact phones.
 */
@Composable
fun AdaptiveWidthContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 760.dp,
    contentAlignment: Alignment = Alignment.TopCenter,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = contentAlignment
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            content = content
        )
    }
}
