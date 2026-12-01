package com.example.lifeos.domain.finance

import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.summarizeFinance
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class BudgetStatusItem(
    val category: String,
    val limitAmount: Double,
    val spentAmount: Double,
    val currency: String,
    val utilizationPct: Int,
    val isOverBudget: Boolean,
)

data class SavingsGoalStatusItem(
    val id: String,
    val title: String,
    val targetAmount: Double,
    val currentAmount: Double,
    val currency: String,
    val progressPct: Int,
)

data class DebtStatusItem(
    val id: String,
    val title: String,
    val balance: Double,
    val aprPct: Double,
    val monthlyPayment: Double,
    val estimatedPayoffMonths: Int,
)

data class SpendingAnomaly(
    val category: String,
    val title: String,
    val amount: Double,
    val baselineAvg: Double,
    val multiplier: Double,
    val currency: String,
)

data class FinanceHealthReport(
    val currency: String,
    val totalIncome: Double,
    val totalExpenses: Double,
    val netCashFlow: Double,
    val savingsRatePct: Int,
    val totalDebt: Double,
    val monthlyRecurringTotal: Double,
    val healthScore: Int, // 0..100
    val budgets: List<BudgetStatusItem>,
    val savingsGoals: List<SavingsGoalStatusItem>,
    val debts: List<DebtStatusItem>,
    val anomalies: List<SpendingAnomaly>,
    val forecast90dNet: Double,
    val summaryText: String,
)

object FinanceIntelligenceEngine {

    fun analyze(
        entries: List<FeatureRecord>,
        budgets: List<FeatureRecord> = emptyList(),
        savingsGoals: List<FeatureRecord> = emptyList(),
        debts: List<FeatureRecord> = emptyList(),
        recurring: List<FeatureRecord> = emptyList(),
    ): FinanceHealthReport {
        val base = summarizeFinance(entries)
        val spentByCategory = mutableMapOf<String, Double>()
        entries.filter { it.status == "Expense" || it.fields["kind"]?.equals("Expense", ignoreCase = true) == true }
            .forEach { e ->
                val cat = e.fields["category"]?.trim()?.ifBlank { "General" } ?: "General"
                val amt = e.fields["amount"]?.toDoubleOrNull() ?: 0.0
                spentByCategory[cat.lowercase()] = (spentByCategory[cat.lowercase()] ?: 0.0) + amt
            }

        val budgetStatuses = budgets.map { b ->
            val cat = b.fields["category"]?.trim()?.ifBlank { b.fields["title"].orEmpty() }?.ifBlank { "General" } ?: "General"
            val limit = max(1.0, b.fields["limit"]?.toDoubleOrNull() ?: b.fields["amount"]?.toDoubleOrNull() ?: 500.0)
            val spent = spentByCategory[cat.lowercase()] ?: 0.0
            val pct = ((spent / limit) * 100.0).roundToInt().coerceAtLeast(0)
            BudgetStatusItem(
                category = cat,
                limitAmount = limit,
                spentAmount = spent,
                currency = base.currency,
                utilizationPct = pct,
                isOverBudget = spent > limit,
            )
        }.sortedByDescending { it.utilizationPct }

        val savingsItems = savingsGoals.map { s ->
            val target = max(1.0, s.fields["target"]?.toDoubleOrNull() ?: s.fields["amount"]?.toDoubleOrNull() ?: 1000.0)
            val current = max(0.0, s.fields["current"]?.toDoubleOrNull() ?: s.fields["saved"]?.toDoubleOrNull() ?: 0.0)
            SavingsGoalStatusItem(
                id = s.id,
                title = s.fields["title"]?.ifBlank { "Savings Goal" } ?: "Savings Goal",
                targetAmount = target,
                currentAmount = current,
                currency = base.currency,
                progressPct = ((current / target) * 100.0).roundToInt().coerceIn(0, 100),
            )
        }

        val debtItems = debts.map { d ->
            val bal = max(0.0, d.fields["balance"]?.toDoubleOrNull() ?: d.fields["amount"]?.toDoubleOrNull() ?: 0.0)
            val apr = (d.fields["apr"]?.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 99.0)
            val payment = max(1.0, d.fields["monthly_payment"]?.toDoubleOrNull() ?: (bal * 0.05).coerceAtLeast(50.0))
            val months = estimateDebtMonths(bal, apr, payment)
            DebtStatusItem(
                id = d.id,
                title = d.fields["title"]?.ifBlank { "Debt Account" } ?: "Debt Account",
                balance = bal,
                aprPct = apr,
                monthlyPayment = payment,
                estimatedPayoffMonths = months,
            )
        }

        val recurringTotal = recurring.filter { !it.status.equals("Paused", ignoreCase = true) }
            .sumOf { r ->
                val amt = r.fields["amount"]?.toDoubleOrNull() ?: 0.0
                when (r.fields["cadence"]?.lowercase()) {
                    "weekly" -> amt * 4.33
                    "yearly", "annual" -> amt / 12.0
                    else -> amt
                }
            }

        val anomalies = detectSpendingAnomalies(entries, base.currency)
        val totalDebt = debtItems.sumOf { it.balance }
        val overBudgets = budgetStatuses.count { it.isOverBudget }

        // Deterministic 0..100 Financial Health Score grounded in real logged entries
        var score = 60
        if (entries.isEmpty() && budgets.isEmpty() && debts.isEmpty()) {
            score = 50
        } else {
            score += when {
                base.savingsRatePct >= 25 -> 22
                base.savingsRatePct >= 10 -> 12
                base.savingsRatePct > 0 -> 4
                base.totalIncome > 0 && base.netCashFlow < 0 -> -20
                else -> -8
            }
            score -= overBudgets * 10
            score -= anomalies.size * 5
            if (totalDebt > 0 && base.totalIncome > 0 && totalDebt > base.totalIncome * 6) score -= 12
            if (savingsItems.any { it.progressPct >= 50 }) score += 8
            if (budgets.isNotEmpty() && overBudgets == 0) score += 8
        }
        score = score.coerceIn(5, 100)

        val forecast90dNet = (base.netCashFlow - recurringTotal) * 3.0
        val reportSummary = buildString {
            append("Financial Health Score: $score/100 (${base.currency}). ")
            append("Net cash flow: ${base.netCashFlow.roundToInt()} (${base.savingsRatePct}% savings rate). ")
            if (budgetStatuses.isNotEmpty()) append("${budgetStatuses.size} budget(s) tracked ($overBudgets over limit). ")
            if (totalDebt > 0) append("Total debt: ${totalDebt.roundToInt()} ${base.currency}. ")
            if (recurringTotal > 0) append("Recurring obligations ~${recurringTotal.roundToInt()}/mo. ")
            if (anomalies.isNotEmpty()) append("${anomalies.size} spending anomaly flag(s) detected.")
        }.trim()

        return FinanceHealthReport(
            currency = base.currency,
            totalIncome = base.totalIncome,
            totalExpenses = base.totalExpenses,
            netCashFlow = base.netCashFlow,
            savingsRatePct = base.savingsRatePct,
            totalDebt = totalDebt,
            monthlyRecurringTotal = recurringTotal,
            healthScore = score,
            budgets = budgetStatuses,
            savingsGoals = savingsItems,
            debts = debtItems,
            anomalies = anomalies,
            forecast90dNet = forecast90dNet,
            summaryText = reportSummary,
        )
    }

