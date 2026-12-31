package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.EmberTheme

@Composable
fun UtekuBrandLogo(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    showBorder: Boolean = true,
    contentDescription: String? = stringResource(R.string.cd_uteku_logo)
) {
    val palette = EmberTheme.palette
    val framedModifier = modifier
        .clip(shape)
        .let { base ->
            if (showBorder) base.border(0.75.dp, palette.hairline, shape) else base
        }

    Image(
        painter = painterResource(R.drawable.img_uteku_logo),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = framedModifier
    )
}
