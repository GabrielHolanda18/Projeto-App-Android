package br.com.comercio.presentation.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun IconActionButton(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    enabled: Boolean = true,
    visualSize: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    touchTargetSize: Dp = 48.dp,
    showBorder: Boolean = true
) {
    Box(
        modifier = modifier
            .size(touchTargetSize)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(visualSize),
            shape = CircleShape,
            color = containerColor.copy(alpha = if (enabled) 1f else 0.38f),
            contentColor = tint.copy(alpha = if (enabled) 1f else 0.38f),
            border = if (showBorder) {
                BorderStroke(width = 1.dp, color = tint.copy(alpha = if (enabled) 0.26f else 0.12f))
            } else {
                null
            },
            shadowElevation = if (enabled) 2.dp else 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}
