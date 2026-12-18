package com.jk.gogit.users

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoppers.fragment.UserFields
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.UserItem
import com.jk.gogit.users.viewmodel.UserListViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun UserListScreen(
    login: String = "",
    filter: String = "",
    repoName: String = "",
) {
    if (login.isBlank()) {
        Page(title = { Text(text = filter.replaceFirstChar { it.uppercase() }) }) {
            OfflineError(message = "User list is unavailable.")
        }
        return
    }

    val viewModel =
        koinViewModel<UserListViewModel>(parameters = { parametersOf(login, filter, repoName) })

    Page(title = { Text(text = filter.replaceFirstChar { it.uppercase() }) }) {
        when (val result = viewModel.userListStateFlow.collectAsState().value) {
            is UiState.Loading -> CircularProgressIndicator()
            is UiState.Content<*> -> {
                val items = result.data as List<*>
                LazyColumn(
                    verticalArrangement = Arrangement.Top,
                    modifier =
                        Modifier
                            .padding(horizontal = 8.dp)
                            .fillMaxSize()
                            .navigationBarsPadding(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    items(items.size) { index ->
                        if (index > 0) {
                            // Add a line as a separator
                            HorizontalDivider()
                        }

                        UserItem(items[index] as UserFields)
                    }
                }
            }

            is UiState.Error ->
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.retry() },
                )

            is UiState.Empty ->
                Text(
                    text = stringResource(id = R.string.no_data_available),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
        }
    }
}
