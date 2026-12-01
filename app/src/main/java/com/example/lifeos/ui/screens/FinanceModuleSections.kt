package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class FinanceAddDialogKind {
    BUDGET,
    SAVINGS,
    DEBT,
    RECURRING,
}

@Composable
internal fun FinanceIntelligenceSection(
    vm: LifeosViewModel,
    entries: List<FeatureRecord>,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val budgets by vm.financeBudgets.collectAsStateWithLifecycle()
    val savings by vm.financeSavings.collectAsStateWithLifecycle()
    val debts by vm.financeDebts.collectAsStateWithLifecycle()
    val recurring by vm.financeRecurring.collectAsStateWithLifecycle()
    val wealthMissions by vm.wealthMissions.collectAsStateWithLifecycle()
    val featureFlags by vm.featureFlagsX.collectAsStateWithLifecycle()
    var showWealthDialog by remember { mutableStateOf(false) }

    val report = remember(entries, budgets, savings, debts, recurring) {
        vm.computeFinancialIntelligence()
    }

    var addDialog by remember { mutableStateOf<FinanceAddDialogKind?>(null) }

    val scoreTone = when {
        report.healthScore >= 75 -> "accent"
        report.healthScore >= 50 -> "info"
        else -> "bad"
    }

    LifeosCard(
        accentBorder = if (report.healthScore < 50) c.bad else c.accentDim,
        stripeColor = if (report.healthScore < 50) c.bad else c.accent,
        testTag = "finance_intelligence_card",
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow("FINANCIAL INTELLIGENCE ENGINE")
            StatusPill("Health ${report.healthScore}/100", scoreTone)
        }
        Text(report.summaryText, style = MaterialTheme.typography.bodyMedium, color = c.text)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                label = "90d Forecast",
                value = "${report.forecast90dNet.roundToInt()}",
                icon = Icons.Outlined.TrendingUp,
                accentColor = if (report.forecast90dNet >= 0) c.accent else c.bad,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Total Debt",
                value = "${report.totalDebt.roundToInt()}",
                icon = Icons.Outlined.AccountBalance,
                accentColor = if (report.totalDebt > 0) c.warn else c.accent,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Recurring/mo",
                value = "${report.monthlyRecurringTotal.roundToInt()}",
                icon = Icons.Outlined.Payments,
                accentColor = c.info,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryBtn("+ Budget", icon = Icons.Outlined.Add, onClick = { addDialog = FinanceAddDialogKind.BUDGET }, testTag = "fin_add_budget_btn")
            SecondaryBtn("+ Savings Goal", icon = Icons.Outlined.Savings, onClick = { addDialog = FinanceAddDialogKind.SAVINGS }, testTag = "fin_add_savings_btn")
            SecondaryBtn("+ Debt", icon = Icons.Outlined.AccountBalance, onClick = { addDialog = FinanceAddDialogKind.DEBT }, testTag = "fin_add_debt_btn")
            SecondaryBtn("+ Recurring", icon = Icons.Outlined.Payments, onClick = { addDialog = FinanceAddDialogKind.RECURRING }, testTag = "fin_add_recurring_btn")
        }
    }

    if (report.anomalies.isNotEmpty()) {
        LifeosCard(accentBorder = c.warnLine, stripeColor = c.warn, testTag = "finance_anomalies_card") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = c.warn)
                Eyebrow("SPENDING ANOMALIES (${report.anomalies.size})", color = c.warn)
            }
            report.anomalies.forEach { a ->
                MutedText("• ${a.title} (${a.category}): ${a.amount.roundToInt()} ${a.currency} (${a.multiplier}x baseline avg ${a.baselineAvg.roundToInt()})")
            }
        }
    }

    if (budgets.isNotEmpty()) {
        LifeosCard(testTag = "finance_budgets_card") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("CATEGORY BUDGETS (${budgets.size})")
                QuietBtn("+ Add", onClick = { addDialog = FinanceAddDialogKind.BUDGET })
            }
            report.budgets.forEachIndexed { idx, b ->
                val raw = budgets.getOrNull(idx)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.category, style = MaterialTheme.typography.titleSmall, color = c.text)
                            MutedText("${b.spentAmount.roundToInt()} / ${b.limitAmount.roundToInt()} ${b.currency} (${b.utilizationPct}%)")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(if (b.isOverBudget) "OVER LIMIT" else "${b.utilizationPct}%", if (b.isOverBudget) "bad" else "accent")
                            if (raw != null) {
                                IconButton(onClick = { scope.launch { vm.deleteFeatureRecord(raw.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete budget", tint = c.muted)
                                }
                            }
                        }
                    }
                    ProgressBar(fraction = (b.utilizationPct / 100f).coerceIn(0f, 1f))
                }
            }
        }
    }

    if (savings.isNotEmpty()) {
        LifeosCard(testTag = "finance_savings_card") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("SAVINGS GOALS (${savings.size})")
                QuietBtn("+ Add", onClick = { addDialog = FinanceAddDialogKind.SAVINGS })
            }
            report.savingsGoals.forEach { s ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                            MutedText("${s.currentAmount.roundToInt()} / ${s.targetAmount.roundToInt()} ${s.currency} (${s.progressPct}%)")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill("${s.progressPct}%", if (s.progressPct >= 50) "accent" else "info")
                            IconButton(onClick = { scope.launch { vm.deleteFeatureRecord(s.id) } }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete savings goal", tint = c.muted)
                            }
                        }
                    }
                    ProgressBar(fraction = (s.progressPct / 100f).coerceIn(0f, 1f))
                }
            }
        }
    }

    if (debts.isNotEmpty()) {
        LifeosCard(testTag = "finance_debts_card") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("DEBT PAYOFF TRACKER (${debts.size})")
                QuietBtn("+ Add", onClick = { addDialog = FinanceAddDialogKind.DEBT })
            }
            report.debts.forEach { d ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                        MutedText("Balance ${d.balance.roundToInt()} · ${d.aprPct}% APR · ${d.monthlyPayment.roundToInt()}/mo · Est. ${d.estimatedPayoffMonths} mo")
                    }
                    IconButton(onClick = { scope.launch { vm.deleteFeatureRecord(d.id) } }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete debt", tint = c.muted)
                    }
                }
            }
        }
    }

    if (recurring.isNotEmpty()) {
        LifeosCard(testTag = "finance_recurring_card") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("RECURRING OBLIGATIONS (${recurring.size})")
                QuietBtn("+ Add", onClick = { addDialog = FinanceAddDialogKind.RECURRING })
            }
            recurring.forEach { r ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.fields["title"] ?: "Recurring", style = MaterialTheme.typography.titleSmall, color = c.text)
                        MutedText("${r.fields["amount"] ?: "0"} ${report.currency} · ${r.fields["cadence"] ?: "Monthly"}")
                    }
                    IconButton(onClick = { scope.launch { vm.deleteFeatureRecord(r.id) } }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete recurring", tint = c.muted)
                    }
                }
            }
        }
    }

    if (featureFlags.isEnabled(com.example.lifeos.domain.LifeXFeatureFlag.WEALTH_BUILDER)) {
        LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent, testTag = "wealth_builder_card") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("WEALTH BUILDER MISSIONS (${wealthMissions.size})")
                QuietBtn("+ Mission", onClick = { showWealthDialog = true }, testTag = "wealth_add_btn")
            }
            if (wealthMissions.isEmpty()) {
                MutedText("Turn financial targets (Savings, Debt Payoff, Emergency Runway, Investing) into visual milestone missions.")
            } else {
                wealthMissions.forEach { m ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${m.title} (${m.kind})", style = MaterialTheme.typography.titleSmall, color = c.text)
                                val eta = m.monthsToTarget?.let { if (it == 0) "Target reached!" else "Est. $it mo" } ?: "Set monthly plan"
                                MutedText("${m.currentAmount.roundToInt()} / ${m.targetAmount.roundToInt()} · $eta")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                QuietBtn("+100", onClick = { scope.launch { vm.contributeWealthMission(m, 100.0) } }, testTag = "wealth_contrib_${m.id}")
                                IconButton(onClick = { scope.launch { vm.deleteWealthMission(m.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete mission", tint = c.muted)
                                }
                            }
                        }
                        ProgressBar(fraction = m.progressFraction)
                    }
                }
            }
        }
    }

    if (showWealthDialog) {
        var mTitle by remember { mutableStateOf("") }
        var mKind by remember { mutableStateOf("SAVINGS") }
        var mTarget by remember { mutableStateOf("2000") }
        var mCurrent by remember { mutableStateOf("200") }
        var mMonthly by remember { mutableStateOf("250") }
        AlertDialog(
            onDismissRequest = { showWealthDialog = false },
            containerColor = c.surface,
            title = { Text("New Wealth Mission", color = c.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SAVINGS", "DEBT", "RUNWAY", "INVEST").forEach { k ->
                            FilterChipPill(k, mKind == k, { mKind = k })
                        }
                    }
                    LifeosTextField(mTitle, { mTitle = it }, "Mission title *", testTag = "wealth_dlg_title")
                    LifeosTextField(mTarget, { mTarget = it }, "Target amount *", keyboardType = KeyboardType.Decimal, testTag = "wealth_dlg_target")
                    LifeosTextField(mCurrent, { mCurrent = it }, "Current amount", keyboardType = KeyboardType.Decimal, testTag = "wealth_dlg_current")
                    LifeosTextField(mMonthly, { mMonthly = it }, "Monthly contribution", keyboardType = KeyboardType.Decimal, testTag = "wealth_dlg_monthly")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = mTitle.isNotBlank() && (mTarget.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        scope.launch {
                            vm.saveWealthMission(
                                title = mTitle,
                                kind = mKind,
                                targetAmount = mTarget.toDoubleOrNull() ?: 1000.0,
                                currentAmount = mCurrent.toDoubleOrNull() ?: 0.0,
                                monthlyContribution = mMonthly.toDoubleOrNull() ?: 0.0,
                            )
                            showWealthDialog = false
                        }
                    },
                    modifier = Modifier.testTag("wealth_dlg_save"),
                ) { Text("Save", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { showWealthDialog = false }) { Text("Cancel", color = c.muted) } },
        )
    }

    addDialog?.let { kind ->
        FinanceAddSubRecordDialog(
            kind = kind,
            onDismiss = { addDialog = null },
            onSaveBudget = { cat, limit ->
                scope.launch { vm.saveFinanceBudget(cat, limit) }
                addDialog = null
            },
            onSaveSavings = { title, target, cur ->
                scope.launch { vm.saveFinanceSavingsGoal(title, target, cur) }
                addDialog = null
            },
            onSaveDebt = { title, bal, apr, pay ->
                scope.launch { vm.saveFinanceDebt(title, bal, apr, pay) }
                addDialog = null
            },
            onSaveRecurring = { title, amt, cadence ->
                scope.launch { vm.saveFinanceRecurring(title, amt, cadence) }
                addDialog = null
            },
        )
    }
}

