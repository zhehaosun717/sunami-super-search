package com.sunami.supersearch.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sunami.supersearch.BuildConfig
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.data.PresetProviders
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.ExternalWakeQueryBehavior
import com.sunami.supersearch.model.FreezerMode
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.service.ScreenSearchAccessibilityService
import com.sunami.supersearch.ui.search.EngineIconBadge
import com.sunami.supersearch.ui.search.ProviderEditorDialog
import com.sunami.supersearch.ui.theme.AppIcons
import com.sunami.supersearch.ui.theme.SuperSearchTheme
import com.sunami.supersearch.util.LauncherHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val incomingSpUri = if (intent?.action == Intent.ACTION_VIEW) intent.data else null

        setContent {
            val prefs by SuperSearchApp.repo.preferences.collectAsState()
            SuperSearchTheme(darkThemeMode = prefs.darkThemeMode, dynamicColor = prefs.dynamicColor) {
                SettingsScreen(
                    incomingSpUri = incomingSpUri,
                    onBack = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    incomingSpUri: Uri?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = SuperSearchApp.repo

    val prefs by repo.preferences.collectAsState()
    val providers by repo.providers.collectAsState()
    val history by repo.history.collectAsState()
    val pins by repo.pins.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProvider by remember { mutableStateOf<SearchProviderEntity?>(null) }
    var pendingImportList by remember { mutableStateOf<List<SearchProviderEntity>?>(null) }
    var showBrowserDialog by remember { mutableStateOf(false) }

    suspend fun loadSpFromUri(uri: Uri) {
        val parsed = withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                repo.parseSpBackup(raw)
            }.getOrNull()
        }
        if (!parsed.isNullOrEmpty()) {
            pendingImportList = parsed
        } else {
            Toast.makeText(context, "解析 .sp 备份失败，请确认文件是有效的 JSON 备份", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(incomingSpUri) {
        if (incomingSpUri != null) {
            loadSpFromUri(incomingSpUri)
        }
    }

    val openSpLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch { loadSpFromUri(uri) }
        }
    }

    val exportSpLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = repo.exportSpBackupJson()
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                }
                Toast.makeText(
                    context,
                    if (ok) "已导出 .sp 引擎备份" else "导出失败",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sunami Super Search (SSS)") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (selectedTab == 0) {
                        IconButton(onClick = { editingProvider = SearchProviderEntity() }) {
                            Icon(AppIcons.Add, contentDescription = "添加引擎")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("引擎与备份") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("搜索与建议") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("外观与小部件") }
                )
            }

            when (selectedTab) {
                0 -> EnginesAndBackupTab(
                    providers = providers,
                    prefs = prefs,
                    onSelectDefault = { repo.setDefaultProvider(it) },
                    onEdit = { editingProvider = it },
                    onMove = { from, to -> repo.moveProvider(from, to) },
                    onImportSpClick = { openSpLauncher.launch(arrayOf("*/*")) },
                    onExportSpClick = {
                        exportSpLauncher.launch("sunami-super-search-backup.sp")
                    },
                    onPreviewPresetPack = { pack -> pendingImportList = pack }
                )
                1 -> SearchAndSuggestionsTab(
                    prefs = prefs,
                    historyCount = history.size,
                    pinCount = pins.size,
                    onUpdatePrefs = { repo.updatePreferences(it) },
                    onPickBrowser = { showBrowserDialog = true },
                    onClearHistory = {
                        repo.clearHistory()
                        Toast.makeText(context, "已清空搜索历史", Toast.LENGTH_SHORT).show()
                    },
                    onOpenAssistSettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
                        }.onFailure {
                            Toast.makeText(context, "当前系统未开放默认数字助理设置页", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenAccessibilitySettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }.onFailure {
                            Toast.makeText(context, "无法打开系统无障碍设置页", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                2 -> AppearanceAndWidgetTab(
                    prefs = prefs,
                    onUpdatePrefs = { repo.updatePreferences(it) }
                )
            }
        }
    }

    if (editingProvider != null) {
        ProviderEditorDialog(
            initial = editingProvider!!,
            isCurrentTranslationProvider = editingProvider!!.id == prefs.translationProviderId,
            onDismiss = { editingProvider = null },
            onSave = { updated, asTrans ->
                repo.upsertProvider(updated, setAsTranslationProvider = asTrans)
                editingProvider = null
            },
            onDelete = if (editingProvider!!.id > 0L && providers.size > 1) {
                {
                    repo.deleteProvider(editingProvider!!.id)
                    editingProvider = null
                }
            } else {
                null
            }
        )
    }

    if (pendingImportList != null) {
        val list = pendingImportList!!
        AlertDialog(
            onDismissRequest = { pendingImportList = null },
            title = { Text("导入引擎配置（共 ${list.size} 项）") },
            text = {
                Text(
                    text = "预览：${list.take(6).joinToString("、") { it.name }}" +
                        (if (list.size > 6) " 等 ${list.size} 个引擎" else "") +
                        "\n\n可选择「合并追加」（保留当前引擎，只补充不存在的项）或「覆盖替换」。"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val added = repo.importProviders(list, overwrite = false)
                        Toast.makeText(context, "已合并新增 $added 个搜索引擎", Toast.LENGTH_SHORT).show()
                        pendingImportList = null
                    }
                ) {
                    Text("合并追加")
                }
            },
            dismissButton = {
                Row {
                    OutlinedButton(
                        onClick = {
                            val total = repo.importProviders(list, overwrite = true)
                            Toast.makeText(context, "已覆盖恢复 $total 个搜索引擎", Toast.LENGTH_SHORT).show()
                            pendingImportList = null
                        }
                    ) {
                        Text("覆盖替换")
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(onClick = { pendingImportList = null }) {
                        Text("取消")
                    }
                }
            }
        )
    }

    if (showBrowserDialog) {
        val browsers = remember { LauncherHelper.listInstalledBrowsers(context) }
        AlertDialog(
            onDismissRequest = { showBrowserDialog = false },
            title = { Text("目标浏览器") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (prefs.targetBrowserPackage.isEmpty()) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                repo.updatePreferences { it.copy(targetBrowserPackage = "") }
                                showBrowserDialog = false
                            }
                    ) {
                        Text("跟随系统默认浏览器", modifier = Modifier.padding(12.dp))
                    }
                    browsers.forEach { (pkg, label) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (prefs.targetBrowserPackage == pkg) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    repo.updatePreferences { it.copy(targetBrowserPackage = pkg) }
                                    showBrowserDialog = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(label, fontWeight = FontWeight.Medium)
                                Text(pkg, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBrowserDialog = false }) { Text("关闭") }
            }
        )
    }
}

