package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CurrencyOption
import com.example.model.FinanceCategory
import com.example.model.FinanceFormatters
import com.example.model.MonthlySummary
import com.example.model.PurchaseDecision
import com.example.model.PurchaseEvaluation
import com.example.model.PurchaseUrgency
import com.example.model.PurchaseVerdict
import com.example.model.TransactionType
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.ScoreGauge
import com.example.ui.theme.ClaridadThemeTokens
import com.example.ui.viewmodel.AdvisorUiState
import com.example.ui.viewmodel.DataUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvisorScreen(
    summary: MonthlySummary,
    currency: CurrencyOption,
    advisorState: AdvisorUiState,
    evaluationsState: DataUiState<List<PurchaseEvaluation>>,
    onEvaluatePurchase: (String, Long, FinanceCategory, PurchaseUrgency, String) -> Unit,
    onMarkDecision: (String, String, Long, FinanceCategory, PurchaseDecision) -> Unit,
    onDeleteEvaluation: (String) -> Unit
) {
    val financeColors = ClaridadThemeTokens.financeColors
    var itemName by rememberSaveable { mutableStateOf("") }
    var priceText by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf(FinanceCategory.SHOPPING.name) }
    var selectedUrgencyName by rememberSaveable { mutableStateOf(PurchaseUrgency.WANT.name) }
    var reasonText by rememberSaveable { mutableStateOf("") }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedCategory = FinanceCategory.fromRaw(selectedCategoryName, TransactionType.EXPENSE)
    val selectedUrgency = PurchaseUrgency.fromRaw(selectedUrgencyName)
    val parsedPriceCents = FinanceFormatters.parseAmountToCents(priceText)

    val expenseCategories = FinanceCategory.forType(TransactionType.EXPENSE)
    val evaluations = (evaluationsState as? DataUiState.Success)?.data.orEmpty()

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
            if (summary.savedByAdvisorCents > 0L) {
                item(key = "saved_banner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = financeColors.incomeContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = financeColors.income,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(
                                    R.string.advisor_saved_banner,
                                    FinanceFormatters.formatCurrency(summary.savedByAdvisorCents, currency)
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = financeColors.income
                            )
                        }
                    }
                }
            }

            item(key = "advisor_form") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, financeColors.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.advisor_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.advisor_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = itemName,
                            onValueChange = {
                                if (it.length <= 100) itemName = it
                                formError = null
                            },
                            label = { Text(stringResource(R.string.advisor_item_label)) },
                            placeholder = { Text(stringResource(R.string.advisor_item_placeholder)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = financeColors.cardBorder,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("advisor_item_input")
                        )

                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { input ->
                                val filtered = input.filter { it.isDigit() || it == '.' || it == ',' }
                                if (filtered.length <= 14) priceText = filtered
                                formError = null
                            },
                            label = { Text(stringResource(R.string.advisor_price_label)) },
                            prefix = {
                                Text(
                                    text = "${currency.symbol} ",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = financeColors.cardBorder,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("advisor_price_input")
                        )

                        // Instant mathematical impact preview before even calling AI
                        if (parsedPriceCents != null) {
                            val remainingAfter = summary.netBalanceCents - parsedPriceCents
                            val previewText = if (summary.netBalanceCents > 0L) {
                                val pct = ((parsedPriceCents.toDouble() / summary.netBalanceCents.toDouble()) * 100.0).toInt()
                                "Equivale al $pct% de tu balance actual · Restaría ${FinanceFormatters.formatCurrency(remainingAfter, currency)}"
                            } else {
                                "Tu balance actual es ${FinanceFormatters.formatCurrency(summary.netBalanceCents, currency)}"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = previewText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.advisor_urgency_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PurchaseUrgency.entries.forEach { urgency ->
                                    val selected = urgency == selectedUrgency
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedUrgencyName = urgency.name },
                                        label = { Text(urgency.labelEs) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("urgency_chip_${urgency.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.field_category),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                expenseCategories.forEach { cat ->
                                    val selected = cat == selectedCategory
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedCategoryName = cat.name },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = cat.icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text(cat.displayNameEs) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("advisor_cat_${cat.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = reasonText,
                            onValueChange = { if (it.length <= 220) reasonText = it },
                            label = { Text(stringResource(R.string.advisor_reason_label)) },
                            placeholder = { Text(stringResource(R.string.advisor_reason_placeholder)) },
                            maxLines = 2,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = financeColors.cardBorder,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("advisor_reason_input")
                        )

                        formError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        val isEvaluating = advisorState is AdvisorUiState.Loading
                        val itemErrText = stringResource(R.string.error_advisor_item)
                        val priceErrText = stringResource(R.string.error_advisor_price)

                        Button(
                            onClick = {
                                val cleanItem = itemName.trim()
                                val cents = FinanceFormatters.parseAmountToCents(priceText)
                                when {
                                    cleanItem.isEmpty() -> formError = itemErrText
                                    cents == null -> formError = priceErrText
                                    else -> {
                                        formError = null
                                        onEvaluatePurchase(
                                            cleanItem,
                                            cents,
                                            selectedCategory,
                                            selectedUrgency,
                                            reasonText.trim()
                                        )
                                    }
                                }
                            },
                            enabled = !isEvaluating,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("evaluate_purchase_submit_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            if (isEvaluating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(stringResource(R.string.advisor_evaluating))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.advisor_evaluate_cta),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            item(key = "advisor_result") {
                AnimatedVisibility(
                    visible = advisorState is AdvisorUiState.ResultReady || advisorState is AdvisorUiState.Error,
                    enter = fadeIn() + expandVertically()
                ) {
                    when (advisorState) {
                        is AdvisorUiState.Error -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = advisorState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }

                        is AdvisorUiState.ResultReady -> {
                            AdvisorVerdictCard(
                                state = advisorState,
                                currency = currency,
                                onMarkDecision = onMarkDecision
                            )
                        }

                        else -> Unit
                    }
                }
            }

            item(key = "history_header") {
                Text(
                    text = stringResource(R.string.advisor_history_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (evaluations.isEmpty()) {
                item(key = "history_empty") {
                    MinimalEmptyState(
                        icon = Icons.Rounded.ShoppingBag,
                        title = stringResource(R.string.advisor_history_title),
                        subtitle = stringResource(R.string.advisor_history_empty)
                    )
                }
            } else {
                items(
                    items = evaluations,
                    key = { it.id }
                ) { eval ->
                    EvaluationHistoryCard(
                        evaluation = eval,
                        currency = currency,
                        onMarkDecision = { decision ->
                            onMarkDecision(
                                eval.id,
                                eval.itemName,
                                eval.amountCents,
                                eval.resolvedCategory(),
                                decision
                            )
                        },
                        onDelete = { onDeleteEvaluation(eval.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdvisorVerdictCard(
    state: AdvisorUiState.ResultReady,
    currency: CurrencyOption,
    onMarkDecision: (String, String, Long, FinanceCategory, PurchaseDecision) -> Unit
) {
    val financeColors = ClaridadThemeTokens.financeColors
    val (accent, container) = when (state.result.verdict) {
        PurchaseVerdict.BUY -> financeColors.income to financeColors.incomeContainer
        PurchaseVerdict.WAIT -> financeColors.caution to financeColors.cautionContainer
        PurchaseVerdict.SKIP -> financeColors.expense to financeColors.expenseContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("advisor_verdict_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = container
                    ) {
                        Text(
                            text = state.result.verdict.labelEs,
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = state.result.headline,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${state.itemName} · ${FinanceFormatters.formatCurrency(state.amountCents, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                ScoreGauge(
                    score = state.result.score,
                    accentColor = accent,
                    trackColor = container
                )
            }

            Text(
                text = state.result.reasoning,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(R.string.advisor_impact_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = state.result.impactSummary,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(financeColors.aiGoldContainer.copy(alpha = 0.7f))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = financeColors.aiGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.advisor_tip_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = financeColors.aiGold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.result.smartTip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            val evalId = state.evaluationId
            if (evalId != null && state.decision == PurchaseDecision.PENDING) {
                HorizontalDivider(color = financeColors.cardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onMarkDecision(
                                evalId,
                                state.itemName,
                                state.amountCents,
                                state.category,
                                PurchaseDecision.SAVED
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("advisor_mark_saved_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.advisor_action_skip))
                    }
                    Button(
                        onClick = {
                            onMarkDecision(
                                evalId,
                                state.itemName,
                                state.amountCents,
                                state.category,
                                PurchaseDecision.BOUGHT
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("advisor_mark_bought_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(stringResource(R.string.advisor_action_buy))
                    }
                }
            } else if (state.decision != PurchaseDecision.PENDING) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = financeColors.income,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Decisión registrada: ${state.decision.labelEs}",
                        style = MaterialTheme.typography.labelLarge,
                        color = financeColors.income
                    )
                }
            }
        }
    }
}

@Composable
private fun EvaluationHistoryCard(
    evaluation: PurchaseEvaluation,
    currency: CurrencyOption,
    onMarkDecision: (PurchaseDecision) -> Unit,
    onDelete: () -> Unit
) {
    val financeColors = ClaridadThemeTokens.financeColors
    val verdict = evaluation.resolvedVerdict()
    val decision = evaluation.resolvedDecision()
    val (accent, container) = when (verdict) {
        PurchaseVerdict.BUY -> financeColors.income to financeColors.incomeContainer
        PurchaseVerdict.WAIT -> financeColors.caution to financeColors.cautionContainer
        PurchaseVerdict.SKIP -> financeColors.expense to financeColors.expenseContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("evaluation_history_${evaluation.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, financeColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = container
                        ) {
                            Text(
                                text = "${verdict.labelEs} · ${evaluation.score}/100",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (decision != PurchaseDecision.PENDING) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = decision.labelEs,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${evaluation.itemName} · ${FinanceFormatters.formatCurrency(evaluation.amountCents, currency)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = evaluation.headline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_evaluation_${evaluation.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (decision == PurchaseDecision.PENDING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onMarkDecision(PurchaseDecision.SAVED) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.advisor_action_skip),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Button(
                        onClick = { onMarkDecision(PurchaseDecision.BOUGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.advisor_action_buy),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
