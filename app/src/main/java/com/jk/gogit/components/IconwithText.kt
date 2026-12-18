package com.jk.gogit.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jk.gogit.R
import com.jk.gogit.ui.theme.GoGitTheme

@Composable
fun IconWithText(
    text: String,
    res: Int,
    tint: Color = Color.Unspecified,
) {
    val resolvedTint = tint.takeOrElse { LocalContentColor.current }
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = res),
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            //  fontFamily = FontFamily(Font(R.font.bebasneue_light)),
        )
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(
    name = "Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
)
@Composable
private fun IconWithTextPreview() {
    GoGitTheme {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.padding(8.dp),
        ) {
            IconWithText(
                text = "12",
                res = R.drawable.baseline_fork_left_24,
            )
        }
    }
}
