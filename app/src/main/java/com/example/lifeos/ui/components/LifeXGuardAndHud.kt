package com.example.lifeos.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExtensionOff
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

/**
 * Runtime isolation wrapper for all LIFEOS X modules.
 * If the user disables a feature flag in Settings, navigating to its route degrades cleanly
 * without crashing or interfering with core LIFEOS modules.
 */
@Composable
fun FeatureFlagGuard(
    vm: LifeosViewModel,
    flag: LifeXFeatureFlag,
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val flags by vm.featureFlagsX.collectAsStateWithLifecycle()
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()

    if (flags.isEnabled(flag)) {
        content()
    } else {
        Scaffold(
            containerColor = c.bg,
            topBar = { LifeosTopBar(title = title, subtitle = "Module disabled", onBack = onBack) },
        ) { padding ->
            LifeosScrollScreen(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                maxContentWidth = 640.dp,
            ) {
                LifeosCard(
                    accentBorder = c.warn,
                    stripeColor = c.warn,
                    testTag = "feature_disabled_card_${flag.key}",
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ModuleIconBadge(
                            icon = Icons.Outlined.ExtensionOff,
                            tint = c.warn,
                            containerColor = c.warnBg,
                        )
                        Column(Modifier.weight(1f)) {
                            Eyebrow("FEATURE FLAG OFF", color = c.warn)
                            Text("${flag.title} is safely disabled", style = MaterialTheme.typography.titleMedium, color = c.text)
                        }
                    }
                    Text(
                        "Core LifeOS tasks, goals, habits, focus timer, and backups continue running normally with zero data loss.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.sub,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn(
                            label = "Enable ${flag.title}",
                            icon = Icons.Outlined.PlayArrow,
                            onClick = { scope.launch { vm.toggleFeatureFlag(flag, true) } },
                            testTag = "feature_reenable_${flag.key}",
                        )
                        SecondaryBtn("Go Back", onClick = onBack, testTag = "feature_disabled_back_${flag.key}")
                    }
                }
            }
        }
    }
}

/**
 * Obsidian Tactical HUD container inspired by the cosmic & JARVIS visual references.
 */
@Composable
fun ObsidianHudCard(
    modifier: Modifier = Modifier,
    glowColor: Color? = null,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalLifeosColors.current
    val resolvedGlow = glowColor ?: c.accent
    val hudBg = if (c.isDark) c.heroStart else c.surface
    val border = resolvedGlow.copy(alpha = if (c.isDark) 0.42f else 0.30f)
    Surface(
        modifier = if (testTag != null) modifier.fillMaxWidth().testTag(testTag) else modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = hudBg,
        border = BorderStroke(1.dp, border),
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}
