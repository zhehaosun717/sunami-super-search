package com.sunami.supersearch.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunami.supersearch.R
import com.sunami.supersearch.i18n.AppStrings
import com.sunami.supersearch.i18n.LocalAppLanguage
import com.sunami.supersearch.i18n.LocalAppStrings
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.ui.search.EngineIconBadge
import com.sunami.supersearch.ui.theme.AppIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PreviewStageMode {
    FLOATING_OVERLAY,
    DESKTOP_WIDGETS;

    fun localizedTitle(strings: AppStrings): String = when (this) {
        FLOATING_OVERLAY -> strings.previewModeOverlay
        DESKTOP_WIDGETS -> strings.previewModeWidgets
    }
}

private enum class DesktopWidgetVariant(
    val containerFill: Color,
    val containerBorder: Color,
    val cornerRadiusDp: Int,
    val hintTextColor: Color,
    val useLightIcons: Boolean,
    val isPixelStyle: Boolean = false,
) {
    TRANSLUCENT(
        containerFill = Color(0x40FFFFFF),
        containerBorder = Color(0x58FFFFFF),
        cornerRadiusDp = 26,
        hintTextColor = Color(0xE6FFFFFF),
        useLightIcons = true,
    ),
    ROUND_LIGHT(
        containerFill = Color(0xF2FFFFFF),
        containerBorder = Color(0x18000000),
        cornerRadiusDp = 26,
        hintTextColor = Color(0x99202124),
        useLightIcons = false,
    ),
    ROUND_DARK(
        containerFill = Color(0xE622242A),
        containerBorder = Color(0x28FFFFFF),
        cornerRadiusDp = 26,
        hintTextColor = Color(0xB8FFFFFF),
        useLightIcons = true,
    ),
    CLASSIC(
        containerFill = Color(0xF8FFFFFF),
        containerBorder = Color(0x1A000000),
        cornerRadiusDp = 10,
        hintTextColor = Color(0x99202124),
        useLightIcons = false,
    ),
    PIXEL(
        containerFill = Color(0xF5FFFFFF),
        containerBorder = Color(0x1F000000),
        cornerRadiusDp = 24,
        hintTextColor = Color(0xFFFFFFFF),
        useLightIcons = false,
        isPixelStyle = true,
    );

    fun localizedLabel(strings: AppStrings): String = when (this) {
        TRANSLUCENT -> strings.widgetVariantTranslucent
        ROUND_LIGHT -> strings.widgetVariantRoundLight
        ROUND_DARK -> strings.widgetVariantRoundDark
        CLASSIC -> strings.widgetVariantClassic
        PIXEL -> strings.widgetVariantPixel
    }
}

/**
 * ~100 ms critically-damped mechanical spring (`DampingRatioNoBouncy`, stiffness 2800f).
 */
private fun <T> crisp100msSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 2800f,
    visibilityThreshold = visibilityThreshold,
)

/**
 * Pinned top interactive stage in the `外观与小部件` settings tab.
 * Eliminates blind slider dragging by rendering live 100 ms spring updates for both the
 * floating search overlay card and all 5 desktop widget styles.
 */
