package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.model.CurrencyOption
import com.example.model.FinanceCategory
import com.example.model.MoneyTransaction
import com.example.model.PurchaseDecision
import com.example.model.PurchaseEvaluation
import com.example.model.PurchaseUrgency
import com.example.model.PurchaseVerdict
import com.example.model.TransactionType
import com.example.model.UserFinancePreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para guardar tus datos.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "La sesión activa cambió; operación cancelada." }
        }
        return uid
    }

    private fun transactionsCol(uid: String) =
        db.collection("users").document(uid).collection("transactions")

    private fun evaluationsCol(uid: String) =
        db.collection("users").document(uid).collection("evaluations")

    private fun preferencesDoc(uid: String) =
        db.collection("users").document(uid).collection("settings").document("preferences")

    fun observeTransactions(userId: String): Flow<List<MoneyTransaction>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            transactionsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MoneyTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<MoneyTransaction> { it.dateEpochDay }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEvaluations(userId: String): Flow<List<PurchaseEvaluation>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/evaluations"
        emitAll(
            evaluationsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PurchaseEvaluation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePreferences(userId: String): Flow<UserFinancePreferences> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/settings/preferences"
        emitAll(
            preferencesDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserFinancePreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: UserFinancePreferences(userId = uid)
                    } else {
                        UserFinancePreferences(userId = uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTransaction(
        userId: String,
        type: TransactionType,
        amountCents: Long,
        title: String,
        category: FinanceCategory,
        note: String?,
        dateEpochDay: Long
    ): Result<String> {
        var docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "El concepto no puede estar vacío." }
            require(amountCents in 1L..99_999_999_999L) { "El monto debe ser mayor a cero." }
            require(category.type == type) { "La categoría no corresponde al tipo de movimiento." }
            require(dateEpochDay in 10_000L..60_000L) { "La fecha no es válida." }
            val cleanNote = note?.trim()?.take(300)?.ifEmpty { null }

            val docRef = transactionsCol(uid).document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "type" to type.name,
                "amountCents" to amountCents,
                "title" to cleanTitle,
                "category" to category.name,
                "note" to cleanNote,
                "dateEpochDay" to dateEpochDay,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        userId: String,
        transactionId: String,
        type: TransactionType,
        amountCents: Long,
        title: String,
        category: FinanceCategory,
        note: String?,
        dateEpochDay: Long
    ): Result<Unit> {
        val docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "ID de movimiento inválido." }
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "El concepto no puede estar vacío." }
            require(amountCents in 1L..99_999_999_999L) { "El monto debe ser mayor a cero." }
            require(category.type == type) { "La categoría no corresponde al tipo de movimiento." }
            require(dateEpochDay in 10_000L..60_000L) { "La fecha no es válida." }
            val cleanNote = note?.trim()?.take(300)?.ifEmpty { null }

            val updates = mapOf<String, Any?>(
                "type" to type.name,
                "amountCents" to amountCents,
                "title" to cleanTitle,
                "category" to category.name,
                "note" to (cleanNote ?: FieldValue.delete()),
                "dateEpochDay" to dateEpochDay,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            transactionsCol(uid).document(transactionId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "ID de movimiento inválido." }
            transactionsCol(uid).document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveEvaluation(
        userId: String,
        itemName: String,
        amountCents: Long,
        category: FinanceCategory,
        urgency: PurchaseUrgency,
        verdict: PurchaseVerdict,
        score: Int,
        headline: String,
        reasoning: String,
        impactSummary: String,
        smartTip: String
    ): Result<String> {
        var docPath = "users/$userId/evaluations"
        return try {
            val uid = requireUserId(userId)
            val cleanName = itemName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Nombre del artículo vacío." }
            require(amountCents in 1L..99_999_999_999L) { "Monto inválido." }
            require(category.type == TransactionType.EXPENSE) { "La categoría debe ser de gasto." }

            val docRef = evaluationsCol(uid).document()
            docPath = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "itemName" to cleanName,
                "amountCents" to amountCents,
                "category" to category.name,
                "urgency" to urgency.name,
                "verdict" to verdict.name,
                "score" to score.coerceIn(0, 100).toLong(),
                "headline" to headline.trim().take(160).ifEmpty { verdict.labelEs },
                "reasoning" to reasoning.trim().take(1200).ifEmpty { "Evaluación generada por IA." },
                "impactSummary" to impactSummary.trim().take(300).ifEmpty { "Impacto analizado en tu mes actual." },
                "smartTip" to smartTip.trim().take(400).ifEmpty { "Revisa tu balance antes de confirmar." },
                "decision" to PurchaseDecision.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateEvaluationDecision(
        userId: String,
        evaluationId: String,
        decision: PurchaseDecision
    ): Result<Unit> {
        val docPath = "users/$userId/evaluations/$evaluationId"
        return try {
            val uid = requireUserId(userId)
            require(evaluationId.isNotBlank()) { "ID de evaluación inválido." }
            require(decision == PurchaseDecision.BOUGHT || decision == PurchaseDecision.SAVED) {
                "La decisión final debe ser BOUGHT o SAVED."
            }
            evaluationsCol(uid).document(evaluationId).update(
                mapOf(
                    "decision" to decision.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEvaluation(userId: String, evaluationId: String): Result<Unit> {
        val docPath = "users/$userId/evaluations/$evaluationId"
        return try {
            val uid = requireUserId(userId)
            require(evaluationId.isNotBlank()) { "ID de evaluación inválido." }
            evaluationsCol(uid).document(evaluationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun savePreferences(
        userId: String,
        currency: CurrencyOption,
        savingsGoalPercent: Int,
        monthlyBudgetCents: Long?
    ): Result<Unit> {
        val docPath = "users/$userId/settings/preferences"
        return try {
            val uid = requireUserId(userId)
            val safeGoal = savingsGoalPercent.coerceIn(0, 90).toLong()
            val safeBudget = monthlyBudgetCents?.takeIf { it in 0L..99_999_999_999L }
            val ref = preferencesDoc(uid)
            val exists = ref.get().await().exists()
            if (exists) {
                val updates = mapOf<String, Any>(
                    "currencyCode" to currency.code,
                    "savingsGoalPercent" to safeGoal,
                    "monthlyBudgetCents" to (safeBudget ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "currencyCode" to currency.code,
                    "savingsGoalPercent" to safeGoal,
                    "monthlyBudgetCents" to safeBudget,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
