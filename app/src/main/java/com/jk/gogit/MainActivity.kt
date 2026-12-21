package com.jk.gogit

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.jk.gogit.components.ComposeLocalWrapper
import com.jk.gogit.login.screen.LoginScreen
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.navigation.GitHubUrlParser
import com.jk.gogit.navigation.Start
import com.jk.gogit.ui.theme.GoGitTheme
import org.koin.core.annotation.KoinExperimentalAPI

class MainActivity : ComponentActivity() {
    private var pendingDeepLinkRoute by mutableStateOf<AppRoute?>(null)

    @OptIn(KoinExperimentalAPI::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            pendingDeepLinkRoute = resolveDeepLink(intent)
        }
        setContent {
            GoGitTheme {
                ComposeLocalWrapper {
                    Start(
                        pendingDeepLinkRoute = pendingDeepLinkRoute,
                        onDeepLinkConsumed = { pendingDeepLinkRoute = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        resolveDeepLink(intent)?.let { route ->
            pendingDeepLinkRoute = route
        }
    }

    private fun resolveDeepLink(intent: Intent?): AppRoute? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> GitHubUrlParser.parse(intent.dataString)
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                val url = GitHubUrlParser.extractGitHubUrl(sharedText)
                GitHubUrlParser.parse(url)
            }
            else -> null
        }
    }
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    GoGitTheme {
        LoginScreen()
    }
}
