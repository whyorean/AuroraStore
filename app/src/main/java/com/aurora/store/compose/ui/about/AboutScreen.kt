/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.aurora.Constants.GITLAB_URL
import com.aurora.Constants.URL_DISCLAIMER
import com.aurora.Constants.URL_LICENSE
import com.aurora.Constants.URL_POLICY
import com.aurora.Constants.URL_TOS
import com.aurora.extensions.copyToClipBoard
import com.aurora.extensions.viewExternal
import com.aurora.store.BuildConfig.VERSION_CODE
import com.aurora.store.BuildConfig.VERSION_NAME
import com.aurora.store.R
import com.aurora.store.compose.composable.LinkListItem
import com.aurora.store.compose.composable.PreferenceHeader
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.collapsingBar
import com.aurora.store.compose.composable.rememberLinkOpener
import com.aurora.store.compose.composable.rememberShortWindowBarBehavior
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.data.model.Link

private const val URL_WEBSITE = "https://auroraoss.com/"
private const val URL_WIKI = "$GITLAB_URL/-/wikis/home"
private const val URL_RELEASES = "$GITLAB_URL/-/releases"
private const val URL_ISSUES = "$GITLAB_URL/-/issues"
private const val URL_XDA =
    "https://xdaforums.com/t/app-5-0-aurora-store-open-source-google-play-client.3739733/"
private const val URL_TELEGRAM = "https://t.me/AuroraSupport"
private const val URL_FDROID = "https://f-droid.org/packages/com.aurora.store/"

private const val ADDRESS_BTC = "bc1qu7cy9fepjj309y4r2x3rymve7mw4ff39c8cpe0"
private const val ADDRESS_BCH = "qpqus3qdlz8guf476vwz0fjl8s34fseukcmrl6eknl"
private const val ADDRESS_ETH = "0x6977446933EC8b5964D921f7377950992337B1C6"
private const val URL_UPI = "upi://pay?pa=whyorean@dbs&pn=whyorean&tn=AuroraOSS"
private const val URL_PAYPAL = "https://paypal.me/AuroraDev"
private const val URL_LIBERAPAY = "https://liberapay.com/on/gitlab/whyorean/"

private const val ADDRESS_ENDS = 6

@Composable
fun AboutScreen() {
    ScreenContent()
}

