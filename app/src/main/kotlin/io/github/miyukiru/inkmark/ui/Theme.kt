package io.github.miyukiru.inkmark.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.miyukiru.inkmark.R
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.defaultTextStyles

@Composable
fun rememberMiSansTextStyles(): TextStyles {
    return remember {
        val family = FontFamily(
            Font(R.font.misans_regular, FontWeight.Normal),
            Font(R.font.misans_medium, FontWeight.Medium),
            Font(R.font.misans_semibold, FontWeight.SemiBold),
            Font(R.font.misans_semibold, FontWeight.Bold),
        )
        val base = defaultTextStyles()
        base.copy(
            main = base.main.copy(fontFamily = family),
            paragraph = base.paragraph.copy(fontFamily = family),
            body1 = base.body1.copy(fontFamily = family),
            body2 = base.body2.copy(fontFamily = family),
            button = base.button.copy(fontFamily = family),
            footnote1 = base.footnote1.copy(fontFamily = family),
            footnote2 = base.footnote2.copy(fontFamily = family),
            headline1 = base.headline1.copy(fontFamily = family),
            headline2 = base.headline2.copy(fontFamily = family),
            subtitle = base.subtitle.copy(fontFamily = family),
            title1 = base.title1.copy(fontFamily = family),
            title2 = base.title2.copy(fontFamily = family),
            title3 = base.title3.copy(fontFamily = family),
            title4 = base.title4.copy(fontFamily = family),
        )
    }
}
