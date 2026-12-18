package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val caution: Color,
    val cautionContainer: Color,
    val aiGold: Color,
    val aiGoldContainer: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroText: Color,
    val heroMuted: Color
)

private val LightFinanceColors = FinanceColors(
    income = IncomeGreenLight,
    incomeContainer = IncomeContainerLight,
    expense = ExpenseCoralLight,
    expenseContainer = ExpenseContainerLight,
    caution = CautionAmberLight,
    cautionContainer = CautionContainerLight,
    aiGold = WarmGold,
    aiGoldContainer = WarmGoldContainer,
    cardBorder = StoneLine,
    heroStart = ForestEmerald,
    heroEnd = ForestEmeraldDark,
    heroText = PurePaper,
    heroMuted = Color(0xFFBBD7CC)
)

private val DarkFinanceColors = FinanceColors(
    income = IncomeGreenDark,
    incomeContainer = IncomeContainerDark,
    expense = ExpenseCoralDark,
    expenseContainer = ExpenseContainerDark,
    caution = CautionAmberDark,
    cautionContainer = CautionContainerDark,
    aiGold = GoldAccentDark,
    aiGoldContainer = GoldContainerDark,
    cardBorder = ObsidianOutline,
    heroStart = Color(0xFF174435),
    heroEnd = Color(0xFF0E2A21),
    heroText = IvoryInk,
    heroMuted = Color(0xFFA2C4B7)
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }

private val LightColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = PurePaper,
    primaryContainer = ForestMist,
    onPrimaryContainer = ForestOnMist,
    secondary = WarmGold,
    onSecondary = PurePaper,
    secondaryContainer = WarmGoldContainer,
    onSecondaryContainer = DeepInk,
    tertiary = IncomeGreenLight,
    onTertiary = PurePaper,
    background = Alabaster,
    onBackground = DeepInk,
    surface = PurePaper,
    onSurface = DeepInk,
    surfaceVariant = SoftStone,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = PurePaper,
    surfaceContainerLow = Color(0xFFFDFCFA),
    surfaceContainer = SoftStone,
    surfaceContainerHigh = WarmSand,
    outline = StoneLine,
    outlineVariant = Color(0xFFECE9E3),
    error = ExpenseCoralLight,
    onError = PurePaper,
    errorContainer = ExpenseContainerLight,
    onErrorContainer = ExpenseCoralLight
)

private val DarkColorScheme = darkColorScheme(
    primary = MintPrimary,
    onPrimary = MintOnPrimary,
    primaryContainer = MintContainer,
    onPrimaryContainer = MintPrimary,
    secondary = GoldAccentDark,
    onSecondary = ObsidianBg,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = GoldAccentDark,
    tertiary = IncomeGreenDark,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = IvoryInk,
    surface = ObsidianSurface,
    onSurface = IvoryInk,
    surfaceVariant = ObsidianContainer,
    onSurfaceVariant = SageMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = Color(0xFF25312C),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF232E29),
    error = ExpenseCoralDark,
    onError = ObsidianBg,
    errorContainer = ExpenseContainerDark,
    onErrorContainer = ExpenseCoralDark
)

val ClaridadShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClaridadTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val financeColors = if (darkTheme) DarkFinanceColors else LightFinanceColors

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ClaridadShapes,
            content = content
        )
    }
}

object ClaridadThemeTokens {
    val financeColors: FinanceColors
        @Composable get() = LocalFinanceColors.current
}
