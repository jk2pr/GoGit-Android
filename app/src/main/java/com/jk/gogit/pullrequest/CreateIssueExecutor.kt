package com.jk.gogit.pullrequest

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.hoppers.CreateIssueMutation
import com.hoppers.GetCreateIssueContextQuery
import com.hoppers.type.RepositoryPermission
import com.jk.gogit.extensions.GitHubApiException
import com.jk.gogit.extensions.formatCalendarDate
import javax.inject.Inject

interface CreateIssueDataSource {
    suspend fun fetchContext(
        owner: String,
        repo: String,
    ): CreateIssueContextUiModel

    suspend fun createIssue(
        repositoryId: String,
        title: String,
        body: String,
        assigneeIds: List<String> = emptyList(),
        labelIds: List<String> = emptyList(),
        milestoneId: String? = null,
        issueTemplate: String? = null,
    ): CreatedIssueResult
}

class CreateIssueExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) : CreateIssueDataSource {
        override suspend fun fetchContext(
            owner: String,
            repo: String,
        ): CreateIssueContextUiModel {
            val response =
                client
                    .query(GetCreateIssueContextQuery(owner = owner, repo = repo))
                    .execute()
            response.exception?.let { throw it }

            val data = response.data
            val repository =
                data?.repository
                    ?: throw GitHubApiException(
                        response.errors?.firstOrNull()?.message
                            ?: "Unable to load repository details for $owner/$repo",
                    )

            val viewer =
                data.viewer.let {
                    CreatePrUserOption(
                        id = it.id,
                        login = it.login,
                        name = it.name.orEmpty(),
                        avatarUrl = it.avatarUrl.toString(),
                    )
                }

            val canManageMetadata =
                repository.viewerPermission in
                    setOf(
                        RepositoryPermission.ADMIN,
                        RepositoryPermission.MAINTAIN,
                        RepositoryPermission.WRITE,
                        RepositoryPermission.TRIAGE,
                    )

            val templates =
                repository.issueTemplates
                    ?.map { template ->
                        IssueTemplateOption(
                            filename = template.filename,
                            name = template.name,
                            about = template.about.orEmpty(),
                            title = template.title.orEmpty(),
                            body = template.body?.trim().orEmpty(),
                            suggestedLabelIds =
                                template.labels
                                    ?.nodes
                                    ?.mapNotNull { it?.id }
                                    .orEmpty(),
                            suggestedAssigneeIds =
                                template.assignees
                                    .nodes
                                    ?.mapNotNull { it?.id }
                                    .orEmpty(),
                        )
                    }.orEmpty()

            val users =
                repository.assignableUsers.nodes
                    ?.mapNotNull { node ->
                        node?.let {
                            CreatePrUserOption(
                                id = it.id,
                                login = it.login,
                                name = it.name.orEmpty(),
                                avatarUrl = it.avatarUrl.toString(),
                            )
                        }
                    }.orEmpty()

            val labelOptions =
                repository.labels
                    ?.nodes
                    ?.mapNotNull { node ->
                        node?.let {
                            CreatePrLabelOption(
                                id = it.id,
                                name = it.name,
                                colorHex = it.color,
                                description = it.description.orEmpty(),
                            )
                        }
                    }.orEmpty()

            val milestoneOptions =
                repository.milestones
                    ?.nodes
                    ?.mapNotNull { node ->
                        node?.let {
                            CreatePrMilestoneOption(
                                id = it.id,
                                number = it.number,
                                title = it.title,
                                dueOn = node.dueOn.formatCalendarDate(),
                            )
                        }
                    }.orEmpty()

            return CreateIssueContextUiModel(
                repositoryId = repository.id,
                owner = owner,
                name = repository.name,
                nameWithOwner = repository.nameWithOwner,
                defaultBranch = repository.defaultBranchRef?.name.orEmpty(),
                hasIssuesEnabled = repository.hasIssuesEnabled,
                canManageMetadata = canManageMetadata,
                viewer = viewer,
                issueTemplates = templates,
                assignableUsers = users,
                labels = labelOptions,
                milestones = milestoneOptions,
            )
        }

        override suspend fun createIssue(
            repositoryId: String,
            title: String,
            body: String,
            assigneeIds: List<String>,
            labelIds: List<String>,
            milestoneId: String?,
            issueTemplate: String?,
        ): CreatedIssueResult {
            val response =
                client
                    .mutation(
                        CreateIssueMutation(
                            repositoryId = repositoryId,
                            title = title.trim(),
                            body = Optional.presentIfNotNull(body.trim().takeIf { it.isNotEmpty() }),
                            assigneeIds = Optional.presentIfNotNull(assigneeIds.takeIf { it.isNotEmpty() }),
                            labelIds = Optional.presentIfNotNull(labelIds.takeIf { it.isNotEmpty() }),
                            milestoneId = Optional.presentIfNotNull(milestoneId?.takeIf { it.isNotBlank() }),
                            issueTemplate = Optional.presentIfNotNull(issueTemplate?.takeIf { it.isNotBlank() }),
                        ),
                    ).execute()
            response.exception?.let { throw it }

            val created =
                response.data?.createIssue?.issue
                    ?: throw GitHubApiException(
                        response.errors?.firstOrNull()?.message
                            ?: "Unable to create issue",
                    )

            return CreatedIssueResult(
                id = created.id,
                number = created.number,
                title = created.title,
            )
        }
    }
