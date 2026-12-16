package com.jk.gogit.overview.model

import com.hoppers.GetOrganizationDetailQuery
import com.hoppers.GetUserQuery
import com.hoppers.fragment.GistFields
import com.hoppers.fragment.Repos

data class OverViewTabData(
    val user: GetUserQuery.User? = null,
    val org: GetOrganizationDetailQuery.Organization? = null,
    val html: String,
    val listType: String,
    val pinnedRepos: List<Repos> = emptyList(),
    val pinnedGists: List<GistFields> = emptyList(),
    val popularRepos: List<Repos>,
    val orderedPinnedItems: List<OverViewScreenData.OverViewItem> = emptyList(),
) {
    fun toOverViewScreenData(): OverViewScreenData {
        val pinnedItems =
            orderedPinnedItems.ifEmpty {
                val pinnedRepoItems =
                    pinnedRepos.map { OverViewScreenData.OverViewItem.PinnedRepository(it) }
                val pinnedGistItems =
                    pinnedGists.map { OverViewScreenData.OverViewItem.PinnedGist(it) }
                pinnedRepoItems + pinnedGistItems
            }
        val popularRepoItems =
            popularRepos.map { OverViewScreenData.OverViewItem.PopularRepository(it) }
        val allItems = pinnedItems + popularRepoItems
        return OverViewScreenData(
            user = user,
            org = org,
            html = html,
            listType = listType,
            list = allItems,
        )
    }

    data class OverViewScreenData(
        val user: GetUserQuery.User?,
        val org: GetOrganizationDetailQuery.Organization? = null,
        val html: String,
        val listType: String,
        val list: List<OverViewItem>,
    ) {
        sealed class OverViewItem {
            data class PinnedRepository(
                val repo: Repos,
            ) : OverViewItem()

            data class PinnedGist(
                val gist: GistFields,
            ) : OverViewItem()

            data class PopularRepository(
                val repo: Repos,
            ) : OverViewItem()
        }
    }
}
