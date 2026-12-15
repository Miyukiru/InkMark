package io.github.miyukiru.inkmark.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.miyukiru.inkmark.data.AppInfo
import io.github.miyukiru.inkmark.data.WatermarkFont
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsScreen(
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    fonts: List<WatermarkFont>,
    onImportFont: () -> Unit,
    onDeleteFont: (WatermarkFont) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDetect: () -> Unit,
    onShowDisclaimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val importedFonts = fonts.filter { !it.bundled }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        SectionCard(title = "外观") {
            Text(
                text = "主题模式",
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("system" to "跟随系统", "light" to "浅色", "dark" to "深色").forEach { (mode, label) ->
                    val selected = themeMode == mode
                    Button(
                        onClick = { onThemeModeChange(mode) },
                        modifier = Modifier.weight(1f),
                        colors = if (selected) {
                            ButtonDefaults.buttonColorsPrimary()
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        insideMargin = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                    ) {
                        Text(label, style = MiuixTheme.textStyles.body2)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "界面字体固定使用 MiSans，水印字体可单独选择。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }

        SectionCard(title = "字体") {
            Text(
                text = "内置字体",
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "MiSans 常规 / 中等 / 粗体",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "已导入字体（${importedFonts.size}）",
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            if (importedFonts.isEmpty()) {
                Text(
                    text = "还没有导入自定义字体，支持 TTF 与 OTF 格式。",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                importedFonts.forEach { font ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = font.displayName,
                                style = MiuixTheme.textStyles.body1,
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = font.sourceLabel,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        TextButton(
                            text = "删除",
                            onClick = { onDeleteFont(font) },
                            colors = ButtonDefaults.textButtonColors(),
                            minHeight = 32.dp,
                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onImportFont,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(),
            ) {
                Text("导入字体（TTF / OTF）", style = MiuixTheme.textStyles.button)
            }
        }

        SectionCard(title = "工具") {
            SettingsLinkRow(label = "检测隐形水印", onClick = onOpenDetect)
        }

        SectionCard(title = "关于") {
            SettingsLinkRow(label = "关于墨印", onClick = onOpenAbout)
            HorizontalDivider()
            SettingsLinkRow(label = "隐私政策", onClick = onOpenPrivacy)
            HorizontalDivider()
            SettingsLinkRow(label = "开源声明", onClick = onShowDisclaimer)
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "墨印 InkMark · 版本 ${AppInfo.VERSION}",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
        )
    }
}

@Composable
private fun SettingsLinkRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Next, defaultSize = 20.dp),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        )
    }
}
