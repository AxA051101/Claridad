package com.example.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalDining
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TransactionType(val labelEs: String) {
    INCOME("Ingreso"),
    EXPENSE("Gasto");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class FinanceCategory(
    val displayNameEs: String,
    val type: TransactionType,
    val icon: ImageVector
) {
    // Income
    SALARY("Sueldo", TransactionType.INCOME, Icons.Rounded.AccountBalanceWallet),
    FREELANCE("Freelance", TransactionType.INCOME, Icons.Rounded.WorkOutline),
    INVESTMENT("Inversiones", TransactionType.INCOME, Icons.AutoMirrored.Rounded.TrendingUp),
    GIFT("Regalo", TransactionType.INCOME, Icons.Rounded.CardGiftcard),
    OTHER_INCOME("Otros ingresos", TransactionType.INCOME, Icons.Rounded.MoreHoriz),

    // Expense
    FOOD("Comida", TransactionType.EXPENSE, Icons.Rounded.LocalDining),
    HOUSING("Hogar", TransactionType.EXPENSE, Icons.Rounded.Home),
    TRANSPORT("Transporte", TransactionType.EXPENSE, Icons.Rounded.DirectionsBus),
    SHOPPING("Compras", TransactionType.EXPENSE, Icons.Rounded.Checkroom),
    ENTERTAINMENT("Ocio", TransactionType.EXPENSE, Icons.Rounded.LocalMovies),
    HEALTH("Salud", TransactionType.EXPENSE, Icons.Rounded.FavoriteBorder),
    SUBSCRIPTIONS("Suscripciones", TransactionType.EXPENSE, Icons.Rounded.Repeat),
    EDUCATION("Educación", TransactionType.EXPENSE, Icons.Rounded.School),
    OTHER_EXPENSE("Otros gastos", TransactionType.EXPENSE, Icons.Rounded.MoreHoriz);

    companion object {
        fun forType(type: TransactionType): List<FinanceCategory> =
            entries.filter { it.type == type }

        fun fromRaw(raw: String?, fallbackType: TransactionType = TransactionType.EXPENSE): FinanceCategory =
            entries.firstOrNull { it.name == raw }
                ?: if (fallbackType == TransactionType.INCOME) OTHER_INCOME else OTHER_EXPENSE
    }
}

enum class PurchaseUrgency(val labelEs: String, val hintEs: String) {
    ESSENTIAL("Esencial", "Lo necesitas para vivir o trabajar"),
    USEFUL("Útil", "Mejora tu día a día"),
    WANT("Deseo", "Gusto personal o capricho");

    companion object {
        fun fromRaw(raw: String?): PurchaseUrgency =
            entries.firstOrNull { it.name == raw } ?: WANT
    }
}

enum class PurchaseVerdict(val labelEs: String) {
    BUY("Buena compra"),
    WAIT("Mejor esperar"),
    SKIP("No recomendada");

    companion object {
        fun fromRaw(raw: String?): PurchaseVerdict =
            entries.firstOrNull { it.name == raw } ?: WAIT
    }
}

enum class PurchaseDecision(val labelEs: String) {
    PENDING("Pendiente"),
    BOUGHT("Comprado"),
    SAVED("Ahorrado");

    companion object {
        fun fromRaw(raw: String?): PurchaseDecision =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class CurrencyOption(val code: String, val symbol: String, val labelEs: String) {
    USD("USD", "$", "USD ($)"),
    MXN("MXN", "$", "MXN ($)"),
    EUR("EUR", "€", "EUR (€)"),
    COP("COP", "$", "COP ($)"),
    ARS("ARS", "$", "ARS ($)"),
    CLP("CLP", "$", "CLP ($)"),
    PEN("PEN", "S/", "PEN (S/)");

    companion object {
        fun fromCode(code: String?): CurrencyOption =
            entries.firstOrNull { it.code == code } ?: USD
    }
}

@Keep
@IgnoreExtraProperties
data class MoneyTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val amountCents: Long = 0L,
    val title: String = "",
    val category: String = FinanceCategory.OTHER_EXPENSE.name,
    val note: String? = null,
    val dateEpochDay: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): TransactionType = TransactionType.fromRaw(type)
    fun resolvedCategory(): FinanceCategory = FinanceCategory.fromRaw(category, resolvedType())
}

@Keep
@IgnoreExtraProperties
data class PurchaseEvaluation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemName: String = "",
    val amountCents: Long = 0L,
    val category: String = FinanceCategory.SHOPPING.name,
    val urgency: String = PurchaseUrgency.WANT.name,
    val verdict: String = PurchaseVerdict.WAIT.name,
    val score: Long = 50L,
    val headline: String = "",
    val reasoning: String = "",
    val impactSummary: String = "",
    val smartTip: String = "",
    val decision: String = PurchaseDecision.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): FinanceCategory =
        FinanceCategory.fromRaw(category, TransactionType.EXPENSE)

    fun resolvedUrgency(): PurchaseUrgency = PurchaseUrgency.fromRaw(urgency)
    fun resolvedVerdict(): PurchaseVerdict = PurchaseVerdict.fromRaw(verdict)
    fun resolvedDecision(): PurchaseDecision = PurchaseDecision.fromRaw(decision)
}

@Keep
@IgnoreExtraProperties
data class UserFinancePreferences(
    val userId: String = "",
    val currencyCode: String = CurrencyOption.USD.code,
    val savingsGoalPercent: Long = 20L,
    val monthlyBudgetCents: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCurrency(): CurrencyOption = CurrencyOption.fromCode(currencyCode)
}

data class CategoryBreakdownItem(
    val category: FinanceCategory,
    val amountCents: Long,
    val fraction: Float
)

data class MonthlySummary(
    val totalIncomeCents: Long = 0L,
    val totalExpenseCents: Long = 0L,
    val netBalanceCents: Long = 0L,
    val savingsRatePercent: Int = 0,
    val expenseByCategory: List<CategoryBreakdownItem> = emptyList(),
    val savedByAdvisorCents: Long = 0L,
    val transactionCount: Int = 0
)

data class AiPurchaseResult(
    val verdict: PurchaseVerdict,
    val score: Int,
    val headline: String,
    val reasoning: String,
    val impactSummary: String,
    val smartTip: String
)

data class AiMonthlyInsight(
    val status: String,
    val headline: String,
    val summary: String,
    val tips: List<String>
)

data class YearMonthKey(val year: Int, val month: Int) {
    fun previous(): YearMonthKey =
        if (month == 1) YearMonthKey(year - 1, 12) else YearMonthKey(year, month - 1)

    fun next(): YearMonthKey =
        if (month == 12) YearMonthKey(year + 1, 1) else YearMonthKey(year, month + 1)
}
