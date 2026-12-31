package com.sunami.supersearch.ui.settings

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sunami.supersearch.i18n.AppStrings
import com.sunami.supersearch.i18n.LocalAppStrings
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.service.ScreenSearchAccessibilityService
import com.sunami.supersearch.ui.search.EngineIconBadge
import com.sunami.supersearch.ui.theme.AppIcons
import com.sunami.supersearch.util.LauncherHelper
import com.sunami.supersearch.util.PinyinHelper
import java.util.Locale

enum class EngineSemanticKind(val label: String) {
    APP_DEEPLINK("App 直达"),
    DICTIONARY("词典"),
    WEB("网页");

    fun localizedLabel(strings: AppStrings): String = when (this) {
        APP_DEEPLINK -> strings.engineKindAppDeepLink
        DICTIONARY -> strings.engineKindDictionary
        WEB -> strings.engineKindWeb
    }
}

private val DICTIONARY_DOMAIN_MARKERS = listOf(
    "iciba.com",
    "collinsdictionary.com",
    "dictionary.cambridge.org",
    "cambridge.org/dictionary",
    "weblio.jp",
    "dictionary.goo.ne.jp",
    "dict.naver.com",
    "bkrs.info",
    "jisho.org",
    "youdao.com",
    "eudic.net",
    "merriam-webster.com",
    "oxfordlearnersdictionaries.com",
    "dict.",
    "dictionary.",
)

private val DICTIONARY_NAME_MARKERS = listOf(
    "词霸",
    "词典",
    "詞典",
    "字典",
    "辞書",
    "사전",
    "collins",
    "cambridge",
    "weblio",
    "goo ",
    "naver",
    "bkrs",
    "jisho",
    "有道",
    "翻译",
)

/**
 * Classifies a [SearchProviderEntity] into `App 直达`, `词典`, or `网页` so users see semantic kind
 * badges rather than raw technical `%s` URL strings in the engine list.
 */
fun classifyEngineSemanticKind(provider: SearchProviderEntity): EngineSemanticKind {
    val rawUrl = provider.url.trim()
    val schemeSep = rawUrl.indexOf("://")
    if (schemeSep > 0) {
        val scheme = rawUrl.substring(0, schemeSep).lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") {
            return EngineSemanticKind.APP_DEEPLINK
        }
    } else if (rawUrl.startsWith("intent:", ignoreCase = true)) {
        return EngineSemanticKind.APP_DEEPLINK
    }

    val lowerUrl = rawUrl.lowercase(Locale.ROOT)
    val lowerName = provider.name.lowercase(Locale.ROOT)
    if (DICTIONARY_DOMAIN_MARKERS.any { lowerUrl.contains(it) } ||
        DICTIONARY_NAME_MARKERS.any { lowerName.contains(it) }
    ) {
        return EngineSemanticKind.DICTIONARY
    }
    return EngineSemanticKind.WEB
}

/**
 * Extracts clean quick-tag tokens for keycap display, optionally falling back to Pinyin initials
 * when [rawTags] is blank and [fallbackName] is provided.
 */
