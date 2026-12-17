package com.jk.gogit.extensions

import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.UnknownHostException
import java.time.Instant
import java.time.ZoneId

class ExtensionTest {
    private val istZone = ZoneId.of("Asia/Kolkata")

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

    @Test
    fun `formatRelativeTimestamp preserves exact instant and timezone instead of truncating to midnight`() {
        val now = Instant.parse("2026-12-17T12:28:05Z") // 17:58:05 IST

        assertEquals(
            "an hour ago",
            "2026-12-17T11:12:33Z".formatRelativeTimestamp(now = now, zoneId = istZone),
        )
        assertEquals(
            "2 hours ago",
            "2026-12-17T15:30:00+05:30".formatRelativeTimestamp(now = now, zoneId = istZone),
        )
        assertEquals(
            "1 minute ago",
            "2026-12-17T12:27:00Z".formatRelativeTimestamp(now = now, zoneId = istZone),
        )
        assertEquals(
            "just now",
            "2026-12-17T12:27:40Z".formatRelativeTimestamp(now = now, zoneId = istZone),
        )
    }

    @Test
    fun `formatRelativeTimestamp handles midnight boundary and UTC date crossover properly`() {
        val justAfterMidnightIst = Instant.parse("2026-12-17T18:40:00Z") // 2026-12-18 00:10 IST

        assertEquals(
            "20 minutes ago",
            "2026-12-17T18:20:00Z".formatRelativeTimestamp(now = justAfterMidnightIst, zoneId = istZone),
        )
        assertEquals(
            "Yesterday",
            "2026-12-16T18:00:00Z".formatRelativeTimestamp(now = justAfterMidnightIst, zoneId = istZone),
        )
        assertEquals(
            "last week",
            "2026-12-08T18:40:00Z".formatRelativeTimestamp(now = justAfterMidnightIst, zoneId = istZone),
        )
        assertEquals(
            "02 Dec 2026",
            "2026-12-01T18:40:00Z".formatRelativeTimestamp(now = justAfterMidnightIst, zoneId = istZone),
        )
    }

    @Test
    fun `formatRelativeTimestamp formats future dates cleanly without negative counts`() {
        val now = Instant.parse("2026-12-17T12:28:05Z")

        assertEquals(
            "25 Dec 2026",
            "2026-12-25T08:00:00Z".formatRelativeTimestamp(now = now, zoneId = istZone),
        )
    }

    @Test
    fun `formatDateGroupHeader groups same local calendar day across UTC midnight`() {
        val now = Instant.parse("2026-12-18T12:28:05Z") // 2026-12-18 17:58:05 IST

        // 2026-12-17T20:00:00Z is 2026-12-18 01:30 IST -> Today in IST
        assertEquals(
            "Today",
            "2026-12-17T20:00:00Z".toDate().formatDateGroupHeader(now = now, zoneId = istZone),
        )
        assertEquals(
            "Today",
            "2026-12-18T10:00:00Z".toDate().formatDateGroupHeader(now = now, zoneId = istZone),
        )
        assertEquals(
            "Yesterday",
            "2026-12-17T11:00:00Z".toDate().formatDateGroupHeader(now = now, zoneId = istZone),
        )
        assertEquals(
            "15 Dec 2026",
            "2026-12-15T11:00:00Z".toDate().formatDateGroupHeader(now = now, zoneId = istZone),
        )
    }

    @Test
    fun `formatCalendarDate formats milestone dates and handles blank values`() {
        assertEquals("25 Dec 2026", "2026-12-25T08:00:00Z".formatCalendarDate(zoneId = istZone))
        assertEquals("", "".formatCalendarDate(zoneId = istZone))
        assertEquals("", null.formatCalendarDate(zoneId = istZone))
    }
}
