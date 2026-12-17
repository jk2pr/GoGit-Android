package com.jk.gogit.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.tusharhow.connext.helper.connectivityStatus
import com.tusharhow.connext.models.ConnectionStatus

sealed class GoGitSnackbarVisuals(
    override val message: String,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = false,
) : SnackbarVisuals {
    data class Normal(
        override val message: String,
    ) : GoGitSnackbarVisuals(message)

    data class Error(
        override val message: String,
    ) : GoGitSnackbarVisuals(message)
}

@Composable
fun Page(
    title: @Composable () -> Unit = {},
    menuItems: List<DropdownMenuItemContent> = emptyList(),
    floatingActionButton: @Composable () -> Unit = {},
    contentAlignment: Alignment = Alignment.Center,
    showNavigationIcon: Boolean = true,
    content: @Composable () -> Unit,
) {
    val snackBarHostState = LocalSnackBarHostState.current
    val connection by connectivityStatus()
    val isConnected = connection === ConnectionStatus.Connected
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppBar(
                menuItems = menuItems,
                title = title,
                showNavigationIcon = showNavigationIcon,
            )
        },
        floatingActionButton = floatingActionButton,
        content = { paddingValues ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                contentAlignment = contentAlignment,
            ) {
                content()
                if (!isConnected) {
                    LaunchedEffect(connection) {
                        snackBarHostState.showSnackbar(GoGitSnackbarVisuals.Normal("No Internet Connection"))
                    }
                }
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackBarHostState,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(Alignment.Bottom),
                snackbar = { snackbarData ->
                    val isError = snackbarData.visuals is GoGitSnackbarVisuals.Error
                    val backgroundColor =
                        if (isError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.inverseSurface
                        }
                    val contentColor =
                        if (isError) {
                            MaterialTheme.colorScheme.onError
                        } else {
                            MaterialTheme.colorScheme.inverseOnSurface
                        }

                    Snackbar(
                        snackbarData = snackbarData,
                        containerColor = backgroundColor,
                        contentColor = contentColor,
                    )
                },
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppBar(
    menuItems: List<DropdownMenuItemContent>,
    title: @Composable () -> Unit,
    showNavigationIcon: Boolean,
) {
    TopAppBar(
        title = title,
        actions = { menuItems.forEach { it.menu() } },
        navigationIcon = {
            if (showNavigationIcon) {
                val navController = LocalNavController.current
                val isRootScreen = navController.previousBackStackEntry == null
                if (!isRootScreen) NavigationIcon(navController = navController)
            }
        },
    )
}

@Composable
private fun NavigationIcon(navController: NavController) {
    IconButton(
        onClick = {
            if (navController.previousBackStackEntry != null &&
                navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED
            ) {
                navController.popBackStack()
            }
        },
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
        )
    }
}

data class DropdownMenuItemContent(
    val menu: @Composable () -> Unit,
)