@Composable
fun LiveAppearancePreviewStage(
    prefs: AppPreferences,
    activeProvider: SearchProviderEntity,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    var mode by remember { mutableStateOf(PreviewStageMode.FLOATING_OVERLAY) }
    var selectedWidgetIdx by remember { mutableIntStateOf(0) }

    // Automatically focus the relevant preview mode when the user edits overlay-only or widget-only controls
    var lastOverlayKey by remember {
        mutableStateOf(
            Triple(prefs.cardCornerRadiusDp, prefs.showScreenSearchButton, prefs.showQrButton)
        )
    }
    var lastWidgetKey by remember {
        mutableStateOf(
            listOf(
                prefs.widgetHorizontalMarginDp,
                prefs.widgetShowQr,
                prefs.widgetShowScreenSearch,
                prefs.widgetForceGoogleIcon,
            )
        )
    }

    LaunchedEffect(prefs.cardCornerRadiusDp, prefs.showScreenSearchButton, prefs.showQrButton) {
        val next = Triple(prefs.cardCornerRadiusDp, prefs.showScreenSearchButton, prefs.showQrButton)
        if (next != lastOverlayKey) {
            lastOverlayKey = next
            mode = PreviewStageMode.FLOATING_OVERLAY
        }
    }

    LaunchedEffect(
        prefs.widgetHorizontalMarginDp,
        prefs.widgetShowQr,
        prefs.widgetShowScreenSearch,
        prefs.widgetForceGoogleIcon,
    ) {
        val next = listOf(
            prefs.widgetHorizontalMarginDp,
            prefs.widgetShowQr,
            prefs.widgetShowScreenSearch,
            prefs.widgetForceGoogleIcon,
        )
        if (next != lastWidgetKey) {
            val marginChanged = next[0] != lastWidgetKey[0]
            lastWidgetKey = next
            mode = PreviewStageMode.DESKTOP_WIDGETS
            // If user drags horizontal margin while on Pixel (which uses fixed desktop padding), focus a bar widget
            if (marginChanged && DesktopWidgetVariant.entries[selectedWidgetIdx].isPixelStyle) {
                selectedWidgetIdx = 0
            }
        }
    }

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (prefs.darkThemeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }

    val animatedCornerDp by animateDpAsState(
        targetValue = prefs.cardCornerRadiusDp.coerceIn(6, 28).dp,
        animationSpec = crisp100msSpring(Dp.VisibilityThreshold),
        label = "liveCardCornerDp",
    )
    val animatedWidgetMarginDp by animateDpAsState(
        targetValue = prefs.widgetHorizontalMarginDp.coerceIn(0, 24).dp,
        animationSpec = crisp100msSpring(Dp.VisibilityThreshold),
        label = "liveWidgetMarginDp",
    )

    val tnumLabelStyle = MaterialTheme.typography.labelSmall.merge(
        TextStyle(fontFeatureSettings = "tnum")
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Top bar: Stage Title + Tabular Readout + Crisp Segmented Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.previewStageTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val readoutText = if (mode == PreviewStageMode.FLOATING_OVERLAY) {
                        String.format(
                            Locale.ROOT,
                            strings.previewOverlayReadoutTemplate,
                            prefs.cardCornerRadiusDp,
                            if (effectiveDark) strings.previewDarkLabel else strings.previewLightLabel,
                            if (prefs.dynamicColor) strings.previewDynamicColorLabel else strings.previewCoralColorLabel,
                        )
                    } else {
                        val variant = DesktopWidgetVariant.entries[selectedWidgetIdx]
                        val vLabel = variant.localizedLabel(strings)
                        if (variant.isPixelStyle) {
                            String.format(Locale.ROOT, strings.previewPixelFixedMarginTemplate, vLabel)
                        } else {
                            String.format(Locale.ROOT, strings.previewWidgetMarginReadoutTemplate, vLabel, prefs.widgetHorizontalMarginDp)
                        }
                    }
                    Text(
                        text = readoutText,
                        style = tnumLabelStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(8.dp))

                PreviewModeSegmentedControl(
                    selectedMode = mode,
                    onSelectMode = { mode = it },
                )
            }

            // Framed Wallpaper-Textured Stage Viewport
            WallpaperPreviewViewport(
                effectiveDark = effectiveDark,
                isOverlayMode = mode == PreviewStageMode.FLOATING_OVERLAY,
            ) {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        (fadeIn(tween(100)) + scaleIn(crisp100msSpring(), initialScale = 0.98f))
                            .togetherWith(fadeOut(tween(80)))
                    },
                    label = "stageModeTransition",
                ) { targetMode ->
                    when (targetMode) {
                        PreviewStageMode.FLOATING_OVERLAY -> {
                            SimulatedFloatingOverlayBar(
                                prefs = prefs,
                                activeProvider = activeProvider,
                                cornerRadius = animatedCornerDp,
                            )
                        }
                        PreviewStageMode.DESKTOP_WIDGETS -> {
                            val variant = DesktopWidgetVariant.entries[selectedWidgetIdx]
                            SimulatedDesktopWidgetStage(
                                variant = variant,
                                prefs = prefs,
                                activeProvider = activeProvider,
                                animatedMarginDp = animatedWidgetMarginDp,
                            )
                        }
                    }
                }
            }

            // 5-Widget Style Switcher Strip (shown when Desktop Widgets mode is active)
            AnimatedVisibility(
                visible = mode == PreviewStageMode.DESKTOP_WIDGETS,
                enter = fadeIn(tween(100)),
                exit = fadeOut(tween(80)),
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                    itemsIndexed(DesktopWidgetVariant.entries) { idx, variant ->
                        val isSelected = idx == selectedWidgetIdx
                        val pillBg by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            animationSpec = crisp100msSpring(),
                            label = "widgetPillBg",
                        )
                        val pillFg by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = crisp100msSpring(),
                            label = "widgetPillFg",
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = pillBg,
                            modifier = Modifier.clickable { selectedWidgetIdx = idx },
                        ) {
                            Text(
                                text = "${idx + 1}. ${variant.localizedLabel(strings)}",
                                style = tnumLabelStyle,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = pillFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewModeSegmentedControl(
    selectedMode: PreviewStageMode,
    onSelectMode: (PreviewStageMode) -> Unit,
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PreviewStageMode.entries.forEach { entry ->
                val selected = entry == selectedMode
                val segColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    },
                    animationSpec = crisp100msSpring(),
                    label = "segBg",
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = crisp100msSpring(),
                    label = "segFg",
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(segColor)
                        .clickable { onSelectMode(entry) }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = entry.localizedTitle(strings),
                        style = MaterialTheme.typography.labelSmall.merge(
                            TextStyle(fontFeatureSettings = "tnum")
                        ),
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Procedural wallpaper-textured stage container using pure Compose Canvas (< 0.15 ms draw time, 0 B assets).
 * Adapts smoothly to light/dark theme and dynamic color palette.
 */
@Composable
private fun WallpaperPreviewViewport(
    effectiveDark: Boolean,
    isOverlayMode: Boolean,
    content: @Composable () -> Unit,
) {
    val primaryTone = MaterialTheme.colorScheme.primary
    val tertiaryTone = MaterialTheme.colorScheme.tertiary

    val topStart by animateColorAsState(
        targetValue = if (effectiveDark) {
            Color(0xFF17202B)
        } else {
            Color(0xFF2D435E)
        },
        animationSpec = crisp100msSpring(),
        label = "wpTopStart",
    )
    val bottomEnd by animateColorAsState(
        targetValue = if (effectiveDark) {
            Color(0xFF241B29)
        } else {
            Color(0xFF473A54)
        },
        animationSpec = crisp100msSpring(),
        label = "wpBottomEnd",
    )
    val accentWash by animateColorAsState(
        targetValue = primaryTone.copy(alpha = if (effectiveDark) 0.22f else 0.28f),
        animationSpec = crisp100msSpring(),
        label = "wpAccentWash",
    )
    val secondaryWash by animateColorAsState(
        targetValue = tertiaryTone.copy(alpha = if (effectiveDark) 0.18f else 0.24f),
        animationSpec = crisp100msSpring(),
        label = "wpSecondaryWash",
    )
    val scrimAlpha = if (isOverlayMode) 0.28f else 0.04f

    val stageShape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(106.dp)
            .clip(stageShape)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.14f),
                shape = stageShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(topStart, bottomEnd),
                    start = Offset.Zero,
                    end = Offset(w, h),
                )
            )
            // Architectural diagonal washes reflecting active theme palette
            drawCircle(
                color = accentWash,
                radius = w * 0.44f,
                center = Offset(w * 0.18f, h * 0.15f),
            )
            drawCircle(
                color = secondaryWash,
                radius = w * 0.40f,
                center = Offset(w * 0.84f, h * 0.92f),
            )

            // Subtle launcher grid hairlines
            val gridColor = Color.White.copy(alpha = 0.06f)
            val cols = 4
            for (i in 1 until cols) {
                val x = w * i / cols.toFloat()
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1f,
                )
            }
            drawLine(
                color = gridColor,
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 1f,
            )

            if (scrimAlpha > 0f) {
                drawRect(color = Color.Black.copy(alpha = scrimAlpha))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun SimulatedFloatingOverlayBar(
    prefs: AppPreferences,
    activeProvider: SearchProviderEntity,
    cornerRadius: Dp,
) {
    val strings = LocalAppStrings.current
    val barShape = RoundedCornerShape(cornerRadius)
    val surfaceColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surface,
        animationSpec = crisp100msSpring(),
        label = "simBarSurface",
    )
    val subCardColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = crisp100msSpring(),
        label = "simSubSurface",
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Main Floating Search Bar
        Surface(
            shape = barShape,
            color = surfaceColor,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = Pair(activeProvider, prefs.autoEngineIcon),
                    transitionSpec = {
                        (fadeIn(tween(95)) + scaleIn(crisp100msSpring(), initialScale = 0.86f))
                            .togetherWith(fadeOut(tween(75)) + scaleOut(tween(75), targetScale = 0.86f))
                    },
                    label = "overlayEngineBadgeMorph",
                ) { (provider, autoIcon) ->
                    EngineIconBadge(
                        provider = provider,
                        autoEngineIcon = autoIcon,
                    )
                }

                Spacer(Modifier.width(10.dp))

                // Input area with live cursor + optional hint text
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(Modifier.width(3.dp))
                    AnimatedVisibility(
                        visible = !prefs.hideSearchHint,
                        enter = fadeIn(tween(95)),
                        exit = fadeOut(tween(80)),
                    ) {
                        Text(
                            text = strings.formatSearchWithEngine(activeProvider.name),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = prefs.showScreenSearchButton,
                    enter = fadeIn(tween(95)) + expandHorizontally(crisp100msSpring()),
                    exit = fadeOut(tween(75)) + shrinkHorizontally(crisp100msSpring()),
                ) {
                    Icon(
                        imageVector = AppIcons.DocumentScanner,
                        contentDescription = strings.cdScreenSearch,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 5.dp)
                            .size(20.dp),
                    )
                }

                AnimatedVisibility(
                    visible = prefs.showQrButton,
                    enter = fadeIn(tween(95)) + expandHorizontally(crisp100msSpring()),
                    exit = fadeOut(tween(75)) + shrinkHorizontally(crisp100msSpring()),
                ) {
                    Icon(
                        imageVector = AppIcons.QrCodeScanner,
                        contentDescription = strings.cdQrScanner,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 5.dp)
                            .size(20.dp),
                    )
                }

                Icon(
                    imageVector = AppIcons.MoreVert,
                    contentDescription = strings.actionMore,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(20.dp),
                )
            }
        }

        // Miniature matching suggestion card edge preview so corner radius is felt across card stack
        Surface(
            shape = barShape,
            color = subCardColor.copy(alpha = 0.92f),
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = String.format(Locale.ROOT, strings.previewSharedRadiusNoteTemplate, prefs.cardCornerRadiusDp),
                        style = MaterialTheme.typography.labelSmall.merge(
                            TextStyle(fontFeatureSettings = "tnum")
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (prefs.disableOpenExitAnimation) strings.previewZeroMsInstant else strings.previewSmoothTransition,
                    style = MaterialTheme.typography.labelSmall.merge(
                        TextStyle(fontFeatureSettings = "tnum")
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun SimulatedDesktopWidgetStage(
    variant: DesktopWidgetVariant,
    prefs: AppPreferences,
    activeProvider: SearchProviderEntity,
    animatedMarginDp: Dp,
) {
    val strings = LocalAppStrings.current
    val activeLanguage = LocalAppLanguage.current
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f) }

    val effectiveMarginDp = if (variant.isPixelStyle) 6.dp else animatedMarginDp
    val animatedCornerDp by animateDpAsState(
        targetValue = variant.cornerRadiusDp.dp,
        animationSpec = crisp100msSpring(Dp.VisibilityThreshold),
        label = "widgetCornerDp",
    )
    val animatedFill by animateColorAsState(
        targetValue = variant.containerFill,
        animationSpec = crisp100msSpring(),
        label = "widgetFillColor",
    )
    val animatedBorder by animateColorAsState(
        targetValue = variant.containerBorder,
        animationSpec = crisp100msSpring(),
        label = "widgetBorderColor",
    )

    val iconResId = resolveWidgetEngineDrawableRes(
        prefs = prefs,
        activeEngine = activeProvider,
        useLightIcons = variant.useLightIcons,
    )
    val widgetIconStateKey = "${activeProvider.id}_${activeProvider.name}_${prefs.widgetForceGoogleIcon}_${prefs.autoEngineIcon}_${variant.useLightIcons}"
    val screenIconRes = if (variant.useLightIcons) {
        R.drawable.ic_screen_ocr
    } else {
        R.drawable.ic_screen_ocr_dark
    }
    val qrIconRes = if (variant.useLightIcons) {
        R.drawable.ic_qr_scan
    } else {
        R.drawable.ic_qr_scan_dark
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle margin ruler hairlines when horizontal margin > 0 on standard bar widgets
        if (!variant.isPixelStyle && prefs.widgetHorizontalMarginDp > 0) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val marginPx = effectiveMarginDp.toPx().coerceAtMost(size.width * 0.25f)
                val guideColor = Color.White.copy(alpha = 0.42f)
                drawLine(
                    color = guideColor,
                    start = Offset(marginPx, 6f),
                    end = Offset(marginPx, size.height - 6f),
                    strokeWidth = 1.5f,
                    pathEffect = dashEffect,
                )
                drawLine(
                    color = guideColor,
                    start = Offset(size.width - marginPx, 6f),
                    end = Offset(size.width - marginPx, size.height - 6f),
                    strokeWidth = 1.5f,
                    pathEffect = dashEffect,
                )
            }
        }

        if (!variant.isPixelStyle) {
            val widgetShape = RoundedCornerShape(animatedCornerDp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = effectiveMarginDp)
                    .height(48.dp)
                    .clip(widgetShape)
                    .background(animatedFill)
                    .border(1.dp, animatedBorder, widgetShape)
                    .padding(horizontal = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = widgetIconStateKey to iconResId,
                        transitionSpec = {
                            (fadeIn(tween(95)) + scaleIn(crisp100msSpring(), initialScale = 0.86f))
                                .togetherWith(fadeOut(tween(75)))
                        },
                        label = "widgetIconMorph",
                    ) { (_, resId) ->
                        if (resId != null) {
                            Icon(
                                painter = painterResource(resId),
                                contentDescription = activeProvider.name,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            EngineIconBadge(
                                provider = activeProvider,
                                autoEngineIcon = true,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !prefs.hideSearchHint,
                            enter = fadeIn(tween(95)),
                            exit = fadeOut(tween(80)),
                        ) {
                            Text(
                                text = strings.formatSearchWithEngine(activeProvider.name),
                                color = variant.hintTextColor,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = prefs.widgetShowScreenSearch,
                        enter = fadeIn(tween(95)) + expandHorizontally(crisp100msSpring()),
                        exit = fadeOut(tween(75)) + shrinkHorizontally(crisp100msSpring()),
                    ) {
                        Icon(
                            painter = painterResource(screenIconRes),
                            contentDescription = strings.cdScreenSearch,
                            tint = Color.Unspecified,
                            modifier = Modifier
                                .padding(horizontal = 6.dp)
                                .size(21.dp),
                        )
                    }

                    AnimatedVisibility(
                        visible = prefs.widgetShowQr,
                        enter = fadeIn(tween(95)) + expandHorizontally(crisp100msSpring()),
                        exit = fadeOut(tween(75)) + shrinkHorizontally(crisp100msSpring()),
                    ) {
                        Icon(
                            painter = painterResource(qrIconRes),
                            contentDescription = strings.cdQrScanner,
                            tint = Color.Unspecified,
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(21.dp),
                        )
                    }
                }
            }
        } else {
            // Style 5: Pixel Pill + Date / Weekday Layout (faithful to widget_bar_pixel.xml)
            val datePair = remember(strings, activeLanguage) {
                val now = Date()
                val loc = activeLanguage.toJavaLocale()
                val dateStr = SimpleDateFormat(strings.pixelWidgetDatePattern, loc).format(now)
                val weekStr = SimpleDateFormat("EEEE · yyyy", loc).format(now)
                dateStr to weekStr
            }
            val pillShape = CircleShape
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .height(46.dp)
                        .clip(pillShape)
                        .background(animatedFill)
                        .border(1.dp, animatedBorder, pillShape)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = widgetIconStateKey to iconResId,
                        transitionSpec = {
                            (fadeIn(tween(95)) + scaleIn(crisp100msSpring(), initialScale = 0.86f))
                                .togetherWith(fadeOut(tween(75)))
                        },
                        label = "pixelIconMorph",
                    ) { (_, resId) ->
                        if (resId != null) {
                            Icon(
                                painter = painterResource(resId),
                                contentDescription = activeProvider.name,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            EngineIconBadge(
                                provider = activeProvider,
                                autoEngineIcon = true,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = prefs.widgetShowScreenSearch,
                        enter = fadeIn(tween(95)) + expandHorizontally(crisp100msSpring()),
                        exit = fadeOut(tween(75)) + shrinkHorizontally(crisp100msSpring()),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_screen_ocr_dark),
                            contentDescription = strings.cdScreenSearch,
                            tint = Color.Unspecified,
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .size(21.dp),
                        )
                    }

                    AnimatedVisibility(
                        visible = prefs.widgetShowQr,
                        enter = fadeIn(tween(95)) + expandHorizontally(crisp100msSpring()),
                        exit = fadeOut(tween(75)) + shrinkHorizontally(crisp100msSpring()),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_qr_scan_dark),
                            contentDescription = strings.cdQrScanner,
                            tint = Color.Unspecified,
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .size(21.dp),
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = datePair.first,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    Text(
                        text = datePair.second,
                        color = Color(0xE6FFFFFF),
                        fontSize = 11.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

private fun resolveWidgetEngineDrawableRes(
    prefs: AppPreferences,
    activeEngine: SearchProviderEntity,
    useLightIcons: Boolean,
): Int? {
    return when {
        prefs.widgetForceGoogleIcon -> R.drawable.ic_engine_google
        !prefs.autoEngineIcon -> if (useLightIcons) R.drawable.ic_search_lens else R.drawable.ic_search_lens_dark
        activeEngine.type == SearchProviderEntity.TYPE_GOOGLE ||
            activeEngine.name.equals("Google", ignoreCase = true) -> R.drawable.ic_engine_google
        activeEngine.type == SearchProviderEntity.TYPE_BING ||
            activeEngine.name.equals("Bing", ignoreCase = true) -> R.drawable.ic_engine_bing
        activeEngine.type == SearchProviderEntity.TYPE_BAIDU ||
            activeEngine.name.contains("百度") -> R.drawable.ic_engine_baidu
        else -> null
    }
}
