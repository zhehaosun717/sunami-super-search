package com.sunami.supersearch.i18n

import java.util.Locale

data class LocalizedPlayableRecipe(
    val id: String,
    val keycapPrefix: String? = null,
    val bodyText: String,
    val queryToPopulate: String,
    val swatchArgb: Long? = null,
    val suffixTag: String? = null,
)

/**
 * Compile-time-safe 5-language (`zh-CN`, `zh-TW`, `en`, `ja`, `ko`) UI string contract.
 *
 * Follows Nintendo Switch-menu zero-text-wall discipline:
 * - Short, crisp Settings tab titles that never truncate on narrow phones;
 * - Settings subtitles <= 14 CJK chars / <= 42 English chars;
 * - Zero dashes and zero external dependencies.
 */
interface AppStrings {
    val language: AppLanguage

    // --- Language Selector & Common Actions ---
    val languageSectionTitle: String
    val languageSettingTitle: String
    val languageSettingSubtitle: String
    val languageFollowSystem: String
    val languageNameZhCn: String
    val languageNameZhTw: String
    val languageNameEn: String
    val languageNameJa: String
    val languageNameKo: String

    val actionBack: String
    val actionClose: String
    val actionCancel: String
    val actionSave: String
    val actionDelete: String
    val actionEdit: String
    val actionCopy: String
    val actionCopied: String
    val actionSearch: String
    val actionTranslate: String
    val actionClear: String
    val actionSelectAll: String
    val actionRetry: String
    val actionExpand: String
    val actionCollapse: String
    val actionDismiss: String
    val actionExit: String
    val actionMore: String

    // --- SearchOverlayScreen & Widgets ---
    val searchHintTemplate: String
    val pixelWidgetDatePattern: String
    val cdScreenSearch: String
    val cdQrScanner: String
    val cdMoreAndSettings: String

    val menuSwitchEngine: String
    val menuShowPlayableRecipes: String
    val menuScreenSearchOcr: String
    val menuQrAndImage: String
    val menuSettingsAndBackup: String

    val pureModeBadge: String

    val clipboardOpenLink: String
    val clipboardSearchContent: String
    val clipboardOpenUrlSuggestion: String
    val clipboardSearchTextSuggestion: String
    val cdFillIntoSearchBar: String
    val cdFillIntoInput: String
    val cdExecuteSmartRoute: String
    val smartRouteDirectBadge: String

    val pinAddedToast: String
    val pinAlreadyExistsToast: String
    val pinAction: String
    val pinnedStateLabel: String
    val unpinnedAppToast: String
    val unpinnedTextToastTemplate: String
    val deleteHistoryItem: String
    val copiedToastTemplate: String
    val copiedPlainToast: String

    val quickTagSearchWithTemplate: String
    val providerSwitchHeaderTemplate: String
    val directOpenUrlLabel: String
    val appFrozenTapToUnfreeze: String
    val appFrozenShort: String
    val cdAppActions: String
    val expandAllAppsTemplate: String

    val appFrozenOrDisabledSuffix: String
    val unfreezeAndLaunchViaHail: String
    val freezeViaHail: String
    val unfreezeAndLaunchViaIceBox: String
    val systemAppInfo: String

    // --- EngineSwitcherCard & ProviderEditorDialog ---
    val engineSwitcherTitle: String
    val engineSwitcherSubtitle: String
    val cdAddEngine: String
    val cdEngineAndSettings: String
    val currentEngineBadge: String

    val editEngineTitle: String
    val addEngineTitle: String
    val engineNameLabel: String
    val engineUrlLabel: String
    val engineUrlPlaceholder: String
    val extractedKeywordConvertTemplate: String
    val enginePreviewSampleWord: String
    val enginePreviewQueryTemplate: String
    val quickTagsLabel: String
    val quickTagsPlaceholder: String
    val autoKeycapLabel: String
    val previewKeycapLabel: String
    val setAsDefaultTranslationEngine: String
    val nameAndUrlRequiredToast: String