    fun detectSpendingAnomalies(entries: List<FeatureRecord>, currency: String): List<SpendingAnomaly> {
        val expenses = entries.filter { it.status == "Expense" || it.fields["kind"]?.equals("Expense", ignoreCase = true) == true }
        if (expenses.size < 3) return emptyList()
        val byCat = expenses.groupBy { it.fields["category"]?.trim()?.ifBlank { "General" } ?: "General" }
        val allAmounts = expenses.mapNotNull { it.fields["amount"]?.toDoubleOrNull() }.filter { it > 0.0 }
        if (allAmounts.size < 3) return emptyList()
        val globalMean = allAmounts.average()
        val globalStd = sqrt(allAmounts.map { (it - globalMean) * (it - globalMean) }.average())

        val out = mutableListOf<SpendingAnomaly>()
        for ((cat, items) in byCat) {
            val vals = items.mapNotNull { it.fields["amount"]?.toDoubleOrNull() }.filter { it > 0.0 }
            val baseline = if (vals.size >= 3) vals.average() else globalMean
            items.forEach { rec ->
                val amt = rec.fields["amount"]?.toDoubleOrNull() ?: return@forEach
                val mult = amt / max(1.0, baseline)
                if (mult >= 2.0 && (amt > globalMean + globalStd || amt >= baseline * 2.2)) {
                    out += SpendingAnomaly(
                        category = cat,
                        title = rec.fields["title"]?.ifBlank { cat } ?: cat,
                        amount = amt,
                        baselineAvg = baseline,
                        multiplier = (mult * 10).roundToInt() / 10.0,
                        currency = currency,
                    )
                }
            }
        }
        return out.sortedByDescending { it.multiplier }.take(6)
    }

    private fun estimateDebtMonths(balance: Double, aprPct: Double, monthlyPayment: Double): Int {
        if (balance <= 0.0) return 0
        var rem = balance
        val monthlyRate = (aprPct / 100.0) / 12.0
        var months = 0
        while (rem > 0.5 && months < 360) {
            rem = rem * (1.0 + monthlyRate) - monthlyPayment
            months++
            if (months == 1 && rem >= balance) return 360
        }
        return months
    }
}
