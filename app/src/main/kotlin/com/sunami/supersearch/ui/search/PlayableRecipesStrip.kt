package com.sunami.supersearch.ui.search

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunami.supersearch.i18n.LocalAppStrings
import com.sunami.supersearch.i18n.LocalizedPlayableRecipe
import com.sunami.supersearch.ui.settings.TactileKeycapBadge
import com.sunami.supersearch.ui.theme.AppIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class PlayableRecipe(
    val id: String,
    val keycapPrefix: String? = null,
    val bodyText: String,
    val queryToPopulate: String,
    val swatchColor: Color? = null,
    val suffixTag: String? = null,
)

object PlayableRecipesCatalog {
    /**
     * Playable "World 1-1" grammar & micro-vis recipes teaching quick tags, Japanese dictionary,
     * math/function evaluation, world time, color inspection, and inline suffix engine switching.
     */
    val ENGINE_SWITCHER_RECIPES: List<PlayableRecipe> = listOf(
        PlayableRecipe(
            id = "bili_tag",
            keycapPrefix = "bl",
            bodyText = "极客湾",
            queryToPopulate = "bl 极客湾",
        ),
        PlayableRecipe(
            id = "jp_dict",
            keycapPrefix = "ご",
            bodyText = "木漏れ日",
            queryToPopulate = "ご 木漏れ日",
        ),
        PlayableRecipe(
            id = "math_sin",
            bodyText = "sin(x)",
            queryToPopulate = "sin(x)",
        ),
        PlayableRecipe(
            id = "world_clock",
            bodyText = "东京时间",
            queryToPopulate = "东京时间",
        ),
        PlayableRecipe(
            id = "color_hex",
            bodyText = "#FF6B4A",
            queryToPopulate = "#FF6B4A",
            swatchColor = Color(0xFFFF6B4A),
        ),
        PlayableRecipe(
            id = "suffix_switch",
            bodyText = "极客湾",
            suffixTag = "-bl",
            queryToPopulate = "极客湾-bl",
        ),
    )

    val FIRST_SCREEN_RECIPES: List<PlayableRecipe> = listOf(
        ENGINE_SWITCHER_RECIPES[0],
        ENGINE_SWITCHER_RECIPES[1],
        ENGINE_SWITCHER_RECIPES[2],
        ENGINE_SWITCHER_RECIPES[3],
        ENGINE_SWITCHER_RECIPES[4],
        ENGINE_SWITCHER_RECIPES[5],
    )

    fun fromLocalized(recipes: List<LocalizedPlayableRecipe>): List<PlayableRecipe> {
        return recipes.map { item ->
            PlayableRecipe(
                id = item.id,
                keycapPrefix = item.keycapPrefix,
                bodyText = item.bodyText,
                queryToPopulate = item.queryToPopulate,
                swatchColor = item.swatchArgb?.let { Color(it.toInt()) },
                suffixTag = item.suffixTag,
            )
        }
    }
}

internal fun performTickHaptic(view: View) {
    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}

internal fun performConfirmHaptic(view: View) {
    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    view.performHapticFeedback(code)
}

/**
 * Playable recipe strip anchored at the bottom of `EngineSwitcherCard` (`点一下试玩：...`).
 * Tapping any chip triggers `CLOCK_TICK` haptic, closes the switcher, and populates the search bar.
 */
@Composable
fun EngineSwitcherPlayableRecipesFooter(
    onSelectRecipeQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    val recipes = remember(strings) { PlayableRecipesCatalog.fromLocalized(strings.playableRecipes) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = strings.tapToTryLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(recipes, key = { it.id }) { recipe ->
                PlayableRecipeKeycapChip(
                    recipe = recipe,
                    onClick = {
                        performTickHaptic(view)
                        onSelectRecipeQuery(recipe.queryToPopulate)
                    },
                )
            }
        }
    }
}

/**
 * Calm single-row playable recipe strip shown on the Empty First Screen when
 * `!prefs.dismissedPlayableRecipes`, with a subtle `×` dismiss icon persisting user preference.
 */
