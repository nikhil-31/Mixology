package com.capstone.nik.mixology.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.ui.SaveConfetti
import com.capstone.nik.mixology.ui.theme.PosterBadge

@Composable
fun FavoriteButton(
    saved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Int = 30,
    overlay: Boolean = false,
) {
    val view = LocalView.current
    // Only read on a tap, so it's kept out of snapshot state: nothing recomposes as rows scroll.
    val placed = remember { PlacedHolder(saved) }
    val icon = if (saved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
    val contentDescription = stringResource(
        if (saved) R.string.content_desc_unsave_cocktail else R.string.content_desc_save_cocktail,
    )
    val tint = if (overlay) {
        Color.White
    } else if (saved) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    fun handleClick() {
        // A tick in the hand for both saving and unsaving; the confetti is only for saving.
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (!saved) {
            val coordinates = placed.coordinates?.takeIf { it.isAttached }
            if (coordinates != null) {
                val pos = coordinates.positionInWindow()
                SaveConfetti.burstAt(
                    view,
                    pos.x + coordinates.size.width / 2f,
                    pos.y + coordinates.size.height / 2f,
                )
            }
        }
        onClick()
    }

    val positionModifier = remember(placed) { Modifier.onPlaced { placed.coordinates = it } }

    // The heart pops when it's saved or unsaved, but not when it first appears.
    val scale = remember { Animatable(1f) }
    LaunchedEffect(saved) {
        if (placed.lastSaved == saved) return@LaunchedEffect
        placed.lastSaved = saved
        scale.snapTo(0.7f)
        scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    val popModifier = Modifier.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
    // On the tappable node itself, so it reads the same whatever is drawn inside.
    val labelModifier = Modifier.semantics { this.contentDescription = contentDescription }

    if (overlay) {
        // The badge stays 32dp; the box around it is the 48dp a finger needs.
        Box(
            modifier = modifier
                .then(positionModifier)
                .size(OverlayTouchSize)
                .clip(CircleShape)
                .then(labelModifier)
                .toggleable(value = saved, role = Role.Checkbox, onValueChange = { handleClick() }),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(OverlayBadgeSize)
                    .clip(RoundedCornerShape(20.dp))
                    .background(PosterBadge),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp).then(popModifier),
                    tint = tint,
                )
            }
        }
    } else {
        // The icon keeps its size; the box around it is at least the 48dp a finger needs.
        Box(
            modifier = modifier
                .then(positionModifier)
                .size(size.dp.coerceAtLeast(MinTouchSize))
                .clip(CircleShape)
                .then(labelModifier)
                .toggleable(value = saved, role = Role.Checkbox, onValueChange = { handleClick() }),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(size.dp)
                    .padding(2.dp)
                    .then(popModifier),
                tint = tint,
            )
        }
    }
}

/** What a tap needs and nothing a frame needs: where the button is, and the state it last showed. */
private class PlacedHolder(var lastSaved: Boolean) {
    var coordinates: LayoutCoordinates? = null
}

private val MinTouchSize = 48.dp

private val OverlayTouchSize = 48.dp
private val OverlayBadgeSize = 32.dp

/** How far the overlay badge sits inside its touch area, for callers lining the badge up with an edge. */
val FavoriteOverlayInset = (OverlayTouchSize - OverlayBadgeSize) / 2

/** How far the default 30dp heart sits inside its touch area, for rows lining it up with an edge. */
val FavoriteButtonInset = (MinTouchSize - 30.dp) / 2
