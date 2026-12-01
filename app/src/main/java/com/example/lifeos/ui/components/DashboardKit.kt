package com.example.lifeos.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.LocalReducedMotion
import com.example.lifeos.ui.theme.tabular

@Composable
fun LifeosSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search...",
    modifier: Modifier = Modifier,
    testTag: String = "search_bar",
) {
    val c = LocalLifeosColors.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search",
                tint = c.muted,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(48.dp).testTag("${testTag}_clear"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Clear,
                        contentDescription = "Clear search",
                        tint = c.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(999.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.text,
            unfocusedTextColor = c.text,
            focusedContainerColor = c.surface,
            unfocusedContainerColor = c.surface,
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.line,
            cursorColor = c.accent,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
    )
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    deltaText: String? = null,
    deltaPositive: Boolean? = null,
    icon: ImageVector? = null,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val c = LocalLifeosColors.current
    val toneColor = accentColor ?: c.accent
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = shape,
        color = c.surfaceElevated,
        border = BorderStroke(1.dp, toneColor.copy(alpha = if (c.isDark) 0.24f else 0.20f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(toneColor.copy(alpha = 0.85f), toneColor.copy(alpha = 0.12f)),
                        ),
                    ),
            )
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = toneColor,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                    ).tabular(),
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!deltaText.isNullOrBlank()) {
                    val deltaColor = when (deltaPositive) {
                        true -> c.secondary
                        false -> c.bad
                        null -> toneColor
                    }
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = deltaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTestTag: String? = null,
) {
    val c = LocalLifeosColors.current
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(if (!subtitle.isNullOrBlank()) 28.dp else 18.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.verticalGradient(listOf(c.accent, c.secondary))),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            QuietBtn(
                label = actionLabel,
                onClick = onAction,
                testTag = actionTestTag ?: "section_action_btn",
            )
        }
    }
}

@Composable
fun ExpandableCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    eyebrow: String? = null,
    initiallyExpanded: Boolean = false,
    testTag: String? = null,
    toggleTestTag: String? = null,
    headerTrailing: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalLifeosColors.current
    val reducedMotion = LocalReducedMotion.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }

    LifeosCard(
        modifier = modifier.animateContentSize(),
        testTag = testTag,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded }
                .let { if (toggleTestTag != null) it.testTag(toggleTestTag) else it },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!eyebrow.isNullOrBlank()) Eyebrow(eyebrow)
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = c.text)
                if (!subtitle.isNullOrBlank()) {
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = c.muted)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (headerTrailing != null) headerTrailing()
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = c.muted,
                )
            }
        }
        if (reducedMotion) {
            if (expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        } else {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        }
    }
}

@Composable
fun ModuleIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    containerColor: Color? = null,
    size: Dp = 42.dp,
) {
    val c = LocalLifeosColors.current
    val fg = tint ?: c.accent
    val bg = containerColor ?: fg.copy(alpha = if (c.isDark) 0.14f else 0.10f)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(11.dp))
            .background(
                Brush.linearGradient(
                    listOf(bg, bg.copy(alpha = (bg.alpha * 0.6f).coerceAtLeast(0.05f))),
                ),
            )
            .border(1.dp, fg.copy(alpha = 0.30f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
fun SkeletonBar(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
) {
    val c = LocalLifeosColors.current
    val reducedMotion = LocalReducedMotion.current
    val alpha = if (reducedMotion) {
        0.55f
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton_pulse")
        val a by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.78f,
            animationSpec = infiniteRepeatable(
                animation = tween(900),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "skeleton_alpha",
        )
        a
    }
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(c.surface2.copy(alpha = alpha)),
    )
}

@Composable
fun SkeletonCard(modifier: Modifier = Modifier) {
    LifeosCard(modifier = modifier) {
        SkeletonBar(modifier = Modifier.fillMaxWidth(0.45f), height = 12.dp)
        SkeletonBar(modifier = Modifier.fillMaxWidth(0.85f), height = 18.dp)
        Spacer(Modifier.height(2.dp))
        SkeletonBar(modifier = Modifier.fillMaxWidth(), height = 12.dp)
    }
}

@Composable
fun LifeosConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String = "Confirm",
    dismissLabel: String = "Cancel",
    isDanger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmTestTag: String = "confirm_dialog_ok",
) {
    val c = LocalLifeosColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        titleContentColor = c.text,
        textContentColor = c.sub,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium, color = c.sub) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = 48.dp).testTag(confirmTestTag),
            ) {
                Text(
                    confirmLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isDanger) c.badText else c.accent,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(dismissLabel, style = MaterialTheme.typography.labelLarge, color = c.muted)
            }
        },
    )
}
