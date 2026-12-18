package com.jk.gogit.components

import android.content.Intent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.core.net.toUri
import com.mikepenz.markdown.coil2.Coil2ImageTransformerImpl
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.highlightedCodeBlock
import com.mikepenz.markdown.compose.elements.highlightedCodeFence
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.elements.MarkdownCheckBox
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.ImageData
import com.mikepenz.markdown.model.ImageTransformer
import com.mikepenz.markdown.model.ImageWidth
import com.mikepenz.markdown.model.PlaceholderConfig
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotatorConfig
import kotlin.math.min

data class GitHubIssuePrLinkTarget(
    val owner: String,
    val repo: String,
    val number: Int,
    val isPullRequestHint: Boolean? = null,
)

@Composable
fun GoGitMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    owner: String? = null,
    repo: String? = null,
    branch: String? = null,
    directoryPath: String? = null,
    onIssuePrLinkClick: ((GitHubIssuePrLinkTarget) -> Unit)? = null,
) {
    val context = LocalContext.current
    val isDarkTheme = isSystemInDarkTheme()
    val linkifyIssueRefs = onIssuePrLinkClick != null

    val processedMarkdown =
        remember(markdown, owner, repo, branch, directoryPath, isDarkTheme, linkifyIssueRefs) {
            preprocessGitHubMarkdown(
                raw = markdown,
                owner = owner,
                repo = repo,
                branch = branch,
                directoryPath = directoryPath,
                isDarkTheme = isDarkTheme,
                linkifyIssueReferences = linkifyIssueRefs,
            )
        }

    val imageTransformer =
        remember(processedMarkdown.imageHints, owner, repo, branch, directoryPath) {
            GitHubMarkdownImageTransformer(
                owner = owner,
                repo = repo,
                branch = branch,
                directoryPath = directoryPath,
                imageHints = processedMarkdown.imageHints,
            )
        }

    val safeUriHandler =
        remember(context, owner, repo, branch, directoryPath, onIssuePrLinkClick) {
            object : UriHandler {
                override fun openUri(uri: String) {
                    if (onIssuePrLinkClick != null) {
                        parseGitHubIssuePrLink(uri)?.let { target ->
                            onIssuePrLinkClick(target)
                            return
                        }
                    }

                    val targetUrl =
                        resolveGitHubLinkUrl(
                            rawUrl = uri,
                            owner = owner,
                            repo = repo,
                            branch = branch,
                            directoryPath = directoryPath,
                        ) ?: return

                    val intent = Intent(Intent.ACTION_VIEW, targetUrl.toUri())
                    if (intent.resolveActivity(context.packageManager) != null) {
                        runCatching { context.startActivity(intent) }
                    }
                }
            }
        }

    val bodyStyle = MaterialTheme.typography.bodyMedium
    val colors =
        markdownColor(
            text = MaterialTheme.colorScheme.onSurface,
            codeBackground = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            inlineCodeBackground = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            dividerColor = MaterialTheme.colorScheme.outlineVariant,
            tableBackground = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        )
    val typography =
        markdownTypography(
            h1 = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            h2 = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            h3 = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            h4 = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            h5 = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            h6 = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            text = bodyStyle,
            paragraph = bodyStyle,
            ordered = bodyStyle,
            bullet = bodyStyle,
            list = bodyStyle,
            code = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            inlineCode =
                bodyStyle.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = TextUnit.Unspecified,
                ),
            textLink =
                TextLinkStyles(
                    style =
                        bodyStyle
                            .copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline,
                            ).toSpanStyle(),
                ),
            table = bodyStyle,
            alertTitle = bodyStyle.copy(fontWeight = FontWeight.Bold),
        )
    val components =
        remember {
            markdownComponents(
                codeFence = highlightedCodeFence,
                codeBlock = highlightedCodeBlock,
                checkbox = { MarkdownCheckBox(it.content, it.node, it.typography.text) },
            )
        }
    val annotator =
        remember {
            markdownAnnotator(
                config =
                    markdownAnnotatorConfig(
                        inlineImageAsBlock = false,
                    ),
            )
        }

    CompositionLocalProvider(LocalUriHandler provides safeUriHandler) {
        Markdown(
            content = processedMarkdown.markdown,
            colors = colors,
            typography = typography,
            modifier = modifier.fillMaxWidth(),
            imageTransformer = imageTransformer,
            annotator = annotator,
            components = components,
        )
    }
}

