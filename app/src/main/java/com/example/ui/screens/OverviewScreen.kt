package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CategoryBreakdownItem
import com.example.model.CurrencyOption
import com.example.model.FinanceFormatters
import com.example.model.MoneyTransaction
import com.example.model.MonthlySummary
import com.example.model.UserFinancePreferences
import com.example.model.YearMonthKey
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.ClaridadThemeTokens
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.InsightUiState

@Composable
fun OverviewScreen(
    selectedMonth: YearMonthKey,
    transactionsState: DataUiState<List<MoneyTransaction>>,
    monthlyTransactions: List<MoneyTransaction>,
    summary: MonthlySummary,
    preferences: UserFinancePreferences,
    insightState: InsightUiState,
    onQuickAddIncome: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onOpenAdvisor: () -> Unit,
    onRequestInsight: () -> Unit,
    onViewAllTransactions: () -> Unit,
    onEditTransaction: (MoneyTransaction) -> Unit
) {
    val currency = preferences.resolvedCurrency()
    val financeColors = ClaridadThemeTokens.financeColors

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "hero_balance") {
                HeroBalanceCard(
                    summary = summary,
                    preferences = preferences,
                    currency = currency
                )
            }

            item(key = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionPill(
                        label = stringResource(R.string.overview_quick_income),
                        icon = Icons.Rounded.Add,
                        accent = financeColors.income,
                        container = financeColors.incomeContainer,
                        onClick = onQuickAddIncome,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_income_button")
                    )
                    QuickActionPill(
                        label = stringResource(R.string.overview_quick_expense),
                        icon = Icons.Rounded.Remove,
                        accent = financeColors.expense,
                        container = financeColors.expenseContainer,
                        onClick = onQuickAddExpense,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_expense_button")
                    )
                    QuickActionPill(
                        label = stringResource(R.string.overview_quick_evaluate),
                        icon = Icons.Rounded.AutoAwesome,
                        accent = financeColors.aiGold,
                        container = financeColors.aiGoldContainer,
                        onClick = onOpenAdvisor,
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("quick_evaluate_purchase_button")
                    )
                }
            }

            item(key = "ai_pulse_card") {
                AiMonthlyPulseCard(
                    selectedMonth = selectedMonth,
                    hasTransactions = summary.transactionCount > 0,
                    insightState = insightState,
                    onRequestInsight = onRequestInsight
                )
            }

            if (summary.expenseByCategory.isNotEmpty()) {
                item(key = "category_breakdown") {
                    CategoryBreakdownCard(
                        items = summary.expenseByCategory.take(5),
                        currency = currency
                    )
                }
            }

            when (transactionsState) {
                is DataUiState.Loading -> {
                    item(key = "loading_indicator") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp
                            )
                        }
                    }
                }

                is DataUiState.Error -> {
                    item(key = "error_banner") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = transactionsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is DataUiState.Success -> {
                    if (monthlyTransactions.isEmpty()) {
                        item(key = "empty_month") {
                            MinimalEmptyState(
                                icon = Icons.Rounded.AccountBalanceWallet,
                                title = stringResource(R.string.overview_empty_title),
                                subtitle = stringResource(R.string.overview_empty_subtitle)
                            )
                        }
                    } else {
                        item(key = "recent_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.overview_recent_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                TextButton(
                                    onClick = onViewAllTransactions,
                                    modifier = Modifier.testTag("view_all_transactions_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.overview_view_all),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        items(
                            items = monthlyTransactions.take(4),
                            key = { "recent_${it.id}" }
                        ) { tx ->
                            TransactionRowCard(
                                transaction = tx,
                                currency = currency,
                                onClick = { onEditTransaction(tx) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBalanceCard(
    summary: MonthlySummary,
    preferences: UserFinancePreferences,
    currency: CurrencyOption
) {
    val financeColors = ClaridadThemeTokens.financeColors
    val gradient = Brush.linearGradient(
        colors = listOf(financeColors.heroStart, financeColors.heroEnd)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(gradient)
            .padding(22.dp)
            .testTag("hero_balance_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.overview_balance_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = financeColors.heroMuted
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${stringResource(R.string.overview_savings_rate)} ${summary.savingsRatePercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = financeColors.heroText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = FinanceFormatters.formatCurrency(summary.netBalanceCents, currency),
                style = MaterialTheme.typography.displayLarge,
                color = financeColors.heroText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HeroMetricCell(
                    icon = Icons.Rounded.ArrowDownward,
                    label = stringResource(R.string.overview_income_label),
                    value = FinanceFormatters.formatCurrency(summary.totalIncomeCents, currency),
                    textColor = financeColors.heroText,
                    mutedColor = financeColors.heroMuted,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                HeroMetricCell(
                    icon = Icons.Rounded.ArrowUpward,
                    label = stringResource(R.string.overview_expense_label),
                    value = FinanceFormatters.formatCurrency(summary.totalExpenseCents, currency),
                    textColor = financeColors.heroText,
                    mutedColor = financeColors.heroMuted,
                    modifier = Modifier.weight(1f)
                )
            }

            val budget = preferences.monthlyBudgetCents
            if (budget != null && budget > 0L) {
                Spacer(modifier = Modifier.height(14.dp))
                val progress = (summary.totalExpenseCents.toFloat() / budget.toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.overview_budget_used),
                        style = MaterialTheme.typography.labelSmall,
                        color = financeColors.heroMuted
                    )
                    Text(
                        text = "${(progress * 100).toInt()}% de ${FinanceFormatters.formatCurrency(budget, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = financeColors.heroText
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (progress >= 0.9f) financeColors.caution else financeColors.heroText,
                    trackColor = Color.White.copy(alpha = 0.18f)
                )
            }
        }
    }
}

@Composable
private fun HeroMetricCell(
    icon: ImageVector,
    label: String,
    value: String,
    textColor: Color,
    mutedColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = mutedColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = mutedColor
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = container
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AiMonthlyPulseCard(
    selectedMonth: YearMonthKey,
    hasTransactions: Boolean,
    insightState: InsightUiState,
    onRequestInsight: () -> Unit
) {
    val financeColors = ClaridadThemeTokens.financeColors
    val activeInsight = (insightState as? InsightUiState.Success)
        ?.takeIf { it.monthKey == selectedMonth }
        ?.insight

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_monthly_pulse_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, financeColors.cardBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(financeColors.aiGoldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = financeColors.aiGold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.overview_ai_pulse_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (activeInsight != null) {
                    IconButton(
                        onClick = onRequestInsight,
                        modifier = Modifier.testTag("refresh_ai_pulse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.overview_ai_pulse_refresh),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                insightState is InsightUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.advisor_evaluating),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                activeInsight != null -> {
                    Text(
                        text = activeInsight.headline,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeInsight.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnimatedVisibility(visible = activeInsight.tips.isNotEmpty()) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeInsight.tips.forEach { tip ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = tip,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (insightState is InsightUiState.Error) {
                        Text(
                            text = insightState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    } else {
                        Text(
                            text = if (hasTransactions) {
                                stringResource(R.string.overview_ai_pulse_prompt)
                            } else {
                                stringResource(R.string.overview_ai_pulse_empty)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (hasTransactions) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRequestInsight,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("analyze_month_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.overview_ai_pulse_cta),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    items: List<CategoryBreakdownItem>,
    currency: CurrencyOption
) {
    val financeColors = ClaridadThemeTokens.financeColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, financeColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.overview_categories_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            items.forEach { item ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = item.category.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.category.displayNameEs,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = FinanceFormatters.formatCurrency(item.amountCents, currency),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${(item.fraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { item.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}
