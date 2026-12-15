package io.github.miyukiru.inkmark.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.miyukiru.inkmark.data.AppInfo
import io.github.miyukiru.inkmark.data.FontRepository
import io.github.miyukiru.inkmark.data.ImageRepository
import io.github.miyukiru.inkmark.data.InvisibleWatermark
import io.github.miyukiru.inkmark.data.InvisibleWatermarkCore
import io.github.miyukiru.inkmark.data.Prefs
import io.github.miyukiru.inkmark.data.WatermarkPresets
import io.github.miyukiru.inkmark.data.WatermarkRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Album1
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

@Composable
fun InkMarkApp() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var themeMode by remember { mutableStateOf(prefs.themeMode) }
    val controller = remember(themeMode) {
        ThemeController(
            colorSchemeMode = when (themeMode) {
                "light" -> ColorSchemeMode.Light
                "dark" -> ColorSchemeMode.Dark
                else -> ColorSchemeMode.System
            },
        )
    }
    val textStyles = rememberMiSansTextStyles()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var route by rememberSaveable { mutableStateOf("main") }
    var config by remember { mutableStateOf(WatermarkPresets.all.first().config) }
    var selectedPresetId by rememberSaveable { mutableStateOf(WatermarkPresets.all.first().id) }
    var fonts by remember { mutableStateOf(FontRepository.listFonts(context)) }

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewBase by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var detectResult by remember { mutableStateOf<InvisibleWatermarkCore.ExtractResult?>(null) }
    var isDetecting by remember { mutableStateOf(false) }

    var showDisclaimer by remember { mutableStateOf(!prefs.disclaimerDontShow) }
    var disclaimerDontShow by remember { mutableStateOf(false) }

    val editorScroll = MiuixScrollBehavior()

    fun showMessage(message: String) {
        scope.launch {
            snackbar.showSnackbar(message)
        }
    }

    fun openUrl(url: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Exception) {
            showMessage("无法打开链接，请手动访问 $url")
        }
    }

    fun copyText(text: String, label: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText("InkMark", text))
            showMessage("已复制$label")
        } else {
            showMessage("复制失败")
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val decoded = ImageRepository.decodeBitmap(context, uri)
                    val base = withContext(Dispatchers.Default) {
                        WatermarkRenderer.createPreviewBase(decoded)
                    }
                    sourceBitmap = decoded
                    previewBase = base
                    previewBitmap = null
                    showMessage("照片已载入")
                } catch (e: Exception) {
                    showMessage("照片读取失败：${e.message ?: "未知错误"}")
                }
            }
        }
    }

    val detectPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isDetecting = true
                detectResult = null
                try {
                    val decoded = ImageRepository.decodeBitmap(context, uri)
                    val result = withContext(Dispatchers.Default) {
                        InvisibleWatermark.extract(decoded)
                    }
                    detectResult = result
                } catch (e: Exception) {
                    showMessage("图片读取失败：${e.message ?: "未知错误"}")
                } finally {
                    isDetecting = false
                }
            }
        }
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val displayName = queryDisplayName(context, uri)
                        FontRepository.importFont(context, displayName) {
                            context.contentResolver.openInputStream(uri)
                        }
                    }
                    result.onSuccess { font ->
                        fonts = FontRepository.listFonts(context)
                        config = config.copy(fontId = font.id)
                        showMessage("已导入字体：${font.displayName}")
                    }.onFailure { error ->
                        showMessage("字体导入失败：${error.message ?: "未知错误"}")
                    }
                } catch (e: Exception) {
                    showMessage("字体导入失败：${e.message ?: "未知错误"}")
                }
            }
        }
    }

    val pickImage: () -> Unit = {
        imagePicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    val pickFont: () -> Unit = {
        fontPicker.launch(arrayOf("*/*"))
    }

    val pickDetectImage: () -> Unit = {
        detectPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    val applyPreset: (io.github.miyukiru.inkmark.data.WatermarkPreset) -> Unit = { preset ->
        config = preset.config.copy(
            fontId = config.fontId,
            invisibleWatermark = config.invisibleWatermark,
            invisibleText = config.invisibleText,
        )
        selectedPresetId = preset.id
        showMessage("已应用预设：${preset.name}")
    }

    val updateConfig: (io.github.miyukiru.inkmark.data.WatermarkConfig) -> Unit = { newConfig ->
        config = newConfig
    }

    val saveImage: () -> Unit = {
        val source = sourceBitmap
        if (source != null && !isSaving) {
            scope.launch {
                isSaving = true
                try {
                    val typeface = FontRepository.loadTypeface(context, config.fontId)
                    val invisible = config.invisibleWatermark
                    val customInvisible = config.invisibleText.trim()
                    val saveResult = withContext(Dispatchers.Default) {
                        val rendered = WatermarkRenderer.render(source, config, typeface)
                        val payload = if (customInvisible.isEmpty()) {
                            InvisibleWatermark.defaultPayload()
                        } else {
                            WatermarkRenderer.resolveText(customInvisible)
                        }
                        val embedded = invisible &&
                            InvisibleWatermark.embed(rendered, payload) != null
                        rendered to embedded
                    }
                    val (result, embedded) = saveResult
                    val wantedInvisible = invisible
                    ImageRepository.saveToGallery(context, result)
                    when {
                        wantedInvisible && embedded -> showMessage("已保存到相册 Pictures/InkMark，已嵌入隐形水印")
                        wantedInvisible && !embedded -> showMessage("已保存到相册，但图片尺寸过小，未能嵌入隐形水印")
                        else -> showMessage("已保存到相册 Pictures/InkMark")
                    }
                } catch (e: Exception) {
                    showMessage("保存失败：${e.message ?: "未知错误"}")
                } finally {
                    isSaving = false
                }
            }
        }
    }

    LaunchedEffect(previewBase, config, fonts) {
        val base = previewBase ?: return@LaunchedEffect
        delay(90)
        isRendering = true
        try {
            val typeface = FontRepository.loadTypeface(context, config.fontId)
            val rendered = withContext(Dispatchers.Default) {
                WatermarkRenderer.render(base, config, typeface)
            }
            previewBitmap = rendered
        } finally {
            isRendering = false
        }
    }

    MiuixTheme(controller = controller, textStyles = textStyles) {
        val view = LocalView.current
        val darkTheme = MiuixTheme.colorScheme.background.luminance() < 0.5f
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }

        BackHandler(enabled = route != "main" || tab != 0) {
            if (route != "main") {
                route = "main"
            } else if (tab != 0) {
                tab = 0
            }
        }

        if (route == "main") {
            Scaffold(
                topBar = {
                    when (tab) {
                        0 -> TopAppBar(
                            title = AppInfo.APP_NAME,
                            subtitle = "照片水印工坊",
                            scrollBehavior = editorScroll,
                            actions = {
                                IconButton(onClick = { route = "about" }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Info, defaultSize = 24.dp),
                                        contentDescription = "关于",
                                    )
                                }
                            },
                        )

                        1 -> TopAppBar(title = "预设", expandable = false)
                        else -> TopAppBar(title = "设置", expandable = false)
                    }
                },
                bottomBar = {
                    val editIcon = remember { MiuixIcons.Symbol.Image.toImageVector(weight = SymbolWeights.Medium) }
                    val presetIcon = remember { MiuixIcons.Symbol.Album1.toImageVector(weight = SymbolWeights.Medium) }
                    val settingsIcon = remember { MiuixIcons.Symbol.Settings.toImageVector(weight = SymbolWeights.Medium) }
                    NavigationBar {
                        NavigationBarItem(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            icon = editIcon,
                            label = "编辑",
                        )
                        NavigationBarItem(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            icon = presetIcon,
                            label = "预设",
                        )
                        NavigationBarItem(
                            selected = tab == 2,
                            onClick = { tab = 2 },
                            icon = settingsIcon,
                            label = "设置",
                        )
                    }
                },
                snackbarHost = { SnackbarHost(snackbar) },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                ) {
                    when (tab) {
                        0 -> EditorScreen(
                            config = config,
                            selectedPresetId = selectedPresetId,
                            previewBitmap = previewBitmap,
                            fonts = fonts,
                            isRendering = isRendering,
                            isSaving = isSaving,
                            scrollBehavior = editorScroll,
                            onConfigChange = updateConfig,
                            onApplyPreset = applyPreset,
                            onPickImage = pickImage,
                            onSaveImage = saveImage,
                            onImportFont = pickFont,
                        )

                        1 -> PresetsScreen(
                            selectedPresetId = selectedPresetId,
                            onApplyPreset = { preset ->
                                applyPreset(preset)
                                tab = 0
                            },
                        )

                        else -> SettingsScreen(
                            themeMode = themeMode,
                            onThemeModeChange = {
                                themeMode = it
                                prefs.themeMode = it
                            },
                            fonts = fonts,
                            onImportFont = pickFont,
                            onDeleteFont = { font ->
                                val deleted = FontRepository.deleteFont(context, font.id)
                                if (deleted) {
                                    fonts = FontRepository.listFonts(context)
                                    if (config.fontId == font.id) {
                                        config = config.copy(fontId = FontRepository.BUNDLED_REGULAR)
                                    }
                                    showMessage("已删除字体：${font.displayName}")
                                } else {
                                    showMessage("无法删除该字体")
                                }
                            },
                            onOpenAbout = { route = "about" },
                            onOpenPrivacy = { route = "privacy" },
                            onOpenDetect = {
                                detectResult = null
                                route = "detect"
                            },
                            onShowDisclaimer = {
                                disclaimerDontShow = false
                                showDisclaimer = true
                            },
                        )
                    }

                    DisclaimerDialog(
                        show = showDisclaimer,
                        dontShowAgain = disclaimerDontShow,
                        onDontShowAgainChange = { disclaimerDontShow = it },
                        onDismissRequest = { showDisclaimer = false },
                        onOpenRepo = { openUrl(AppInfo.REPO_URL) },
                        onConfirm = {
                            if (disclaimerDontShow) prefs.disclaimerDontShow = true
                            showDisclaimer = false
                        },
                    )
                }
            }
        } else {
            val title = when (route) {
                "about" -> "关于墨印"
                "privacy" -> "隐私政策"
                else -> "检测隐形水印"
            }
            Scaffold(
                topBar = {
                    SmallTopAppBar(
                        title = title,
                        navigationIcon = {
                            IconButton(onClick = { route = "main" }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Back, defaultSize = 24.dp),
                                    contentDescription = "返回",
                                )
                            }
                        },
                    )
                },
                snackbarHost = { SnackbarHost(snackbar) },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                ) {
                    if (route == "about") {
                        AboutScreen(
                            onCopyText = { text ->
                                val label = when (text) {
                                    AppInfo.QQ -> "QQ 号"
                                    AppInfo.EMAIL -> "邮箱地址"
                                    else -> "内容"
                                }
                                copyText(text, label)
                            },
                            onOpenRepo = { openUrl(AppInfo.REPO_URL) },
                            onOpenPrivacy = { route = "privacy" },
                            onOpenEmail = {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${AppInfo.EMAIL}"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                } catch (_: Exception) {
                                    showMessage("未找到邮件应用，可复制邮箱地址")
                                }
                            },
                        )
                    } else if (route == "privacy") {
                        PrivacyScreen()
                    } else {
                        DetectScreen(
                            result = detectResult,
                            isDetecting = isDetecting,
                            onPickImage = pickDetectImage,
                        )
                    }
                }
            }
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) cursor.getString(index) else null
        } else {
            null
        }
    }
}
