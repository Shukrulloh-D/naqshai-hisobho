package com.note.fehrist.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Secondary action: a light background instead of bare text, so it is clear that it can be pressed. */
@Composable
fun SoftButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        content = content,
    )
}

/** Icon buttons in top bars. */
@Composable
fun softIconColors(): IconButtonColors =
    IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)

/** Chips that are not selected; the selected look stays as it is unless given. */
@Composable
fun softChipColors(): SelectableChipColors =
    FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