    // --- LauncherHelper Fallbacks & LocalIntentRouter Titles ---
    val noAppForSchemeToastTemplate: String
    val cannotOpenLinkToastTemplate: String
    val frozenAppNoFreezerToast: String
    val invalidLinkToastTemplate: String
    val targetAppFrozenWakingToast: String
    val browserFrozenWakingToast: String
    val browserFrozenManualUnfreezeToast: String
    val noAvailableBrowserToast: String

    val routeInstantConversion: String
    val routeInstantFxEstimate: String
    val routeInstantUnitConversion: String
    val routeOpenVideoInTemplate: String
    val routeTrackWaybillWithTemplate: String
    val routeSearchProductOnTemplate: String
    val routeSearchOnTemplate: String
    val routeDirectExtractedLink: String
    val routeLookupJpWithTemplate: String
    val routeLookupKrWithTemplate: String
    val routeLookupRuWithTemplate: String
    val routeLookupEnWithTemplate: String
    val routeUnfreezeAndLaunchTemplate: String
    val routeLaunchAppTemplate: String

    // --- PlayableRecipesStrip & PullThresholdGauge ---
    val tapToTryLabel: String
    val tryShortLabel: String
    val cdHidePlayableStrip: String
    val playableRecipes: List<LocalizedPlayableRecipe>

    val pullToRestoreSuggestions: String
    val pullToHideSuggestions: String
    val releaseToTogglePureMode: String
    val releaseToDismissOverlay: String

    // --- InlineMicroVisCards & Direct-Answer Cards ---
    val cdCopyResult: String

    val colorCardHeader: String
    val colorHslLightnessTemplate: String
    val colorWcagLuminanceTemplate: String
    val colorOnWhiteBg: String
    val colorOnBlackBg: String
    val wcagLowContrastBadge: String

    val timestampHeaderMsTemplate: String
    val timestampHeaderSecTemplate: String
    val timestampLocalPill: String
    val timestampDayProgressTemplate: String
    val timeJustNow: String
    val timeMinutesAgoTemplate: String
    val timeMinutesLaterTemplate: String
    val timeHoursAgoTemplate: String
    val timeHoursLaterTemplate: String
    val timeDaysAgoTemplate: String
    val timeDaysLaterTemplate: String
    val timeYearsAgoTemplate: String
    val timeYearsLaterTemplate: String

    val convHeaderTemperature: String
    val convHeaderCurrency: String
    val convHeaderStorage: String
    val convHeaderLength: String
    val convHeaderMass: String
    val convHeaderVolume: String
    val convScaleUnitLabelTemplate: String
    val convOfflineRateSuffix: String
    val convTempRefAnchorsNote: String
    val convTempAnchorAbsoluteZero: String
    val convTempAnchorFreezing: String
    val convTempAnchorBody: String
    val convTempAnchorBoiling: String
    val convTempAnchorBaking: String
    val convTempSyncRefTemplate: String
    val convStorageBaseTick: String
    val cdCopyConversion: String

    val plotUndefinedAtXTemplate: String
    val plotRootBadge: String
    val plotExtremumBadge: String
    val plotScrubSnapHint: String
    val plotScrubExploreHint: String
    val cdCopyCoordinates: String

    val dayPhaseDawn: String
    val dayPhaseDaylight: String
    val dayPhaseDusk: String
    val dayPhaseNight: String
    val dayToday: String
    val dayYesterday: String
    val dayTomorrow: String
    val worldSameOffsetTemplate: String
    val worldLocalDeviceClockTemplate: String
    val worldLocalDeviceClockWithDayTemplate: String
    val cdCopyWorldTime: String

    val cdCopyDefinition: String
    val cdPronounceWord: String
    val googleTranslateLabel: String
    val dictionaryMeaningLabel: String

    // --- SettingsActivity, SettingsVisualGuides, & LiveAppearancePreview ---
    val settingsTopBarTitle: String
    val settingsTabEngines: String
    val settingsTabSearch: String
    val settingsTabStyle: String

