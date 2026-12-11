package com.capstone.nik.mixology.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Narrowest a drink card gets in the adaptive grids: two columns on any phone, more on wider windows. */
val DrinkGridMinCellWidth = 150.dp

/** The adaptive columns the drink grids share. */
val DrinkGridColumns = GridCells.Adaptive(minSize = DrinkGridMinCellWidth)

/** The pulse every skeleton shares, read in the draw phase so it doesn't recompose. */
@Composable
fun rememberSkeletonPulse(): State<Float> =
    rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )

/** A placeholder block that pulses with [pulse]. */
fun Modifier.skeleton(pulse: State<Float>, color: Color, shape: Shape = RectangleShape): Modifier =
    this
        .graphicsLayer { alpha = pulse.value }
        .background(color, shape)

/**
 * Placeholder drinks while a grid or list loads, laid out like [DrinkCard] or [DrinkListItem]
 * so the real ones land where the blocks were.
 */
@Composable
fun DrinkResultsSkeleton(
    listView: Boolean,
    modifier: Modifier = Modifier,
    posterAspectRatio: Float = 1f,
    gutter: Dp = 6.dp,
) {
    val pulse = rememberSkeletonPulse()
    val color = MaterialTheme.colorScheme.surfaceVariant
    if (listView) {
        Column(modifier = modifier.fillMaxSize().loadingSemantics()) {
            repeat(SKELETON_ROWS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(Modifier.size(64.dp).skeleton(pulse, color, RoundedCornerShape(12.dp)))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(width = 160.dp, height = 16.dp).skeleton(pulse, color, RoundedCornerShape(6.dp)))
                        Box(Modifier.size(width = 96.dp, height = 12.dp).skeleton(pulse, color, RoundedCornerShape(6.dp)))
                    }
                }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = DrinkGridColumns,
            modifier = modifier.fillMaxSize().loadingSemantics(),
            contentPadding = PaddingValues(gutter),
            horizontalArrangement = Arrangement.spacedBy(gutter),
            verticalArrangement = Arrangement.spacedBy(gutter),
            userScrollEnabled = false,
        ) {
            items(SKELETON_CARDS) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(posterAspectRatio)
                        .skeleton(pulse, color, RoundedCornerShape(16.dp)),
                )
            }
        }
    }
}

/** The Home tab's sections while they load: a hero card and two section cards. */
@Composable
fun SectionCardsSkeleton(modifier: Modifier = Modifier) {
    val pulse = rememberSkeletonPulse()
    val color = MaterialTheme.colorScheme.surfaceVariant
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .loadingSemantics(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .skeleton(pulse, color, RoundedCornerShape(24.dp)),
        )
        repeat(2) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .skeleton(pulse, color, RoundedCornerShape(18.dp)),
            )
        }
    }
}

/** Reads as one indeterminate progress bar to TalkBack, like the spinner it replaces. */
private fun Modifier.loadingSemantics(): Modifier =
    clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }

private const val SKELETON_ROWS = 8
private const val SKELETON_CARDS = 8