internal data class HtmlImageHint(
    val widthDp: Float?,
    val heightDp: Float?,
)

internal data class PreprocessedMarkdown(
    val markdown: String,
    val imageHints: Map<String, HtmlImageHint>,
)

private class GitHubMarkdownImageTransformer(
    private val owner: String?,
    private val repo: String?,
    private val branch: String?,
    private val directoryPath: String?,
    private val imageHints: Map<String, HtmlImageHint>,
) : ImageTransformer {
    @Composable
    override fun transform(link: String): ImageData? {
        val resolvedLink =
            resolveGitHubImageUrl(
                rawUrl = link,
                owner = owner,
                repo = repo,
                branch = branch,
                directoryPath = directoryPath,
            )
        return Coil2ImageTransformerImpl.transform(resolvedLink)
    }

    @Composable
    override fun intrinsicSize(painter: Painter) = Coil2ImageTransformerImpl.intrinsicSize(painter)

    override fun placeholderConfig(
        link: String,
        density: Density,
        containerSize: Size,
        imageWidth: ImageWidth,
        imageSize: Size,
        imageSizeChanged: ((link: String, Size) -> Unit)?,
    ): PlaceholderConfig {
        val resolvedLink =
            resolveGitHubImageUrl(
                rawUrl = link,
                owner = owner,
                repo = repo,
                branch = branch,
                directoryPath = directoryPath,
            )
        val hint = imageHints[resolvedLink] ?: imageHints[link]
        val containerWidthDp =
            if (!containerSize.isUnspecified && containerSize.width > 0f) {
                with(density) { containerSize.width.toDp().value }
            } else {
                320f
            }

        if (hint != null && (hint.widthDp != null || hint.heightDp != null)) {
            val targetSize =
                computeHintedImageSize(
                    hint = hint,
                    containerWidthDp = containerWidthDp,
                    intrinsicSizePx = imageSize,
                )
            return PlaceholderConfig(
                size = targetSize,
                verticalAlign = PlaceholderVerticalAlign.Center,
            )
        }

        if (imageSize.isUnspecified) {
            return PlaceholderConfig(
                size = Size(32f, 24f),
                verticalAlign = PlaceholderVerticalAlign.Center,
            )
        }

        if (isCssPixelSizedSvg(resolvedLink)) {
            val rawW = imageSize.width.coerceAtLeast(1f)
            val rawH = imageSize.height.coerceAtLeast(1f)
            val cappedW = min(rawW, containerWidthDp)
            val scale = cappedW / rawW
            return PlaceholderConfig(
                size = Size(cappedW, rawH * scale),
                verticalAlign = PlaceholderVerticalAlign.Center,
            )
        }

        val fallback =
            super.placeholderConfig(
                link = resolvedLink,
                density = density,
                containerSize = containerSize,
                imageWidth = imageWidth,
                imageSize = imageSize,
                imageSizeChanged = imageSizeChanged,
            )
        return fallback.copy(verticalAlign = PlaceholderVerticalAlign.Center)
    }
}

private fun computeHintedImageSize(
    hint: HtmlImageHint,
    containerWidthDp: Float,
    intrinsicSizePx: Size,
): Size {
    val hasIntrinsic = !intrinsicSizePx.isUnspecified && intrinsicSizePx.width > 0f && intrinsicSizePx.height > 0f
    val aspect =
        if (hasIntrinsic) {
            intrinsicSizePx.height / intrinsicSizePx.width
        } else {
            1f
        }

    var width = hint.widthDp
    var height = hint.heightDp

    if (width != null && height == null) {
        height = width * aspect
    } else if (height != null && width == null) {
        width = height / aspect
    }

    val finalWidth = (width ?: 40f).coerceAtLeast(1f)
    val finalHeight = (height ?: 40f).coerceAtLeast(1f)
    return if (finalWidth > containerWidthDp) {
        val scale = containerWidthDp / finalWidth
        Size(containerWidthDp, finalHeight * scale)
    } else {
        Size(finalWidth, finalHeight)
    }
}

private fun isCssPixelSizedSvg(url: String): Boolean {
    val lower = url.lowercase()
    return lower.contains(".svg") ||
        lower.contains("komarev.com/ghpvc") ||
        lower.contains("github-readme-stats") ||
        lower.contains("img.shields.io") ||
        lower.contains("streak-stats")
}

