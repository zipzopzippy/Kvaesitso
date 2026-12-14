package de.mm20.launcher2.ui.launcher.scaffold.components

import android.view.animation.PathInterpolator
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

private val interpolator = PathInterpolator(0f, 0f, 0f, 1f)

// The bubble that drops in from the top while the notification shade or quick settings gesture is dragged,
// growing once releasing would open the shade (progress 0.5).
@Composable
internal fun ShadeGestureIndicator(
    progress: Float,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        if (progress >= 0.5f) 1.2f else 1f
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .systemBarsPadding()
                .padding(16.dp)
                .size(64.dp)
                .offset(
                    y = -134.dp * interpolator.getInterpolation(1f - progress * 2f)
                        .coerceAtLeast(0f)
                )
                .scale(scale)
                .shadow(4.dp, CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(icon), null,
                modifier = Modifier.padding(16.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
