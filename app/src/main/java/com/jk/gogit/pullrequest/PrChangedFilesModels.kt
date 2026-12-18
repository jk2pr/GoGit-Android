package com.jk.gogit.pullrequest

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PrChangedFileDto(
    val sha: String? = null,
    val filename: String,
    val status: String,
    val additions: Int = 0,
    val deletions: Int = 0,
    val changes: Int = 0,
    val patch: String? = null,
    @SerialName("previous_filename")
    val previousFilename: String? = null,
)

@Serializable
data class CommitDetailDto(
    val sha: String? = null,
    val files: List<PrChangedFileDto> = emptyList(),
)

@Serializable
data class GitHubErrorDto(
    val message: String? = null,
)

enum class PrFileChangeStatus(
    val label: String,
) {
    ADDED("Added"),
    MODIFIED("Modified"),
    REMOVED("Deleted"),
    RENAMED("Renamed"),
    OTHER("Changed"),
}

enum class DiffLineType {
    HUNK_HEADER,
    ADDED,
    REMOVED,
    CONTEXT,
}

data class DiffLine(
    val type: DiffLineType,
    val text: String,
    val oldLineNumber: Int?,
    val newLineNumber: Int?,
)

data class PrChangedFileUiModel(
    val id: String,
    val filename: String,
    val previousFilename: String? = null,
    val status: PrFileChangeStatus,
    val additions: Int,
    val deletions: Int,
    val diffLines: List<DiffLine>,
    val hasPatch: Boolean,
)

data class PrChangedFilesPage(
    val files: List<PrChangedFileUiModel>,
    val hasMore: Boolean,
)

data class PrChangedFilesUiModel(
    val files: List<PrChangedFileUiModel>,
    val totalAdditions: Int,
    val totalDeletions: Int,
    val hasMore: Boolean,
    val isLoadingMore: Boolean = false,
)

private val HUNK_HEADER_REGEX = Regex("^@@ -(\\d+)(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@.*")

fun parseUnifiedDiffPatch(patch: String?): List<DiffLine> {
    if (patch.isNullOrBlank()) return emptyList()

    val lines = patch.lines()
    val result = ArrayList<DiffLine>(lines.size)
    var oldLine = 0
    var newLine = 0

    for (line in lines) {
        val hunkMatch = HUNK_HEADER_REGEX.matchEntire(line)
        when {
            hunkMatch != null -> {
                oldLine = hunkMatch.groupValues[1].toIntOrNull() ?: 0
                newLine = hunkMatch.groupValues[2].toIntOrNull() ?: 0
                result.add(
                    DiffLine(
                        type = DiffLineType.HUNK_HEADER,
                        text = line,
                        oldLineNumber = null,
                        newLineNumber = null,
                    ),
                )
            }

            line.startsWith("+") -> {
                result.add(
                    DiffLine(
                        type = DiffLineType.ADDED,
                        text = line,
                        oldLineNumber = null,
                        newLineNumber = newLine,
                    ),
                )
                newLine++
            }

            line.startsWith("-") -> {
                result.add(
                    DiffLine(
                        type = DiffLineType.REMOVED,
                        text = line,
                        oldLineNumber = oldLine,
                        newLineNumber = null,
                    ),
                )
                oldLine++
            }

            line.startsWith("\\") -> {
                result.add(
                    DiffLine(
                        type = DiffLineType.CONTEXT,
                        text = line,
                        oldLineNumber = null,
                        newLineNumber = null,
                    ),
                )
            }

            else -> {
                result.add(
                    DiffLine(
                        type = DiffLineType.CONTEXT,
                        text = line,
                        oldLineNumber = oldLine,
                        newLineNumber = newLine,
                    ),
                )
                oldLine++
                newLine++
            }
        }
    }

    return result
}

internal fun String.toPrFileChangeStatus(): PrFileChangeStatus =
    when (lowercase()) {
        "added" -> PrFileChangeStatus.ADDED
        "modified" -> PrFileChangeStatus.MODIFIED
        "removed" -> PrFileChangeStatus.REMOVED
        "renamed" -> PrFileChangeStatus.RENAMED
        else -> PrFileChangeStatus.OTHER
    }
