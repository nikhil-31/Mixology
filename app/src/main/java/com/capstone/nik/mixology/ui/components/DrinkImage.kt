package com.capstone.nik.mixology.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.capstone.nik.mixology.R
import com.capstone.nik.mixology.data.Drink

@Composable
fun DrinkImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    errorRes: Int = R.drawable.empty_glass,
    contentDescription: String? = stringResource(R.string.content_desc_drink_image),
    /** The side of a fixed-size thumbnail, so it's decoded at that size; null measures the layout. */
    size: Dp? = null,
) {
    AsyncImage(
        model = rememberImageRequest(Drink.resolveThumbUrl(url), errorRes, size),
        contentDescription = contentDescription,
        contentScale = contentScale,
        placeholder = rememberPlaceholder(),
        modifier = modifier,
    )
}

@Composable
fun CircularDrinkImage(
    url: String?,
    size: Dp,
    errorRes: Int = R.drawable.empty_glass,
    contentDescription: String? = stringResource(R.string.content_desc_drink_image),
) {
    AsyncImage(
        model = rememberImageRequest(Drink.resolveThumbUrl(url), errorRes, size),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        placeholder = rememberPlaceholder(),
        modifier = Modifier
            .size(size)
            .clip(CircleShape),
    )
}

@Composable
fun IngredientImage(
    url: String,
    size: Dp,
    contentDescription: String? = stringResource(R.string.content_desc_ingredients_image),
) {
    AsyncImage(
        model = rememberImageRequest(url, R.drawable.error_ingredient_image, size),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        placeholder = rememberPlaceholder(),
        modifier = Modifier.size(size),
    )
}

/** Built once per photo, not on every recomposition of the row or card showing it. */
@Composable
private fun rememberImageRequest(data: String?, errorRes: Int, side: Dp? = null): ImageRequest {
    val context = LocalContext.current
    val sidePx = if (side != null) with(LocalDensity.current) { side.roundToPx() } else 0
    return remember(context, data, errorRes, sidePx) {
        val builder = ImageRequest.Builder(context)
            .data(data)
            .error(errorRes)
            .fallback(errorRes)
            .crossfade(true)
        // Without a side, Coil sizes the request from the layout, as before.
        if (sidePx > 0) builder.size(sidePx)
        builder.build()
    }
}

/** The surface-variant block shown while a photo loads. */
@Composable
private fun rememberPlaceholder(): ColorPainter {
    val color = MaterialTheme.colorScheme.surfaceVariant
    return remember(color) { ColorPainter(color) }
}
