package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.Outcome
import com.example.lifeos.domain.validateGoalEdit
import com.example.lifeos.ui.components.DatePickerField
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun GoalFormScreen(
    vm: LifeosViewModel,
    goalId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val existing = remember(goals, goalId) { goalId?.let { id -> goals.firstOrNull { it.id == id } } }

    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var motivation by remember(existing) { mutableStateOf(existing?.motivation.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "personal") }
    var priority by remember(existing) { mutableStateOf(existing?.priority ?: "medium") }
    var targetDate by remember(existing) { mutableStateOf(existing?.targetDate?.take(10).orEmpty()) }
    var outcomeDesc by remember(existing) { mutableStateOf(existing?.outcome?.description.orEmpty()) }
    var unit by remember(existing) { mutableStateOf(existing?.outcome?.unit.orEmpty()) }
    var currentVal by remember(existing) { mutableStateOf(existing?.outcome?.currentValue?.toString().orEmpty()) }
    var targetVal by remember(existing) { mutableStateOf(existing?.outcome?.targetValue?.toString().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    val categories = listOf("personal", "career", "health", "finance", "learning", "relationships")
    val priorities = listOf("low", "medium", "high", "critical")

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = if (existing == null) "New Goal" else "Edit Goal",
                subtitle = "Define outcome, timeline & motivation",
                onBack = onBack,
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LifeosScrollScreen(maxContentWidth = 840.dp) {
                if (error != null) {
                    LifeosCard(backgroundColor = c.badBg, accentBorder = c.bad) {
                        Text(error ?: "", color = c.badText)
                    }
                }
                LifeosCard(stripeColor = c.accent) {
                    Eyebrow("Core identity")
                    LifeosTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = "Goal title",
                        placeholder = "e.g. Save $5,000 emergency reserve",
                        testTag = "goal_form_title",
                    )
                    LifeosTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = "Description",
                        singleLine = false,
                        minLines = 2,
                        testTag = "goal_form_description",
                    )
                    LifeosTextField(
                        value = motivation,
                        onValueChange = { motivation = it },
                        label = "Why does this matter?",
                        singleLine = false,
                        minLines = 2,
                        testTag = "goal_form_motivation",
                    )
                    Eyebrow("Category")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { cat ->
                            FilterChipPill(
                                label = cat.replaceFirstChar { it.uppercase() },
                                selected = category == cat,
                                onClick = { category = cat },
                                testTag = "goal_cat_$cat",
                            )
                        }
                    }
                    Eyebrow("Priority")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        priorities.forEach { p ->
                            FilterChipPill(
                                label = p.replaceFirstChar { it.uppercase() },
                                selected = priority == p,
                                onClick = { priority = p },
                                testTag = "goal_pri_$p",
                            )
                        }
                    }
                    DatePickerField(
                        label = "Target date",
                        value = targetDate,
                        onChange = { targetDate = it },
                        testTag = "goal_form_date",
                    )
                }

                LifeosCard {
                    Eyebrow("Measurable outcome (optional)")
                    LifeosTextField(
                        value = outcomeDesc,
                        onValueChange = { outcomeDesc = it },
                        label = "Observable result",
                        placeholder = "What proves the goal was reached?",
                        testTag = "goal_form_outcome_desc",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LifeosTextField(
                            value = currentVal,
                            onValueChange = { currentVal = it },
                            label = "Current",
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                            testTag = "goal_form_current",
                        )
                        LifeosTextField(
                            value = targetVal,
                            onValueChange = { targetVal = it },
                            label = "Target",
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f),
                            testTag = "goal_form_target",
                        )
                    }
                    LifeosTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = "Unit",
                        placeholder = "USD, km, chapters, hours…",
                        testTag = "goal_form_unit",
                    )
                }

                PrimaryBtn(
                    label = if (existing == null) "Create Goal" else "Save Changes",
                    onClick = {
                        val validationError = validateGoalEdit(title, description, motivation, targetDate, currentVal, targetVal)
                        if (validationError != null) {
                            error = validationError
                            return@PrimaryBtn
                        }
                        val curNum = currentVal.trim().toDoubleOrNull()
                        val tarNum = targetVal.trim().toDoubleOrNull()
                        val hasOutcome = outcomeDesc.isNotBlank() || tarNum != null || curNum != null || unit.isNotBlank()
                        val outcome = if (hasOutcome) {
                            Outcome(
                                description = outcomeDesc.trim().takeIf { it.isNotEmpty() },
                                unit = unit.trim().takeIf { it.isNotEmpty() },
                                currentValue = curNum,
                                targetValue = tarNum,
                            )
                        } else null

                        scope.launch {
                            val savedId = if (existing == null) {
                                vm.createGoal(title, description, category, priority, motivation, targetDate, outcome)
                            } else {
                                vm.updateGoal(
                                    existing.copy(
                                        title = title.trim(),
                                        description = description.trim().takeIf { it.isNotEmpty() },
                                        motivation = motivation.trim().takeIf { it.isNotEmpty() },
                                        category = category,
                                        priority = priority,
                                        targetDate = targetDate.trim().takeIf { it.isNotEmpty() },
                                        outcome = outcome,
                                    ),
                                )
                            }
                            onSaved(savedId)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "goal_form_submit",
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
