package com.jk.gogit

import com.hoppers.networkmodule.network.apolloClient
import com.hoppers.networkmodule.network.ktorHttpClient
import com.jk.gogit.home.FeedExecutor
import com.jk.gogit.home.FeedViewModel
import com.jk.gogit.home.HomeDashboardDataSource
import com.jk.gogit.home.HomeDashboardExecutor
import com.jk.gogit.home.HomeDashboardViewModel
import com.jk.gogit.home.MyWorkListDataSource
import com.jk.gogit.home.MyWorkListExecutor
import com.jk.gogit.home.MyWorkListViewModel
import com.jk.gogit.login.AuthViewModel
import com.jk.gogit.notifications.NotificationViewModel
import com.jk.gogit.notifications.services.NotificationExecutor
import com.jk.gogit.organisation.OrgExecutor
import com.jk.gogit.organisation.OrgListViewModel
import com.jk.gogit.orgdetails.OrgDetailsExecutor
import com.jk.gogit.orgdetails.OrgDetailsViewModel
import com.jk.gogit.profile.UserProfileViewModel
import com.jk.gogit.profile.services.UserProfileExecutor
import com.jk.gogit.pullrequest.CreateIssueDataSource
import com.jk.gogit.pullrequest.CreateIssueExecutor
import com.jk.gogit.pullrequest.CreateIssueViewModel
import com.jk.gogit.pullrequest.CreatePullRequestDataSource
import com.jk.gogit.pullrequest.CreatePullRequestExecutor
import com.jk.gogit.pullrequest.CreatePullRequestViewModel
import com.jk.gogit.pullrequest.IssuePrDetailDataSource
import com.jk.gogit.pullrequest.IssuePrDetailExecutor
import com.jk.gogit.pullrequest.IssuePrDetailViewModel
import com.jk.gogit.pullrequest.PrChangedFilesDataSource
import com.jk.gogit.pullrequest.PrChangedFilesExecutor
import com.jk.gogit.pullrequest.PrChangedFilesViewModel
import com.jk.gogit.pullrequest.PullRequestListDataSource
import com.jk.gogit.pullrequest.PullRequestListExecutor
import com.jk.gogit.pullrequest.PullRequestListViewModel
import com.jk.gogit.repos.RepoListViewModel
import com.jk.gogit.repos.services.RepoExecutor
import com.jk.gogit.repositorydetails.RepoDetailExecutor
import com.jk.gogit.repositorydetails.RepoDetailViewModel
import com.jk.gogit.repositorydetails.commits.CommitListDataSource
import com.jk.gogit.repositorydetails.commits.CommitListExecutor
import com.jk.gogit.repositorydetails.commits.CommitListViewModel
import com.jk.gogit.repositorydetails.tree.FileContentDataSource
import com.jk.gogit.repositorydetails.tree.FileContentExecutor
import com.jk.gogit.repositorydetails.tree.FileContentViewModel
import com.jk.gogit.repositorydetails.tree.RepoTreeExecutor
import com.jk.gogit.repositorydetails.tree.RepoTreeViewModel
import com.jk.gogit.review.InAppReviewCoordinator
import com.jk.gogit.search.SearchExecutor
import com.jk.gogit.search.SearchViewModel
import com.jk.gogit.users.services.UserListExecutor
import com.jk.gogit.users.viewmodel.UserListViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule =
    module {
        single { ktorHttpClient }
        single { apolloClient }
        single<DispatcherProvider> { DefaultDispatchers() }
        single { InAppReviewCoordinator.createDefault(androidContext()) }
        single<UserProfileExecutor> { UserProfileExecutor(get()) }
        single<FeedExecutor> { FeedExecutor(get()) }
        single<HomeDashboardDataSource> { HomeDashboardExecutor(get()) }
        single<MyWorkListDataSource> { MyWorkListExecutor(get()) }
        single<RepoExecutor> { RepoExecutor(get()) }
        single<RepoTreeExecutor> { RepoTreeExecutor(get()) }
        single<FileContentDataSource> { FileContentExecutor(get()) }
        single<SearchExecutor> { SearchExecutor(get()) }
        single<UserListExecutor> { UserListExecutor(get()) }
        single<RepoDetailExecutor> { RepoDetailExecutor(get()) }
        single<OrgExecutor> { OrgExecutor(get()) }
        single<OrgDetailsExecutor> { OrgDetailsExecutor(get()) }
        single<CommitListDataSource> { CommitListExecutor(get()) }
        single<IssuePrDetailDataSource> { IssuePrDetailExecutor(get()) }
        single<PrChangedFilesDataSource> { PrChangedFilesExecutor(get()) }
        single<PullRequestListDataSource> { PullRequestListExecutor(get()) }
        single<CreatePullRequestDataSource> { CreatePullRequestExecutor(get()) }
        single<CreateIssueDataSource> { CreateIssueExecutor(get()) }
        single { NotificationExecutor(get()) }
        viewModel { _ -> AuthViewModel() }
        viewModel { params -> FeedViewModel(feedExecutor = get(), dispatchers = get(), login = params.get()) }
        viewModel { _ -> HomeDashboardViewModel(dataSource = get(), dispatchers = get()) }
        viewModel { params ->
            MyWorkListViewModel(
                dataSource = get(),
                dispatchers = get(),
                isPullRequest = params.get(),
                initialFilterName = params.get(),
            )
        }
        viewModel { params -> UserProfileViewModel(userProfileExecutor = get(), dispatchers = get(), login = params.get()) }
        viewModel { params ->
            RepoListViewModel(
                repoExecutor = get(),
                dispatchers = get(),
                login = params.get(),
                isStarred = params.get(),
                isOrg = params.get(),
                filter = params.get(),
                repoName = params.get(),
            )
        }
        viewModel { params ->
            UserListViewModel(
                userListExecutor = get(),
                dispatchers = get(),
                login = params.get(),
                filter = params.get(),
                repoName = params.get(),
            )
        }
        viewModel { _ -> SearchViewModel(searchExecutor = get(), dispatchers = get()) }
        viewModel { params ->
            RepoDetailViewModel(
                repoDetailExecutor = get(),
                dispatchers = get(),
                login = params.get(),
                repo = params.get(),
                path = params.get(),
            )
        }
        viewModel { params -> OrgListViewModel(orgExecutor = get(), dispatchers = get(), login = params.get()) }
        viewModel { params -> OrgDetailsViewModel(orgDetailsExecutor = get(), dispatchers = get(), login = params.get()) }
        viewModel { params ->
            RepoTreeViewModel(
                repoTreeExecutor = get(),
                dispatchers = get(),
                login = params.get(),
                repo = params.get(),
                basePath = params.get(),
            )
        }
        viewModel { params ->
            FileContentViewModel(
                dataSource = get(),
                dispatchers = get(),
                owner = params.getOrNull(),
                repo = params.getOrNull(),
                refPath = params.get(),
                fileName = params.get(),
                contentKey = params.get(),
            )
        }
        viewModel { params ->
            CommitListViewModel(
                dataSource = get(),
                dispatchers = get(),
                login = params.get(),
                repo = params.get(),
                initialBranch = params.get(),
            )
        }
        viewModel { params ->
            IssuePrDetailViewModel(
                dataSource = get(),
                dispatchers = get(),
                owner = params.get(),
                repo = params.get(),
                number = params.get(),
                isPullRequest = params.get(),
            )
        }
        viewModel { params ->
            PrChangedFilesViewModel(
                dataSource = get(),
                dispatchers = get(),
                owner = params.get(),
                repo = params.get(),
                number = params.get(),
                commitSha = params.get(),
            )
        }
        viewModel { params ->
            PullRequestListViewModel(
                dataSource = get(),
                dispatchers = get(),
                owner = params.get(),
                repo = params.get(),
                isPullRequest = params.get(),
            )
        }
        viewModel { params ->
            CreatePullRequestViewModel(
                dataSource = get(),
                dispatchers = get(),
                owner = params.get(),
                repo = params.get(),
                initialHeadBranch = params.get(),
                initialLinkedIssueNumber = params.getOrNull<Int>()?.takeIf { it > 0 },
            )
        }
        viewModel { params ->
            CreateIssueViewModel(
                dataSource = get(),
                dispatchers = get(),
                owner = params.get(),
                repo = params.get(),
            )
        }
        viewModel { _ ->
            NotificationViewModel(
                executor = get(),
                dispatchers = get(),
            )
        }
    }
