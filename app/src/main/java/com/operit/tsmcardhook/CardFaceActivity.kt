package com.operit.tsmcardhook

import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Check
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Home as HomeIcon
import top.yukonga.miuix.kmp.icon.extended.Photos as PhotosIcon
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Reset
import top.yukonga.miuix.kmp.icon.extended.Settings as SettingsIcon
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import kotlin.math.roundToInt

class CardFaceActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cardDir by lazy { File(filesDir, "cardfaces").apply { mkdirs() } }

    private val statusLine = mutableStateOf("读取中…")
    private val cardStateText = mutableStateOf("官方卡面")
    private val heroTitle = mutableStateOf("读取中…")
    private val heroSummary = mutableStateOf("正在读取 LSPosed 状态")
    private val heroActive = mutableStateOf(true)
    private val cards = mutableStateOf<List<File>>(emptyList())
    private val selectedFile = mutableStateOf<File?>(null)
    private val previewBitmap = mutableStateOf<ImageBitmap?>(null)
    private val previewLabel = mutableStateOf("预览：尚未选择图片")
    private val showRestartDialog = mutableStateOf(false)
    private val lsposedVersion = mutableStateOf("未知")

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) handlePicked(uri)
    }

    private val cropper = registerForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) {
            val uri = result.uriContent
            if (uri != null) {
                saveCroppedUri(uri)
            } else {
                Toast.makeText(this@CardFaceActivity, "裁剪结果为空", Toast.LENGTH_LONG).show()
            }
        } else {
            if (result.error != null) {
                Toast.makeText(this@CardFaceActivity, "已取消裁剪", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        setContent {
            val colors = if (isSystemInDarkTheme()) {
                darkColorScheme(
                    background = Color(0xFF191919),
                    surface = Color(0xFF191919),
                    surfaceContainer = Color(0xFF2A2A2A),
                    surfaceVariant = Color(0xFF2A2A2A),
                    surfaceContainerHigh = Color(0xFF2A2A2A),
                    surfaceContainerHighest = Color(0xFF343434),
                    outline = Color(0xFF4A4A4A),
                    dividerLine = Color(0xFF333333),
                )
            } else {
                lightColorScheme(
                    background = Color(0xFFF1F1F1),
                    surface = Color(0xFFF1F1F1),
                    surfaceContainer = Color(0xFFFFFFFF),
                    surfaceVariant = Color(0xFFFFFFFF),
                    surfaceContainerHigh = Color(0xFFFFFFFF),
                    surfaceContainerHighest = Color(0xFFE8E8E8),
                    outline = Color(0xFFDADADA),
                    dividerLine = Color(0xFFE2E2E2),
                )
            }
            MiuixTheme(colors = colors) {
                AppShell()
            }
        }
        refreshAll()
        loadLsposedVersion()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    // ---------------- 外壳 + 底部 Tab ----------------

    @Composable
    private fun AppShell() {
        val pagerState = rememberPagerState(pageCount = { 3 })
        val scope = rememberCoroutineScope()
        val current = pagerState.targetPage
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.background),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    beyondViewportPageCount = 1,
                ) { page ->
                    when (page) {
                        0 -> HomePage(
                            onOpenCards = {
                                scope.launch { pagerState.animateScrollToPage(1) }
                            },
                        )
                        1 -> CardPage()
                        else -> SettingsPage()
                    }
                }
                val tabs: List<Pair<String, ImageVector>> = listOf(
                    "模块" to MiuixIcons.HomeIcon,
                    "卡面" to MiuixIcons.PhotosIcon,
                    "设置" to MiuixIcons.SettingsIcon,
                )
                NavigationBar {
                    tabs.forEachIndexed { index, (label, icon) ->
                        NavigationBarItem(
                            selected = current == index,
                            onClick = {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            },
                            icon = icon,
                            label = label,
                        )
                    }
                }
            }
        }

        if (showRestartDialog.value) RestartScopeDialog()
    }

    @Composable
    private fun PageScroll(content: @Composable ColumnScope.() -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            content = content,
        )
    }

    // ---------------- 首页（照搬 OppoPods 的信息展示） ----------------

    @Composable
    private fun HomePage(onOpenCards: () -> Unit) {
        val info = listOf(
            "系统版本" to Build.DISPLAY,
            "应用版本" to appVersionString(),
            "Android 版本" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "LSPosed 版本" to lsposedVersion.value,
            "设备型号" to listOf(Build.MANUFACTURER, Build.MODEL)
                .filter { it.isNotBlank() }
                .joinToString(" "),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "卡面替换",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { refreshAll() }) {
                        Icon(imageVector = MiuixIcons.Refresh, contentDescription = "刷新")
                    }
                    IconButton(onClick = { showRestartDialog.value = true }) {
                        Icon(imageVector = MiuixIcons.Reset, contentDescription = "重启作用域")
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth().height(152.dp)) {
                    Card(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        colors = CardDefaults.defaultColors(
                            color = if (heroActive.value) Color(0xFFDFFAE4) else Color(0xFFFFE6E6)
                        ),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier.fillMaxSize().offset(27.dp, 31.dp),
                                contentAlignment = Alignment.BottomEnd,
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (heroActive.value) R.drawable.ic_module_status_check
                                        else R.drawable.ic_module_status_cross
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(110.dp),
                                    tint = (if (heroActive.value) Color(0xFF36D167) else Color(0xFFF72727)).copy(alpha = 0.78f),
                                )
                            }
                            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                                Text(
                                    heroTitle.value,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (heroActive.value) Color(0xFF101010) else Color(0xFF7A1414),
                                )
                                Text(
                                    heroSummary.value,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = (if (heroActive.value) Color(0xFF2F3A32) else Color(0xFF8C3A3A)).copy(alpha = 0.78f),
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = 8.dp),
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            onClick = onOpenCards,
                            showIndication = true,
                        ) {
                            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                                Text(
                                    "本地卡面数",
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    cards.value.size.toString(),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Card(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                                Text(
                                    "卡面状态",
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    cardStateText.value,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            items(info) { (title, content) ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MiuixTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        InfoText(title, content, bottomPadding = 0.dp)
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("卡面提示", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "图片按 960x606 比例，页面会 centerCrop 裁边，关键内容放中间。\n" +
                                "在底部「卡面」页添加本地卡面并应用，需 root（su）。",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun InfoText(title: String, content: String, bottomPadding: Dp = 24.dp) {
        Text(
            text = title,
            fontSize = MiuixTheme.textStyles.headline1.fontSize,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Text(
            text = content,
            fontSize = MiuixTheme.textStyles.body2.fontSize,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(top = 2.dp, bottom = bottomPadding),
        )
    }

    // ---------------- 第二页：本地卡面管理 ----------------

    @Composable
    private fun CardPage() {
        val list = cards.value
        PageScroll {
            Text(
                "本地卡面管理",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(12.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    val bmp = previewBitmap.value
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "预览",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        previewLabel.value,
                        fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    text = "选择图片",
                    onClick = { picker.launch(arrayOf("image/*")) },
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                )
                Spacer(Modifier.width(8.dp))
                TextButton(
                    text = "应用卡面",
                    onClick = { applyToCard() },
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
                Spacer(Modifier.width(8.dp))
                TextButton(
                    text = "恢复默认",
                    onClick = { clearCustom() },
                    modifier = Modifier.weight(1f),
                    minHeight = 44.dp,
                )
            }

            Spacer(Modifier.height(14.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(
                        "本地卡面 (${list.size})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (list.isEmpty()) {
                        Text(
                            "暂无本地卡面，点「选择图片」添加。",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            list.forEachIndexed { idx, f -> LocalCardPreviewItem(idx + 1, f) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                "提示：图片按 960x606 比例，页面会 centerCrop 裁边，关键内容放中间。\n" +
                    "「应用卡面」会写入小米智能卡私有目录并强停它，重新双击电源键即可看到。\n" +
                    "本模块操作需要 root（su）。",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }

    @Composable
    private fun LocalCardPreviewItem(index: Int, f: File) {
        val isSelected = selectedFile.value?.absolutePath == f.absolutePath
        val bmp = remember(f.absolutePath, f.lastModified()) { decodePreview(f) }

        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(8.dp),
            onClick = {
                selectedFile.value = f
                reloadPreview()
            },
            showIndication = true,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(960f / 606f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainerHighest),
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "卡面$index",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    IconButton(
                        onClick = { deleteLocalCard(f) },
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        Icon(imageVector = MiuixIcons.Delete, contentDescription = "删除")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "卡面$index",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = MiuixIcons.Basic.Check,
                            contentDescription = "已选择",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        "${f.length() / 1024} KB",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }

    // ---------------- 第三页：设置 ----------------

    @Composable
    private fun SettingsPage() {
        PageScroll {
            Text(
                "设置",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showRestartDialog.value = true },
                showIndication = true,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("重启作用域", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "选择要通过 root 强停的作用域应用",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    InfoRow("当前状态", statusLine.value)
                    InfoRow("被 Hook 应用", "小米智能卡 (com.miui.tsmclient)")
                    InfoRow("卡面路径", TARGET)
                    InfoRow("模块版本", appVersionString())
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                "TsmCardHook · 通过 LSPosed 拦截 SlideView 的卡面加载",
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }

    @Composable
    private fun InfoRow(label: String, value: String) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Spacer(Modifier.width(12.dp))
            Text(value, fontSize = 13.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
    }

    // ---------------- 重启作用域（二级界面，参考 OppoPods RestartScopeDialog） ----------------

    @Composable
    private fun RestartScopeDialog() {
        val scopes = remember { availableScopes() }
        var selected by remember { mutableStateOf(scopes.map { it.first }.toSet()) }

        Dialog(
            onDismissRequest = { showRestartDialog.value = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            "重启作用域",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "选择要通过 root 重启的作用域应用。",
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))

                        scopes.forEach { (pkg, label) ->
                            val checked = pkg in selected
                            val toggle = {
                                selected = if (checked) selected - pkg else selected + pkg
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { toggle() }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label, fontSize = 16.sp, modifier = Modifier.weight(1f))
                                Checkbox(state = ToggleableState(checked), onClick = { toggle() })
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                text = "取消",
                                onClick = { showRestartDialog.value = false },
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                text = "确认",
                                onClick = {
                                    restartSelected(selected)
                                    showRestartDialog.value = false
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                            )
                        }
                    }
                }
            }
        }
    }

    // ---------------- 逻辑 ----------------

    private fun refreshAll() {
        reloadLocalCards()
        reloadPreview()
        refreshStatus()
    }

    private fun appVersionString(): String = runCatching {
        val pi = packageManager.getPackageInfo(packageName, 0)
        "${pi.versionName} (${pi.longVersionCode})"
    }.getOrDefault("未知")

    private fun loadLsposedVersion() {
        scope.launch {
            val out = withContext(Dispatchers.IO) {
                su("grep '^version=' /data/adb/modules/zygisk_lsposed/module.prop 2>/dev/null | head -1")
            }
            val v = out.substringAfter("=", "").trim().removePrefix("v")
            lsposedVersion.value = if (v.isNotEmpty()) "LSPosed $v" else "未知"
        }
    }

    private fun reloadLocalCards() {
        scope.launch {
            val list = withContext(Dispatchers.IO) {
                cardDir.listFiles()
                    ?.filter { it.isFile }
                    ?.sortedByDescending { it.lastModified() }
                    ?: emptyList()
            }
            cards.value = list
            val cur = selectedFile.value
            if (cur == null || !list.any { it.absolutePath == cur.absolutePath }) {
                selectedFile.value = list.firstOrNull()
            }
        }
    }

    private fun reloadPreview() {
        val f = selectedFile.value
        if (f == null || !f.exists()) {
            previewBitmap.value = null
            previewLabel.value = "预览：尚未选择图片"
            return
        }
        scope.launch {
            val data = withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeFile(f.absolutePath)?.let { bm ->
                        Triple(bm.width, bm.height, bm.asImageBitmap())
                    }
                }.getOrNull()
            }
            val d = data
            if (d != null) {
                previewBitmap.value = d.third
                previewLabel.value = "预览：已选择 ${d.first} x ${d.second}"
            } else {
                previewBitmap.value = null
                previewLabel.value = "预览：尚未选择图片"
            }
        }
    }

    /**
     * 读取 LSPosed 的真实配置：把 /data/adb/lspd/config/modules_config.db 拷到 app 私有目录，
     * 用 SQLiteDatabase 查询 modules_state.enabled 与 scope 里是否勾选了小米智能卡。
     * 返回 (enabled, scopeCount)，失败返回 null。
     */
    private fun queryLsposedState(): Pair<Boolean, Int>? {
        return runCatching {
            val dir = File(cacheDir, "lspdstate")
            val uid = android.os.Process.myUid()
            val dump = su(
                "rm -rf ${dir.absolutePath}; mkdir -p ${dir.absolutePath}; " +
                    "cp /data/adb/lspd/config/modules_config.db ${dir.absolutePath}/ 2>/dev/null; " +
                    "cp /data/adb/lspd/config/modules_config.db-wal ${dir.absolutePath}/ 2>/dev/null; " +
                    "cp /data/adb/lspd/config/modules_config.db-shm ${dir.absolutePath}/ 2>/dev/null; " +
                    "chown -R $uid:$uid ${dir.absolutePath}; ls ${dir.absolutePath}"
            )
            if (!dump.contains("modules_config.db")) return null
            val dbFile = File(dir, "modules_config.db")
            if (!dbFile.exists()) return null
            val userId = (android.os.Process.myUid() / 100000).toString()
            val db = android.database.sqlite.SQLiteDatabase.openDatabase(
                dbFile.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY
            )
            try {
                var enabled = false
                db.rawQuery(
                    "select enabled from modules_state where module_pkg_name=? and user_id=?",
                    arrayOf(packageName, userId)
                ).use { c ->
                    if (c.moveToFirst()) enabled = c.getInt(0) != 0
                }
                var scopeCount = 0
                db.rawQuery(
                    "select count(*) from scope where module_pkg_name=? and app_pkg_name=? and user_id=?",
                    arrayOf(packageName, APP, userId)
                ).use { c ->
                    if (c.moveToFirst()) scopeCount = c.getInt(0)
                }
                enabled to scopeCount
            } finally {
                db.close()
                dir.deleteRecursively()
            }
        }.getOrNull()
    }

    private fun refreshStatus() {
        scope.launch {
            val out = withContext(Dispatchers.IO) {
                val lsp = queryLsposedState()
                val sizeOut = su("if [ -f $TARGET ]; then stat -c %s $TARGET; else echo -1; fi")
                lsp to sizeOut
            }
            val lsp = out.first
            when {
                lsp == null -> {
                    heroActive.value = false
                    heroTitle.value = "无法读取状态"
                    heroSummary.value = "请检查 root 授权"
                }

                !lsp.first -> {
                    heroActive.value = false
                    heroTitle.value = "模块未启用"
                    heroSummary.value = "LSPosed 中「启用模块」未打开"
                }

                lsp.second == 0 -> {
                    heroActive.value = false
                    heroTitle.value = "未勾选作用域"
                    heroSummary.value = "LSPosed 中勾选「小米智能卡」"
                }

                else -> {
                    heroActive.value = true
                    heroTitle.value = "模块已激活"
                    heroSummary.value = "LSPosed 已启用 · 作用域已勾选"
                }
            }
            val last = out.second.lineSequence().map { it.trim() }.lastOrNull { it.isNotEmpty() } ?: ""
            val size = last.toLongOrNull()
            if (size != null && size > 0) {
                statusLine.value = "修改卡面（$size 字节）"
                cardStateText.value = "修改卡面"
            } else {
                statusLine.value = "官方卡面"
                cardStateText.value = "官方卡面"
            }
        }
    }

    private fun handlePicked(uri: Uri) {
        val options = CropImageOptions().apply {
            aspectRatioX = 960
            aspectRatioY = 606
            fixAspectRatio = true
            guidelines = CropImageView.Guidelines.ON
            outputCompressFormat = android.graphics.Bitmap.CompressFormat.PNG
            outputCompressQuality = 100
            allowRotation = true
            allowFlipping = true
            autoZoomEnabled = true
            multiTouchEnabled = true
            activityBackgroundColor = android.graphics.Color.parseColor("#191919")
            toolbarColor = android.graphics.Color.parseColor("#191919")
            activityMenuIconColor = android.graphics.Color.WHITE
            activityMenuTextColor = android.graphics.Color.WHITE
            activityTitle = "裁剪卡面"
            cropMenuCropButtonTitle = "完成"
        }
        cropper.launch(CropImageContractOptions(uri, options))
    }

    private fun saveCroppedUri(uri: Uri) {
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = decodeUriBitmap(uri) ?: error("decode failed")
                    val outBmp = android.graphics.Bitmap.createScaledBitmap(bmp, 960, 606, true)
                    val f = File(cardDir, "card_${System.currentTimeMillis()}.png")
                    f.outputStream().use { out ->
                        outBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                    }
                    if (outBmp != bmp) outBmp.recycle()
                    bmp.recycle()
                    f
                }.getOrNull()
            }
            if (saved != null) {
                selectedFile.value = saved
                reloadLocalCards()
                reloadPreview()
                Toast.makeText(this@CardFaceActivity, "已保存裁剪后的卡面", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@CardFaceActivity, "保存失败", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun decodeUriBitmap(uri: Uri): android.graphics.Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return null
            var sample = 1
            while (maxOf(w, h) / sample > 3200) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (t: Throwable) {
            null
        }
    }

    private fun applyToCard() {
        val f = selectedFile.value
        if (f == null || !f.exists()) {
            Toast.makeText(this, "先选择一张图片", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val out = withContext(Dispatchers.IO) {
                val cmd = "cp '${f.absolutePath}' $TARGET" +
                    " && chown nfc:nfc $TARGET && chmod 644 $TARGET" +
                    " && chcon u:object_r:nfc_data_file:s0 $TARGET && echo OK || echo FAIL"
                su(cmd).also { su("am force-stop $APP") }
            }
            val ok = out.contains("OK") && !out.contains("FAIL")
            Toast.makeText(
                this@CardFaceActivity,
                if (ok) "已应用，重新双击电源键查看" else "应用失败：$out",
                Toast.LENGTH_LONG,
            ).show()
            refreshStatus()
        }
    }

    private fun clearCustom() {
        scope.launch {
            withContext(Dispatchers.IO) {
                su("rm -f $TARGET")
                su("am force-stop $APP")
            }
            refreshStatus()
            Toast.makeText(this@CardFaceActivity, "已恢复官方卡面", Toast.LENGTH_SHORT).show()
        }
    }

    private fun restartSelected(pkgs: Set<String>) {
        if (pkgs.isEmpty()) return
        scope.launch {
            withContext(Dispatchers.IO) {
                pkgs.forEach { su("am force-stop $it") }
            }
            Toast.makeText(
                this@CardFaceActivity,
                "已重启 ${pkgs.size} 个作用域应用",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun deleteLocalCard(f: File) {
        scope.launch {
            withContext(Dispatchers.IO) { f.delete() }
            if (selectedFile.value?.absolutePath == f.absolutePath) {
                selectedFile.value = null
            }
            reloadLocalCards()
            reloadPreview()
        }
    }

    private fun availableScopes(): List<Pair<String, String>> =
        listOf(
            "com.miui.tsmclient" to "小米智能卡",
            "com.mipay.wallet" to "小米钱包",
        ).filter { isInstalled(it.first) }

    private fun isInstalled(pkg: String): Boolean =
        runCatching {
            packageManager.getPackageInfo(pkg, 0)
            true
        }.getOrDefault(false)

    private fun decodePreview(f: File): ImageBitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
    }.getOrNull()

    private fun decodeThumb(f: File): ImageBitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
    }.getOrNull()

    private fun su(cmd: String): String = try {
        val p = ProcessBuilder("/system/bin/su", "-M", "-c", cmd)
            .redirectErrorStream(true)
            .start()
        val out = p.inputStream.bufferedReader().use { it.readText() }
        p.waitFor()
        out.trim()
    } catch (t: Throwable) {
        "ERR:$t"
    }

    private companion object {
        const val TARGET = "/data/user/0/com.miui.tsmclient/files/custom_cardface.png"
        const val APP = "com.miui.tsmclient"
    }
}