internal fun preprocessGitHubMarkdown(
    raw: String,
    owner: String? = null,
    repo: String? = null,
    branch: String? = null,
    directoryPath: String? = null,
    isDarkTheme: Boolean = false,
    linkifyIssueReferences: Boolean = false,
): PreprocessedMarkdown {
    if (raw.isBlank()) return PreprocessedMarkdown(raw, emptyMap())

    val imageHints = linkedMapOf<String, HtmlImageHint>()
    val result = StringBuilder(raw.length)
    val lines = raw.lines()
    var inFence = false
    var fenceMarker = ""
    val normalBuffer = StringBuilder()

    fun flushNormalBuffer() {
        if (normalBuffer.isNotEmpty()) {
            result.append(
                transformOutsideCodeSpans(
                    text = normalBuffer.toString(),
                    owner = owner,
                    repo = repo,
                    branch = branch,
                    directoryPath = directoryPath,
                    isDarkTheme = isDarkTheme,
                    linkifyIssueReferences = linkifyIssueReferences,
                    imageHints = imageHints,
                ),
            )
            normalBuffer.clear()
        }
    }

    lines.forEachIndexed { index, line ->
        val trimmed = line.trimStart()
        val match = FENCE_REGEX.find(trimmed)
        if (match != null) {
            val marker = match.groupValues[1]
            if (!inFence) {
                flushNormalBuffer()
                inFence = true
                fenceMarker = marker
                result.append(line)
            } else if (marker.startsWith(fenceMarker.first()) && marker.length >= fenceMarker.length) {
                inFence = false
                fenceMarker = ""
                result.append(line)
            } else {
                result.append(line)
            }
        } else if (inFence) {
            result.append(line)
        } else {
            normalBuffer.append(line)
        }

        if (index < lines.lastIndex) {
            if (inFence || match != null) {
                result.append('\n')
            } else {
                normalBuffer.append('\n')
            }
        }
    }
    flushNormalBuffer()

    val cleaned =
        result
            .toString()
            .replace(EXCESS_NEWLINES_REGEX, "\n\n")
            .trim()

    return PreprocessedMarkdown(markdown = cleaned, imageHints = imageHints)
}

private fun transformOutsideCodeSpans(
    text: String,
    owner: String?,
    repo: String?,
    branch: String?,
    directoryPath: String?,
    isDarkTheme: Boolean,
    linkifyIssueReferences: Boolean,
    imageHints: MutableMap<String, HtmlImageHint>,
): String {
    val hasHtmlOrThemeTag = text.contains('<') || text.contains('&') || text.contains("#gh-", ignoreCase = true)
    val shouldLinkifyRefs = linkifyIssueReferences && text.contains('#')
    if (!hasHtmlOrThemeTag && !shouldLinkifyRefs) {
        return text
    }

    val output = StringBuilder(text.length)
    var index = 0
    val length = text.length
    val plainBuffer = StringBuilder()

    while (index < length) {
        if (text[index] == '`') {
            var tickCount = 0
            while (index + tickCount < length && text[index + tickCount] == '`') {
                tickCount++
            }
            val delimiter = "`".repeat(tickCount)
            val closeIndex = text.indexOf(delimiter, index + tickCount)
            if (closeIndex != -1) {
                if (plainBuffer.isNotEmpty()) {
                    output.append(
                        convertPlainFragment(
                            fragment = plainBuffer.toString(),
                            owner = owner,
                            repo = repo,
                            branch = branch,
                            directoryPath = directoryPath,
                            isDarkTheme = isDarkTheme,
                            linkifyIssueReferences = linkifyIssueReferences,
                            imageHints = imageHints,
                        ),
                    )
                    plainBuffer.clear()
                }
                output.append(text, index, closeIndex + tickCount)
                index = closeIndex + tickCount
                continue
            }
        }
        plainBuffer.append(text[index])
        index++
    }

    if (plainBuffer.isNotEmpty()) {
        output.append(
            convertPlainFragment(
                fragment = plainBuffer.toString(),
                owner = owner,
                repo = repo,
                branch = branch,
                directoryPath = directoryPath,
                isDarkTheme = isDarkTheme,
                linkifyIssueReferences = linkifyIssueReferences,
                imageHints = imageHints,
            ),
        )
    }

    return output.toString()
}

