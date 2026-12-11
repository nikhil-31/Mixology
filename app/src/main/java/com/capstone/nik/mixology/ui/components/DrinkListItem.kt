package com.capstone.nik.mixology.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.data.Drink

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrinkListItem(
    drink: Drink,
    onDrinkClick: (Drink) -> Unit,
    onToggleSaved: (Drink) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    /** Shown under the row, lined up with the name, above the divider. */
    footer: (@Composable () -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val saveLabel = stringResource(
        if (drink.saved) R.string.content_desc_unsave_cocktail else R.string.content_desc_save_cocktail,
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { onDrinkClick(drink) },
                    onLongClickLabel = if (drink.isUserRecipe) null else saveLabel,
                    onLongClick = { if (!drink.isUserRecipe) menuOpen = true },
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DrinkImage(
                url = drink.thumb,
                modifier = Modifier
                    .size(ThumbSize)
                    .clip(RoundedCornerShape(12.dp)),
                // Decorative: the name is right beside it.
                contentDescription = null,
                size = ThumbSize,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = drink.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (!drink.isUserRecipe) {
                FavoriteButton(
                    saved = drink.saved,
                    onClick = { onToggleSaved(drink) },
                    // Keeps the heart 16dp from the edge; its touch area runs into the margin.
                    modifier = Modifier.offset(x = FavoriteButtonInset),
                )
            } else {
                SourceBadge(source = drink.source, sourceUrl = drink.sourceUrl)
            }
        }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text(saveLabel) },
                    onClick = {
                        menuOpen = false
                        onToggleSaved(drink)
                    },
                )
            }
        }
        if (footer != null) {
            Box(modifier = Modifier.padding(start = 96.dp, end = 16.dp, bottom = 10.dp)) {
                footer()
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 96.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        )
    }
}

private val ThumbSize = 64.dp
