package com.example.moneymanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.moneymanager.domain.repository.SyncState
import com.example.moneymanager.ui.theme.MediumGreen

@Composable
fun SyncStatusIndicator(
    syncState: SyncState,
    onTriggerSync: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent,
    idleTint: Color = MediumGreen.copy(alpha = 0.85f)
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sync_rotation")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation_angle"
    )

    val (icon, description, tint, enabled) = when (syncState) {
        SyncState.SYNCING -> Quad(Icons.Default.Sync, "Syncing...", idleTint, false)
        SyncState.OFFLINE -> Quad(Icons.Default.CloudOff, "Offline Mode", Color(0xFF90A4AE), true)
        SyncState.ERROR -> Quad(Icons.Default.SyncProblem, "Sync Problem - Tap to retry", Color(0xFFE57373), true)
        SyncState.IDLE -> Quad(Icons.Default.CloudDone, "Cloud Synced - Tap to sync", idleTint, true)
    }

    Surface(
        onClick = { if (enabled) onTriggerSync() },
        enabled = enabled,
        shape = CircleShape,
        color = containerColor,
        modifier = modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = tint,
                modifier = Modifier
                    .size(20.dp)
                    .then(if (syncState == SyncState.SYNCING) Modifier.rotate(angle) else Modifier)
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