private fun convertPlainFragment(
    fragment: String,
    owner: String?,
    repo: String?,
    branch: String?,
    directoryPath: String?,
    isDarkTheme: Boolean,
    linkifyIssueReferences: Boolean,
    imageHints: MutableMap<String, HtmlImageHint>,
): String {
    var out =
        convertHtmlFragment(
            fragment = fragment,
            owner = owner,
            repo = repo,
            branch = branch,
            directoryPath = directoryPath,
            isDarkTheme = isDarkTheme,
            imageHints = imageHints,
        )
    if (linkifyIssueReferences && out.contains('#')) {
        out = linkifyGitHubIssueReferences(out, owner = owner, repo = repo)
    }
    return out
}

private fun shouldExcludeThemeImage(
    url: String,
    isDarkTheme: Boolean,
): Boolean {
    val lower = url.lowercase()
    return if (isDarkTheme) {
        lower.endsWith("#gh-light-mode-only")
    } else {
        lower.endsWith("#gh-dark-mode-only")
    }
}

private fun stripGitHubThemeFragment(url: String): String =
    url
        .replace(GH_THEME_FRAGMENT_REGEX, "")
        .trim()

private fun convertHtmlFragment(
    fragment: String,
    owner: String?,
    repo: String?,
    branch: String?,
    directoryPath: String?,
    isDarkTheme: Boolean,
    imageHints: MutableMap<String, HtmlImageHint>,
): String {
    var out = fragment

    if (out.contains('<')) {
        // Remove HTML comments
        out = HTML_COMMENT_REGEX.replace(out, "")

        // Convert <a ... href="..."><img .../></a> -> [![alt](src)](href)
        out =
            ANCHOR_IMG_REGEX.replace(out) { match ->
                val anchorAttrs = match.groupValues[1]
                val imgAttrs = match.groupValues[2]
                val href = extractHtmlAttribute(anchorAttrs, "href").orEmpty()
                val rawSrc = extractHtmlAttribute(imgAttrs, "src").orEmpty()
                if (rawSrc.isBlank() || shouldExcludeThemeImage(rawSrc, isDarkTheme)) {
                    ""
                } else {
                    val src = stripGitHubThemeFragment(rawSrc)
                    val alt = extractHtmlAttribute(imgAttrs, "alt").orEmpty()
                    recordImageHint(src, imgAttrs, owner, repo, branch, directoryPath, imageHints)
                    if (href.isNotBlank()) {
                        "[![$alt]($src)]($href) "
                    } else {
                        "![$alt]($src) "
                    }
                }
            }

        // Convert standalone <img ...> tags -> ![alt](src)
        out =
            IMG_TAG_REGEX.replace(out) { match ->
                val attrs = match.groupValues[1]
                val rawSrc = extractHtmlAttribute(attrs, "src").orEmpty()
                if (rawSrc.isBlank() || shouldExcludeThemeImage(rawSrc, isDarkTheme)) {
                    ""
                } else {
                    val src = stripGitHubThemeFragment(rawSrc)
                    val alt = extractHtmlAttribute(attrs, "alt").orEmpty()
                    recordImageHint(src, attrs, owner, repo, branch, directoryPath, imageHints)
                    "![$alt]($src) "
                }
            }

        // Convert <h1..h6>...</h1..h6> -> Markdown headings
        out =
            HEADING_TAG_REGEX.replace(out) { match ->
                val level = match.groupValues[1].toIntOrNull()?.coerceIn(1, 6) ?: 3
                val inner = convertInlineTags(match.groupValues[2]).trim()
                if (inner.isBlank()) "" else "\n\n${"#".repeat(level)} $inner\n\n"
            }

        // Convert <summary>...</summary>
        out =
            SUMMARY_TAG_REGEX.replace(out) { match ->
                val inner = convertInlineTags(match.groupValues[1]).trim()
                if (inner.isBlank()) "" else "\n\n**$inner**\n\n"
            }

        // Convert <a href="...">text</a>
        out =
            ANCHOR_TEXT_REGEX.replace(out) { match ->
                val attrs = match.groupValues[1]
                val inner = convertInlineTags(match.groupValues[2]).trim()
                val href = extractHtmlAttribute(attrs, "href").orEmpty()
                if (href.isNotBlank() && inner.isNotBlank()) {
                    "[$inner]($href)"
                } else {
                    inner
                }
            }

        out = convertInlineTags(out)

        // Unwrap container block tags into paragraph breaks
        out = BLOCK_CONTAINER_REGEX.replace(out, "\n\n")
        out = INLINE_CONTAINER_REGEX.replace(out, "")
        out = STRAY_CLOSING_ANCHOR_REGEX.replace(out, "")
    }

    // Filter Markdown image syntax with #gh-dark-mode-only / #gh-light-mode-only
    if (out.contains("#gh-", ignoreCase = true)) {
        out =
            MARKDOWN_LINKED_IMAGE_THEME_REGEX.replace(out) { match ->
                val rawUrl = match.groupValues[2]
                if (shouldExcludeThemeImage(rawUrl, isDarkTheme)) {
                    ""
                } else {
                    "[![${match.groupValues[1]}](${stripGitHubThemeFragment(rawUrl)})](${match.groupValues[3]})"
                }
            }
        out =
            MARKDOWN_IMAGE_THEME_REGEX.replace(out) { match ->
                val rawUrl = match.groupValues[2]
                if (shouldExcludeThemeImage(rawUrl, isDarkTheme)) {
                    ""
                } else {
                    "![${match.groupValues[1]}](${stripGitHubThemeFragment(rawUrl)})"
                }
            }
    }

    if (out.contains('&')) {
        out = decodeSafeHtmlEntities(out)
    }

    return out
}

