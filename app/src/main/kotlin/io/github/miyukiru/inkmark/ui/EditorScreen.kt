@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.miyukiru.inkmark.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.miyukiru.inkmark.data.FontRepository
import io.github.miyukiru.inkmark.data.WatermarkConfig
import io.github.miyukiru.inkmark.data.WatermarkFont
import io.github.miyukiru.inkmark.data.WatermarkPosition
import io.github.miyukiru.inkmark.data.WatermarkPreset
import io.github.miyukiru.inkmark.data.WatermarkPresets
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.ColorPalette
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private val swatches = listOf(
    "纯白" to 0xFFFFFFFF.toInt(),
    "暖白" to 0xFFFFF2D8.toInt(),
    "墨黑" to 0xFF101014.toInt(),
    "琥珀" to 0xFFF2B84B.toInt(),
    "朱砂" to 0xFFD9534F.toInt(),
    "靛蓝" to 0xFF4C7EB3.toInt(),
    "松绿" to 0xFF4A7C59.toInt(),
    "银灰" to 0xFFB8BCC4.toInt(),
)

@Composable
fun EditorScreen(
    config: WatermarkConfig,
    selectedPresetId: String,
    previewBitmap: Bitmap?,
    fonts: List<WatermarkFont>,
    isRendering: Boolean,
    isSaving: Boolean,
    scrollBehavior: ScrollBehavior?,
    onConfigChange: (WatermarkConfig) -> Unit,
    onApplyPreset: (WatermarkPreset) -> Unit,
    onPickImage: () -> Unit,
    onSaveImage: () -> Unit,
    onImportFont: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showColorSheet by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .then(
                if (scrollBehavior != null) {
                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                } else {
                    Modifier
                },
            )
            .padding(bottom = 24.dp),
    ) {
        PreviewCard(
            previewBitmap = previewBitmap,
            isRendering = isRendering,
            onPickImage = onPickImage,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onPickImage,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(),
            ) {
                Text("选择照片", style = MiuixTheme.textStyles.button)
            }
            Button(
                onClick = onSaveImage,
                enabled = previewBitmap != null && !isSaving,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(if (isSaving) "保存中…" else "保存图片", style = MiuixTheme.textStyles.button)
            }
        }

        SectionCard(title = "预设") {
            LazyHorizontalGrid(
                rows = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(WatermarkPresets.all, key = { it.id }) { preset ->
                    val selected = preset.id == selectedPresetId
                    Card(
                        onClick = { onApplyPreset(preset) },
                        modifier = Modifier
                            .width(132.dp)
                            .fillMaxHeight(),
                        cornerRadius = 14.dp,
                        insideMargin = PaddingValues(12.dp),
                        colors = if (selected) {
                            CardDefaults.defaultColors(
                                color = MiuixTheme.colorScheme.primary,
                                contentColor = MiuixTheme.colorScheme.onPrimary,
                            )
                        } else {
                            CardDefaults.defaultColors(
                                color = MiuixTheme.colorScheme.secondaryVariant,
                                contentColor = MiuixTheme.colorScheme.onSecondaryVariant,
                            )
                        },
                    ) {
                        Text(preset.name, style = MiuixTheme.textStyles.headline2)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            preset.tag,
                            style = MiuixTheme.textStyles.footnote2,
                            color = if (selected) {
                                MiuixTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                    }
                }
            }
        }

        SectionCard(title = "水印内容") {
            WatermarkTextField(
                text = config.text,
                onTextChange = { onConfigChange(config.copy(text = it)) },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "支持换行，也可使用变量：{date}、{time}、{datetime}、{year}、{model}",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }

        SectionCard(title = "隐形水印") {
            ToggleRow(
                label = "嵌入隐形水印",
                summary = "保存时写入不可见的来源信息，可在设置的工具中检测；仅保存时生效，不影响预览观感。",
                checked = config.invisibleWatermark,
                onCheckedChange = { onConfigChange(config.copy(invisibleWatermark = it)) },
            )
            if (config.invisibleWatermark) {
                Spacer(Modifier.height(10.dp))
                WatermarkTextField(
                    text = config.invisibleText,
                    onTextChange = { onConfigChange(config.copy(invisibleText = it)) },
                    label = "隐形水印文字",
                    maxLines = 2,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "留空时写入默认内容 InkMark · 作者 · 日期；支持 {date}、{time}、{datetime}、{year}、{model} 变量，最多 48 字节。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        SectionCard(title = "水印字体") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                fonts.forEach { font ->
                    val selected = font.id == config.fontId
                    Card(
                        onClick = { onConfigChange(config.copy(fontId = font.id)) },
                        modifier = Modifier.width(142.dp),
                        cornerRadius = 14.dp,
                        insideMargin = PaddingValues(12.dp),
                        colors = if (selected) {
                            CardDefaults.defaultColors(
                                color = MiuixTheme.colorScheme.primary,
                                contentColor = MiuixTheme.colorScheme.onPrimary,
                            )
                        } else {
                            CardDefaults.defaultColors(
                                color = MiuixTheme.colorScheme.secondaryVariant,
                                contentColor = MiuixTheme.colorScheme.onSecondaryVariant,
                            )
                        },
                    ) {
                        Text(
                            text = font.displayName,
                            style = MiuixTheme.textStyles.headline2,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = font.sourceLabel,
                            style = MiuixTheme.textStyles.footnote2,
                            color = if (selected) {
                                MiuixTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                            maxLines = 1,
                        )
                    }
                }
                Card(
                    onClick = onImportFont,
                    modifier = Modifier.width(132.dp),
                    cornerRadius = 14.dp,
                    insideMargin = PaddingValues(12.dp),
                    colors = CardDefaults.defaultColors(
                        color = MiuixTheme.colorScheme.secondaryVariant,
                        contentColor = MiuixTheme.colorScheme.onSecondaryVariant,
                    ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Add, defaultSize = 20.dp),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("导入字体", style = MiuixTheme.textStyles.headline2)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "支持 TTF / OTF",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "内置 MiSans 字体，导入的字体仅保存在本机。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }

        SectionCard(title = "样式") {
            LabeledSlider(
                label = "字号",
                valueText = "${(config.fontSizeRatio * 100).roundToInt()}%",
                value = config.fontSizeRatio,
                valueRange = 0.025f..0.16f,
                onValueChange = { onConfigChange(config.copy(fontSizeRatio = it)) },
            )
            Spacer(Modifier.height(8.dp))
            LabeledSlider(
                label = "不透明度",
                valueText = "${(config.opacity * 100).roundToInt()}%",
                value = config.opacity,
                valueRange = 0.1f..1f,
                onValueChange = { onConfigChange(config.copy(opacity = it)) },
            )
            Spacer(Modifier.height(8.dp))
            LabeledSlider(
                label = "字距",
                valueText = String.format("%.2f em", config.letterSpacing),
                value = config.letterSpacing,
                valueRange = 0f..0.4f,
                onValueChange = { onConfigChange(config.copy(letterSpacing = it)) },
            )
            Spacer(Modifier.height(8.dp))
            LabeledSlider(
                label = "旋转角度",
                valueText = "${config.rotation.roundToInt()}°",
                value = config.rotation,
                valueRange = -45f..45f,
                onValueChange = { onConfigChange(config.copy(rotation = it)) },
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "颜色",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                TextButton(
                    text = "更多颜色",
                    onClick = { showColorSheet = true },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    minHeight = 32.dp,
                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                swatches.forEach { (name, argb) ->
                    val selected = config.colorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .then(
                                if (selected) {
                                    Modifier.border(2.dp, MiuixTheme.colorScheme.primary, CircleShape)
                                } else {
                                    Modifier.border(1.dp, MiuixTheme.colorScheme.outline, CircleShape)
                                },
                            )
                            .clickable { onConfigChange(config.copy(colorArgb = argb)) }
                            .semantics { contentDescription = "颜色 $name" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb)),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            ToggleRow(
                label = "文字阴影",
                summary = "在复杂背景上保持文字清晰",
                checked = config.shadow,
                onCheckedChange = { onConfigChange(config.copy(shadow = it)) },
            )
            HorizontalDivider()
            ToggleRow(
                label = "底衬标签",
                summary = "在文字下方铺设半透明圆角底衬",
                checked = config.background,
                onCheckedChange = { onConfigChange(config.copy(background = it)) },
            )
            HorizontalDivider()
            ToggleRow(
                label = "平铺重复",
                summary = "将文字斜向重复铺满整张照片",
                checked = config.tile,
                onCheckedChange = { onConfigChange(config.copy(tile = it)) },
            )
        }

        SectionCard(title = "位置与边距") {
            val positions = WatermarkPosition.entries
            for (row in 0..2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (col in 0..2) {
                        val position = positions[row * 3 + col]
                        PositionCell(
                            position = position,
                            selected = config.position == position,
                            onClick = { onConfigChange(config.copy(position = position)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (row < 2) Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(12.dp))
            LabeledSlider(
                label = "画面边距",
                valueText = "${(config.marginRatio * 100).roundToInt()}%",
                value = config.marginRatio,
                valueRange = 0.01f..0.12f,
                onValueChange = { onConfigChange(config.copy(marginRatio = it)) },
            )
        }
    }

    OverlayBottomSheet(
        show = showColorSheet,
        title = "自定义颜色",
        onDismissRequest = { showColorSheet = false },
        insideMargin = DpSize(16.dp, 12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ColorPalette(
                color = Color(config.colorArgb),
                onColorChanged = { onConfigChange(config.copy(colorArgb = it.toArgb())) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            TextButton(
                text = "完成",
                onClick = { showColorSheet = false },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WatermarkTextField(
    text: String,
    onTextChange: (String) -> Unit,
    label: String = "水印文字",
    maxLines: Int = 4,
) {
    val state = rememberTextFieldState(initialText = text)
    val currentText by rememberUpdatedState(text)
    val currentOnTextChange by rememberUpdatedState(onTextChange)

    LaunchedEffect(text) {
        if (state.text.toString() != text) {
            state.edit {
                replace(0, length, text)
                if (length > 0) placeCursorAfterCharAt(length - 1)
            }
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { value ->
            if (value != currentText) currentOnTextChange(value)
        }
    }
    TextField(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        label = label,
        useLabelAsPlaceholder = true,
        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = maxLines),
    )
}

@Composable
private fun PreviewCard(
    previewBitmap: Bitmap?,
    isRendering: Boolean,
    onPickImage: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        cornerRadius = 20.dp,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = Color(0xFF111318)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 280.dp, max = 420.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (previewBitmap != null) {
                androidx.compose.foundation.Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "水印预览",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
                if (isRendering) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x99000000))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "正在生成预览",
                            style = MiuixTheme.textStyles.footnote2,
                            color = Color.White,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Image, defaultSize = 48.dp),
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = Color(0xFF9AA0AB),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "还没有选择照片",
                        style = MiuixTheme.textStyles.title4,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "从相册选择一张照片，开始添加水印",
                        style = MiuixTheme.textStyles.body2,
                        color = Color(0xFF9AA0AB),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onPickImage,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text("选择照片", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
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
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PositionCell(
    position: WatermarkPosition,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.aspectRatio(1.15f),
        cornerRadius = 12.dp,
        insideMargin = PaddingValues(0.dp),
        colors = if (selected) {
            CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.primary,
                contentColor = MiuixTheme.colorScheme.onPrimary,
            )
        } else {
            CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.secondaryVariant,
                contentColor = MiuixTheme.colorScheme.onSecondaryVariant,
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            contentAlignment = positionAlignment(position),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 18.dp, height = 7.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSecondaryVariant,
                    ),
            )
        }
    }
}

private fun positionAlignment(position: WatermarkPosition): Alignment {
    return when (position) {
        WatermarkPosition.TopStart -> Alignment.TopStart
        WatermarkPosition.TopCenter -> Alignment.TopCenter
        WatermarkPosition.TopEnd -> Alignment.TopEnd
        WatermarkPosition.CenterStart -> Alignment.CenterStart
        WatermarkPosition.Center -> Alignment.Center
        WatermarkPosition.CenterEnd -> Alignment.CenterEnd
        WatermarkPosition.BottomStart -> Alignment.BottomStart
        WatermarkPosition.BottomCenter -> Alignment.BottomCenter
        WatermarkPosition.BottomEnd -> Alignment.BottomEnd
    }
}