fun parseProviderTagTokens(
    rawTags: String,
    fallbackName: String = "",
    maxTokens: Int = 5,
): List<String> {
    val explicit = rawTags
        .split(Regex("[\\s,;，；]+"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
    if (explicit.isNotEmpty()) return explicit.take(maxTokens)
    if (fallbackName.isBlank()) return emptyList()
    return PinyinHelper.generateDefaultTag(fallbackName)
        .split(' ')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(maxTokens)
}

/**
 * Physical controller-style keycap badge with subtle top inner sheen and 2 dp bottom bevel lip.
 */
@Composable
fun TactileKeycapBadge(
    tag: String,
    accentColor: Color? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val faceColor = when {
        accentColor != null -> accentColor.copy(alpha = if (isDark) 0.24f else 0.14f)
        isDark -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surface
    }
    val rimColor = when {
        accentColor != null -> accentColor.copy(alpha = if (isDark) 0.56f else 0.42f)
        isDark -> Color.Black.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.92f)
    }
    val borderStrokeColor = when {
        accentColor != null -> accentColor.copy(alpha = if (isDark) 0.46f else 0.34f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.55f else 0.72f)
    }
    val textColor = accentColor ?: MaterialTheme.colorScheme.onSurface

    val cornerDp = if (compact) 5.dp else 6.dp
    val bevelDp = if (compact) 1.6.dp else 2.dp

    Box(
        modifier = modifier
            .drawBehind {
                val r = cornerDp.toPx()
                val bevelPx = bevelDp.toPx()
                // Bottom physical keycap bevel base
                drawRoundRect(
                    color = rimColor,
                    topLeft = Offset(0f, bevelPx),
                    size = Size(size.width, (size.height - bevelPx).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(r, r),
                )
                // Main raised keycap top face
                drawRoundRect(
                    color = faceColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, (size.height - bevelPx).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(r, r),
                )
                // Crisp keycap outline
                drawRoundRect(
                    color = borderStrokeColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, (size.height - bevelPx).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            .padding(
                start = if (compact) 5.5.dp else 6.5.dp,
                end = if (compact) 5.5.dp else 6.5.dp,
                top = if (compact) 1.5.dp else 2.dp,
                bottom = if (compact) 3.dp else 4.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tag,
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 10.5.sp else 11.5.sp,
                fontFeatureSettings = "tnum",
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
fun SemanticKindBadge(
    kind: EngineSemanticKind,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val (bg, fg) = when (kind) {
        EngineSemanticKind.APP_DEEPLINK ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        EngineSemanticKind.DICTIONARY ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        EngineSemanticKind.WEB ->
            MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        modifier = modifier,
    ) {
        Text(
            text = kind.localizedLabel(strings),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
        )
    }
}

@Composable
private fun EngineRolePill(
    label: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
        )
    }
}

/**
 * Semantic engine card for `EnginesAndBackupTab`: hides raw technical `%s` URLs and displays
 * Engine Icon + Name + Role Pills (`默认`/`翻译`) + Semantic Kind (`App 直达`/`词典`/`网页`) + Keycap Tags.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngineSemanticListCard(
    provider: SearchProviderEntity,
    isDefault: Boolean,
    isTranslation: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onSelectDefault: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    val kind = remember(provider.url, provider.name) { classifyEngineSemanticKind(provider) }
    val tagTokens = remember(provider.tags, provider.name) {
        parseProviderTagTokens(provider.tags, fallbackName = provider.name, maxTokens = 4)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDefault) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = if (isDefault) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onSelectDefault()
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EngineIconBadge(provider = provider, autoEngineIcon = true)
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = provider.name,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isDefault) {
                        EngineRolePill(
                            label = strings.engineRoleDefault,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    if (isTranslation) {
                        EngineRolePill(
                            label = strings.engineRoleTranslation,
                            containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                            contentColor = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    SemanticKindBadge(kind = kind)
                }

                if (tagTokens.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tagTokens.forEach { tok ->
                            TactileKeycapBadge(tag = tok, compact = true)
                        }
                    }
                }
            }

            IconButton(
                enabled = canMoveUp,
                onClick = onMoveUp,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(AppIcons.ArrowUpward, contentDescription = strings.cdMoveUp, modifier = Modifier.size(17.dp))
            }
            IconButton(
                enabled = canMoveDown,
                onClick = onMoveDown,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(AppIcons.ArrowDownward, contentDescription = strings.cdMoveDown, modifier = Modifier.size(17.dp))
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(AppIcons.Edit, contentDescription = strings.actionEdit, modifier = Modifier.size(17.dp))
            }
        }
    }
}

/**
 * Nintendo Switch-style 2-Step `Canvas` Micro-Wireframe Card replacing the 178+ char wall of prose
 * for Zero-Popup Screen Capture (`ScreenSearchAccessibilityService`).
 *
 * Automatically collapses into a clean single-row ready badge (`已就绪 · 0 弹窗秒截`) with an optional
 * `"展开引导图"` chevron when `isConnected && preferZeroPopup` is already active.
 */
@Composable
fun ZeroPopupCaptureVisualCard(
    preferZeroPopup: Boolean,
    onTogglePreferZeroPopup: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalAppStrings.current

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

    val isReadyActive = isConnected && preferZeroPopup
    var manualExpandGuide by remember { mutableStateOf(false) }
    val showGuidePanels = !isReadyActive || manualExpandGuide

    val chevronRot by animateFloatAsState(
        targetValue = if (manualExpandGuide) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 1800f,
        ),
        label = "guideChevronRot",
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Switch Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.zeroPopupTitle,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (!isReadyActive) {
                        val subStatus = when {
                            isConnected && !preferZeroPopup -> strings.zeroPopupStatusPaused
                            isEnabledInSettings -> strings.zeroPopupStatusBinding
                            else -> strings.zeroPopupStatusTwoSteps
                        }
                        Text(
                            text = subStatus,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = preferZeroPopup,
                    onCheckedChange = { enabled ->
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onTogglePreferZeroPopup(enabled)
                    },
                )
            }

            // Collapsed Ready Strip when `isConnected && preferZeroPopup`
            if (isReadyActive) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            manualExpandGuide = !manualExpandGuide
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CheckmarkBadgeDot(
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = strings.zeroPopupReadyBadge,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (manualExpandGuide) strings.zeroPopupCollapseGuide else strings.zeroPopupExpandGuide,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(3.dp))
                            Icon(
                                imageVector = AppIcons.ArrowDownward,
                                contentDescription = strings.zeroPopupExpandGuide,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(14.dp)
                                    .rotate(chevronRot),
                            )
                        }
                    }
                }
            }

            // 2-Step Canvas Micro-Wireframe Panels
            AnimatedVisibility(
                visible = showGuidePanels,
                enter = fadeIn(tween(110)) + expandVertically(tween(130)),
                exit = fadeOut(tween(90)) + shrinkVertically(tween(110)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Panel 1: App Info -> Top-Right 3-dot Menu -> Unlock Restricted Settings
                    StepWireframePanel(
                        stepNumber = "1",
                        stepTitle = strings.zeroPopupStep1Title,
                        isCompleted = isConnected || isEnabledInSettings,
                        buttonLabel = strings.zeroPopupStep1Button,
                        emphasizePrimaryButton = !isConnected && !isEnabledInSettings,
                        onButtonClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            LauncherHelper.openAppDetails(context, context.packageName)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        AppInfoUnlockMicroWireframe(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp),
                        )
                    }

                    // Panel 2: Accessibility Service Toggle -> ON
                    StepWireframePanel(
                        stepNumber = "2",
                        stepTitle = strings.zeroPopupStep2Title,
                        isCompleted = isConnected,
                        buttonLabel = strings.zeroPopupStep2Button,
                        emphasizePrimaryButton = !isConnected,
                        onButtonClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onOpenAccessibilitySettings()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        AccessibilityToggleMicroWireframe(
                            isConnected = isConnected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp),
                        )
                    }
                }
            }

            // Bottom Compact Privacy Shield Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
            ) {
                PrivacyShieldGlyph(
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = strings.zeroPopupPrivacyBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StepWireframePanel(
    stepNumber: String,
    stepTitle: String,
    isCompleted: Boolean,
    buttonLabel: String,
    emphasizePrimaryButton: Boolean,
    onButtonClick: () -> Unit,
    modifier: Modifier = Modifier,
    wireframe: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCompleted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            },
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(17.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stepNumber,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stepTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (isCompleted) {
                    CheckmarkBadgeDot(
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            wireframe()

            if (emphasizePrimaryButton) {
                Button(
                    onClick = onButtonClick,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                ) {
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onButtonClick,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                ) {
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Miniature `Canvas` wireframe of Android App Info highlighting top-right `⋮` menu + unlock pill.
 */
@Composable
private fun AppInfoUnlockMicroWireframe(modifier: Modifier = Modifier) {
    val frameBg = MaterialTheme.colorScheme.surface
    val lineMuted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    val accent = MaterialTheme.colorScheme.primary
    val menuCardBg = MaterialTheme.colorScheme.primaryContainer
    val onMenuAccent = MaterialTheme.colorScheme.onPrimaryContainer

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(frameBg)
            .border(1.dp, lineMuted, RoundedCornerShape(8.dp)),
    ) {
        val w = size.width
        val h = size.height

        // Mini App Info header icon + two skeleton bars on top-left
        val pad = 7.dp.toPx()
        val iconSz = 12.dp.toPx()
        drawRoundRect(
            color = accent.copy(alpha = 0.22f),
            topLeft = Offset(pad, pad),
            size = Size(iconSz, iconSz),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )
        drawRoundRect(
            color = lineMuted,
            topLeft = Offset(pad + iconSz + 5.dp.toPx(), pad + 1.5.dp.toPx()),
            size = Size((w * 0.34f).coerceAtLeast(12f), 3.5.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
        drawRoundRect(
            color = lineMuted.copy(alpha = 0.16f),
            topLeft = Offset(pad + iconSz + 5.dp.toPx(), pad + 7.5.dp.toPx()),
            size = Size((w * 0.22f).coerceAtLeast(8f), 2.8.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )

        // Highlighted top-right `⋮` 3-dot circle
        val menuCenterX = w - 12.dp.toPx()
        val menuCenterY = pad + iconSz * 0.5f
        drawCircle(
            color = accent.copy(alpha = 0.18f),
            radius = 8.5.dp.toPx(),
            center = Offset(menuCenterX, menuCenterY),
        )
        drawCircle(
            color = accent,
            radius = 8.5.dp.toPx(),
            center = Offset(menuCenterX, menuCenterY),
            style = Stroke(width = 1.2.dp.toPx()),
        )
        val dotR = 1.25.dp.toPx()
        val dotGap = 3.1.dp.toPx()
        for (dy in listOf(-dotGap, 0f, dotGap)) {
            drawCircle(
                color = accent,
                radius = dotR,
                center = Offset(menuCenterX, menuCenterY + dy),
            )
        }

        // Popover unlock pill anchored under top-right `⋮`
        val pillW = (w * 0.66f).coerceAtMost(w - 14.dp.toPx())
        val pillH = 18.dp.toPx()
        val pillLeft = w - pillW - 6.dp.toPx()
        val pillTop = h - pillH - 6.dp.toPx()
        drawRoundRect(
            color = menuCardBg,
            topLeft = Offset(pillLeft, pillTop),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.55f),
            topLeft = Offset(pillLeft, pillTop),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )

        // Mini open-padlock icon + unlock bar inside pill
        val lockX = pillLeft + 7.dp.toPx()
        val lockY = pillTop + pillH * 0.5f
        drawRoundRect(
            color = onMenuAccent,
            topLeft = Offset(lockX, lockY - 1.dp.toPx()),
            size = Size(6.dp.toPx(), 5.dp.toPx()),
            cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
        )
        drawArc(
            color = onMenuAccent,
            startAngle = 180f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(lockX + 0.8.dp.toPx(), lockY - 5.2.dp.toPx()),
            size = Size(4.6.dp.toPx(), 5.2.dp.toPx()),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
        )
        drawRoundRect(
            color = onMenuAccent.copy(alpha = 0.82f),
            topLeft = Offset(lockX + 9.5.dp.toPx(), lockY - 1.8.dp.toPx()),
            size = Size((pillW - 21.dp.toPx()).coerceAtLeast(8f), 3.6.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
    }
}

/**
 * Miniature `Canvas` wireframe of Android Accessibility Toggle turning ON with live checkmark state.
 */
@Composable
private fun AccessibilityToggleMicroWireframe(
    isConnected: Boolean,
    modifier: Modifier = Modifier,
) {
    val frameBg = MaterialTheme.colorScheme.surface
    val lineMuted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    val activeTrack = if (isConnected) Color(0xFF2E9B5F) else MaterialTheme.colorScheme.primary
    val rowFill = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(frameBg)
            .border(1.dp, lineMuted, RoundedCornerShape(8.dp)),
    ) {
        val w = size.width
        val h = size.height

        // Inner settings row card
        val rowPadX = 6.dp.toPx()
        val rowH = 30.dp.toPx()
        val rowTop = (h - rowH) * 0.5f
        drawRoundRect(
            color = rowFill,
            topLeft = Offset(rowPadX, rowTop),
            size = Size(w - rowPadX * 2f, rowH),
            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
        )

        // Left SSS service dot + 2 label bars
        val dotX = rowPadX + 9.dp.toPx()
        val centerY = h * 0.5f
        drawCircle(
            color = activeTrack.copy(alpha = 0.24f),
            radius = 5.dp.toPx(),
            center = Offset(dotX, centerY),
        )
        drawCircle(
            color = activeTrack,
            radius = 2.4.dp.toPx(),
            center = Offset(dotX, centerY),
        )

        val textStart = dotX + 8.dp.toPx()
        val switchW = 30.dp.toPx()
        val switchH = 16.dp.toPx()
        val switchLeft = w - rowPadX - switchW - 7.dp.toPx()
        val availBarW = (switchLeft - textStart - 6.dp.toPx()).coerceAtLeast(10f)

        drawRoundRect(
            color = activeTrack.copy(alpha = 0.72f),
            topLeft = Offset(textStart, centerY - 4.5.dp.toPx()),
            size = Size(availBarW * 0.85f, 3.6.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
        drawRoundRect(
            color = lineMuted,
            topLeft = Offset(textStart, centerY + 1.8.dp.toPx()),
            size = Size(availBarW * 0.56f, 2.8.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )

        // Switch Track (ON position highlighted)
        val switchTop = centerY - switchH * 0.5f
        drawRoundRect(
            color = activeTrack,
            topLeft = Offset(switchLeft, switchTop),
            size = Size(switchW, switchH),
            cornerRadius = CornerRadius(switchH * 0.5f, switchH * 0.5f),
        )

        // Switch Thumb on right (ON)
        val thumbR = (switchH * 0.5f) - 2.2.dp.toPx()
        val thumbCx = switchLeft + switchW - (switchH * 0.5f)
        drawCircle(
            color = Color.White,
            radius = thumbR,
            center = Offset(thumbCx, centerY),
        )

        // Crisp checkmark inside thumb
        val ck = Path().apply {
            moveTo(thumbCx - thumbR * 0.45f, centerY + 0.2.dp.toPx())
            lineTo(thumbCx - thumbR * 0.10f, centerY + thumbR * 0.38f)
            lineTo(thumbCx + thumbR * 0.48f, centerY - thumbR * 0.36f)
        }
        drawPath(
            path = ck,
            color = activeTrack,
            style = Stroke(
                width = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/**
 * 3-tile visual diagram card replacing the 68-character prose row for system invocation entry points:
 * `长按 Home 助理` (clickable -> `ACTION_VOICE_INPUT_SETTINGS`) | `选中文字 · SSS` | `控制中心双磁贴`.
 */
@Composable
fun SystemEntryTrioCard(
    onOpenAssistSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text(
                text = strings.systemEntryCardTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Tile 1: Long-Press Home Digital Assistant (Clickable -> System Voice/Assist Settings)
                EntryDiagramTile(
                    title = strings.entryTileHomeTitle,
                    badgeText = strings.entryTileHomeBadge,
                    accentColor = accent,
                    isInteractive = true,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onOpenAssistSettings()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                    ) {
                        val cx = size.width * 0.5f
                        val barY = size.height - 8.dp.toPx()
                        // Phone bottom frame line
                        drawRoundRect(
                            color = accent.copy(alpha = 0.16f),
                            topLeft = Offset(size.width * 0.14f, 5.dp.toPx()),
                            size = Size(size.width * 0.72f, size.height - 9.dp.toPx()),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                        // Long-press concentric ripples
                        drawCircle(
                            color = accent.copy(alpha = 0.22f),
                            radius = 12.dp.toPx(),
                            center = Offset(cx, barY - 4.dp.toPx()),
                        )
                        drawCircle(
                            color = accent.copy(alpha = 0.42f),
                            radius = 7.dp.toPx(),
                            center = Offset(cx, barY - 4.dp.toPx()),
                            style = Stroke(width = 1.3.dp.toPx()),
                        )
                        // Home gesture pill
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(cx - 13.dp.toPx(), barY - 2.dp.toPx()),
                            size = Size(26.dp.toPx(), 3.6.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )
                    }
                }

                // Tile 2: Text Selection Action_Process_Text
                EntryDiagramTile(
                    title = strings.entryTileSelectionTitle,
                    badgeText = strings.entryTileSelectionBadge,
                    accentColor = secondary,
                    isInteractive = false,
                    onClick = null,
                    modifier = Modifier.weight(1f),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                    ) {
                        val cx = size.width * 0.5f
                        val selY = size.height - 11.dp.toPx()
                        val selW = (size.width * 0.54f).coerceAtLeast(24f)
                        val selLeft = cx - selW * 0.5f

                        // Floating context popup pill above selected text
                        val popW = 34.dp.toPx()
                        val popH = 12.dp.toPx()
                        drawRoundRect(
                            color = secondary,
                            topLeft = Offset(cx - popW * 0.5f, 4.dp.toPx()),
                            size = Size(popW, popH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.88f),
                            topLeft = Offset(cx - 9.dp.toPx(), 8.5.dp.toPx()),
                            size = Size(18.dp.toPx(), 3.dp.toPx()),
                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                        )

                        // Highlighted text selection band + two selection handles
                        drawRoundRect(
                            color = secondary.copy(alpha = 0.25f),
                            topLeft = Offset(selLeft, selY - 5.dp.toPx()),
                            size = Size(selW, 8.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )
                        drawCircle(
                            color = secondary,
                            radius = 2.8.dp.toPx(),
                            center = Offset(selLeft, selY + 5.dp.toPx()),
                        )
                        drawCircle(
                            color = secondary,
                            radius = 2.8.dp.toPx(),
                            center = Offset(selLeft + selW, selY + 5.dp.toPx()),
                        )
                    }
                }

                // Tile 3: Control Center Dual Quick Settings Tiles
                EntryDiagramTile(
                    title = strings.entryTileQsTitle,
                    badgeText = strings.entryTileQsBadge,
                    accentColor = tertiary,
                    isInteractive = false,
                    onClick = null,
                    modifier = Modifier.weight(1f),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                    ) {
                        val gap = 5.dp.toPx()
                        val tileW = ((size.width - 12.dp.toPx() - gap) * 0.5f).coerceAtLeast(16f)
                        val tileH = 20.dp.toPx()
                        val top = (size.height - tileH) * 0.5f
                        val left1 = 6.dp.toPx()
                        val left2 = left1 + tileW + gap

                        // Tile A (Search QS Pill)
                        drawRoundRect(
                            color = tertiary,
                            topLeft = Offset(left1, top),
                            size = Size(tileW, tileH),
                            cornerRadius = CornerRadius(tileH * 0.5f, tileH * 0.5f),
                        )
                        val c1x = left1 + tileW * 0.5f
                        val cy = top + tileH * 0.5f
                        drawCircle(
                            color = Color.White,
                            radius = 3.6.dp.toPx(),
                            center = Offset(c1x - 1.dp.toPx(), cy - 1.dp.toPx()),
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                        drawLine(
                            color = Color.White,
                            start = Offset(c1x + 1.6.dp.toPx(), cy + 1.6.dp.toPx()),
                            end = Offset(c1x + 4.2.dp.toPx(), cy + 4.2.dp.toPx()),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )

                        // Tile B (Screen OCR QS Pill)
                        drawRoundRect(
                            color = tertiary.copy(alpha = 0.28f),
                            topLeft = Offset(left2, top),
                            size = Size(tileW, tileH),
                            cornerRadius = CornerRadius(tileH * 0.5f, tileH * 0.5f),
                        )
                        drawRoundRect(
                            color = tertiary,
                            topLeft = Offset(left2, top),
                            size = Size(tileW, tileH),
                            cornerRadius = CornerRadius(tileH * 0.5f, tileH * 0.5f),
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
                        val c2x = left2 + tileW * 0.5f
                        drawRoundRect(
                            color = tertiary,
                            topLeft = Offset(c2x - 4.2.dp.toPx(), cy - 4.2.dp.toPx()),
                            size = Size(8.4.dp.toPx(), 8.4.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryDiagramTile(
    title: String,
    badgeText: String,
    accentColor: Color,
    isInteractive: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    diagram: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isInteractive) {
            accentColor.copy(alpha = 0.10f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isInteractive) {
                accentColor.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
            },
        ),
        modifier = modifier.then(
            if (onClick != null) {
                Modifier.clickable(onClick = onClick)
            } else {
                Modifier
            }
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            diagram()
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isInteractive) {
                    accentColor
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = if (isInteractive) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isInteractive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                )
            }
        }
    }
}

@Composable
private fun CheckmarkBadgeDot(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.5f
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(color = tint, radius = r, center = c)
        val p = Path().apply {
            moveTo(c.x - r * 0.42f, c.y + r * 0.02f)
            lineTo(c.x - r * 0.10f, c.y + r * 0.34f)
            lineTo(c.x + r * 0.45f, c.y - r * 0.32f)
        }
        drawPath(
            path = p,
            color = Color.White,
            style = Stroke(
                width = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
private fun PrivacyShieldGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.88f, h * 0.22f)
            lineTo(w * 0.88f, h * 0.52f)
            cubicTo(w * 0.88f, h * 0.76f, w * 0.68f, h * 0.90f, w * 0.5f, h * 0.96f)
            cubicTo(w * 0.32f, h * 0.90f, w * 0.12f, h * 0.76f, w * 0.12f, h * 0.52f)
            lineTo(w * 0.12f, h * 0.22f)
            close()
        }
        drawPath(
            path = shield,
            color = tint.copy(alpha = 0.18f),
        )
        drawPath(
            path = shield,
            color = tint,
            style = Stroke(width = 1.3.dp.toPx(), join = StrokeJoin.Round),
        )
        val check = Path().apply {
            moveTo(w * 0.33f, h * 0.52f)
            lineTo(w * 0.46f, h * 0.65f)
            lineTo(w * 0.69f, h * 0.39f)
        }
        drawPath(
            path = check,
            color = tint,
            style = Stroke(
                width = 1.3.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