private fun decodeSafeHtmlEntities(input: String): String {
    var out =
        NUMERIC_ENTITY_REGEX.replace(input) { match ->
            val decimal = match.groupValues[1]
            val hex = match.groupValues[2]
            val codePoint =
                if (decimal.isNotEmpty()) {
                    decimal.toIntOrNull()
                } else {
                    hex.toIntOrNull(16)
                }
            when (codePoint) {
                null -> match.value
                0x200B, 0x200C, 0x200D, 0xFEFF -> ""
                else -> runCatching { String(Character.toChars(codePoint)) }.getOrDefault(match.value)
            }
        }
    NAMED_SAFE_ENTITIES.forEach { (entity, replacement) ->
        if (out.contains(entity)) {
            out = out.replace(entity, replacement)
        }
    }
    return out
}

private fun convertInlineTags(input: String): String {
    var out = input
    out = BR_TAG_REGEX.replace(out, "  \n")
    out = HR_TAG_REGEX.replace(out, "\n\n---\n\n")
    out = STRONG_TAG_REGEX.replace(out) { "**${it.groupValues[2].trim()}**" }
    out = EM_TAG_REGEX.replace(out) { "*${it.groupValues[2].trim()}*" }
    out = CODE_TAG_REGEX.replace(out) { "`${it.groupValues[1].trim()}`" }
    out = STRIKE_TAG_REGEX.replace(out) { "~~${it.groupValues[2].trim()}~~" }
    return out
}

private fun recordImageHint(
    src: String,
    attrs: String,
    owner: String?,
    repo: String?,
    branch: String?,
    directoryPath: String?,
    imageHints: MutableMap<String, HtmlImageHint>,
) {
    if (src.isBlank()) return
    val widthDp = parseHtmlDimensionDp(extractHtmlAttribute(attrs, "width"))
    val heightDp = parseHtmlDimensionDp(extractHtmlAttribute(attrs, "height"))
    if (widthDp != null || heightDp != null) {
        val hint = HtmlImageHint(widthDp = widthDp, heightDp = heightDp)
        imageHints[src] = hint
        val resolved =
            resolveGitHubImageUrl(
                rawUrl = src,
                owner = owner,
                repo = repo,
                branch = branch,
                directoryPath = directoryPath,
            )
        imageHints[resolved] = hint
    }
}

private fun parseHtmlDimensionDp(raw: String?): Float? {
    val clean = raw?.trim()?.lowercase()?.removeSuffix("px") ?: return null
    if (clean.endsWith("%")) return null
    return clean.toFloatOrNull()?.takeIf { it > 0f }
}

private fun extractHtmlAttribute(
    attrs: String,
    name: String,
): String? {
    val regex = Regex("""\b$name\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>/]+))""", RegexOption.IGNORE_CASE)
    val match = regex.find(attrs) ?: return null
    return match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }
}