@Composable
private fun FinanceAddSubRecordDialog(
    kind: FinanceAddDialogKind,
    onDismiss: () -> Unit,
    onSaveBudget: (String, Double) -> Unit,
    onSaveSavings: (String, Double, Double) -> Unit,
    onSaveDebt: (String, Double, Double, Double) -> Unit,
    onSaveRecurring: (String, Double, String) -> Unit,
) {
    val c = LocalLifeosColors.current
    var text1 by remember(kind) { mutableStateOf("") }
    var num1 by remember(kind) { mutableStateOf("") }
    var num2 by remember(kind) { mutableStateOf("") }
    var num3 by remember(kind) { mutableStateOf("") }
    var cadence by remember(kind) { mutableStateOf("Monthly") }

    val title = when (kind) {
        FinanceAddDialogKind.BUDGET -> "New Category Budget"
        FinanceAddDialogKind.SAVINGS -> "New Savings Goal"
        FinanceAddDialogKind.DEBT -> "Add Debt Account"
        FinanceAddDialogKind.RECURRING -> "Add Recurring Obligation"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(title, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (kind) {
                    FinanceAddDialogKind.BUDGET -> {
                        LifeosTextField(text1, { text1 = it }, "Category (e.g. Dining, Groceries)", testTag = "fin_dlg_text1")
                        LifeosTextField(num1, { num1 = it }, "Monthly limit", keyboardType = KeyboardType.Decimal, testTag = "fin_dlg_num1")
                    }
                    FinanceAddDialogKind.SAVINGS -> {
                        LifeosTextField(text1, { text1 = it }, "Goal title", testTag = "fin_dlg_text1")
                        LifeosTextField(num1, { num1 = it }, "Target amount", keyboardType = KeyboardType.Decimal, testTag = "fin_dlg_num1")
                        LifeosTextField(num2, { num2 = it }, "Current saved amount", keyboardType = KeyboardType.Decimal, testTag = "fin_dlg_num2")
                    }
                    FinanceAddDialogKind.DEBT -> {
                        LifeosTextField(text1, { text1 = it }, "Debt name", testTag = "fin_dlg_text1")
                        LifeosTextField(num1, { num1 = it }, "Remaining balance", keyboardType = KeyboardType.Decimal, testTag = "fin_dlg_num1")
                        LifeosTextField(num2, { num2 = it }, "APR %", keyboardType = KeyboardType.Decimal, testTag = "fin_dlg_num2")
                        LifeosTextField(num3, { num3 = it }, "Monthly payment", keyboardType = KeyboardType.Decimal, testTag = "fin_dlg_num3")
                    }
                    FinanceAddDialogKind.RECURRING -> {
                        LifeosTextField(text1, { text1 = it }, "Obligation name", testTag = "fin_dlg_text1")
                        LifeosTextField(num1, { num1 = it }, "Amount", keyboardType = KeyboardType.Decimal, testTag = "fin_dlg_num1")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Weekly", "Monthly", "Yearly").forEach { cad ->
                                FilterChipPill(cad, cadence == cad, { cadence = cad })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = text1.isNotBlank() && (num1.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    val v1 = num1.toDoubleOrNull() ?: 0.0
                    val v2 = num2.toDoubleOrNull() ?: 0.0
                    val v3 = num3.toDoubleOrNull() ?: (v1 * 0.05).coerceAtLeast(25.0)
                    when (kind) {
                        FinanceAddDialogKind.BUDGET -> onSaveBudget(text1, v1)
                        FinanceAddDialogKind.SAVINGS -> onSaveSavings(text1, v1, v2)
                        FinanceAddDialogKind.DEBT -> onSaveDebt(text1, v1, v2, v3)
                        FinanceAddDialogKind.RECURRING -> onSaveRecurring(text1, v1, cadence)
                    }
                },
            ) { Text("Save", color = c.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.muted) } },
    )
}
