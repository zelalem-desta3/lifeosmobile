package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.summarizeFinance
import com.example.lifeos.domain.summarizeWellbeing
import com.example.lifeos.ui.components.CategoryBreakdownBars
import com.example.lifeos.ui.components.DonutBreakdownChart
import com.example.lifeos.ui.components.DonutSlice
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun FinanceOverviewCard(
    records: List<FeatureRecord>,
    onSimulate: (String) -> Unit,
) {
    val c = LocalLifeosColors.current
    val fin = remember(records) { summarizeFinance(records) }
    val expenseSlices = remember(fin, c) {
        fin.topExpenseCategories.mapIndexed { idx, cat ->
            DonutSlice(
                label = cat.category,
                value = cat.amount,
                color = c.chartPalette[idx % c.chartPalette.size],
            )
        }
    }

    LifeosCard(
        accentBorder = c.accentDim,
        stripeColor = if (fin.netCashFlow >= 0) c.accent else c.bad,
        elevated = true,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow("LIVE CASH FLOW (${fin.currency})")
            StatusPill("${fin.savingsRatePct}% savings rate", if (fin.netCashFlow >= 0) "accent" else "bad")
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                label = "Income",
                value = "${fin.totalIncome.roundToInt()}",
                icon = Icons.Outlined.TrendingUp,
                accentColor = c.accent,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Expenses",
                value = "${fin.totalExpenses.roundToInt()}",
                icon = Icons.Outlined.Payments,
                accentColor = c.warn,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Net",
                value = "${fin.netCashFlow.roundToInt()}",
                deltaText = fin.currency,
                deltaPositive = fin.netCashFlow >= 0,
                icon = Icons.Outlined.AccountBalanceWallet,
                accentColor = if (fin.netCashFlow >= 0) c.accent else c.bad,
                modifier = Modifier.weight(1f),
            )
        }
        if (expenseSlices.isNotEmpty()) {
            DonutBreakdownChart(
                slices = expenseSlices,
                centerTitle = "Expenses",
                centerValue = "${fin.totalExpenses.roundToInt()}",
                valueFormatter = { "${it.roundToInt()} ${fin.currency}" },
                testTag = "finance_donut_chart",
            )
            CategoryBreakdownBars(
                items = fin.topExpenseCategories.map { it.category to it.amount },
                valueFormatter = { "${it.roundToInt()} ${fin.currency}" },
            )
        }
        SecondaryBtn(
            label = "Simulate Net Savings in Future Simulator",
            icon = Icons.Outlined.Timeline,
            onClick = { onSimulate(max(0, fin.netCashFlow.roundToInt()).toString()) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "finance_send_simulator_btn",
        )
    }
}

@Composable
internal fun WellbeingOverviewCard(
    records: List<FeatureRecord>,
    onAskCoach: (energy: String, stress: String, sleep: String) -> Unit,
) {
    val c = LocalLifeosColors.current
    val wb = remember(records) { summarizeWellbeing(records) }
    val eTxt = wb.avgEnergy?.let { "${(it * 10).roundToInt() / 10.0}/5" } ?: "—"
    val sTxt = wb.avgStress?.let { "${(it * 10).roundToInt() / 10.0}/5" } ?: "—"
    val slTxt = wb.avgSleep?.let { "${(it * 10).roundToInt() / 10.0}h" } ?: "—"

    LifeosCard(
        accentBorder = if (wb.burnoutRisk) c.bad else c.accentDim,
        stripeColor = if (wb.burnoutRisk) c.bad else c.accent,
        elevated = true,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow("7-DAY LIFE BALANCE (${wb.sampleCount} LOGS)")
            if (wb.burnoutRisk) {
                StatusPill("Burnout Risk Elevated", "bad")
            } else {
                StatusPill("Balanced", "accent")
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Energy", eTxt, icon = Icons.Outlined.Bolt, accentColor = c.accent, modifier = Modifier.weight(1f))
            MetricTile("Stress", sTxt, icon = Icons.Outlined.FavoriteBorder, accentColor = if (wb.burnoutRisk) c.bad else c.warn, modifier = Modifier.weight(1f))
            MetricTile("Sleep", slTxt, icon = Icons.Outlined.Bedtime, accentColor = c.info, modifier = Modifier.weight(1f))
        }
        if (wb.burnoutRisk) {
            MutedText("Stress is elevated while energy or sleep dipped. Ask Coach for a gentle recovery plan.")
        }
        SecondaryBtn(
            label = "Ask AI Coach for Balance Plan",
            icon = Icons.Outlined.AutoAwesome,
            onClick = { onAskCoach(eTxt, sTxt, slTxt) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "wellbeing_ask_coach_btn",
        )
    }
}
