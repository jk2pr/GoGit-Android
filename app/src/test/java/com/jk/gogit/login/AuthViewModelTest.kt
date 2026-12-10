package com.jk.gogit.login

import app.cash.turbine.test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is AuthenticationState Initial`() =
        runTest {
            val viewModel = AuthViewModel()
            viewModel.authenticationState.test {
                assertEquals(AuthenticationState.Initial, awaitItem())
            }
        }

    @Test
    fun `resetState transitions state back to AuthenticationState Initial`() =
        runTest {
            val viewModel = AuthViewModel()
            viewModel.resetState()
            viewModel.authenticationState.test {
                assertEquals(AuthenticationState.Initial, awaitItem())
            }
        }
}
