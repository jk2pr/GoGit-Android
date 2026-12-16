package com.jk.gogit.orgdetails

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.hoppers.GetOrganizationDetailQuery
import com.jk.gogit.R

@Composable
fun OrgDetailsHeader(
    data: GetOrganizationDetailQuery.Organization,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Column(
        modifier = modifier.padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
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

        Row(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                contentScale = ContentScale.Crop,
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    softWrap = true,
                    text = data.name.orEmpty().ifBlank { data.login },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    softWrap = true,
                    text = data.login,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OrgBulletList(
                    style = MaterialTheme.typography.bodyMedium,
                    items =
                        listOfNotNull(
                            data.email
                                ?.takeIf { it.isNotBlank() }
                                ?.let { email ->
                                    OrgBulletItem(
                                        icon = Icons.Outlined.MailOutline,
                                        text = email,
                                        onClick = { openOrgExternalUrl(context, "mailto:$email") },
                                    )
                                },
                            data.location
                                ?.takeIf { it.isNotBlank() }
                                ?.let { location ->
                                    OrgBulletItem(
                                        icon = Icons.Outlined.LocationOn,
                                        text = location,
                                    )
                                },
                        ),
                )
            }
        }

        val website = data.websiteUrl?.toString()?.takeIf { it.isNotBlank() }
        if (website != null) {
            OrgBulletList(
                style = MaterialTheme.typography.bodyMedium,
                maxLine = 1,
                items =
                    listOf(
                        OrgBulletItem(
                            icon = ImageVector.vectorResource(id = R.drawable.baseline_link_24),
                            text = website,
                            onClick = { openOrgExternalUrl(context, website) },
                        ),
                    ),
            )
        }
        val description = data.description?.takeIf { it.isNotBlank() }
        if (description != null) {
            OrgBulletList(
                style = MaterialTheme.typography.bodyMedium,
                items = listOf(OrgBulletItem(icon = Icons.Outlined.Info, text = description)),
            )
        }
    }
    HorizontalDivider()
}

private data class OrgBulletItem(
    val icon: ImageVector,
    val text: String,
    val onClick: (() -> Unit)? = null,
)

@Composable
private fun OrgBulletList(
    modifier: Modifier = Modifier,
    maxLine: Int = Int.MAX_VALUE,
    tint: Color = LocalContentColor.current,
    style: TextStyle,
    lineSpacing: Dp = 8.dp,
    items: List<OrgBulletItem>,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { item ->
            if (item.text.isBlank()) return@forEach
            val rowModifier =
                if (item.onClick != null) {
                    Modifier
                        .fillMaxWidth()
                        .clickable { item.onClick.invoke() }
                } else {
                    Modifier.fillMaxWidth()
                }
            Row(
                modifier = rowModifier,
                verticalAlignment = if (maxLine == 1) Alignment.CenterVertically else Alignment.Top,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = "",
                    modifier =
                        Modifier
                            .padding(top = if (maxLine == 1) 0.dp else 2.dp)
                            .size(16.dp),
                    tint = tint,
                )
                Spacer(modifier = Modifier.width(lineSpacing))
                Text(
                    text = item.text,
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

private fun openOrgExternalUrl(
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
