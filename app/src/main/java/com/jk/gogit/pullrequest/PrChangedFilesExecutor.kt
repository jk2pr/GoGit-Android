package com.jk.gogit.pullrequest

import com.jk.gogit.extensions.GitHubApiException
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.url
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import javax.inject.Inject

interface PrChangedFilesDataSource {
    suspend fun fetchChangedFiles(
        owner: String,
        repo: String,
        number: Int,
        page: Int,
        perPage: Int = 30,
    ): PrChangedFilesPage

    suspend fun fetchCommitFiles(
        owner: String,
        repo: String,
        commitSha: String,
    ): PrChangedFilesPage
}

class PrChangedFilesExecutor
    @Inject
    constructor(
        private val client: HttpClient,
    ) : PrChangedFilesDataSource {
        override suspend fun fetchChangedFiles(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
            perPage: Int,
        ): PrChangedFilesPage {
            val response =
                client.get {
                    url("repos/$owner/$repo/pulls/$number/files")
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                    parameter("page", page)
                    parameter("per_page", perPage)
                }

            if (response.status == HttpStatusCode.Unauthorized) {
                throw GitHubApiException("Unauthorized access, Please login again")
            }

            if (!response.status.isSuccess()) {
                val errorMessage =
                    runCatching { response.body<GitHubErrorDto>().message }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: "Unable to load changed files (HTTP ${response.status.value})"
                throw GitHubApiException(errorMessage)
            }

            val dtos = response.body<List<PrChangedFileDto>>()
            val files = dtos.map { it.toUiModel() }
            val linkHeader = response.headers[HttpHeaders.Link]
            val hasMore =
                linkHeader?.contains("rel=\"next\"") ?: (dtos.size >= perPage)

            return PrChangedFilesPage(
                files = files,
                hasMore = hasMore,
            )
        }

        override suspend fun fetchCommitFiles(
            owner: String,
            repo: String,
            commitSha: String,
        ): PrChangedFilesPage {
            val response =
                client.get {
                    url("repos/$owner/$repo/commits/$commitSha")
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                }

            if (response.status == HttpStatusCode.Unauthorized) {
                throw GitHubApiException("Unauthorized access, Please login again")
            }

            if (!response.status.isSuccess()) {
                val errorMessage =
                    runCatching { response.body<GitHubErrorDto>().message }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: "Unable to load commit files (HTTP ${response.status.value})"
                throw GitHubApiException(errorMessage)
            }

            val dto = response.body<CommitDetailDto>()
            return PrChangedFilesPage(
                files = dto.files.map { it.toUiModel() },
                hasMore = false,
            )
        }
    }

internal fun PrChangedFileDto.toUiModel(): PrChangedFileUiModel =
    PrChangedFileUiModel(
        id = "${sha.orEmpty()}_$filename",
        filename = filename,
        previousFilename = previousFilename,
        status = status.toPrFileChangeStatus(),
        additions = additions,
        deletions = deletions,
        diffLines = parseUnifiedDiffPatch(patch),
        hasPatch = !patch.isNullOrBlank(),
    )
