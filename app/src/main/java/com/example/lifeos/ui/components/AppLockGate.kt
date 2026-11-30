package com.example.lifeos.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.lifeos.R
import com.example.lifeos.data.security.BiometricHelper
import com.example.lifeos.ui.theme.LocalLifeosColors

@Composable
fun AppLockGate(
    locked: Boolean,
    activity: FragmentActivity,
    onUnlocked: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (!locked) {
        content()
        return
    }

    val c = LocalLifeosColors.current
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun triggerAuth() {
        errorMsg = null
        BiometricHelper.authenticate(
            activity = activity,
            title = "Unlock LIFEOS",
            subtitle = "Verify your identity to access your private goals and records",
            onSuccess = onUnlocked,
            onError = { errorMsg = it },
        )
    }

    LaunchedEffect(locked) {
        if (locked) triggerAuth()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.lifeos_icon_1796045136725),
                contentDescription = "LIFEOS Emblem",
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = "Locked",
                tint = c.accent,
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = "LIFEOS is locked",
                style = MaterialTheme.typography.headlineMedium,
                color = c.text,
            )
            Text(
                text = "Biometric or device credential verification keeps your goals, notes, and vault private.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.muted,
                textAlign = TextAlign.Center,
            )
            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.badText,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(4.dp))
            PrimaryBtn(
                label = "Unlock LIFEOS",
                onClick = { triggerAuth() },
                testTag = "unlock_app_button",
            )
        }
    }
}