private val FENCE_REGEX = Regex("""^(`{3,}|~{3,})""")
private val EXCESS_NEWLINES_REGEX = Regex("""\n{3,}""")
private val HTML_COMMENT_REGEX = Regex("""<!--[\s\S]*?-->""")
private val ANCHOR_IMG_REGEX =
    Regex("""<a\b([^>]*)>\s*<img\b([^>]*)/?>\s*</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val IMG_TAG_REGEX = Regex("""<img\b([^>]*)/?>""", RegexOption.IGNORE_CASE)
private val HEADING_TAG_REGEX =
    Regex("""<h([1-6])\b[^>]*>(.*?)</h\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val SUMMARY_TAG_REGEX =
    Regex("""<summary\b[^>]*>(.*?)</summary>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val ANCHOR_TEXT_REGEX =
    Regex("""<a\b([^>]*)>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val BR_TAG_REGEX = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
private val HR_TAG_REGEX = Regex("""<hr\s*/?>""", RegexOption.IGNORE_CASE)
private val STRONG_TAG_REGEX =
    Regex("""<(strong|b)\b[^>]*>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val EM_TAG_REGEX =
    Regex("""<(em|i)\b[^>]*>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val CODE_TAG_REGEX =
    Regex("""<code\b[^>]*>(.*?)</code>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val STRIKE_TAG_REGEX =
    Regex("""<(del|s)\b[^>]*>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val BLOCK_CONTAINER_REGEX =
    Regex(
        """</?(?:p|div|center|details|blockquote|section|article|header|footer|figure|figcaption)\b[^>]*>""",
        RegexOption.IGNORE_CASE,
    )
private val INLINE_CONTAINER_REGEX = Regex("""</?(?:span|picture|source|sub|sup|kbd)\b[^>]*>""", RegexOption.IGNORE_CASE)
private val STRAY_CLOSING_ANCHOR_REGEX = Regex("""</a>""", RegexOption.IGNORE_CASE)
private val GH_THEME_FRAGMENT_REGEX = Regex("""#gh-(?:dark|light)-mode-only$""", RegexOption.IGNORE_CASE)
private val MARKDOWN_LINKED_IMAGE_THEME_REGEX =
    Regex("""\[!\[([^\]]*)]\(([^)\s]+#gh-(?:dark|light)-mode-only)\)]\(([^)]+)\)""", RegexOption.IGNORE_CASE)
private val MARKDOWN_IMAGE_THEME_REGEX =
    Regex("""!\[([^\]]*)]\(([^)\s]+#gh-(?:dark|light)-mode-only)\)""", RegexOption.IGNORE_CASE)
private val NUMERIC_ENTITY_REGEX = Regex("""&#(?:(\d+)|[xX]([0-9a-fA-F]+));""")
private val NAMED_SAFE_ENTITIES =
    listOf(
        "&nbsp;" to " ",
        "&ndash;" to "–",
        "&mdash;" to "—",
        "&lsquo;" to "‘",
        "&rsquo;" to "’",
        "&ldquo;" to "“",
        "&rdquo;" to "”",
        "&hellip;" to "…",
    )

internal fun isMarkdownFileName(fileName: String): Boolean {
    val lower = fileName.trim().lowercase()
    return lower.endsWith(".md") ||
        lower.endsWith(".markdown") ||
        lower.endsWith(".mdown") ||
        lower.endsWith(".mkd") ||
        lower.endsWith(".mdx")
}

internal fun resolveGitHubImageUrl(
    rawUrl: String,
    owner: String?,
    repo: String?,
    branch: String?,
    directoryPath: String? = null,
): String {
    val trimmed = stripGitHubThemeFragment(rawUrl.trim())
    if (trimmed.isEmpty()) return trimmed
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("data:", ignoreCase = true)
    ) {
        return trimmed
    }
    if (trimmed.startsWith("//")) return "https:$trimmed"
    if (owner.isNullOrBlank() || repo.isNullOrBlank()) return trimmed

    val ref = branch?.takeIf { it.isNotBlank() && it != "null" } ?: "HEAD"
    val normalizedPath = joinRepoPath(directoryPath = directoryPath, relativePath = trimmed)
    return "https://raw.githubusercontent.com/$owner/$repo/$ref/$normalizedPath"
}

internal fun resolveGitHubLinkUrl(
    rawUrl: String,
    owner: String?,
    repo: String?,
    branch: String?,
    directoryPath: String? = null,
): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty() || trimmed.startsWith("#")) return null
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("mailto:", ignoreCase = true)
    ) {
        return trimmed
    }
    if (trimmed.startsWith("//")) return "https:$trimmed"
    if (owner.isNullOrBlank() || repo.isNullOrBlank()) return null

    val ref = branch?.takeIf { it.isNotBlank() && it != "null" } ?: "HEAD"
    val normalizedPath = joinRepoPath(directoryPath = directoryPath, relativePath = trimmed)
    return "https://github.com/$owner/$repo/blob/$ref/$normalizedPath"
}

