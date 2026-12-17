package com.jk.gogit.extensions

import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.UnknownHostException

class ExtensionTest {
    @Test
    fun `printifyMessage preserves GitHubApiException message`() {
        val exception = GitHubApiException("Branch protection rule prevented merge.")

        assertEquals("Branch protection rule prevented merge.", exception.printifyMessage())
    }

    @Test
    fun `printifyMessage maps 401 http error to unauthorized message`() {
        val exception = ApolloHttpException(statusCode = 401, headers = emptyList(), body = null, message = "Unauthorized")

        assertEquals("Unauthorized access, Please login again", exception.printifyMessage())
    }

    @Test
    fun `printifyMessage maps non-401 http error to properly spelled generic message`() {
        val exception = ApolloHttpException(statusCode = 500, headers = emptyList(), body = null, message = "Server error")

        assertEquals("Something went wrong, Please try again", exception.printifyMessage())
    }

    @Test
    fun `printifyMessage maps network and host exceptions to No Internet Connection`() {
        val networkException = ApolloNetworkException("timeout")
        val unknownHost = UnknownHostException("api.github.com")

        assertEquals("No Internet Connection", networkException.printifyMessage())
        assertEquals("No Internet Connection", unknownHost.printifyMessage())
    }

    @Test
    fun `printifyMessage maps IllegalStateException to organization restriction message`() {
        val exception = IllegalStateException("SAML enforcement")

        assertEquals("Access to this data is restricted by organization.", exception.printifyMessage())
    }
}
