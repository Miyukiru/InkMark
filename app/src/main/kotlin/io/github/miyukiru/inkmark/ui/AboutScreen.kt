package io.github.miyukiru.inkmark.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.miyukiru.inkmark.data.AppInfo
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.PrivacyProtectionWatermark
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AboutScreen(
    onCopyText: (String) -> Unit,
    onOpenRepo: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenEmail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(top = 12.dp),
            cornerRadius = 20.dp,
            insideMargin = PaddingValues(20.dp),
            colors = CardDefaults.defaultColors(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(
                            MiuixIcons.Symbol.PrivacyProtectionWatermark,
                            defaultSize = 56.dp,
                        ),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MiuixTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${AppInfo.APP_NAME} · ${AppInfo.APP_NAME_EN}",
                    style = MiuixTheme.textStyles.title3,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "版本 ${AppInfo.VERSION}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "为照片添上一枚安静的水印。所有处理都在本机完成，不联网、不上传、不留痕。",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        SectionCard(title = "开发者与联系") {
            InfoRow(label = "开发者", value = AppInfo.AUTHOR)
            HorizontalDivider()
            InfoRow(
                label = "QQ",
                value = AppInfo.QQ,
                actionLabel = "复制",
                onAction = { onCopyText(AppInfo.QQ) },
            )
            HorizontalDivider()
            InfoRow(
                label = "邮箱",
                value = AppInfo.EMAIL,
                actionLabel = "复制",
                onAction = { onCopyText(AppInfo.EMAIL) },
            )
            HorizontalDivider()
            InfoRow(
                label = "写信给我",
                value = AppInfo.EMAIL,
                actionLabel = "打开",
                onAction = onOpenEmail,
            )
        }

        SectionCard(title = "开源声明") {
            Text(
                text = "本软件为开源免费软件，禁止商用和倒卖软件，尊重他人劳动成果。",
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "如果它对你的生活有一点帮助，欢迎前往 GitHub 仓库点亮一颗 Star，这是对开发者最直接的鼓励。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            Card(
                onClick = onOpenRepo,
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 12.dp,
                insideMargin = PaddingValues(12.dp),
                colors = CardDefaults.defaultColors(
                    color = MiuixTheme.colorScheme.secondaryVariant,
                    contentColor = MiuixTheme.colorScheme.onSecondaryVariant,
                ),
            ) {
                Text(
                    text = AppInfo.REPO_DISPLAY,
                    style = MiuixTheme.textStyles.body2,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "点击访问仓库",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary,
                )
            }
        }

        SectionCard(title = "隐私与数据") {
            Text(
                text = "墨印不收集任何个人信息，不申请网络权限。照片只在本机内存中处理，导出结果保存至系统相册；导入的字体仅存放于应用私有目录。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(
                text = "查看完整隐私政策",
                onClick = onOpenPrivacy,
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionCard(title = "第三方组件") {
            Text(
                text = "MiSans 字体：版权归小米所有，依据小米字体许可协议使用。\nMiuix：Apache-2.0 许可。\nAndroidX 与 Jetpack Compose：Apache-2.0 许可。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.width(8.dp))
            TextButton(
                text = actionLabel,
                onClick = onAction,
                colors = ButtonDefaults.textButtonColorsPrimary(),
                minHeight = 32.dp,
                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun PrivacyScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(top = 12.dp),
            cornerRadius = 20.dp,
            insideMargin = PaddingValues(18.dp),
            colors = CardDefaults.defaultColors(),
        ) {
            Text("墨印隐私政策", style = MiuixTheme.textStyles.title4)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "更新日期：2026 年 12 月 15 日",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(14.dp))
            PolicySection(
                title = "一、信息收集",
                body = "墨印是一款完全离线运行的照片水印工具。本软件不收集、不上传、不存储任何个人信息，不申请网络权限，也不集成任何广告、统计或第三方分析 SDK。",
            )
            PolicySection(
                title = "二、照片处理",
                body = "你选择的照片仅在本机内存中解码并绘制水印。保存时，结果会写入系统相册的 Pictures/InkMark 目录，由你自行管理与删除；墨印不会在私有目录中保留照片副本。",
            )
            PolicySection(
                title = "三、字体文件",
                body = "导入的 TTF 或 OTF 字体仅复制到应用私有目录，用于水印渲染，不会上传、共享或用于其他用途。你可以随时在设置中删除已导入的字体。",
            )
            PolicySection(
                title = "四、本地设置",
                body = "主题模式与声明提示偏好仅保存在本机 SharedPreferences 中。卸载应用后，这些设置以及导入的字体文件都会被系统清除。",
            )
            PolicySection(
                title = "五、权限说明",
                body = "照片选择通过系统照片选择器完成，墨印仅能读取你主动选中的图片；导出通过 MediaStore 写入相册，Android 10 及以上无需申请存储权限。应用不申请相机、位置、通讯录等权限。",
            )
            PolicySection(
                title = "六、联系方式",
                body = "如对本政策有任何疑问，请联系开发者 ${AppInfo.AUTHOR}：QQ ${AppInfo.QQ}，邮箱 ${AppInfo.EMAIL}。",
            )
            PolicySection(
                title = "七、政策更新",
                body = "如本政策发生变更，我们会在 GitHub 仓库中同步更新本页面。继续使用本软件即视为你已阅读并接受更新后的政策。",
            )
        }
    }
}

@Composable
private fun PolicySection(title: String, body: String) {
    Spacer(Modifier.height(12.dp))
    Text(
        text = title,
        style = MiuixTheme.textStyles.headline2,
        color = MiuixTheme.colorScheme.onSurface,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = body,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}