@Composable
fun FirstScreenPlayableRecipesBar(
    shape: RoundedCornerShape,
    onSelectRecipeQuery: (String) -> Unit,
    onDismissForever: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    val recipes = remember(strings) { PlayableRecipesCatalog.fromLocalized(strings.playableRecipes) }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strings.tryShortLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(recipes, key = { it.id }) { recipe ->
                    PlayableRecipeKeycapChip(
                        recipe = recipe,
                        onClick = {
                            performTickHaptic(view)
                            onSelectRecipeQuery(recipe.queryToPopulate)
                        },
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable {
                        performTickHaptic(view)
                        onDismissForever()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = strings.cdHidePlayableStrip,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayableRecipeKeycapChip(
    recipe: PlayableRecipe,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.5.dp),
        ) {
            if (recipe.keycapPrefix != null) {
                TactileKeycapBadge(
                    tag = recipe.keycapPrefix,
                    accentColor = MaterialTheme.colorScheme.primary,
                    compact = true,
                )
            }
            if (recipe.swatchColor != null) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(recipe.swatchColor)
                )
            }
            Text(
                text = recipe.bodyText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = if (recipe.swatchColor != null || recipe.bodyText == "sin(x)") {
                        FontFamily.Monospace
                    } else {
                        FontFamily.Default
                    },
                    fontSize = 12.sp,
                ),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            if (recipe.suffixTag != null) {
                Text(
                    text = recipe.suffixTag,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Tactile Pin button with `100 ms` tilt + scale micro-animation, `CONFIRM`/`CLOCK_TICK` haptic,
 * and inline corner checkmark badge replacing noisy long OS Toasts.
 */
@Composable
fun TactilePinActionButton(
    isAlreadyPinned: Boolean,
    onPinCurrentQuery: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val strings = LocalAppStrings.current
    var pulseTrigger by remember { mutableIntStateOf(0) }
    var showCheckBadge by remember { mutableStateOf(false) }

    val scaleAnim = remember { Animatable(1f) }
    val tiltAnim = remember { Animatable(0f) }

    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger > 0) {
            showCheckBadge = true
            // 100 ms crisp pin press-tilt & spring settle
            launch {
                scaleAnim.animateTo(1.24f, tween(durationMillis = 45))
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 2400f,
                    ),
                )
            }
            launch {
                tiltAnim.animateTo(-18f, tween(durationMillis = 45))
                tiltAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 2400f,
                    ),
                )
            }
            delay(1100L)
            showCheckBadge = false
        }
    }

    val badgeVisible = isAlreadyPinned || showCheckBadge
    val primaryColor = MaterialTheme.colorScheme.primary

    IconButton(
        onClick = {
            val added = onPinCurrentQuery()
            if (added) {
                performConfirmHaptic(view)
            } else {
                performTickHaptic(view)
            }
            pulseTrigger++
        },
        modifier = modifier,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = AppIcons.PushPin,
                contentDescription = if (isAlreadyPinned) strings.pinnedStateLabel else strings.pinAction,
                tint = if (badgeVisible) {
                    primaryColor
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    rotationZ = tiltAnim.value
                },
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = badgeVisible,
                enter = fadeIn(tween(80)) + scaleIn(
                    initialScale = 0.6f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 2400f,
                    ),
                ),
                exit = fadeOut(tween(80)) + scaleOut(targetScale = 0.6f, animationSpec = tween(80)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(top = 10.dp, start = 10.dp),
            ) {
                Canvas(modifier = Modifier.size(11.dp)) {
                    val r = size.minDimension * 0.5f
                    val c = androidx.compose.ui.geometry.Offset(r, r)
                    drawCircle(color = primaryColor, radius = r, center = c)
                    val path = Path().apply {
                        moveTo(c.x - r * 0.44f, c.y + r * 0.02f)
                        lineTo(c.x - r * 0.10f, c.y + r * 0.36f)
                        lineTo(c.x + r * 0.46f, c.y - r * 0.34f)
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(
                            width = 1.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
        }
    }
}
