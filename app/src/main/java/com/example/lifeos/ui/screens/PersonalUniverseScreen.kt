package com.example.lifeos.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.UniverseWorldId
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FeatureFlagGuard
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.ObsidianHudCard
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.LocalReducedMotion
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun PersonalUniverseScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    FeatureFlagGuard(
        vm = vm,
        flag = LifeXFeatureFlag.PERSONAL_UNIVERSE,
        title = "Personal Universe",
        onBack = onBack,
    ) {
        val c = LocalLifeosColors.current
        val reducedMotion = LocalReducedMotion.current
        val goals by vm.goals.collectAsStateWithLifecycle()
        val tasks by vm.tasks.collectAsStateWithLifecycle()
        val habits by vm.habits.collectAsStateWithLifecycle()
        val habitLogs by vm.habitLogs.collectAsStateWithLifecycle()
        val focus by vm.focusSessions.collectAsStateWithLifecycle()
        val finance by vm.financeEntries.collectAsStateWithLifecycle()
        val wealthMissions by vm.wealthMissions.collectAsStateWithLifecycle()
        val wellbeing by vm.wellbeingEntries.collectAsStateWithLifecycle()
        val skills by vm.skillsInventory.collectAsStateWithLifecycle()
        val skillProg by vm.skillNodeProgress.collectAsStateWithLifecycle()
        val roadmaps by vm.learningRoadmaps.collectAsStateWithLifecycle()
        val objectives by vm.careerObjectives.collectAsStateWithLifecycle()
        val decisions by vm.decisions.collectAsStateWithLifecycle()
        val notes by vm.knowledgeNotes.collectAsStateWithLifecycle()
        val topics by vm.researchTopics.collectAsStateWithLifecycle()
        val bookProgress by vm.bookProgressList.collectAsStateWithLifecycle()

        val snapshot = remember(
            goals, tasks, habits, habitLogs, focus, finance, wealthMissions, wellbeing,
            skills, skillProg, roadmaps, objectives, decisions, notes, topics, bookProgress,
        ) {
            vm.buildPersonalUniverse()
        }

        var selectedWorldId by remember { mutableStateOf(snapshot.dominantWorld) }
        val selectedWorld = remember(snapshot, selectedWorldId) {
            snapshot.worlds.firstOrNull { it.worldId == selectedWorldId } ?: snapshot.worlds.first()
        }

        val pulseTransition = rememberInfiniteTransition(label = "universe_pulse")
        val animPulse by pulseTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
            label = "aura_scale",
        )
        val pulse = if (reducedMotion) 1f else animPulse

        Scaffold(
            containerColor = c.bg,
            topBar = {
                LifeosTopBar(
                    title = "Personal Universe",
                    subtitle = "Cosmic Energy ${snapshot.totalCosmicPower}% · ${snapshot.worlds.sumOf { it.nodeCount }} living nodes",
                    onBack = onBack,
                )
            },
        ) { padding ->
            LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 860.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "Universe Power",
                        value = "${snapshot.totalCosmicPower}%",
                        icon = Icons.Outlined.Public,
                        accentColor = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Strongest World",
                        value = snapshot.dominantWorld.title.removeSuffix(" World"),
                        icon = Icons.Outlined.AutoAwesome,
                        accentColor = Color(snapshot.dominantWorld.colorHex),
                        modifier = Modifier.weight(1f),
                    )
                }

                // Cosmic Interactive Constellation Canvas
                ObsidianHudCard(
                    glowColor = Color(selectedWorld.worldId.colorHex),
                    testTag = "universe_constellation_canvas_card",
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("INTERCONNECTED LIFE COSMOS", color = Color(0xFF38BDF8))
                        StatusPill("${snapshot.crossWorldEdges.size} Causal Links", "info")
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .testTag("universe_canvas_box"),
                    ) {
                        val worldOrder = UniverseWorldId.entries
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(snapshot) {
                                    detectTapGestures { tap ->
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val orbitR = minOf(size.width, size.height) * 0.34f
                                        var bestWorld: UniverseWorldId? = null
                                        var bestDist = 72f
                                        worldOrder.forEachIndexed { idx, wid ->
                                            val angle = (-PI / 2.0) + idx * (2.0 * PI / worldOrder.size)
                                            val wx = cx + (orbitR * cos(angle)).toFloat()
                                            val wy = cy + (orbitR * sin(angle)).toFloat()
                                            val dist = hypot(tap.x - wx, tap.y - wy)
                                            if (dist < bestDist) {
                                                bestDist = dist
                                                bestWorld = wid
                                            }
                                        }
                                        bestWorld?.let { selectedWorldId = it }
                                    }
                                },
                        ) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val orbitR = minOf(size.width, size.height) * 0.34f

                            // Background starfield
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF0E1B33), Color(0xFF050811)),
                                    center = Offset(cx, cy),
                                    radius = maxOf(size.width, size.height) * 0.7f,
                                ),
                            )
                            val stars = listOf(
                                0.12f to 0.18f, 0.28f to 0.11f, 0.78f to 0.15f, 0.91f to 0.27f,
                                0.15f to 0.76f, 0.84f to 0.82f, 0.44f to 0.12f, 0.63f to 0.88f,
                                0.07f to 0.48f, 0.94f to 0.54f,
                            )
                            stars.forEach { (sx, sy) ->
                                drawCircle(Color.White.copy(alpha = 0.42f), radius = 1.6.dp.toPx(), center = Offset(size.width * sx, size.height * sy))
                            }

                            // Concentric orbital rings
                            drawCircle(Color(0xFF38BDF8).copy(alpha = 0.16f), radius = orbitR, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
                            drawCircle(Color(0xFF38BDF8).copy(alpha = 0.08f), radius = orbitR * 0.56f, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))

                            val worldCenters = worldOrder.mapIndexed { idx, wid ->
                                val angle = (-PI / 2.0) + idx * (2.0 * PI / worldOrder.size)
                                wid to Offset(cx + (orbitR * cos(angle)).toFloat(), cy + (orbitR * sin(angle)).toFloat())
                            }.toMap()

                            // Causal Constellation Links
                            snapshot.crossWorldEdges.forEach { edge ->
                                val a = worldCenters[edge.fromWorld] ?: return@forEach
                                val b = worldCenters[edge.toWorld] ?: return@forEach
                                val activeEdge = edge.fromWorld == selectedWorldId || edge.toWorld == selectedWorldId
                                drawLine(
                                    color = if (activeEdge) Color(0xFF38BDF8).copy(alpha = 0.72f) else Color(0xFF64748B).copy(alpha = 0.28f),
                                    start = a,
                                    end = b,
                                    strokeWidth = if (activeEdge) 2.2.dp.toPx() else 1.1.dp.toPx(),
                                )
                            }

                            // Center Core Singularity ("LIFEOS CORE")
                            drawCircle(Color(0xFF3EE6A0).copy(alpha = 0.22f * pulse), radius = 24.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(Color(0xFF3EE6A0), radius = 11.dp.toPx(), center = Offset(cx, cy))

                            // World Orbs scaled by live luminosityScore
                            snapshot.worlds.forEach { world ->
                                val pos = worldCenters[world.worldId] ?: return@forEach
                                val baseCol = Color(world.worldId.colorHex)
                                val isSel = world.worldId == selectedWorldId
                                val coreR = (11f + (world.luminosityScore / 100f) * 11f).dp.toPx()
                                if (isSel) {
                                    drawCircle(baseCol.copy(alpha = 0.28f), radius = coreR * 1.65f * pulse, center = pos)
                                    drawCircle(Color.White.copy(alpha = 0.8f), radius = coreR * 1.25f, center = pos, style = Stroke(width = 1.6.dp.toPx()))
                                } else {
                                    drawCircle(baseCol.copy(alpha = 0.18f), radius = coreR * 1.35f, center = pos)
                                }
                                drawCircle(baseCol, radius = coreR, center = pos)
                            }
                        }
                    }

                    Text(
                        snapshot.systemNarrative,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (c.isDark) Color(0xFFC5D7ED) else c.sub,
                    )
                }

                // World Selector Chips
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    snapshot.worlds.forEach { w ->
                        FilterChipPill(
                            label = "${w.worldId.title.removeSuffix(" World")} (${w.luminosityScore}%)",
                            selected = w.worldId == selectedWorldId,
                            onClick = { selectedWorldId = w.worldId },
                            testTag = "universe_world_chip_${w.worldId.key}",
                        )
                    }
                }

                // Selected World Inspector Card
                val worldColor = Color(selectedWorld.worldId.colorHex)
                LifeosCard(
                    accentBorder = worldColor,
                    stripeColor = worldColor,
                    elevated = true,
                    testTag = "universe_inspector_card",
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow(selectedWorld.title.uppercase(), color = worldColor)
                            Text(selectedWorld.tagline, style = MaterialTheme.typography.bodyMedium, color = c.text)
                        }
                        StatusPill("${selectedWorld.luminosityScore}% Power", "accent")
                    }
                    ProgressBar(fraction = selectedWorld.luminosityScore / 100f, color = worldColor)
                    selectedWorld.activeHighlights.forEach { hl ->
                        Text("• $hl", style = MaterialTheme.typography.bodySmall, color = c.sub)
                    }
                    if (selectedWorld.nodes.isNotEmpty()) {
                        Eyebrow("TOP CONSTELLATION BODIES (${selectedWorld.nodes.size})")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            selectedWorld.nodes.forEach { node ->
                                StatusPill(node.label.take(24), "info")
                            }
                        }
                    }
                    Text(
                        "Cross-World Effect: ${selectedWorld.impactExplanation}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = c.text,
                    )
                    MutedText("Recommended Next Move: ${selectedWorld.nextBestMove}")

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn(
                            label = "Explore ${selectedWorld.worldId.title.removeSuffix(" World")}",
                            icon = Icons.AutoMirrored.Outlined.ArrowForward,
                            onClick = { onNavigate(routeForWorld(selectedWorld.worldId)) },
                            testTag = "universe_open_world_btn",
                        )
                        SecondaryBtn(
                            label = "Discover Connections",
                            onClick = { onNavigate(Route.DiscoveryEngine) },
                            testTag = "universe_open_discovery_btn",
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun routeForWorld(id: UniverseWorldId): Route = when (id) {
    UniverseWorldId.KNOWLEDGE -> Route.ResearchRadar
    UniverseWorldId.CAREER -> Route.SkillTree
    UniverseWorldId.WEALTH -> Route.FeatureModule("finance")
    UniverseWorldId.PRODUCTIVITY -> Route.Planner
    UniverseWorldId.GROWTH -> Route.Achievements
    UniverseWorldId.STRATEGY -> Route.Goals
}