    val backupParseFailedToast: String
    val backupExportSuccessToast: String
    val backupExportFailedToast: String
    val importEnginesDialogTitleTemplate: String
    val importEnginesDialogHint: String
    val importMergeButton: String
    val importOverwriteButton: String
    val importMergedToastTemplate: String
    val importOverwrittenToastTemplate: String
    val targetBrowserDialogTitle: String
    val followSystemBrowser: String

    val spBackupCardTitle: String
    val importSpButton: String
    val exportSpButton: String
    val quickLoadPresetTitle: String
    val presetPackRegionalRecommended: String
    val presetPackMainlandCn: String
    val presetPackGlobalEn: String
    val presetPackJapan: String
    val presetPackKorea: String
    val presetPackDailyDeepLinks: String
    val presetPackMultilingualDicts: String
    val presetPackFullDefaults: String
    val presetPackModernExtras: String
    val enginesListSectionHeader: String
    val engineRoleDefault: String
    val engineRoleTranslation: String
    val engineKindAppDeepLink: String
    val engineKindDictionary: String
    val engineKindWeb: String
    val cdMoveUp: String
    val cdMoveDown: String

    val sectionCoreInteraction: String
    val settingAutoCloseTitle: String
    val settingAutoCloseSubtitle: String
    val settingEnterFirstTitle: String
    val settingEnterFirstSubtitle: String
    val settingGoogleFirstTitle: String
    val settingGoogleFirstSubtitle: String
    val settingCustomTabsTitle: String
    val settingCustomTabsSubtitle: String
    val settingTargetBrowserTitle: String
    val settingNoKeyboardTitle: String
    val settingNoKeyboardSubtitle: String
    val settingPlayableRecipesTitle: String
    val settingPlayableRecipesSubtitle: String
    val settingWakeQueryTitle: String
    val settingWakeQuerySubtitle: String
    val wakeBehaviorClear: String
    val wakeBehaviorSelectAll: String
    val wakeBehaviorKeep: String

    val sectionSearchSuggestions: String
    val settingSmartRouteTitle: String
    val settingSmartRouteSubtitle: String
    val settingAppSearchTitle: String
    val settingAppSearchSubtitle: String
    val settingFreezerTitle: String
    val freezerModeAuto: String
    val freezerModeHail: String
    val freezerModeIceBox: String
    val settingTranslationTitle: String
    val settingTranslationSubtitle: String
    val settingCalculatorTitle: String
    val settingCalculatorSubtitle: String
    val settingNetSuggestTitle: String
    val settingNetSuggestSubtitle: String
    val settingClipboardChipTitle: String
    val settingClipboardChipSubtitle: String
    val settingHistoryTitle: String
    val settingHistorySubtitleTemplate: String
    val clearAllHistoryButtonTemplate: String
    val historyClearedToast: String
    val assistSettingsUnavailableToast: String
    val accessibilitySettingsUnavailableToast: String

    val sectionQuickInvokeAndCapture: String
    val zeroPopupTitle: String
    val zeroPopupStatusPaused: String
    val zeroPopupStatusBinding: String
    val zeroPopupStatusTwoSteps: String
    val zeroPopupReadyBadge: String
    val zeroPopupCollapseGuide: String
    val zeroPopupExpandGuide: String
    val zeroPopupStep1Title: String
    val zeroPopupStep1Button: String
    val zeroPopupStep2Title: String
    val zeroPopupStep2Button: String
    val zeroPopupPrivacyBadge: String

    val systemEntryCardTitle: String
    val entryTileHomeTitle: String
    val entryTileHomeBadge: String
    val entryTileSelectionTitle: String
    val entryTileSelectionBadge: String
    val entryTileQsTitle: String
    val entryTileQsBadge: String

