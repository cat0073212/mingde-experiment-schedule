package net.mdsy.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slaviboy.liquidglass.LiquidGlassTheme
import com.slaviboy.liquidglass.backdrop.LiquidGlassBackdrop
import com.slaviboy.liquidglass.config.GlassAppearance
import com.slaviboy.liquidglass.config.GlassColorScheme
import com.slaviboy.liquidglass.config.GlassVariant
import com.slaviboy.liquidglass.config.LiquidGlassSettings
import com.slaviboy.liquidglass.config.LiquidGlassStyle
import com.slaviboy.liquidglass.tabbar.LiquidGlassTabBar
import com.slaviboy.liquidglass.tabbar.LiquidGlassTabBarDefaults
import com.slaviboy.liquidglass.tabbar.TabBarMinimizeBehavior
import com.slaviboy.liquidglass.tabbar.rememberLiquidGlassTabBarState

/**
 * 真实背景折射导航：课表、排课动作、AI 助手与我的课程共用同一套液态玻璃样式。
 */
@Composable
fun LiquidGlassBottomBar(
    backdrop: LiquidGlassBackdrop,
    selectedTab: Int,
    canSchedule: Boolean,
    onScheduleClick: () -> Unit,
    onCreateClick: () -> Unit,
    onAiClick: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = Bg.luminance() < 0.5f
    val primary = Primary
    val faint = TextFaint
    val selectedIndex = when (selectedTab) {
        0 -> 0
        2 -> 2
        else -> 3
    }
    val state = rememberLiquidGlassTabBarState(initialSelectedIndex = selectedIndex)
    val labels = listOf("课表", "排课", "AI 助手", "我的课程")

    LaunchedEffect(selectedIndex) {
        if (state.selectedIndex != selectedIndex) state.select(selectedIndex, animate = true)
    }

    val settings = LiquidGlassSettings(
        variant = GlassVariant.Regular,
        appearance = GlassAppearance.Clear,
        colorScheme = if (dark) GlassColorScheme.Dark else GlassColorScheme.Light,
        deviceTiltHighlight = true,
        haptics = true,
    )
    val style = LiquidGlassStyle(
        vibrancy = 1.35f,
        frost = 0.72f,
        tintColor = primary,
        tintIntensity = 0.10f,
        accentColor = primary,
        lensMagnification = 1.12f,
    )
    val dimensions = LiquidGlassTabBarDefaults.dimensions(
        height = 60.dp,
        horizontalMargin = 14.dp,
        bottomMargin = 4.dp,
        inset = 4.dp,
        lensGrow = 7.dp,
        iconSize = 20.dp,
        labelSize = 10.sp,
    )

    LiquidGlassTheme(settings = settings, style = style) {
        LiquidGlassTabBar(
            tabCount = 4,
            backdrop = backdrop,
            modifier = modifier,
            state = state,
            dimensions = dimensions,
            windowInsets = WindowInsets.navigationBars,
            minimizeBehavior = TabBarMinimizeBehavior.Never,
            onTabSelected = { index ->
                when (index) {
                    0 -> onScheduleClick()
                    1 -> {
                        onCreateClick()
                        state.select(selectedIndex, animate = true)
                    }
                    2 -> onAiClick()
                    3 -> onProfileClick()
                }
            },
            onTabReselected = { index ->
                if (index == 1) {
                    onCreateClick()
                    state.select(selectedIndex, animate = true)
                }
            },
            tabContentDescription = { labels[it] },
        ) { index ->
            val tint = if (index == 1 && !canSchedule) faint else contentColor
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (index == 1) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(
                                if (canSchedule) {
                                    Brush.linearGradient(
                                        listOf(Color(0xFF71D5F2), primary, Color(0xFF7187E8)),
                                    )
                                } else {
                                    Brush.linearGradient(listOf(faint.copy(alpha = 0.38f), faint.copy(alpha = 0.52f)))
                                },
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    Icon(
                        when (index) {
                            0 -> Icons.Default.DateRange
                            2 -> Icons.Default.AutoAwesome
                            else -> Icons.Default.Person
                        },
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(dimensions.iconSize),
                    )
                }
                Spacer(Modifier.height(1.dp))
                BasicText(
                    text = labels[index],
                    maxLines = 1,
                    style = TextStyle(
                        color = tint,
                        fontSize = dimensions.labelSize,
                        fontWeight = if (index != 1 && isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
    }
}
