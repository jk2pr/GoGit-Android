package com.jk.gogit.profile

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.text.HtmlCompat
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.hoppers.GetUserQuery
import com.hoppers.networkmodule.AuthManager
import com.hoppers.type.SocialAccountProvider
import com.jk.gogit.R
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.extensions.formatNumber
import com.jk.gogit.navigation.AppScreens
import com.jk.gogit.navigation.NavigationArgs

@Composable
fun UserProfileHeader(
    data: GetUserQuery.User,
    modifier: Modifier = Modifier,
    onFollow: (Boolean) -> Unit,
) {
    val localNavController = LocalNavController.current
    val context = LocalContext.current
    val loggedInUser = AuthManager.getLogin()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
    ) {
        val painter =
            rememberAsyncImagePainter(
                model =
                    ImageRequest
                        .Builder(context)
                        .data(data.avatarUrl)
                        .placeholder(R.drawable.ic_image_black_24dp)
                        .error(R.drawable.ic_broken_image_black_24dp)
                        .crossfade(enable = true)
                        .build(),
                contentScale = ContentScale.Inside,
            )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(112.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    softWrap = true,
                    text =
                        buildAnnotatedString {
                            append(data.login)
                            if (data.pronouns.orEmpty().isNotBlank()) {
                                append(" \u2022 (${data.pronouns})")
                            }
                        },
                )

                BulletList(
                    maxLine = 1,
                    items =
                        listOfNotNull(
                            data.email
                                .takeIf { it.isNotBlank() }
                                ?.let { email ->
                                    BulletItem(
                                        icon = Icons.Outlined.MailOutline,
                                        text = email,
                                        onClick = { openExternalUrl(context, "mailto:$email") },
                                    )
                                },
                            data.location
                                ?.takeIf { it.isNotBlank() }
                                ?.let { location ->
                                    BulletItem(
                                        icon = Icons.Outlined.LocationOn,
                                        text = location,
                                    )
                                },
                            data.company
                                ?.takeIf { it.isNotBlank() }
                                ?.let { company ->
                                    BulletItem(
                                        icon = ImageVector.vectorResource(id = R.drawable.outline_home_work_24),
                                        text = company,
                                    )
                                },
                        ),
                )
            }
        }

        val linkIcon = ImageVector.vectorResource(id = R.drawable.baseline_link_24)
        val linkItems =
            buildList {
                val website = data.websiteUrl?.toString()?.takeIf { it.isNotBlank() }
                if (website != null) {
                    add(
                        BulletItem(
                            icon = linkIcon,
                            text = website,
                            onClick = { openExternalUrl(context, website) },
                        ),
                    )
                }
                data.socialAccounts
                    .nodes
                    .orEmpty()
                    .filterNotNull()
                    .forEach { account ->
                        val url = account.url.toString().takeIf { it.isNotBlank() }
                        val providerLabel = formatSocialProvider(account.provider)
                        val label =
                            if (providerLabel.isNotBlank()) {
                                "$providerLabel: ${account.displayName}"
                            } else {
                                account.displayName
                            }
                        if (label.isNotBlank()) {
                            add(
                                BulletItem(
                                    icon = linkIcon,
                                    text = label,
                                    onClick = url?.let { target -> { openExternalUrl(context, target) } },
                                ),
                            )
                        }
                    }
            }
        if (linkItems.isNotEmpty()) {
            BulletList(
                maxLine = 1,
                items = linkItems,
            )
        }

        val bioOrStatus =
            listOfNotNull(
                data.bio?.takeIf { it.isNotBlank() }?.let { BulletItem(icon = Icons.Outlined.Info, text = it) },
                data.status
                    ?.message
                    ?.takeIf { it.isNotBlank() }
                    ?.let { BulletItem(icon = Icons.Outlined.Info, text = it) },
            )
        if (bioOrStatus.isNotEmpty()) {
            BulletList(items = bioOrStatus)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.Start)) {
                TextButton(
                    contentPadding = PaddingValues(0.dp),
                    onClick = {
                        localNavController.currentBackStackEntry
                            ?.savedStateHandle
                            ?.let {
                                it[NavigationArgs.USER_NAME] = data.login
                                it[NavigationArgs.FILTER] = "followers"
                            }

                        localNavController.navigate(AppScreens.USERLIST.route)
                    },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.group_24dp),
                            contentDescription = "follow icon",
                        )
                        Text(text = "${data.followers.totalCount.formatNumber()} followers")
                    }
                }
                TextButton(
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.align(Alignment.CenterVertically),
                    onClick = {
                        localNavController.currentBackStackEntry
                            ?.savedStateHandle
                            ?.let {
                                it[NavigationArgs.USER_NAME] = data.login
                                it[NavigationArgs.FILTER] = "following"
                            }

                        localNavController.navigate(AppScreens.USERLIST.route)
                    },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.bullet_24dp),
                            contentDescription = "following icon",
                        )
                        Text(
                            text = "${data.following.totalCount.formatNumber()} following",
                        )
                    }
                }
            }
            if (data.login != loggedInUser) {
                ElevatedButton(
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    onClick = {
                        onFollow(data.viewerIsFollowing)
                    },
                ) {
                    Text(
                        text = if (data.viewerIsFollowing) "unfollow" else "Follow",
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
    HorizontalDivider()
}

private data class BulletItem(
    val icon: ImageVector,
    val text: String,
    val onClick: (() -> Unit)? = null,
)

@Composable
private fun BulletList(
    modifier: Modifier = Modifier,
    maxLine: Int = Int.MAX_VALUE,
    tint: Color = LocalContentColor.current,
    style: TextStyle = LocalTextStyle.current,
    lineSpacing: Dp = 8.dp,
    items: List<BulletItem>,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        items.forEach { item ->
            if (item.text.isBlank()) return@forEach
            val rowModifier =
                Modifier
                    .fillMaxWidth()
                    .let { base ->
                        if (item.onClick != null) {
                            base.clickable { item.onClick.invoke() }
                        } else {
                            base
                        }
                    }.padding(vertical = 2.dp)
            Row(
                modifier = rowModifier,
                horizontalArrangement = Arrangement.spacedBy(lineSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = "",
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = HtmlCompat.fromHtml(item.text, 0).toString(),
                    style =
                        if (item.onClick != null) {
                            style.copy(color = MaterialTheme.colorScheme.primary)
                        } else {
                            style
                        },
                    maxLines = maxLine,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = true),
                )
            }
        }
    }
}

internal fun formatSocialProvider(provider: SocialAccountProvider): String =
    when (provider) {
        SocialAccountProvider.LINKEDIN -> "LinkedIn"
        SocialAccountProvider.TWITTER -> "X"
        SocialAccountProvider.YOUTUBE -> "YouTube"
        SocialAccountProvider.NPM -> "npm"
        SocialAccountProvider.GENERIC, SocialAccountProvider.UNKNOWN__ -> ""
        else -> provider.rawValue.lowercase().replaceFirstChar { it.uppercase() }
    }

private fun openExternalUrl(
    context: Context,
    rawUrl: String,
) {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return
    val normalized =
        if (trimmed.contains("://") || trimmed.startsWith("mailto:", ignoreCase = true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
    val intent = Intent(Intent.ACTION_VIEW, normalized.toUri())
    if (intent.resolveActivity(context.packageManager) != null) {
        runCatching { context.startActivity(intent) }
    }
}