@Composable
private fun ScreenContent() {
    val context = LocalContext.current
    val openLink = rememberLinkOpener()

    val community = listOf(
        Link(
            id = 0,
            title = stringResource(R.string.details_dev_website),
            subtitle = stringResource(R.string.about_website_summary),
            url = URL_WEBSITE,
            icon = R.drawable.ic_web
        ),
        Link(
            id = 1,
            title = stringResource(R.string.about_wiki_title),
            subtitle = stringResource(R.string.about_wiki_summary),
            url = URL_WIKI,
            icon = R.drawable.ic_faq
        ),
        Link(
            id = 2,
            title = stringResource(R.string.details_changelog),
            subtitle = stringResource(R.string.about_whats_new_summary),
            url = URL_RELEASES,
            icon = R.drawable.ic_history
        ),
        Link(
            id = 3,
            title = stringResource(R.string.about_report_problem),
            subtitle = stringResource(R.string.about_report_problem_summary),
            url = URL_ISSUES,
            icon = R.drawable.ic_bug_report
        ),
        Link(
            id = 4,
            title = stringResource(R.string.about_xda),
            subtitle = stringResource(R.string.about_xda_summary),
            url = URL_XDA,
            icon = R.drawable.ic_xda,
            brand = true
        ),
        Link(
            id = 5,
            title = stringResource(R.string.about_telegram),
            subtitle = stringResource(R.string.about_telegram_summary),
            url = URL_TELEGRAM,
            icon = R.drawable.ic_telegram,
            brand = true
        ),
        Link(
            id = 6,
            title = stringResource(R.string.about_gitlab),
            subtitle = stringResource(R.string.about_gitlab_summary),
            url = GITLAB_URL,
            icon = R.drawable.ic_gitlab,
            brand = true
        ),
        Link(
            id = 7,
            title = stringResource(R.string.about_fdroid),
            subtitle = stringResource(R.string.about_fdroid_summary),
            url = URL_FDROID,
            icon = R.drawable.ic_fdroid,
            brand = true
        )
    )

    val legal = listOf(
        Link(
            id = 100,
            title = stringResource(R.string.privacy_policy_title),
            subtitle = stringResource(R.string.privacy_policy_subtitle),
            url = URL_POLICY,
            icon = R.drawable.ic_privacy
        ),
        Link(
            id = 101,
            title = stringResource(R.string.menu_terms),
            subtitle = stringResource(R.string.about_terms_summary),
            url = URL_TOS,
            icon = R.drawable.ic_google
        ),
        Link(
            id = 102,
            title = stringResource(R.string.menu_disclaimer),
            subtitle = stringResource(R.string.disclaimer_subtitle),
            url = URL_DISCLAIMER,
            icon = R.drawable.ic_gavel
        ),
        Link(
            id = 103,
            title = stringResource(R.string.menu_license),
            subtitle = stringResource(R.string.license_subtitle),
            url = URL_LICENSE,
            icon = R.drawable.ic_license
        )
    )

    val donate = listOf(
        Link(
            id = 200,
            title = stringResource(R.string.about_bitcoin_btc),
            subtitle = stringResource(R.string.about_copy_address, shortAddress(ADDRESS_BTC)),
            url = ADDRESS_BTC,
            icon = R.drawable.ic_bitcoin_btc,
            brand = true
        ),
        Link(
            id = 201,
            title = stringResource(R.string.about_bitcoin_bch),
            subtitle = stringResource(R.string.about_copy_address, shortAddress(ADDRESS_BCH)),
            url = ADDRESS_BCH,
            icon = R.drawable.ic_bitcoin_bch,
            brand = true
        ),
        Link(
            id = 202,
            title = stringResource(R.string.about_bitcoin_eth),
            subtitle = stringResource(R.string.about_copy_address, shortAddress(ADDRESS_ETH)),
            url = ADDRESS_ETH,
            icon = R.drawable.ic_ethereum_eth,
            brand = true
        ),
        Link(
            id = 203,
            title = stringResource(R.string.about_bhim),
            subtitle = stringResource(R.string.about_bhim_summary),
            url = URL_UPI,
            icon = R.drawable.ic_bhim,
            brand = true
        ),
        Link(
            id = 204,
            title = stringResource(R.string.about_paypal),
            subtitle = stringResource(R.string.about_paypal_summary),
            url = URL_PAYPAL,
            icon = R.drawable.ic_paypal,
            brand = true
        ),
        Link(
            id = 205,
            title = stringResource(R.string.about_libera),
            subtitle = stringResource(R.string.about_libera_summary),
            url = URL_LIBERAPAY,
            icon = R.drawable.ic_libera_pay,
            brand = true
        )
    )

    fun open(link: Link) {
        when {
            link.url.startsWith("http") -> openLink(link.url, link.title)
            // upi:// opens a payment app; if none is installed (or for crypto
            // addresses, which have no handler) copy the value to the clipboard.
            link.url.startsWith("upi") && context.viewExternal(link.url) -> Unit
            else -> context.copyToClipBoard(link.url)
        }
    }

    fun LazyListScope.section(title: Int, links: List<Link>) {
        item(key = "header_$title") { PreferenceHeader(title = stringResource(title)) }
        items(items = links, key = { item -> item.id }) { link ->
            LinkListItem(
                link = link,
                onClick = { open(link) },
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClickLabel = stringResource(
                    if (link.url.startsWith("http")) {
                        R.string.action_open
                    } else {
                        R.string.action_copy
                    }
                )
            )
        }
    }

    val barBehavior = rememberShortWindowBarBehavior()
    Scaffold(
        modifier = Modifier.collapsingBar(barBehavior),
        topBar = {
            TopAppBar(
                scrollBehavior = barBehavior,
                title = stringResource(R.string.title_about)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = paddingValues
        ) {
            item {
                Surface(modifier = Modifier.fillMaxWidth()) {
                    BrandHeader()
                }
            }
            item {
                Text(
                    modifier = Modifier.padding(
                        horizontal = dimensionResource(R.dimen.spacing_large)
                    ),
                    text = stringResource(R.string.about_aurora_store_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            section(R.string.about_group_community, community)
            section(R.string.about_group_legal, legal)
            section(R.string.about_group_donate, donate)
        }
    }
}

private fun shortAddress(address: String): String =
    "${address.take(ADDRESS_ENDS)}…${address.takeLast(ADDRESS_ENDS)}"

@Composable
private fun BrandHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(dimensionResource(R.dimen.spacing_medium)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_xsmall))
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(R.mipmap.ic_launcher)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .requiredSize(dimensionResource(R.dimen.icon_size))
                .clip(CircleShape)
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(R.string.version, VERSION_NAME, VERSION_CODE),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.made_with_love, String(Character.toChars(0x2764))),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AboutScreenPreview() {
    ScreenContent()
}
