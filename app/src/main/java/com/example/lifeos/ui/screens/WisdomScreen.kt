package com.example.lifeos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.domain.FearSettingWorksheet
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeading
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun WisdomScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val w = vm.wisdom
    val fearWorksheets by vm.fearWorksheets.collectAsStateWithLifecycle()

    val tabs = listOf("Advisors", "Mental Models", "Biases", "Dark Tactics", "Fear Setting", "Burnout", "Values", "Horsemen & Shadow")
    var selectedTab by remember { mutableStateOf("Advisors") }
    var search by remember { mutableStateOf("") }
    var advisorPrompt by remember { mutableStateOf("") }
    var selectedAdvisorId by remember { mutableStateOf(w.advisors.firstOrNull()?.id ?: "") }
    var advisorReply by remember { mutableStateOf<String?>(null) }
    var asking by remember { mutableStateOf(false) }

    // Fear Setting interactive worksheet state
    var fearTitle by remember { mutableStateOf("") }
    var fearDefine by remember { mutableStateOf("") }
    var fearPrevent by remember { mutableStateOf("") }
    var fearRepair by remember { mutableStateOf("") }
    var fearInaction by remember { mutableStateOf("") }
    var fearNext by remember { mutableStateOf("") }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Wisdom Toolkit",
                subtitle = "Thinkers, mental models, biases & fear setting",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tabs.forEach { t ->
                    FilterChipPill(t, selectedTab == t, { selectedTab = t }, testTag = "wisdom_tab_$t")
                }
            }

            if (selectedTab in listOf("Mental Models", "Biases")) {
                LifeosSearchBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Filter ${selectedTab.lowercase()}…",
                    testTag = "wisdom_search_input",
                )
            }

            when (selectedTab) {
                "Advisors" -> {
                    LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent) {
                        val active = w.advisors.firstOrNull { it.id == selectedAdvisorId } ?: w.advisors.firstOrNull()
                        Eyebrow("CONSULT A THINKER")
                        if (active != null) {
                            Text("${active.name} — ${active.lens}", style = MaterialTheme.typography.titleMedium, color = c.text)
                            MutedText(active.voice)
                            Text("Signature question: \"${active.opens}\"", style = MaterialTheme.typography.bodyMedium, color = c.accent)
                            LifeosTextField(
                                value = advisorPrompt,
                                onValueChange = { advisorPrompt = it },
                                label = "Ask ${active.name}",
                                placeholder = "Describe a dilemma or decision…",
                                singleLine = false,
                                minLines = 2,
                                testTag = "wisdom_advisor_input",
                            )
                            PrimaryBtn(
                                label = if (asking) "Consulting…" else "Ask ${active.name}",
                                enabled = !asking && advisorPrompt.isNotBlank(),
                                onClick = {
                                    asking = true
                                    advisorReply = null
                                    scope.launch {
                                        val res = vm.askCoach(
                                            prompt = advisorPrompt,
                                            extraSystem = "Respond strictly as advisor persona ${active.name} (${active.voice}). Apply lens: ${active.lens}.",
                                        )
                                        asking = false
                                        advisorReply = when (res) {
                                            is GeminiClient.AskResult.Success -> res.text
                                            is GeminiClient.AskResult.Failure -> res.message
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "wisdom_advisor_ask_btn",
                            )
                            if (advisorReply != null) {
                                LifeosCard(backgroundColor = c.surface2) {
                                    Eyebrow(active.name.uppercase())
                                    Text(advisorReply!!, style = MaterialTheme.typography.bodyMedium, color = c.text)
                                }
                            }
                        }
                    }
                    w.advisors.forEach { adv ->
                        val isSel = adv.id == selectedAdvisorId
                        LifeosCard(
                            onClick = { selectedAdvisorId = adv.id; advisorReply = null },
                            accentBorder = if (isSel) c.accent else c.line,
                            stripeColor = if (isSel) c.accent else null,
                            testTag = "advisor_card_${adv.id}",
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(adv.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                                StatusPill(adv.lens, if (adv.id == selectedAdvisorId) "accent" else "info")
                            }
                            MutedText(adv.voice)
                        }
                    }
                }
                "Mental Models" -> {
                    w.mentalModels.filter { search.isBlank() || it.name.contains(search, true) || it.prompt.contains(search, true) }.forEach { m ->
                        LifeosCard {
                            Text(m.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                            Text(m.prompt, style = MaterialTheme.typography.bodyMedium, color = c.sub)
                        }
                    }
                }
                "Biases" -> {
                    w.cognitiveBiases.filter { search.isBlank() || it.name.contains(search, true) || it.description.contains(search, true) }.forEach { b ->
                        LifeosCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(b.name, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                                StatusPill(b.quadrant, "warn")
                            }
                            MutedText(b.description)
                            Text("Check: ${b.check}", style = MaterialTheme.typography.bodyMedium, color = c.text)
                            Text("Defense: ${b.defense}", style = MaterialTheme.typography.bodyMedium, color = c.accent)
                        }
                    }
                }
                "Dark Tactics" -> {
                    w.darkTactics.forEach { dt ->
                        LifeosCard {
                            Text(dt.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                            MutedText("Look for: ${dt.look}")
                            Text("Defense: ${dt.defense}", style = MaterialTheme.typography.bodyMedium, color = c.accent)
                        }
                    }
                }
                "Fear Setting" -> {
                    LifeosCard(accentBorder = c.accentDim) {
                        Eyebrow("INTERACTIVE FEAR-SETTING WORKSHEET")
                        LifeosTextField(fearTitle, { fearTitle = it }, "What decision or leap are you avoiding? *", testTag = "fear_title_input")
                        LifeosTextField(fearDefine, { fearDefine = it }, "1. Define — Worst-case scenarios (1-10 impact)", singleLine = false, minLines = 2, testTag = "fear_define_input")
                        LifeosTextField(fearPrevent, { fearPrevent = it }, "2. Prevent — Steps to reduce likelihood", singleLine = false, minLines = 2, testTag = "fear_prevent_input")
                        LifeosTextField(fearRepair, { fearRepair = it }, "3. Repair — How to recover if it happens", singleLine = false, minLines = 2, testTag = "fear_repair_input")
                        LifeosTextField(fearInaction, { fearInaction = it }, "4. Cost of inaction (6 months / 1 year)", singleLine = false, minLines = 2, testTag = "fear_inaction_input")
                        LifeosTextField(fearNext, { fearNext = it }, "Smallest next action (within 48h)", testTag = "fear_next_input")
                        PrimaryBtn(
                            label = "Save Worksheet",
                            enabled = fearTitle.trim().isNotEmpty(),
                            onClick = {
                                scope.launch {
                                    val ws = FearSettingWorksheet(
                                        id = UUID.randomUUID().toString(),
                                        title = fearTitle.trim(),
                                        defineFears = fearDefine.trim(),
                                        preventSteps = fearPrevent.trim(),
                                        repairSteps = fearRepair.trim(),
                                        inactionCost = fearInaction.trim(),
                                        nextAction = fearNext.trim(),
                                    )
                                    vm.saveFearWorksheet(ws)
                                    fearTitle = ""; fearDefine = ""; fearPrevent = ""; fearRepair = ""; fearInaction = ""; fearNext = ""
                                    vm.showMessage("Fear Setting worksheet saved.")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "fear_save_btn",
                        )
                    }

                    if (fearWorksheets.isNotEmpty()) {
                        SectionHeading("Saved Worksheets (${fearWorksheets.size})")
                        fearWorksheets.sortedByDescending { it.updatedAt }.forEach { ws ->
                            LifeosCard(testTag = "fear_card_${ws.id}") {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(ws.title, style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { scope.launch { vm.deleteFearWorksheet(ws.id) } }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete worksheet", tint = c.muted)
                                    }
                                }
                                if (ws.defineFears.isNotBlank()) MutedText("Define: ${ws.defineFears}")
                                if (ws.preventSteps.isNotBlank()) MutedText("Prevent: ${ws.preventSteps}")
                                if (ws.repairSteps.isNotBlank()) MutedText("Repair: ${ws.repairSteps}")
                                if (ws.inactionCost.isNotBlank()) Text("Cost of inaction: ${ws.inactionCost}", style = MaterialTheme.typography.bodyMedium, color = c.warn)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (ws.nextAction.isNotBlank()) {
                                        SecondaryBtn("→ Add to Planner", onClick = {
                                            scope.launch {
                                                vm.addTask(ws.nextAction, priority = "high", dueAt = todayDateKey())
                                                vm.showMessage("Added \"${ws.nextAction}\" to Planner.")
                                            }
                                        })
                                    }
                                    QuietBtn("AI Reality Check", onClick = {
                                        scope.launch {
                                            vm.askCoach("Evaluate my Fear Setting exercise for '${ws.title}'. Fears: ${ws.defineFears}. Prevent: ${ws.preventSteps}. Repair: ${ws.repairSteps}. Cost of inaction: ${ws.inactionCost}.")
                                            onNavigate(Route.Coach)
                                        }
                                    })
                                }
                            }
                        }
                    }

                    SectionHeading("Stoic Fear-Setting Prompts")
                    w.fearSettingPrompts.forEach { step ->
                        LifeosCard {
                            Eyebrow("STEP ${step.step}")
                            Text(step.prompt, style = MaterialTheme.typography.bodyLarge, color = c.text)
                        }
                    }
                }
                "Burnout" -> {
                    w.burnoutDimensions.forEach { dim ->
                        LifeosCard {
                            Text(dim.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                            Text(dim.prompt, style = MaterialTheme.typography.bodyMedium, color = c.sub)
                            MutedText(dim.meaning)
                        }
                    }
                }
                "Values" -> {
                    w.schwartzValues.forEach { v ->
                        LifeosCard {
                            Text(v.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                            MutedText(v.desc)
                        }
                    }
                }
                "Horsemen & Shadow" -> {
                    Eyebrow("GOTTMAN'S FOUR HORSEMEN")
                    w.fourHorsemen.forEach { h ->
                        LifeosCard {
                            Text(h.name, style = MaterialTheme.typography.titleMedium, color = c.badText)
                            MutedText("Sign: ${h.look}")
                            Text("Antidote: ${h.antidote}", style = MaterialTheme.typography.bodyMedium, color = c.accent)
                        }
                    }
                    Eyebrow("TOP REGRETS OF THE DYING")
                    w.regretsOfDying.forEach { r ->
                        LifeosCard { Text("“${r.text}”", style = MaterialTheme.typography.bodyMedium, color = c.text) }
                    }
                    Eyebrow("SHADOW WORK PROMPTS")
                    w.shadowPrompts.forEachIndexed { idx, p ->
                        LifeosCard {
                            Eyebrow("PROMPT ${idx + 1}")
                            Text(p, style = MaterialTheme.typography.bodyMedium, color = c.text)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
