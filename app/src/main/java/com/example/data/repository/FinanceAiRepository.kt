package com.example.data.repository

import android.util.Log
import com.example.model.AiMonthlyInsight
import com.example.model.AiPurchaseResult
import com.example.model.CurrencyOption
import com.example.model.FinanceCategory
import com.example.model.FinanceFormatters
import com.example.model.MonthlySummary
import com.example.model.PurchaseUrgency
import com.example.model.PurchaseVerdict
import com.example.model.UserFinancePreferences
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FinanceAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class FinanceAiRepository {

    private val systemPrompt = content {
        text(
            """
            Eres el asesor financiero personal de la app Claridad.
            Hablas siempre en español neutro, claro, directo, empático y sin jerga innecesaria.
            Analizas con rigor matemático los ingresos, gastos, saldo disponible y meta de ahorro del usuario.
            Nunca inventes datos que no estén en el contexto proporcionado.
            Si el usuario aún no tiene ingresos registrados o su balance quedaría negativo, adviértelo con honestidad y calma.
            Responde estrictamente en el formato JSON solicitado.
            """.trimIndent()
        )
    }

    private val purchaseSchema = Schema.obj(
        properties = mapOf(
            "verdict" to Schema.enumeration(
                values = listOf("BUY", "WAIT", "SKIP"),
                description = "BUY si es una compra saludable y viable, WAIT si conviene esperar o planificarla, SKIP si compromete sus finanzas o es impulsiva."
            ),
            "score" to Schema.integer(
                description = "Puntuación de compatibilidad financiera del 0 al 100."
            ),
            "headline" to Schema.string(
                description = "Titular breve y claro en español (máximo 12 palabras)."
            ),
            "reasoning" to Schema.string(
                description = "Explicación personalizada en 2 a 4 oraciones usando las cifras reales del usuario."
            ),
            "impactSummary" to Schema.string(
                description = "Resumen corto del impacto numérico en el balance o presupuesto mensual."
            ),
            "smartTip" to Schema.string(
                description = "Un consejo práctico o alternativa concreta para optimizar esta decisión."
            )
        )
    )

    private val insightSchema = Schema.obj(
        properties = mapOf(
            "status" to Schema.enumeration(
                values = listOf("SALUDABLE", "ATENCION", "AJUSTE"),
                description = "Estado general de las finanzas del mes."
            ),
            "headline" to Schema.string(
                description = "Diagnóstico breve en una frase corta (máximo 12 palabras)."
            ),
            "summary" to Schema.string(
                description = "Resumen conciso de 2 oraciones sobre el balance, ritmo de gastos y ahorro del mes."
            ),
            "tips" to Schema.array(
                items = Schema.string(),
                description = "Exactamente 2 consejos concretos y accionables en español."
            )
        )
    )

    private fun purchaseConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = purchaseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun insightConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = insightSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPurchaseModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = purchaseConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackPurchaseModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = purchaseConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryInsightModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = insightConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackInsightModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = insightConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        suspend fun collectStream(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            return buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { collectStream(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) { collectStream(fallback) }
    }

    suspend fun evaluatePurchase(
        itemName: String,
        amountCents: Long,
        category: FinanceCategory,
        urgency: PurchaseUrgency,
        reason: String,
        monthLabel: String,
        summary: MonthlySummary,
        preferences: UserFinancePreferences
    ): AiPurchaseResult {
        val currency = preferences.resolvedCurrency()
        val fmt: (Long) -> String = { FinanceFormatters.formatCurrency(it, currency) }
        val remainingAfterPurchase = summary.netBalanceCents - amountCents
        val topCategoriesText = if (summary.expenseByCategory.isEmpty()) {
            "Sin gastos registrados todavía este mes."
        } else {
            summary.expenseByCategory.take(4).joinToString(", ") {
                "${it.category.displayNameEs}: ${fmt(it.amountCents)} (${(it.fraction * 100).toInt()}%)"
            }
        }
        val budgetText = preferences.monthlyBudgetCents?.let { budget ->
            "Límite mensual de gasto configurado: ${fmt(budget)} (restante antes de esta compra: ${fmt(budget - summary.totalExpenseCents)})."
        } ?: "Sin límite de gasto mensual fijo configurado."

        val prompt = """
            Evalúa si esta compra es buena o no para el usuario en $monthLabel:

            COMPRA A EVALUAR:
            - Artículo: $itemName
            - Precio: ${fmt(amountCents)} (${currency.code})
            - Categoría: ${category.displayNameEs}
            - Nivel de necesidad: ${urgency.labelEs} (${urgency.hintEs})
            - Contexto del usuario: ${reason.ifBlank { "No especificado" }}

            SITUACIÓN FINANCIERA REAL DEL MES ($monthLabel):
            - Ingresos totales: ${fmt(summary.totalIncomeCents)}
            - Gastos totales actuales: ${fmt(summary.totalExpenseCents)}
            - Balance neto disponible actual: ${fmt(summary.netBalanceCents)}
            - Balance restante SI realiza esta compra: ${fmt(remainingAfterPurchase)}
            - Tasa de ahorro actual: ${summary.savingsRatePercent}%
            - Meta de ahorro del usuario: ${preferences.savingsGoalPercent}%
            - $budgetText
            - Principales categorías de gasto: $topCategoriesText

            Emite tu veredicto honesto, claro y directo.
        """.trimIndent()

        val jsonString = streamJsonWithFallback(
            primary = primaryPurchaseModel,
            fallback = fallbackPurchaseModel,
            prompt = prompt
        )
        if (jsonString.isBlank()) {
            throw IllegalStateException("La IA devolvió una respuesta vacía.")
        }

        val json = JSONObject(jsonString)
        val verdict = PurchaseVerdict.fromRaw(json.optString("verdict"))
        val score = json.optInt("score", 50).coerceIn(0, 100)
        val headline = json.optString("headline").trim().ifEmpty { verdict.labelEs }
        val reasoning = json.optString("reasoning").trim()
            .ifEmpty { "No se pudo generar el detalle del análisis." }
        val impactSummary = json.optString("impactSummary").trim()
            .ifEmpty { "Balance tras compra: ${fmt(remainingAfterPurchase)}" }
        val smartTip = json.optString("smartTip").trim()
            .ifEmpty { "Evalúa si esta compra se alinea con tu meta de ahorro del ${preferences.savingsGoalPercent}%." }

        return AiPurchaseResult(
            verdict = verdict,
            score = score,
            headline = headline,
            reasoning = reasoning,
            impactSummary = impactSummary,
            smartTip = smartTip
        )
    }

    suspend fun generateMonthlyInsight(
        monthLabel: String,
        summary: MonthlySummary,
        preferences: UserFinancePreferences
    ): AiMonthlyInsight {
        val currency: CurrencyOption = preferences.resolvedCurrency()
        val fmt: (Long) -> String = { FinanceFormatters.formatCurrency(it, currency) }
        val categoriesText = summary.expenseByCategory.take(5).joinToString(", ") {
            "${it.category.displayNameEs}: ${fmt(it.amountCents)} (${(it.fraction * 100).toInt()}%)"
        }.ifEmpty { "Ningún gasto registrado" }

        val prompt = """
            Genera un pulso financiero mensual minimalista y claro para $monthLabel:
            - Ingresos del mes: ${fmt(summary.totalIncomeCents)} (${currency.code})
            - Gastos del mes: ${fmt(summary.totalExpenseCents)}
            - Balance neto: ${fmt(summary.netBalanceCents)}
            - Tasa de ahorro actual: ${summary.savingsRatePercent}% (meta: ${preferences.savingsGoalPercent}%)
            - Límite mensual: ${preferences.monthlyBudgetCents?.let(fmt) ?: "No definido"}
            - Distribución de gastos: $categoriesText
            - Ahorro acumulado evitando compras impulsivas: ${fmt(summary.savedByAdvisorCents)}
        """.trimIndent()

        val jsonString = streamJsonWithFallback(
            primary = primaryInsightModel,
            fallback = fallbackInsightModel,
            prompt = prompt
        )
        if (jsonString.isBlank()) {
            throw IllegalStateException("La IA devolvió una respuesta vacía.")
        }

        val json = JSONObject(jsonString)
        val status = json.optString("status", "ATENCION")
        val headline = json.optString("headline").trim().ifEmpty { "Resumen de $monthLabel" }
        val summaryText = json.optString("summary").trim()
            .ifEmpty { "Mantén un registro constante para mejorar tu balance mensual." }
        val tipsArray = json.optJSONArray("tips")
        val tips = buildList {
            if (tipsArray != null) {
                for (i in 0 until tipsArray.length()) {
                    val tip = tipsArray.optString(i).trim()
                    if (tip.isNotEmpty()) add(tip)
                }
            }
        }

        return AiMonthlyInsight(
            status = status,
            headline = headline,
            summary = summaryText,
            tips = tips.take(3)
        )
    }
}
