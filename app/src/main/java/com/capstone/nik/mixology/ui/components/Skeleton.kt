package com.capstone.nik.mixology.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A slow fade in and out for loading placeholders. The alpha is read in the layer, so the
 * pulse redraws without recomposing; put it on the root of a skeleton, not on every block.
 */
fun Modifier.skeletonPulse(): Modifier = composed {
    val alpha = rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    graphicsLayer { this.alpha = alpha.value }
}

/** One placeholder shape; size it with [modifier]. */
@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant, shape))
}

/** Placeholder for a grid of [DrinkCard]s. It doesn't scroll, and reads as loading to TalkBack. */
@Composable
fun DrinkGridSkeleton(
    modifier: Modifier = Modifier,
    minCellSize: Dp = 150.dp,
    count: Int = 6,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
            .skeletonPulse()
            .padding(SkeletonGridGutter),
    ) {
        // As many columns as fit, the way GridCells.Adaptive counts them.
        val columns = if (constraints.hasBoundedWidth) {
            ((maxWidth + SkeletonGridGutter) / (minCellSize + SkeletonGridGutter)).toInt().coerceAtLeast(1)
        } else {
            2
        }
        Column(verticalArrangement = Arrangement.spacedBy(SkeletonGridGutter)) {
            for (rowStart in 0 until count step columns) {
                Row(horizontalArrangement = Arrangement.spacedBy(SkeletonGridGutter)) {
                    repeat(columns) { column ->
                        if (rowStart + column < count) {
                            SkeletonBlock(
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                shape = RoundedCornerShape(16.dp),
                            )
                        } else {
                            // Keeps a short last row's cells the same width as the rest.
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** Placeholder for a list of [DrinkListItem]s: a thumbnail and two lines a row. */
@Composable
fun DrinkListSkeleton(
    modifier: Modifier = Modifier,
    count: Int = 8,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
            .skeletonPulse(),
    ) {
        repeat(count) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SkeletonBlock(Modifier.size(64.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBlock(Modifier.size(160.dp, 16.dp), RoundedCornerShape(8.dp))
                    SkeletonBlock(Modifier.size(96.dp, 12.dp), RoundedCornerShape(8.dp))
                }
            }
        }
    }
}

private val SkeletonGridGutter = 6.dp
