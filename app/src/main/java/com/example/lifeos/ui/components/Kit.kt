package com.example.lifeos.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.LocalReducedMotion
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeosTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
) {
    val c = LocalLifeosColors.current
    Column(modifier = Modifier.fillMaxWidth().background(c.surface)) {
        TopAppBar(
            title = {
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
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("top_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate back",
                            tint = c.text,
                        )
                    }
                }
            },
            actions = { actions() },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = c.surface,
                titleContentColor = c.text,
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(c.lineSubtle, c.accent.copy(alpha = 0.42f), c.lineSubtle),
                    ),
                ),
        )
    }
}

@Composable
fun LifeosScrollScreen(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp = 680.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalLifeosColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
            .drawBehind {
                if (c.isDark) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(c.accent.copy(alpha = 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.06f),
                            radius = size.width * 0.72f,
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.06f),
                        radius = size.width * 0.72f,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(c.info.copy(alpha = 0.06f), Color.Transparent),
                            center = Offset(size.width * 0.12f, size.height * 0.42f),
                            radius = size.width * 0.65f,
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.42f),
                        radius = size.width * 0.65f,
                    )
                }
            }
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun LifeosCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accentBorder: Color? = null,
    backgroundColor: Color? = null,
    stripeColor: Color? = null,
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalLifeosColors.current
    val shape = RoundedCornerShape(14.dp)
    val bg = backgroundColor ?: if (elevated) c.surfaceElevated else c.surface
    val border = accentBorder ?: if (elevated) c.cardLine else c.line
    val sheenBrush = if (backgroundColor == null && c.isDark) {
        Brush.verticalGradient(
            listOf(
                lerp(bg, c.accent, if (elevated) 0.05f else 0.02f),
                bg,
            ),
        )
    } else {
        null
    }
    val mod = modifier
        .fillMaxWidth()
        .clip(shape)
        .let { if (testTag != null) it.testTag(testTag) else it }
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    Surface(
        modifier = mod,
        shape = shape,
        color = bg,
        tonalElevation = if (elevated) 2.dp else 0.dp,
        shadowElevation = if (elevated && !c.isDark) 3.dp else 0.dp,
        border = BorderStroke(1.dp, border),
    ) {
        val innerModifier = if (sheenBrush != null) Modifier.background(sheenBrush) else Modifier
        if (stripeColor != null) {
            Row(modifier = innerModifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(
                                listOf(stripeColor, stripeColor.copy(alpha = 0.45f)),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
            }
        } else {
            Column(
                modifier = innerModifier.padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

@Composable
fun Eyebrow(text: String, color: Color? = null) {
    val c = LocalLifeosColors.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color ?: c.accent,
    )
}

@Composable
fun TitleText(text: String, modifier: Modifier = Modifier) {
    val c = LocalLifeosColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        color = c.text,
        modifier = modifier,
    )
}

@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    val c = LocalLifeosColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = c.text,
        modifier = modifier,
    )
}

@Composable
fun MutedText(text: String, modifier: Modifier = Modifier) {
    val c = LocalLifeosColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = c.muted,
        modifier = modifier,
    )
}

@Composable
fun PrimaryBtn(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String = "primary_btn",
) {
    val c = LocalLifeosColors.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.accent,
            contentColor = c.onAccent,
            disabledContainerColor = c.surface2,
            disabledContentColor = c.muted,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SecondaryBtn(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String = "secondary_btn",
) {
    val c = LocalLifeosColors.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, c.cardLine),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.surface2.copy(alpha = if (c.isDark) 0.85f else 1f),
            contentColor = c.text,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.accent)
            Spacer(Modifier.width(6.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun DangerBtn(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "danger_btn",
) {
    val c = LocalLifeosColors.current
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, c.bad),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.badBg,
            contentColor = c.badText,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun QuietBtn(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color? = null,
    testTag: String = "quiet_btn",
    icon: ImageVector? = null,
) {
    val c = LocalLifeosColors.current
    TextButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = color ?: c.accent)
            Spacer(Modifier.width(6.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = color ?: c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "filter_chip",
) {
    val c = LocalLifeosColors.current
    Surface(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) c.accentSoft else c.surface2,
        border = BorderStroke(1.dp, if (selected) c.accent else c.line),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) c.accent else c.sub,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    tone: String = "neutral", // neutral | accent | warn | bad | info
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeosColors.current
    val (bg, fg, border) = when (tone) {
        "accent" -> Triple(c.accentSoft, c.accent, c.accentDim)
        "warn" -> Triple(c.warnBg, c.warn, c.warnLine)
        "bad" -> Triple(c.badBg, c.badText, c.bad)
        "info" -> Triple(c.infoBg, c.info, c.info.copy(alpha = 0.45f))
        else -> Triple(c.surface2, c.sub, c.line)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun LifeosTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    testTag: String = "text_field",
) {
    val c = LocalLifeosColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = c.sub) },
        placeholder = if (placeholder.isNotEmpty()) { { Text(placeholder, color = c.muted) } } else null,
        singleLine = singleLine,
        minLines = minLines,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.text,
            unfocusedTextColor = c.text,
            focusedContainerColor = c.surface2,
            unfocusedContainerColor = c.surface2,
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
fun ProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    val c = LocalLifeosColors.current
    val reducedMotion = LocalReducedMotion.current
    val clamped = fraction.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 420),
        label = "progress_fill",
    )
    val shown = if (reducedMotion) clamped else animated
    val fillColor = color ?: c.accent
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(c.surface2),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(shown)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(fillColor, lerp(fillColor, c.secondary, 0.35f)),
                    ),
                ),
        )
    }
}

@Composable
fun EmptyState(
    title: String,
    hint: String,
    icon: ImageVector = Icons.Outlined.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = LocalLifeosColors.current
    LifeosCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.accentSoft)
                    .border(1.dp, c.accentDim.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = c.accent)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = c.text)
                Text(text = hint, style = MaterialTheme.typography.bodyMedium, color = c.muted)
            }
        }
        if (actionLabel != null && onAction != null) {
            PrimaryBtn(label = actionLabel, onClick = onAction, testTag = "empty_action_button")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "date_picker_field",
) {
    val c = LocalLifeosColors.current
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { showDialog = true }
                .testTag(testTag),
            shape = RoundedCornerShape(12.dp),
            color = c.surface2,
            border = BorderStroke(1.dp, c.line),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = label,
                        tint = c.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(text = label, style = MaterialTheme.typography.labelMedium, color = c.muted)
                        Text(
                            text = if (value.isBlank()) "Tap to pick date (YYYY-MM-DD)" else value,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (value.isBlank()) c.muted else c.text,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (value.isNotBlank()) {
                        IconButton(onClick = { onChange("") }, modifier = Modifier.size(48.dp)) {
                            Icon(imageVector = Icons.Outlined.Clear, contentDescription = "Clear date", tint = c.muted)
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        val initialMillis = remember(value) {
            runCatching {
                LocalDate.parse(value.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrDefault(System.currentTimeMillis())
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onChange(picked.toString())
                        } ?: onChange(todayDateKey())
                        showDialog = false
                    },
                ) {
                    Text("Done", color = c.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            },
        ) {
            DatePicker(state = state)
        }
    }
}
