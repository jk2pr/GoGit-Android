package com.jk.gogit.extensions

import androidx.compose.ui.graphics.Color
import com.apollographql.apollo.exception.ApolloException
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
import org.joda.time.DateTime
import java.net.UnknownHostException
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date

private val DISPLAY_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")

fun String.toInstant(): Instant {
    val normalized = trim().replace(" ", "T")
    return runCatching { OffsetDateTime.parse(normalized).toInstant() }
        .recoverCatching { Instant.parse(normalized) }
        .recoverCatching { Instant.ofEpochMilli(DateTime.parse(normalized).millis) }
        .getOrThrow()
}

fun String.toDate(): Date = Date.from(toInstant())

fun parseIsoTimestampMillis(raw: Any?): Long? {
    val value = raw?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return runCatching { value.toInstant().toEpochMilli() }.getOrNull()
}

fun Date.formatDateRelativeToToday(
    now: Instant = Instant.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val dateInstant = toInstant()
    val localDateTime = LocalDateTime.ofInstant(dateInstant, zoneId)
    val elapsedSeconds = ChronoUnit.SECONDS.between(dateInstant, now)
    if (elapsedSeconds < 0L) {
        return localDateTime.format(DISPLAY_DATE_FORMATTER)
    }

    val elapsedMinutes = elapsedSeconds / 60L
    val elapsedHours = elapsedMinutes / 60L
    val elapsedDays = elapsedHours / 24L

    return when {
        elapsedMinutes == 0L -> "just now"
        elapsedMinutes == 1L -> "1 minute ago"
        elapsedMinutes < 60L -> "$elapsedMinutes minutes ago"
        elapsedHours == 1L -> "an hour ago"
        elapsedHours < 24L -> "$elapsedHours hours ago"
        elapsedDays == 1L -> "Yesterday"
        elapsedDays < 7L -> "$elapsedDays days ago"
        elapsedDays < 14L -> "last week"
        else -> localDateTime.format(DISPLAY_DATE_FORMATTER)
    }
}

fun Date.formatDateGroupHeader(
    now: Instant = Instant.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val localDate = LocalDateTime.ofInstant(toInstant(), zoneId).toLocalDate()
    val today = LocalDateTime.ofInstant(now, zoneId).toLocalDate()
    return when (ChronoUnit.DAYS.between(localDate, today)) {
        0L -> "Today"
        1L -> "Yesterday"
        else -> localDate.format(DISPLAY_DATE_FORMATTER)
    }
}

fun Any?.formatRelativeTimestamp(
    now: Instant = Instant.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val raw = this?.toString()?.trim().orEmpty()
    if (raw.isBlank()) return ""
    return runCatching {
        raw.toDate().formatDateRelativeToToday(now = now, zoneId = zoneId)
    }.getOrDefault(raw)
}

fun Any?.formatCalendarDate(zoneId: ZoneId = ZoneId.systemDefault()): String {
    val raw = this?.toString()?.trim().orEmpty()
    if (raw.isBlank()) return ""
    return runCatching {
        LocalDateTime.ofInstant(raw.toInstant(), zoneId).format(DISPLAY_DATE_FORMATTER)
    }.getOrDefault(raw)
}

fun Int.formatNumber(): String =
    when {
        this >= 1_000_000_000 -> "${(this / 1_000_000_000.toFloat()).format()}B"
        this >= 1_000_000 -> "${(this / 1_000_000.toFloat()).format()}M"
        this >= 1_000 -> "${(this / 1_000.toFloat()).format()}K"
        else -> this.toString()
    }

fun Float.format(): String =
    if (this == this.toInt().toFloat()) {
        this.toInt().toString()
    } else {
        "%.1f".format(this)
    }

fun String.toColor(): Color = Color(android.graphics.Color.parseColor(this))

class GitHubApiException(
    override val message: String,
) : Exception(message)

fun Throwable.printifyMessage(): String {
    val root = if (this is ApolloException && cause != null) cause else this
    return when (root) {
        is GitHubApiException -> root.message
        is ApolloHttpException ->
            if (root.statusCode == 401) {
                "Unauthorized access, Please login again"
            } else {
                "Something went wrong, Please try again"
            }

        is ApolloNetworkException,
        is UnknownHostException,
        -> "No Internet Connection"

        is IllegalStateException -> "Access to this data is restricted by organization."
        else -> "Something went wrong, Please try again"
    }
}
/*return when {
    this >= 1000000 -> (this / 1000000).toDouble().roundToInt().toString() + "M"
    this >= 1000 -> (this / 1000).toDouble().roundToInt().toString() + "k"
    else -> this.toString()
}*/
