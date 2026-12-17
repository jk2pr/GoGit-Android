package com.jk.gogit.extensions

import androidx.compose.ui.graphics.Color
import com.apollographql.apollo.exception.ApolloException
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
import org.joda.time.DateTime
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date

fun String.toDate(): Date {
    val dateTime = DateTime.parse(replace(" ", "T"))
    return dateTime.toLocalDate().toDate()
}

fun Date.formatDateRelativeToToday(): String {
    val dateInstant = toInstant()
    val localDateTime = LocalDateTime.ofInstant(dateInstant, ZoneId.systemDefault())
    val localDate = localDateTime.toLocalDate()

    val today = LocalDate.now()
    val now = LocalDateTime.now(ZoneId.systemDefault())

    val daysDifference = ChronoUnit.DAYS.between(localDate, today)
    val hoursDifference = ChronoUnit.HOURS.between(localDateTime, now)
    val minutesDifference = ChronoUnit.MINUTES.between(localDateTime, now)

    return when {
        daysDifference == 0L && hoursDifference == 0L && minutesDifference == 0L -> "just now"
        daysDifference == 0L && hoursDifference == 0L -> "$minutesDifference minutes ago"
        daysDifference == 0L -> if (hoursDifference == 1L) "an hour ago" else "$hoursDifference hours ago"

        daysDifference == 1L -> "Yesterday"
        daysDifference < 7L -> "$daysDifference days ago"
        daysDifference < 14L -> "last week"
        else -> localDateTime.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
    }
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
