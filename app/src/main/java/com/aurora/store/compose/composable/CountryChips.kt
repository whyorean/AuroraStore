/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.Dp
import com.aurora.gplayapi.model.Country
import com.aurora.store.R
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.availability.flagEmoji

private const val COLLAPSED_COUNT = 12

@Composable
fun CountryChips(countries: List<Country>, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = if (expanded) countries else countries.take(COLLAPSED_COUNT)
    val hidden = countries.size - shown.size

    Column(modifier = modifier) {
        SectionHeader(
            title = pluralStringResource(
                R.plurals.details_available_countries,
                countries.size,
                countries.size
            )
        )
        FlowRow(
            modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.margin_page)),
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small)),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small)),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            shown.forEach { country ->
                val flag = flagEmoji(country.code)
                StaticChip(
                    label = country.name,
                    leadingIcon = if (flag.isEmpty()) {
                        null
                    } else {
                        { Text(text = flag, modifier = Modifier.clearAndSetSemantics {}) }
                    }
                )
            }
            if (hidden > 0) {
                // Laid out at 48 dp, the chip makes its row taller than the others. Compose
                // still takes a tap within 48 dp of a smaller clickable with nothing around it.
                CompositionLocalProvider(
                    LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                ) {
                    SuggestionChip(
                        onClick = { expanded = true },
                        label = { Text(text = "+$hidden") }
                    )
                }
            }
        }
    }
}

private val previewCountries = listOf(
    Country("US", "United States"),
    Country("IN", "India"),
    Country("JP", "Japan"),
    Country("DE", "Germany"),
    Country("BR", "Brazil"),
    Country("FR", "France"),
    Country("GB", "United Kingdom"),
    Country("KR", "South Korea"),
    Country("CA", "Canada"),
    Country("AU", "Australia"),
    Country("MX", "Mexico"),
    Country("IT", "Italy"),
    Country("ES", "Spain"),
    Country("NL", "Netherlands"),
    Country("SE", "Sweden"),
    Country("PL", "Poland"),
    Country("TR", "Turkey"),
    Country("ID", "Indonesia"),
    Country("ZA", "South Africa"),
    Country("AR", "Argentina")
)

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun CountryChipsFewPreview() {
    CountryChips(countries = previewCountries.take(3))
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview(showBackground = true)
@Composable
private fun CountryChipsManyPreview() {
    CountryChips(countries = previewCountries)
}
