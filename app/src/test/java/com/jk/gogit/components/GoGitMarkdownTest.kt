package com.jk.gogit.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoGitMarkdownTest {
    @Test
    fun `isMarkdownFileName recognizes markdown extensions case-insensitively`() {
        assertTrue(isMarkdownFileName("README.md"))
        assertTrue(isMarkdownFileName("docs/CHANGELOG.MD"))
        assertTrue(isMarkdownFileName("guide.markdown"))
        assertTrue(isMarkdownFileName("notes.mdown"))
        assertTrue(isMarkdownFileName("spec.mkd"))
        assertTrue(isMarkdownFileName("post.mdx"))
        assertTrue(isMarkdownFileName("  README.md  "))

        assertFalse(isMarkdownFileName("build.gradle.kts"))
        assertFalse(isMarkdownFileName("MainActivity.kt"))
        assertFalse(isMarkdownFileName("markdown.txt"))
        assertFalse(isMarkdownFileName(""))
    }

    @Test
    fun `resolveGitHubImageUrl preserves absolute and data URLs`() {
        assertEquals(
            "https://example.com/logo.png",
            resolveGitHubImageUrl("https://example.com/logo.png", "jk2pr", "GoGit-Android", "main"),
        )
        assertEquals(
            "http://example.com/logo.png",
            resolveGitHubImageUrl("http://example.com/logo.png", "jk2pr", "GoGit-Android", "main"),
        )
        assertEquals(
            "data:image/png;base64,abc123",
            resolveGitHubImageUrl("data:image/png;base64,abc123", "jk2pr", "GoGit-Android", "main"),
        )
        assertEquals(
            "https://cdn.example.com/banner.png",
            resolveGitHubImageUrl("//cdn.example.com/banner.png", "jk2pr", "GoGit-Android", "main"),
        )
    }

    @Test
    fun `resolveGitHubImageUrl resolves relative, slash, and parent paths against raw GitHub`() {
        assertEquals(
            "https://raw.githubusercontent.com/jk2pr/GoGit-Android/main/art/preview.png",
            resolveGitHubImageUrl("./art/preview.png", "jk2pr", "GoGit-Android", "main"),
        )
        assertEquals(
            "https://raw.githubusercontent.com/jk2pr/GoGit-Android/main/docs/images/arch.png",
            resolveGitHubImageUrl(
                rawUrl = "images/arch.png",
                owner = "jk2pr",
                repo = "GoGit-Android",
                branch = "main",
                directoryPath = "main:docs",
            ),
        )
        assertEquals(
            "https://raw.githubusercontent.com/jk2pr/GoGit-Android/main/assets/logo.png",
            resolveGitHubImageUrl(
                rawUrl = "../assets/logo.png",
                owner = "jk2pr",
                repo = "GoGit-Android",
                branch = "main",
                directoryPath = "main:docs",
            ),
        )
        assertEquals(
            "https://raw.githubusercontent.com/jk2pr/GoGit-Android/HEAD/root.png",
            resolveGitHubImageUrl(
                rawUrl = "/root.png",
                owner = "jk2pr",
                repo = "GoGit-Android",
                branch = "null",
                directoryPath = "main:docs",
            ),
        )
    }

    @Test
    fun `resolveGitHubLinkUrl handles anchors, external URLs, and relative repo links`() {
        assertNull(resolveGitHubLinkUrl("#getting-started", "jk2pr", "GoGit-Android", "main"))
        assertNull(resolveGitHubLinkUrl("   ", "jk2pr", "GoGit-Android", "main"))
        assertNull(resolveGitHubLinkUrl("docs/guide.md", null, "GoGit-Android", "main"))

        assertEquals(
            "https://github.com/jk2pr/GoGit-Android",
            resolveGitHubLinkUrl("https://github.com/jk2pr/GoGit-Android", "jk2pr", "GoGit-Android", "main"),
        )
        assertEquals(
            "mailto:dev@example.com",
            resolveGitHubLinkUrl("mailto:dev@example.com", "jk2pr", "GoGit-Android", "main"),
        )
        assertEquals(
            "https://github.com/jk2pr/GoGit-Android/blob/main/docs/SETUP.md",
            resolveGitHubLinkUrl("docs/SETUP.md", "jk2pr", "GoGit-Android", "main"),
        )
        assertEquals(
            "https://github.com/jk2pr/GoGit-Android/blob/develop/docs/sub/page.md",
            resolveGitHubLinkUrl(
                rawUrl = "./sub/page.md",
                owner = "jk2pr",
                repo = "GoGit-Android",
                branch = "develop",
                directoryPath = "develop:docs",
            ),
        )
    }

    @Test
    fun `preprocessGitHubMarkdown converts HTML headings, images, and linked badges`() {
        val raw =
            """
            <h1 align="center">Hi 👋, I'm Jitendra</h1>
            <h3 align="center">Mobile developer</h3>

            <img align="right" alt="Coding" width="400" src="https://example.com/coding.gif"/>
            <p align="left">
            <a href="https://linkedin.com/in/jk" target="blank"><img src="https://example.com/li.svg" alt="linkedin" height="30" width="40" /></a>
            <a href="https://kotlinlang.org"><img src="https://example.com/kt.svg" alt="kotlin" width="40" height="40"/></a>
            </p>
            <!-- hidden comment -->
            """.trimIndent()

        val processed = preprocessGitHubMarkdown(raw)

        assertTrue(processed.markdown.contains("# Hi 👋, I'm Jitendra"))
        assertTrue(processed.markdown.contains("### Mobile developer"))
        assertTrue(processed.markdown.contains("![Coding](https://example.com/coding.gif)"))
        assertTrue(processed.markdown.contains("[![linkedin](https://example.com/li.svg)](https://linkedin.com/in/jk)"))
        assertTrue(processed.markdown.contains("[![kotlin](https://example.com/kt.svg)](https://kotlinlang.org)"))
        assertFalse(processed.markdown.contains("hidden comment"))
        assertEquals(HtmlImageHint(widthDp = 40f, heightDp = 30f), processed.imageHints["https://example.com/li.svg"])
        assertEquals(HtmlImageHint(widthDp = 400f, heightDp = null), processed.imageHints["https://example.com/coding.gif"])
    }

    @Test
    fun `preprocessGitHubMarkdown leaves HTML inside fenced and inline code untouched`() {
        val raw =
            """
            Use `<h1>Example</h1>` in HTML.

            ```html
            <h1 align="center">Keep Raw</h1>
            <img src="https://example.com/raw.png" />
            ```
            """.trimIndent()

        val processed = preprocessGitHubMarkdown(raw)

        assertTrue(processed.markdown.contains("Use `<h1>Example</h1>` in HTML."))
        assertTrue(processed.markdown.contains("<h1 align=\"center\">Keep Raw</h1>"))
        assertTrue(processed.markdown.contains("<img src=\"https://example.com/raw.png\" />"))
    }

    @Test
    fun `preprocessGitHubMarkdown decodes numeric and safe HTML entities outside code spans`() {
        val raw =
            """
            See issue #&#8203;4601 and hex &#x2713; check &nbsp;mdash &mdash; done&hellip;
            Keep `#&#8203;4601` inside inline code.

            ```text
            #&#8203;4601
            ```
            """.trimIndent()

        val processed = preprocessGitHubMarkdown(raw)

        assertTrue(processed.markdown.contains("See issue #4601 and hex ✓ check  mdash — done…"))
        assertTrue(processed.markdown.contains("Keep `#&#8203;4601` inside inline code."))
        assertTrue(processed.markdown.contains("```text\n#&#8203;4601\n```"))
    }

    @Test
    fun `preprocessGitHubMarkdown filters GitHub theme-only images for light and dark mode`() {
        val raw =
            """
            <img alt="DarkBanner" src="https://example.com/banner-dark.gif#gh-dark-mode-only" />
            <img alt="LightBanner" src="https://example.com/banner-light.gif#gh-light-mode-only" />
            ![DarkLogo](https://example.com/logo-dark.png#gh-dark-mode-only)
            ![LightLogo](https://example.com/logo-light.png#gh-light-mode-only)
            [![DarkBadge](https://example.com/badge-dark.svg#gh-dark-mode-only)](https://example.com/dark)
            [![LightBadge](https://example.com/badge-light.svg#gh-light-mode-only)](https://example.com/light)
            """.trimIndent()

        val lightResult = preprocessGitHubMarkdown(raw, isDarkTheme = false)
        assertFalse(lightResult.markdown.contains("banner-dark.gif"))
        assertFalse(lightResult.markdown.contains("logo-dark.png"))
        assertFalse(lightResult.markdown.contains("badge-dark.svg"))
        assertTrue(lightResult.markdown.contains("![LightBanner](https://example.com/banner-light.gif)"))
        assertTrue(lightResult.markdown.contains("![LightLogo](https://example.com/logo-light.png)"))
        assertTrue(lightResult.markdown.contains("[![LightBadge](https://example.com/badge-light.svg)](https://example.com/light)"))

        val darkResult = preprocessGitHubMarkdown(raw, isDarkTheme = true)
        assertFalse(darkResult.markdown.contains("banner-light.gif"))
        assertFalse(darkResult.markdown.contains("logo-light.png"))
        assertFalse(darkResult.markdown.contains("badge-light.svg"))
        assertTrue(darkResult.markdown.contains("![DarkBanner](https://example.com/banner-dark.gif)"))
        assertTrue(darkResult.markdown.contains("![DarkLogo](https://example.com/logo-dark.png)"))
        assertTrue(darkResult.markdown.contains("[![DarkBadge](https://example.com/badge-dark.svg)](https://example.com/dark)"))
    }

    @Test
    fun `preprocessGitHubMarkdown linkifies issue and cross-repo references outside code and existing links`() {
        val raw =
            """
            Fixes #46 and relates to (#12) or octocat/hello-world#7.
            Do not touch `#99`, [already linked #15](https://example.com), or https://example.com/page#20.
            ```kotlin
            val ref = "#88"
            ```
            """.trimIndent()

        val processed =
            preprocessGitHubMarkdown(
                raw = raw,
                owner = "jk2pr",
                repo = "GoGit-Android",
                linkifyIssueReferences = true,
            )

        assertTrue(processed.markdown.contains("[#46](gogit://issue-or-pr/jk2pr/GoGit-Android/46)"))
        assertTrue(processed.markdown.contains("([#12](gogit://issue-or-pr/jk2pr/GoGit-Android/12))"))
        assertTrue(processed.markdown.contains("[octocat/hello-world#7](gogit://issue-or-pr/octocat/hello-world/7)"))
        assertTrue(processed.markdown.contains("`#99`"))
        assertTrue(processed.markdown.contains("[already linked #15](https://example.com)"))
        assertTrue(processed.markdown.contains("https://example.com/page#20"))
        assertTrue(processed.markdown.contains("val ref = \"#88\""))
    }

    @Test
    fun `parseGitHubIssuePrLink parses internal gogit scheme and GitHub issue or pull URLs`() {
        assertEquals(
            GitHubIssuePrLinkTarget(
                owner = "jk2pr",
                repo = "GoGit-Android",
                number = 46,
                isPullRequestHint = null,
            ),
            parseGitHubIssuePrLink("gogit://issue-or-pr/jk2pr/GoGit-Android/46"),
        )
        assertEquals(
            GitHubIssuePrLinkTarget(
                owner = "jk2pr",
                repo = "GoGit-Android",
                number = 47,
                isPullRequestHint = true,
            ),
            parseGitHubIssuePrLink("https://github.com/jk2pr/GoGit-Android/pull/47/files"),
        )
        assertEquals(
            GitHubIssuePrLinkTarget(
                owner = "jk2pr",
                repo = "GoGit-Android",
                number = 12,
                isPullRequestHint = false,
            ),
            parseGitHubIssuePrLink("https://github.com/jk2pr/GoGit-Android/issues/12#issuecomment-123"),
        )
        assertNull(parseGitHubIssuePrLink("https://github.com/jk2pr/GoGit-Android/commits/master"))
    }
}
