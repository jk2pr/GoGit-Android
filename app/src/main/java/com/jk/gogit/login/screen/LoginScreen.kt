package com.jk.gogit.login.screen

import android.content.Intent
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.OAuthProvider
import com.jk.gogit.MainActivity
import com.jk.gogit.R
import com.jk.gogit.components.ComposeLocalWrapper
import com.jk.gogit.components.GoGitSnackbarVisuals
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.jk.gogit.login.AuthRequestModel
import com.jk.gogit.login.AuthViewModel
import com.jk.gogit.login.AuthenticationState
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.ui.theme.GoGitTheme
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun LoginScreen() {
    val localNavController = LocalNavController.current

    val authViewModel: AuthViewModel = koinViewModel<AuthViewModel>()

    val authenticationState by authViewModel.authenticationState.collectAsState()
    val snackbarHostState = LocalSnackBarHostState.current
    val scope = rememberCoroutineScope()
    Page(showNavigationIcon = false) {
        when (val state = authenticationState) {
            is AuthenticationState.Initial ->
                Login(authViewModel)

            is AuthenticationState.Authenticated ->
                LaunchedEffect(Unit) {
                    localNavController.navigate(AppRoute.Home) {
                        popUpTo<AppRoute.Login> {
                            inclusive = true
                        }
                    }
                }

            is AuthenticationState.AuthenticationFailed -> {
                Login(authViewModel)
                LaunchedEffect(state) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            GoGitSnackbarVisuals.Error(
                                state.message ?: "Authentication Failed",
                            ),
                        )
                        authViewModel.resetState()
                    }
                }
            }

            is AuthenticationState.Loading ->
                // Show loader
                CircularProgressIndicator(modifier = Modifier.size(50.dp))
        }
    }
}

@Composable
private fun Login(authViewModel: AuthViewModel) {
    val activity = LocalActivity.current as MainActivity
    val snackbarHostState = LocalSnackBarHostState.current
    val scope = rememberCoroutineScope()
    val provider = OAuthProvider.newBuilder("github.com")
    provider.scopes = AuthRequestModel().generate().scopes
    val privacyPolicyUrl = "https://jk2pr.github.io/GoGit-Android/privacy.html"

    LoginContent(
        onSignInClick = {
            activity.lifecycleScope.launch {
                authViewModel.signInWithGithub(
                    activity = activity,
                    provider = provider,
                )
            }
        },
        onPrivacyPolicyClick = {
            val uri = privacyPolicyUrl.toUri()
            val intent = Intent(Intent.ACTION_VIEW, uri)
            if (activity.packageManager.resolveActivity(intent, 0) == null) {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        GoGitSnackbarVisuals.Error(
                            "No web browser found. Please install a browser to open this link.",
                        ),
                    )
                }
                return@LoginContent
            }
            activity.startActivity(intent)
        },
    )
}

@Composable
private fun LoginContent(
    onSignInClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
) {
    Column(
        verticalArrangement =
            Arrangement.spacedBy(
                space = 8.dp,
                alignment = Alignment.Top,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        val iconShape = RoundedCornerShape(28.dp)
        Box(
            modifier =
                Modifier
                    .padding(bottom = 8.dp)
                    .align(Alignment.CenterHorizontally)
                    .size(116.dp)
                    .clip(iconShape)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = iconShape,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                modifier = Modifier.fillMaxSize(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                painter = painterResource(id = R.drawable.ic_launcher_background_gradient),
            )
            Image(
                modifier = Modifier.fillMaxSize(),
                contentDescription = "App Icon",
                contentScale = ContentScale.Fit,
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
            )
        }

        Button(
            onClick = onSignInClick,
            modifier =
                Modifier
                    .padding(vertical = 8.dp),
        ) {
            Text(text = stringResource(id = R.string.sign_in))
        }

        val preLinkText = "Your login indicates acceptance of our "
        val linkText = "\nPrivacy Policy"
        val linkStyles =
            TextLinkStyles(
                style =
                    SpanStyle(
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                    ),
            )

        val annotatedString =
            buildAnnotatedString {
                pushStyle(style = ParagraphStyle(textAlign = TextAlign.Center))
                append(preLinkText)

                val startIndex = length
                append(linkText)
                val endIndex = length

                val clickableAnnotation =
                    LinkAnnotation.Clickable(
                        tag = "PrivacyPolicyURL",
                        styles = linkStyles,
                        linkInteractionListener = {
                            onPrivacyPolicyClick()
                        },
                    )
                addLink(
                    clickableAnnotation,
                    start = startIndex,
                    end = endIndex,
                )
                pop()
            }

        Text(
            modifier =
                Modifier
                    .align(Alignment.CenterHorizontally),
            text = annotatedString,
            style =
                LocalTextStyle.current.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                ),
            maxLines = 2,
        )
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LoginScreenPreview() {
    GoGitTheme {
        ComposeLocalWrapper {
            Page(showNavigationIcon = false) {
                LoginContent(
                    onSignInClick = {},
                    onPrivacyPolicyClick = {},
                )
            }
        }
    }
}
