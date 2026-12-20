/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider

private val LocalShimmerProgress = compositionLocalOf<State<Float>?> { null }

@Composable
internal fun rememberShimmerProgress(): State<Float> = rememberInfiniteTransition(
    label = "shimmer"
).animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
        animation = tween(SHIMMER_MILLIS, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
    ),
    label = "shimmer_offset"
)

internal fun Modifier.shimmer(progress: State<Float>, base: Color): Modifier = drawBehind {
    val x = progress.value * SHIMMER_SWEEP
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                base.copy(alpha = SHIMMER_LOW),
                base.copy(alpha = SHIMMER_HIGH),
                base.copy(alpha = SHIMMER_LOW)
            ),
            start = Offset(x - SHIMMER_BAND, 0f),
            end = Offset(x, SHIMMER_BAND)
        )
    )
}

@Composable
fun ShimmerGroup(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val loading = stringResource(R.string.loading)
    Box(modifier = modifier.semantics { contentDescription = loading }) {
        ProvideShimmer(content)
    }
}

@Composable
private fun ProvideShimmer(content: @Composable () -> Unit) {
    if (LocalShimmerProgress.current != null) {
        content()
    } else {
        CompositionLocalProvider(
            LocalShimmerProgress provides rememberShimmerProgress(),
            content = content
        )
    }
}

@Composable
private fun ShimmerBlock(modifier: Modifier, shape: Shape = MaterialTheme.shapes.small) {
    val progress = LocalShimmerProgress.current
    val base = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (progress != null) {
                    Modifier.shimmer(progress, base)
                } else {
                    Modifier.background(base.copy(alpha = SHIMMER_LOW))
                }
            )
    )
}

@Composable
private fun ShimmerTextStack(modifier: Modifier = Modifier, widthFractions: List<Float>) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
    ) {
        widthFractions.forEach { fraction ->
            ShimmerBlock(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(14.dp)
            )
        }
    }
}

@Composable
private fun ShimmerListRow(showTrailing: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_small)
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_large))
    ) {
        ShimmerBlock(
            modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_medium))
        )
        ShimmerTextStack(
            modifier = Modifier.weight(1f),
            widthFractions = listOf(0.7f, 0.5f, 0.5f)
        )
        if (showTrailing) {
            ShimmerBlock(
                modifier = Modifier
                    .width(ROW_ACTION_MIN_WIDTH)
                    .height(ButtonDefaults.MinHeight),
                shape = CircleShape
            )
        }
    }
}

@Composable
internal fun ShimmerAppRow() {
    ProvideShimmer { ShimmerListRow(showTrailing = false) }
}

@Composable
internal fun ShimmerUpdateItem() {
    ProvideShimmer { ShimmerListRow(showTrailing = true) }
}

@Composable
internal fun ShimmerCategoryRow() = ProvideShimmer {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.margin_page),
                vertical = dimensionResource(R.dimen.spacing_small)
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_large))
    ) {
        ShimmerBlock(
            modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_category))
        )
        ShimmerBlock(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
        )
    }
}

@Composable
internal fun ShimmerCarouselSection() = ProvideShimmer {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = dimensionResource(R.dimen.spacing_xsmall)),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
    ) {
        ShimmerBlock(
            modifier = Modifier
                .padding(horizontal = dimensionResource(R.dimen.margin_page))
                .fillMaxWidth(0.42f)
                .height(16.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = dimensionResource(R.dimen.spacing_medium)),
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
        ) {
            repeat(5) {
                Column(
                    modifier = Modifier
                        .width(dimensionResource(R.dimen.icon_size_cluster))
                        .padding(all = dimensionResource(R.dimen.spacing_xsmall)),
                    verticalArrangement = Arrangement.spacedBy(
                        dimensionResource(R.dimen.spacing_xsmall)
                    )
                ) {
                    ShimmerTile()
                    ShimmerBlock(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(11.dp)
                    )
                    ShimmerBlock(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(11.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShimmerTile() {
    ShimmerBlock(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = MaterialTheme.shapes.large
    )
}

@Composable
internal fun ShimmerAppListItem() = ProvideShimmer {
    Box(
        modifier = Modifier
            .width(dimensionResource(R.dimen.icon_size_cluster))
            .padding(all = dimensionResource(R.dimen.spacing_xsmall))
    ) { ShimmerTile() }
}

@Composable
fun ShimmerAppList(modifier: Modifier = Modifier) {
    ShimmerGroup(modifier = modifier.fillMaxSize().clipToBounds()) {
        Column(modifier = Modifier.padding(vertical = dimensionResource(R.dimen.spacing_small))) {
            repeat(SKELETON_ROWS) { ShimmerAppRow() }
        }
    }
}

private const val SKELETON_ROWS = 8

private const val SHIMMER_MILLIS = 1000
private const val SHIMMER_SWEEP = 1200f
private const val SHIMMER_BAND = 400f
private const val SHIMMER_LOW = 0.08f
private const val SHIMMER_HIGH = 0.20f

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun ShimmerCategoryRowPreview() {
    ShimmerCategoryRow()
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun ShimmerAppRowPreview() {
    ShimmerAppRow()
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun ShimmerUpdateItemPreview() {
    ShimmerUpdateItem()
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun ShimmerCarouselSectionPreview() {
    ShimmerCarouselSection()
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun ShimmerAppListItemPreview() {
    ShimmerAppListItem()
}