private fun joinRepoPath(
    directoryPath: String?,
    relativePath: String,
): String {
    val cleanRelative = relativePath.removePrefix("./").removePrefix("/")
    val baseDir =
        directoryPath
            ?.substringAfter(":", directoryPath)
            ?.trim('/')
            .orEmpty()
    val combined =
        if (baseDir.isBlank() || relativePath.startsWith("/")) {
            cleanRelative
        } else {
            "$baseDir/$cleanRelative"
        }

    val segments = mutableListOf<String>()
    combined.split('/').forEach { segment ->
        when (segment) {
            "", "." -> Unit
            ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
            else -> segments.add(segment)
        }
    }
    return segments.joinToString("/")
}

private const val GOGIT_ISSUE_OR_PR_SCHEME_PREFIX = "gogit://issue-or-pr/"

private val ISSUE_REFERENCE_LINKIFY_REGEX =
    Regex(
        """!?\[[^\]]*]\([^)]*\)|<https?://[^>]+>|(?:^|(?<=[\s(\[,:;—–\-]))([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)?#([1-9]\d*)(?![A-Za-z0-9_])""",
    )

private val GITHUB_ISSUE_OR_PR_URL_REGEX =
    Regex(
        """^https?://(?:www\.)?github\.com/([^/]+)/([^/]+)/(issues|pull)/([1-9]\d*)(?:[/?#].*)?$""",
        RegexOption.IGNORE_CASE,
    )

internal fun linkifyGitHubIssueReferences(
    input: String,
    owner: String?,
    repo: String?,
): String {
    if (!input.contains('#')) return input
    return ISSUE_REFERENCE_LINKIFY_REGEX.replace(input) { match ->
        val raw = match.value
        if (raw.startsWith("[") || raw.startsWith("![") || raw.startsWith("<")) {
            return@replace raw
        }
        val explicitRepo = match.groupValues[1]
        val number = match.groupValues[2]
        if (explicitRepo.isNotEmpty()) {
            val parts = explicitRepo.split('/', limit = 2)
            val targetOwner = parts[0]
            val targetRepo = parts[1]
            "[$explicitRepo#$number]($GOGIT_ISSUE_OR_PR_SCHEME_PREFIX$targetOwner/$targetRepo/$number)"
        } else if (!owner.isNullOrBlank() && !repo.isNullOrBlank()) {
            "[#$number]($GOGIT_ISSUE_OR_PR_SCHEME_PREFIX$owner/$repo/$number)"
        } else {
            raw
        }
    }
}

internal fun parseGitHubIssuePrLink(rawUrl: String): GitHubIssuePrLinkTarget? {
    val trimmed = rawUrl.trim()
    if (trimmed.startsWith(GOGIT_ISSUE_OR_PR_SCHEME_PREFIX)) {
        val parts = trimmed.removePrefix(GOGIT_ISSUE_OR_PR_SCHEME_PREFIX).split('/')
        if (parts.size == 3) {
            val number = parts[2].toIntOrNull()?.takeIf { it > 0 } ?: return null
            if (parts[0].isNotBlank() && parts[1].isNotBlank()) {
                return GitHubIssuePrLinkTarget(
                    owner = parts[0],
                    repo = parts[1],
                    number = number,
                    isPullRequestHint = null,
                )
            }
        }
        return null
    }

    val urlMatch = GITHUB_ISSUE_OR_PR_URL_REGEX.find(trimmed) ?: return null
    val targetOwner = urlMatch.groupValues[1]
    val targetRepo = urlMatch.groupValues[2]
    val kind = urlMatch.groupValues[3].lowercase()
    val number = urlMatch.groupValues[4].toIntOrNull()?.takeIf { it > 0 } ?: return null
    return GitHubIssuePrLinkTarget(
        owner = targetOwner,
        repo = targetRepo,
        number = number,
        isPullRequestHint = kind == "pull",
    )
}
