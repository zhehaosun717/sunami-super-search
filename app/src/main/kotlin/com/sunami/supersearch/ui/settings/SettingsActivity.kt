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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunami.supersearch.BuildConfig
import com.sunami.supersearch.SuperSearchApp
import com.sunami.supersearch.data.PresetProviders
import com.sunami.supersearch.data.RegionalPresets
import com.sunami.supersearch.i18n.AppLanguage
import com.sunami.supersearch.i18n.LocalAppStrings
import com.sunami.supersearch.i18n.withConfiguredAppLocale
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.ExternalWakeQueryBehavior
import com.sunami.supersearch.model.FreezerMode
import com.sunami.supersearch.model.SearchProviderEntity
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
        val initialTab = (intent?.getIntExtra(EXTRA_INITIAL_TAB, 0) ?: 0).coerceIn(0, 2)

        setContent {
            val prefs by SuperSearchApp.repo.preferences.collectAsState()
            SuperSearchTheme(darkThemeMode = prefs.darkThemeMode, dynamicColor = prefs.dynamicColor) {
                SettingsScreen(
                    incomingSpUri = incomingSpUri,
                    initialTab = initialTab,
                    onBack = { finish() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_INITIAL_TAB = "extra_initial_tab"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    incomingSpUri: Uri?,
    initialTab: Int = 0,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = SuperSearchApp.repo
    val strings = LocalAppStrings.current

    val prefs by repo.preferences.collectAsState()
    val providers by repo.providers.collectAsState()
    val history by repo.history.collectAsState()
    val pins by repo.pins.collectAsState()
    val activeProvider = remember(providers, prefs.defaultProviderId, prefs.googleFirst) {
        repo.getActiveProvider()
    }

    var selectedTab by remember { mutableIntStateOf(initialTab) }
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
            Toast.makeText(context.withConfiguredAppLocale(), strings.backupParseFailedToast, Toast.LENGTH_LONG).show()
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
                    context.withConfiguredAppLocale(),
                    if (ok) strings.backupExportSuccessToast else strings.backupExportFailedToast,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTopBarTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowBack, contentDescription = strings.actionBack)
                    }
                },
                actions = {
                    if (selectedTab == 0) {
                        IconButton(onClick = { editingProvider = SearchProviderEntity() }) {
                            Icon(AppIcons.Add, contentDescription = strings.cdAddEngine)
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
            val tabTitles = listOf(
                strings.settingsTabEngines,
                strings.settingsTabSearch,
                strings.settingsTabStyle,
            )
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabTitles.forEachIndexed { idx, title ->
                    val isSelected = selectedTab == idx
                    Tab(
                        selected = isSelected,
                        onClick = { selectedTab = idx },
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            text = title,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 13.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 13.dp)
                        )
                    }
                }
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
                        Toast.makeText(context.withConfiguredAppLocale(), strings.historyClearedToast, Toast.LENGTH_SHORT).show()
                    },
                    onOpenAssistSettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
                        }.onFailure {
                            Toast.makeText(context.withConfiguredAppLocale(), strings.assistSettingsUnavailableToast, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenAccessibilitySettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }.onFailure {
                            Toast.makeText(context.withConfiguredAppLocale(), strings.accessibilitySettingsUnavailableToast, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                2 -> AppearanceAndWidgetTab(
                    prefs = prefs,
                    activeProvider = activeProvider,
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
            title = { Text(strings.formatImportEnginesDialogTitle(list.size)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        list.take(6).forEach { p ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        if (list.size > 6) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "+${list.size - 6}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = strings.importEnginesDialogHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val added = repo.importProviders(list, overwrite = false)
                        Toast.makeText(context.withConfiguredAppLocale(), strings.formatImportMergedToast(added), Toast.LENGTH_SHORT).show()
                        pendingImportList = null
                    }
                ) {
                    Text(strings.importMergeButton)
                }
            },
            dismissButton = {
                Row {
                    OutlinedButton(
                        onClick = {
                            val total = repo.importProviders(list, overwrite = true)
                            Toast.makeText(context.withConfiguredAppLocale(), strings.formatImportOverwrittenToast(total), Toast.LENGTH_SHORT).show()
                            pendingImportList = null
                        }
                    ) {
                        Text(strings.importOverwriteButton)
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(onClick = { pendingImportList = null }) {
                        Text(strings.actionCancel)
                    }
                }
            }
        )
    }

    if (showBrowserDialog) {
        val browsers = remember { LauncherHelper.listInstalledBrowsers(context) }
        AlertDialog(
            onDismissRequest = { showBrowserDialog = false },
            title = { Text(strings.targetBrowserDialogTitle) },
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
                        Text(strings.followSystemBrowser, modifier = Modifier.padding(12.dp))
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
                TextButton(onClick = { showBrowserDialog = false }) { Text(strings.actionClose) }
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
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Text(strings.spBackupCardTitle, style = MaterialTheme.typography.titleSmall)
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
                            Text(strings.importSpButton, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = onExportSpClick
                        ) {
                            Icon(AppIcons.FileDownload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.exportSpButton, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = strings.quickLoadPresetTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            onClick = { onPreviewPresetPack(RegionalPresets.MAINLAND_CN_PACK.providers) }
                        ) {
                            Text(strings.presetPackMainlandCn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            onClick = { onPreviewPresetPack(RegionalPresets.GLOBAL_EN_PACK.providers) }
                        ) {
                            Text(strings.presetPackGlobalEn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            onClick = { onPreviewPresetPack(RegionalPresets.JAPAN_PACK.providers) }
                        ) {
                            Text(strings.presetPackJapan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            onClick = { onPreviewPresetPack(RegionalPresets.KOREA_PACK.providers) }
                        ) {
                            Text(strings.presetPackKorea, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            onClick = { onPreviewPresetPack(PresetProviders.USER_DICT_BACKUP_2022) }
                        ) {
                            Text(strings.presetPackMultilingualDicts, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            onClick = { onPreviewPresetPack(PresetProviders.MODERN_EXTRAS) }
                        ) {
                            Text(strings.presetPackModernExtras, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = strings.enginesListSectionHeader,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        itemsIndexed(providers, key = { _, item -> item.id }) { index, item ->
            EngineSemanticListCard(
                provider = item,
                isDefault = item.id == prefs.defaultProviderId,
                isTranslation = item.id == prefs.translationProviderId,
                canMoveUp = index > 0,
                canMoveDown = index < providers.lastIndex,
                onSelectDefault = { onSelectDefault(item.id) },
                onMoveUp = { onMove(index, index - 1) },
                onMoveDown = { onMove(index, index + 1) },
                onEdit = { onEdit(item) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { SectionHeader(strings.sectionCoreInteraction) }

        item {
            SwitchSettingRow(
                title = strings.settingAutoCloseTitle,
                subtitle = strings.settingAutoCloseSubtitle,
                checked = prefs.autoCloseAfterSearch,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(autoCloseAfterSearch = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingEnterFirstTitle,
                subtitle = strings.settingEnterFirstSubtitle,
                checked = prefs.enterActivatesFirstSuggestion,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enterActivatesFirstSuggestion = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingGoogleFirstTitle,
                subtitle = strings.settingGoogleFirstSubtitle,
                checked = prefs.googleFirst,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(googleFirst = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingCustomTabsTitle,
                subtitle = strings.settingCustomTabsSubtitle,
                checked = prefs.useCustomTabs,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(useCustomTabs = v) } }
            )
        }
        item {
            ClickSettingRow(
                title = strings.settingTargetBrowserTitle,
                subtitle = prefs.targetBrowserPackage.ifBlank { strings.followSystemBrowser },
                onClick = onPickBrowser
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingNoKeyboardTitle,
                subtitle = strings.settingNoKeyboardSubtitle,
                checked = prefs.firstScreenNoKeyboard,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(firstScreenNoKeyboard = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingPlayableRecipesTitle,
                subtitle = strings.settingPlayableRecipesSubtitle,
                checked = !prefs.dismissedPlayableRecipes,
                onCheckedChange = { show ->
                    onUpdatePrefs { it.copy(dismissedPlayableRecipes = !show) }
                }
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(strings.settingWakeQueryTitle, fontWeight = FontWeight.Medium)
                    Text(
                        text = strings.settingWakeQuerySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            ExternalWakeQueryBehavior.CLEAR to strings.wakeBehaviorClear,
                            ExternalWakeQueryBehavior.SELECT_ALL to strings.wakeBehaviorSelectAll,
                            ExternalWakeQueryBehavior.KEEP to strings.wakeBehaviorKeep,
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

        item { SectionHeader(strings.sectionSearchSuggestions) }

        item {
            SwitchSettingRow(
                title = strings.settingSmartRouteTitle,
                subtitle = strings.settingSmartRouteSubtitle,
                checked = prefs.enableLocalSmartRoute,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableLocalSmartRoute = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingAppSearchTitle,
                subtitle = strings.settingAppSearchSubtitle,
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
                    Text(strings.settingFreezerTitle, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            FreezerMode.AUTO to strings.freezerModeAuto,
                            FreezerMode.HAIL to strings.freezerModeHail,
                            FreezerMode.ICEBOX to strings.freezerModeIceBox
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
                title = strings.settingTranslationTitle,
                subtitle = strings.settingTranslationSubtitle,
                checked = prefs.enableRealtimeTranslation,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableRealtimeTranslation = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingCalculatorTitle,
                subtitle = strings.settingCalculatorSubtitle,
                checked = prefs.enableCalculator,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableCalculator = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingNetSuggestTitle,
                subtitle = strings.settingNetSuggestSubtitle,
                checked = prefs.enableNetSuggest,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(enableNetSuggest = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingClipboardChipTitle,
                subtitle = strings.settingClipboardChipSubtitle,
                checked = prefs.showClipboardChipOnFocus,
                onCheckedChange = { v -> onUpdatePrefs { it.copy(showClipboardChipOnFocus = v) } }
            )
        }
        item {
            SwitchSettingRow(
                title = strings.settingHistoryTitle,
                subtitle = strings.formatHistorySubtitle(historyCount, pinCount),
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
                Text(strings.formatClearAllHistoryButton(historyCount))
            }
        }

        item { SectionHeader(strings.sectionQuickInvokeAndCapture) }
        item {
            ZeroPopupCaptureVisualCard(
                preferZeroPopup = prefs.preferZeroPopupCapture,
                onTogglePreferZeroPopup = { enabled ->
                    onUpdatePrefs { it.copy(preferZeroPopupCapture = enabled) }
                },
                onOpenAccessibilitySettings = onOpenAccessibilitySettings
            )
        }
        item {
            SystemEntryTrioCard(
                onOpenAssistSettings = onOpenAssistSettings
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceAndWidgetTab(
    prefs: AppPreferences,
    activeProvider: SearchProviderEntity,
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit,
) {
    val strings = LocalAppStrings.current
    val selectedLanguagePref = remember(prefs.appLanguageTag) {
        AppLanguage.fromPreferenceTag(prefs.appLanguageTag)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LiveAppearancePreviewStage(
            prefs = prefs,
            activeProvider = activeProvider,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { SectionHeader(strings.languageSectionTitle) }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(strings.languageSettingTitle, fontWeight = FontWeight.Medium)
                        Text(
                            text = strings.languageSettingSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        val languageOptions = listOf(
                            AppLanguage.SYSTEM to strings.languageFollowSystem,
                            AppLanguage.ZH_CN to strings.languageNameZhCn,
                            AppLanguage.ZH_TW to strings.languageNameZhTw,
                            AppLanguage.EN to strings.languageNameEn,
                            AppLanguage.JA to strings.languageNameJa,
                            AppLanguage.KO to strings.languageNameKo,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            languageOptions.forEach { (langOption, displayLabel) ->
                                FilterChip(
                                    selected = selectedLanguagePref == langOption,
                                    onClick = {
                                        onUpdatePrefs { it.copy(appLanguageTag = langOption.tag) }
                                    },
                                    label = { Text(displayLabel) }
                                )
                            }
                        }
                    }
                }
            }

            item { SectionHeader(strings.sectionThemeAndBar) }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(strings.settingDarkModeTitle, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                0 to strings.darkModeFollowSystem,
                                1 to strings.darkModeAlwaysLight,
                                2 to strings.darkModeAlwaysDark,
                            ).forEach { (mode, label) ->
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
                    title = strings.settingDynamicColorTitle,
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
                        Text(strings.formatCornerRadiusLabel(prefs.cardCornerRadiusDp), fontWeight = FontWeight.Medium)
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
                    title = strings.settingShowScreenSearchBtn,
                    checked = prefs.showScreenSearchButton,
                    onCheckedChange = { v -> onUpdatePrefs { it.copy(showScreenSearchButton = v) } }
                )
            }
            item {
                SwitchSettingRow(
                    title = strings.settingShowQrBtn,
                    checked = prefs.showQrButton,
                    onCheckedChange = { v -> onUpdatePrefs { it.copy(showQrButton = v) } }
                )
            }
            item {
                SwitchSettingRow(
                    title = strings.settingAutoEngineIcon,
                    checked = prefs.autoEngineIcon,
                    onCheckedChange = { v -> onUpdatePrefs { it.copy(autoEngineIcon = v) } }
                )
            }
            item {
                SwitchSettingRow(
                    title = strings.settingHideSearchHint,
                    checked = prefs.hideSearchHint,
                    onCheckedChange = { v -> onUpdatePrefs { it.copy(hideSearchHint = v) } }
                )
            }
            item {
                SwitchSettingRow(
                    title = strings.settingDisableWindowAnimTitle,
                    subtitle = strings.settingDisableWindowAnimSubtitle,
                    checked = prefs.disableOpenExitAnimation,
                    onCheckedChange = { v -> onUpdatePrefs { it.copy(disableOpenExitAnimation = v) } }
                )
            }

            item { SectionHeader(strings.sectionDesktopWidgets) }

            item {
                SwitchSettingRow(
                    title = strings.settingWidgetQrBtn,
                    checked = prefs.widgetShowQr,
                    onCheckedChange = { v -> onUpdatePrefs { it.copy(widgetShowQr = v) } }
                )
            }
            item {
                SwitchSettingRow(
                    title = strings.settingWidgetScreenSearchBtn,
                    checked = prefs.widgetShowScreenSearch,
                    onCheckedChange = { v -> onUpdatePrefs { it.copy(widgetShowScreenSearch = v) } }
                )
            }
            item {
                SwitchSettingRow(
                    title = strings.settingWidgetForceGoogleIcon,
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
                        Text(strings.formatWidgetMarginLabel(prefs.widgetHorizontalMarginDp), fontWeight = FontWeight.Medium)
                        Slider(
                            value = prefs.widgetHorizontalMarginDp.toFloat(),
                            onValueChange = { v -> onUpdatePrefs { it.copy(widgetHorizontalMarginDp = v.toInt()) } },
                            valueRange = 0f..24f
                        )
                    }
                }
            }

            item { SectionHeader(strings.sectionAbout) }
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
    subtitle: String? = null,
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
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