    val previewStageTitle: String
    val previewModeOverlay: String
    val previewModeWidgets: String
    val previewDarkLabel: String
    val previewLightLabel: String
    val previewDynamicColorLabel: String
    val previewCoralColorLabel: String
    val previewOverlayReadoutTemplate: String
    val previewPixelFixedMarginTemplate: String
    val previewWidgetMarginReadoutTemplate: String
    val previewSharedRadiusNoteTemplate: String
    val previewZeroMsInstant: String
    val previewSmoothTransition: String

    val widgetVariantTranslucent: String
    val widgetVariantRoundLight: String
    val widgetVariantRoundDark: String
    val widgetVariantClassic: String
    val widgetVariantPixel: String

    val sectionThemeAndBar: String
    val settingDarkModeTitle: String
    val darkModeFollowSystem: String
    val darkModeAlwaysLight: String
    val darkModeAlwaysDark: String
    val settingDynamicColorTitle: String
    val settingCornerRadiusTemplate: String
    val settingShowScreenSearchBtn: String
    val settingShowQrBtn: String
    val settingAutoEngineIcon: String
    val settingHideSearchHint: String
    val settingDisableWindowAnimTitle: String
    val settingDisableWindowAnimSubtitle: String

    val sectionDesktopWidgets: String
    val settingWidgetQrBtn: String
    val settingWidgetScreenSearchBtn: String
    val settingWidgetForceGoogleIcon: String
    val settingWidgetMarginTemplate: String
    val sectionAbout: String

    // --- ScreenSearchActivity & QrScanActivity ---
    val screenModeFocus: String
    val screenModeAllBoxes: String
    val screenModeHeatmap: String
    val screenSegmentCountTemplate: String
    val cdPickPhotoOcr: String
    val cdRecaptureScreen: String
    val cdCapturedScreenImage: String
    val ocrRecognizingLabel: String
    val ocrNoTextFoundToast: String
    val capturePermissionDeniedToast: String
    val cannotDecodeImageToast: String
    val screenCopiedPrefixTemplate: String

    val xrayTopCutoffBadge: String
    val xrayBottomCutoffBadge: String
    val xraySuppressedCallout: String
    val xrayDashedLegend: String
    val xrayDimEntity: String
    val xrayDimScript: String
    val xrayDimGaussian: String
    val xrayDimTypography: String
    val focusCardTitleHeatmap: String
    val focusCardTitleRecommend: String
    val focusCardStatsTemplate: String
    val focusEmptyTapAnyBoxHint: String
    val cdSegmentEdit: String

    val segmentSheetTitle: String
    val segmentSwitchToPhrase: String
    val segmentSwitchToChar: String
    val segmentSmartEntityHeader: String
    val segmentCombinedTextFieldLabel: String
    val entityUrl: String
    val entityDeepLink: String
    val entityEmail: String
    val entityPhone: String
    val entityTrackingCode: String
    val entityVersionOrIp: String
    val entityAddress: String

    val qrScreenTitle: String
    val qrCameraPermissionPrompt: String
    val qrGrantCameraButton: String
    val qrPickFromAlbumButton: String
    val qrTorchOff: String
    val qrTorchOn: String
    val qrSelectImageButton: String
    val qrNoBarcodeSheetTitle: String
    val qrNoBarcodeSheetBody: String
    val qrRunOfflineOcrButton: String
    val qrContinueScanningButton: String
    val qrDetectedLinkTitle: String
    val qrDetectedResultTitle: String
    val cdSwitchToOcr: String
    val qrOpenLinkButton: String
    val qrGoSearchButton: String

    // --- Ergonomic Formatting Helpers ---

    fun formatSearchWithEngine(engineName: String): String =
        String.format(Locale.ROOT, searchHintTemplate, engineName)

    fun formatUnpinnedTextToast(value: String): String =
        String.format(Locale.ROOT, unpinnedTextToastTemplate, value)

    fun formatCopiedToast(value: String): String =
        String.format(Locale.ROOT, copiedToastTemplate, value)

    fun formatQuickTagSearchWith(engineName: String): String =
        String.format(Locale.ROOT, quickTagSearchWithTemplate, engineName)

