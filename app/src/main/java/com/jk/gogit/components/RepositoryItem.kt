package com.jk.gogit.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoppers.fragment.Repos
import com.jk.gogit.R
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.ui.theme.primerColors

@Composable
fun RepositoryItem(repo: Repos) {
    val localNavController = LocalNavController.current
    val languageName = repo.primaryLanguage?.name?.takeIf { it.isNotBlank() }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .clickable {
                    localNavController.navigate(
                        AppRoute.RepoDetail(
                            owner = repo.owner.login,
                            repoName = repo.repoName,
                            branch = repo.defaultBranchRef?.name.orEmpty(),
                        ),
                    )
                },
    ) {
        Text(
            text = repo.repoName,
            style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.primary),
            modifier = Modifier.padding(bottom = 4.dp),
        )
        if (repo.isFork) {
            Text(
                text = "Forked from ${repo.owner.login}/${repo.repoName}",
                style = MaterialTheme.typography.bodySmall.copy(MaterialTheme.colorScheme.primary),
            )
        }
        if (!repo.description.isNullOrBlank()) {
            Text(
                text = repo.description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (languageName != null) {
                ColoredBullet(repo.primaryLanguage?.color)
                Text(
                    text = languageName,
                    style = MaterialTheme.typography.bodySmall,
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(start = 4.dp),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                IconWithText(
                    res = R.drawable.baseline_star_24,
                    tint = MaterialTheme.primerColors.star,
                    text = repo.stargazerCount.toString(),
                )

                IconWithText(
                    res = R.drawable.baseline_fork_left_24,
                    tint = LocalContentColor.current,
                    text = repo.forkCount.toString(),
                )
            }
        }
        Text(
            text = repo.updatedAt.toString(),
            style = MaterialTheme.typography.bodySmall,
            //   fontFamily = FontFamily(Font(R.font.bebasneue_light)),
            textAlign = TextAlign.End,
        )
    }
}