@Composable
private fun EnginesAndBackupTab(
    providers: List<SearchProviderEntity>,
    prefs: AppPreferences,
    onSelectDefault: (Long) -> Unit,
    onEdit: (SearchProviderEntity) -> Unit,
    onMove: (Int, Int) -> Unit,
    onImportSpClick: () -> Unit,
    onExportSpClick: () -> Unit,
    onPreviewPresetPack: (List<SearchProviderEntity>) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(".sp 备份导入导出与一键预设包", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = onImportSpClick
                        ) {
                            Icon(AppIcons.FileUpload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("导入 .sp 备份")
                        }
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = onExportSpClick
                        ) {
                            Icon(AppIcons.FileDownload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("导出 .sp 备份")
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "一键载入预设引擎包",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = { onPreviewPresetPack(PresetProviders.USER_BACKUP_2026) }
                        ) {
                            Text("日常深链包 (B站/淘宝)")
                        }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = { onPreviewPresetPack(PresetProviders.USER_DICT_BACKUP_2022) }
                        ) {
                            Text("多语种词典包 (ご/ㅈ/б)")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = { onPreviewPresetPack(PresetProviders.MERGED_USER_DEFAULTS) }
                        ) {
                            Text("完整默认合集")
                        }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = { onPreviewPresetPack(PresetProviders.MODERN_EXTRAS) }
                        ) {
                            Text("现代扩展包 (Perplexity/小红书)")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "当前搜索引擎列表（点击设为默认，支持深链与多语言标签）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        itemsIndexed(providers, key = { _, item -> item.id }) { index, item ->
            val isDefault = item.id == prefs.defaultProviderId
            val isTrans = item.id == prefs.translationProviderId
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDefault) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectDefault(item.id) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EngineIconBadge(provider = item, autoEngineIcon = true)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.name, fontWeight = FontWeight.SemiBold)
                            if (isDefault) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "默认",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (isTrans) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "翻译",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        if (item.tags.isNotBlank()) {
                            Text(
                                text = "快捷标签: ${item.tags}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = item.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        enabled = index > 0,
                        onClick = { onMove(index, index - 1) }
                    ) {
                        Icon(AppIcons.ArrowUpward, contentDescription = "上移", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        enabled = index < providers.lastIndex,
                        onClick = { onMove(index, index + 1) }
                    ) {
                        Icon(AppIcons.ArrowDownward, contentDescription = "下移", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onEdit(item) }) {
                        Icon(AppIcons.Edit, contentDescription = "编辑", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchAndSuggestionsTab(
    prefs: AppPreferences,
    historyCount: Int,
    pinCount: Int,
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit,
    onPickBrowser: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenAssistSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { SectionHeader("核心交互偏好") }

        item {
            SwitchSettingRow(
                title = "搜索或跳转后自动关闭窗口",
                subtitle = "保持用完即走的轻量悬浮体验",
                checked = prefs.autoCloseAfterSearch,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(autoCloseAfterSearch = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "回车键直接激活第一条建议",
                subtitle = "开启后按键盘搜索键直接触发列表首项；标签快捷搜索始终回车直达",
                checked = prefs.enterActivatesFirstSuggestion,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enterActivatesFirstSuggestion = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "优先 Google",
                subtitle = "启动时若探测到 Google 可达，当次搜索自动切为 Google",
                checked = prefs.googleFirst,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(googleFirst = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "使用 Chrome Custom Tabs 打开网页",
                subtitle = "在应用内嵌高速浏览器标签页打开 HTTP/HTTPS 结果（不影响 B站/淘宝深链）",
                checked = prefs.useCustomTabs,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(useCustomTabs = v) } }
            )
        }
        item {
            ClickSettingRow(
                title = "指定目标浏览器",
                subtitle = prefs.targetBrowserPackage.ifBlank { "跟随系统默认浏览器" },
                onClick = onPickBrowser
            )
        }
        item {
            SwitchSettingRow(
                title = "首屏不自动弹出输入法",
                subtitle = "打开时先安静展示已钉住的应用和常用词，点输入框再弹键盘",
                checked = prefs.firstScreenNoKeyboard,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(firstScreenNoKeyboard = v) } }
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("从桌面小部件 / 磁贴 / 图标再次唤起时", fontWeight = FontWeight.Medium)
                    Text(
                        text = "控制上次未提交搜索词的处理方式（划词与外部预填搜索始终填入新词）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ExternalWakeQueryBehavior.CLEAR to "清空旧词",
                            ExternalWakeQueryBehavior.SELECT_ALL to "全选旧词",
                            ExternalWakeQueryBehavior.KEEP to "保留旧词",
                        ).forEach { (behavior, label) ->
                            FilterChip(
                                selected = prefs.onExternalWakeQueryBehavior == behavior,
                                onClick = { onUpdatePrefs { it.copy(onExternalWakeQueryBehavior = behavior) } },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        item { SectionHeader("搜索建议模块开关") }

        item {
            SwitchSettingRow(
                title = "本地智能直达建议",
                subtitle = "免联网毫秒级识别外语词条、BV号、商品比价、快递单号与汇率换算，在固定槽位展示直达建议",
                checked = prefs.enableLocalSmartRoute,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableLocalSmartRoute = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "本地应用搜索（拼音/首字母 + 冻结应用解冻）",
                subtitle = "支持全拼、多音字首字母匹配及冰盒/雹一键解冻启动",
                checked = prefs.enableAppSearch,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableAppSearch = v) } }
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("冻结应用首选解冻器", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            FreezerMode.AUTO to "自动检测",
                            FreezerMode.HAIL to "雹 Hail",
                            FreezerMode.ICEBOX to "冰盒 IceBox"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = prefs.freezerMode == mode,
                                onClick = { onUpdatePrefs { it.copy(freezerMode = mode) } },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }
        item {
            SwitchSettingRow(
                title = "实时中英翻译卡片",
                subtitle = "4 字母以上英文单词或带「意思/翻译/fy」后缀触发（HTTPS 双源自动回退）",
                checked = prefs.enableRealtimeTranslation,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableRealtimeTranslation = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "表达式计算器 (exp4j)",
                subtitle = "如 1*(3-2)+sin(30)，支持中文括号与 × ÷ 符号",
                checked = prefs.enableCalculator,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableCalculator = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "搜索引擎 HTTPS 联想词",
                subtitle = "跟随当前引擎（Google / Bing / 百度）自动补全建议",
                checked = prefs.enableNetSuggest,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableNetSuggest = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "首屏展示剪切板快捷条",
                subtitle = "复制链接或文字后打开搜索，首屏顶部显示一键访问/搜索入口（输入空格也可呼出）",
                checked = prefs.showClipboardChipOnFocus,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(showClipboardChipOnFocus = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "搜索历史记录",
                subtitle = "当前存有 $historyCount 条历史，已钉住 $pinCount 项首屏快捷方式",
                checked = prefs.enableHistory,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableHistory = v) } }
            )
        }
        item {
            FilledTonalButton(
                onClick = onClearHistory,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(AppIcons.DeleteSweep, null)
                Spacer(Modifier.width(8.dp))
                Text("清空全部搜索历史 ($historyCount)")
            }
        }

        item { SectionHeader("系统级快捷呼出与零弹窗截屏") }
        item {
            ZeroPopupCaptureSettingCard(
                preferZeroPopup = prefs.preferZeroPopupCapture,
                onTogglePreferZeroPopup = { enabled ->
                    onUpdatePrefs { it.copy(preferZeroPopupCapture = enabled) }
                },
                onOpenAccessibilitySettings = onOpenAccessibilitySettings
            )
        }
        item {
            ClickSettingRow(
                title = "设为系统默认数字助理（长按 Home / 底角上滑呼出）",
                subtitle = "点击打开系统设置选择「Sunami Super Search」；另外已在系统文本选中菜单注册「SSS」划词搜索，并在控制中心提供「SSS」与「屏幕搜索」两个磁贴",
                onClick = onOpenAssistSettings
            )
        }
    }
}

@Composable
private fun ZeroPopupCaptureSettingCard(
    preferZeroPopup: Boolean,
    onTogglePreferZeroPopup: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isConnected by remember { mutableStateOf(ScreenSearchAccessibilityService.isServiceConnected()) }
    var isEnabledInSettings by remember {
        mutableStateOf(ScreenSearchAccessibilityService.isEnabledInSystemSettings(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isConnected = ScreenSearchAccessibilityService.isServiceConnected()
                isEnabledInSettings = ScreenSearchAccessibilityService.isEnabledInSystemSettings(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("屏幕搜索 · 零弹窗极速截屏", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = when {
                            isConnected && preferZeroPopup -> "状态：已就绪（点击磁贴或按钮 0 弹窗直出分词）"
                            isConnected && !preferZeroPopup -> "状态：服务已连接，但下方开关已暂停优先使用"
                            isEnabledInSettings -> "状态：系统已勾选，等待无障碍服务绑定"
                            else -> "状态：未开启（自动回退为每次 3 步系统截屏授权弹窗）"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isConnected && preferZeroPopup) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Switch(
                    checked = preferZeroPopup,
                    onCheckedChange = onTogglePreferZeroPopup
                )
            }

            Text(
                text = "在 Android 14–17 上，默认截屏接口每次都会弹出「单个应用 / 整个屏幕 → 立即开始」三步确认框。" +
                    "开启「SSS · 零弹窗屏幕取词」单次截屏服务后，控制中心点击磁贴即可 0 弹窗秒开离线取词。\n" +
                    "• 隐私与零耗电设计：不订阅任何界面变化事件（accessibilityEventTypes 为空），且关闭窗口节点读取权限，后台 0% CPU 开销。\n" +
                    "• 开启提示：若本地安装包在 Android 13+ 显示开关置灰（受限制的设置），请先在系统「应用信息 → 右上角 ⋮ → 允许受限制的设置」解锁后再开启一次，重启手机依然持久生效。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onOpenAccessibilitySettings) {
                    Text(if (isConnected) "查看系统无障碍设置" else "前往无障碍设置开启")
                }
            }
        }
    }
}

@Composable
private fun AppearanceAndWidgetTab(
    prefs: AppPreferences,
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { SectionHeader("主题与搜索栏外观") }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("深色模式", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "跟随系统", 1 to "始终浅色", 2 to "始终深色").forEach { (mode, label) ->
                            FilterChip(
                                selected = prefs.darkThemeMode == mode,
                                onClick = { onUpdatePrefs { it.copy(darkThemeMode = mode) } },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        item {
            SwitchSettingRow(
                title = "Material You 动态壁纸取色",
                subtitle = "关闭则使用默认珊瑚红主题色",
                checked = prefs.dynamicColor,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(dynamicColor = v) } }
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("卡片圆角大小：${prefs.cardCornerRadiusDp} dp", fontWeight = FontWeight.Medium)
                    Slider(
                        value = prefs.cardCornerRadiusDp.toFloat(),
                        onValueChange = { v -> onUpdatePrefs { it.copy(cardCornerRadiusDp = v.toInt()) } },
                        valueRange = 6f..28f
                    )
                }
            }
        }

        item {
            SwitchSettingRow(
                title = "搜索栏显示「屏幕搜索」按钮",
                subtitle = "一键截屏并调用本地离线中英 OCR 分词点选",
                checked = prefs.showScreenSearchButton,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(showScreenSearchButton = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "搜索栏显示「二维码」按钮",
                subtitle = "相机扫码或从相册识别图片二维码",
                checked = prefs.showQrButton,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(showQrButton = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "搜索栏图标随当前引擎自动变化",
                subtitle = "关闭则固定显示放大镜图标",
                checked = prefs.autoEngineIcon,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(autoEngineIcon = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "隐藏搜索栏提示文字",
                subtitle = "隐藏「使用 xxx 搜索」占位提示",
                checked = prefs.hideSearchHint,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(hideSearchHint = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "启动与退出无窗口过渡动画",
                subtitle = "极致秒开响应，消除系统窗口切换拖影",
                checked = prefs.disableOpenExitAnimation,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(disableOpenExitAnimation = v) } }
            )
        }

        item { SectionHeader("桌面小部件设置（含半透明 / 圆角 / 经典 / Pixel 共 5 款）") }

        item {
            SwitchSettingRow(
                title = "小部件右侧显示二维码按钮",
                subtitle = "从桌面一键直达扫码",
                checked = prefs.widgetShowQr,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(widgetShowQr = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "小部件右侧显示屏幕搜索按钮",
                subtitle = "从桌面一键截屏取词",
                checked = prefs.widgetShowScreenSearch,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(widgetShowScreenSearch = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = "小部件强制显示 Google 图标",
                subtitle = "忽略当前引擎图标，固定显示彩色 G 图标",
                checked = prefs.widgetForceGoogleIcon,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(widgetForceGoogleIcon = v) } }
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("桌面小部件左右边距：${prefs.widgetHorizontalMarginDp} dp", fontWeight = FontWeight.Medium)
                    Slider(
                        value = prefs.widgetHorizontalMarginDp.toFloat(),
                        onValueChange = { v -> onUpdatePrefs { it.copy(widgetHorizontalMarginDp = v.toInt()) } },
                        valueRange = 0f..24f
                    )
                }
            }
        }

        item { SectionHeader("关于") }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp)
                ) {
                    Text("Sunami Super Search (SSS)", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${BuildConfig.APPLICATION_ID} · v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun ClickSettingRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp)
        ) {
            Text(title, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