    fun formatProviderSwitchHeader(keyword: String): String =
        String.format(Locale.ROOT, providerSwitchHeaderTemplate, keyword)

    fun formatExpandAllApps(count: Int): String =
        String.format(Locale.ROOT, expandAllAppsTemplate, count)

    fun formatExtractedKeywordConvert(keywordShort: String): String =
        String.format(Locale.ROOT, extractedKeywordConvertTemplate, keywordShort)

    fun formatEnginePreviewQuery(sampleWord: String, previewTarget: String): String =
        String.format(Locale.ROOT, enginePreviewQueryTemplate, sampleWord, previewTarget)

    fun formatHistorySubtitle(historyCount: Int, pinCount: Int): String =
        String.format(Locale.ROOT, settingHistorySubtitleTemplate, historyCount, pinCount)

    fun formatClearAllHistoryButton(historyCount: Int): String =
        String.format(Locale.ROOT, clearAllHistoryButtonTemplate, historyCount)

    fun formatImportEnginesDialogTitle(count: Int): String =
        String.format(Locale.ROOT, importEnginesDialogTitleTemplate, count)

    fun formatImportMergedToast(added: Int): String =
        String.format(Locale.ROOT, importMergedToastTemplate, added)

    fun formatImportOverwrittenToast(total: Int): String =
        String.format(Locale.ROOT, importOverwrittenToastTemplate, total)

    fun formatCornerRadiusLabel(dpVal: Int): String =
        String.format(Locale.ROOT, settingCornerRadiusTemplate, dpVal)

    fun formatWidgetMarginLabel(dpVal: Int): String =
        String.format(Locale.ROOT, settingWidgetMarginTemplate, dpVal)

    fun formatScreenSegmentCount(boxCount: Int): String =
        String.format(Locale.ROOT, screenSegmentCountTemplate, boxCount)

    fun formatFocusCardStats(suppressedCount: Int, totalCount: Int, elapsedMsText: String): String =
        String.format(Locale.ROOT, focusCardStatsTemplate, suppressedCount, totalCount, elapsedMsText)

    /**
     * Exposes every Settings subtitle field as `(fieldName, value)` pairs for Switch-menu
     * zero-text-wall length verification (`<= 14` CJK chars / `<= 42` EN chars).
     */
    fun settingsSubtitleEntries(): List<Pair<String, String>> = listOf(
        "languageSettingSubtitle" to languageSettingSubtitle,
        "followSystemBrowser" to followSystemBrowser,
        "settingAutoCloseSubtitle" to settingAutoCloseSubtitle,
        "settingEnterFirstSubtitle" to settingEnterFirstSubtitle,
        "settingGoogleFirstSubtitle" to settingGoogleFirstSubtitle,
        "settingCustomTabsSubtitle" to settingCustomTabsSubtitle,
        "settingNoKeyboardSubtitle" to settingNoKeyboardSubtitle,
        "settingPlayableRecipesSubtitle" to settingPlayableRecipesSubtitle,
        "settingWakeQuerySubtitle" to settingWakeQuerySubtitle,
        "settingSmartRouteSubtitle" to settingSmartRouteSubtitle,
        "settingAppSearchSubtitle" to settingAppSearchSubtitle,
        "settingTranslationSubtitle" to settingTranslationSubtitle,
        "settingCalculatorSubtitle" to settingCalculatorSubtitle,
        "settingNetSuggestSubtitle" to settingNetSuggestSubtitle,
        "settingClipboardChipSubtitle" to settingClipboardChipSubtitle,
        "settingHistorySubtitleSample" to formatHistorySubtitle(12, 4),
        "zeroPopupStatusPaused" to zeroPopupStatusPaused,
        "zeroPopupStatusBinding" to zeroPopupStatusBinding,
        "zeroPopupStatusTwoSteps" to zeroPopupStatusTwoSteps,
        "zeroPopupPrivacyBadge" to zeroPopupPrivacyBadge,
        "settingDisableWindowAnimSubtitle" to settingDisableWindowAnimSubtitle,
    )
}
