package com.kaisarnajar.secondbrain.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.util.Sizes
import com.kaisarnajar.secondbrain.viewmodel.PhoneCheck
import com.kaisarnajar.secondbrain.viewmodel.WelcomeViewModel

@Composable
fun WelcomeScreen(
    /** Called with true when the user wants to set up the AI model next. */
    onContinue: (setUpAi: Boolean) -> Unit,
    viewModel: WelcomeViewModel = hiltViewModel()
) {
    val phone by viewModel.phone.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen)
        ) {
            Spacer(Modifier.height(48.dp))
            Box(
                Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Psychology,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(Modifier.height(Spacing.xl))
            Text(
                "Second Brain",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                "Your notes, with a private AI that lives on your phone",
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.height(Spacing.xl))

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                Feature(
                    Icons.Outlined.Lock,
                    "Private by design",
                    "Notes, search and answers never leave this phone. No account, no cloud."
                )
                Feature(
                    Icons.Outlined.Search,
                    "Search by meaning",
                    "Find a note even when you don't remember the exact words."
                )
                Feature(
                    Icons.AutoMirrored.Outlined.Chat,
                    "Ask your notes",
                    "Get answers drawn from what you've written, with links back to each note."
                )
            }

            Spacer(Modifier.height(Spacing.xl))
            PhoneCard(phone)
            Spacer(Modifier.height(Spacing.lg))
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen, vertical = Spacing.lg)
        ) {
            val needsSetup = !phone.installed && phone.enoughSpace
            Button(
                onClick = { viewModel.finish { onContinue(needsSetup) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(if (needsSetup) "Set up AI" else "Get started", style = MaterialTheme.typography.titleMedium)
            }
            if (needsSetup) {
                TextButton(
                    onClick = { viewModel.finish { onContinue(false) } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Skip for now") }
            }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(44.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(Spacing.lg))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PhoneCard(phone: PhoneCheck) {
    val (icon, tint, verdict) = when {
        phone.installed -> Triple(Icons.Outlined.CheckCircle, MaterialTheme.colorScheme.secondary, "${phone.model.name} is ready on this phone.")
        !phone.enoughSpace -> Triple(
            Icons.Outlined.WarningAmber,
            MaterialTheme.colorScheme.error,
            "${phone.model.name} needs ${Sizes.format(phone.model.sizeBytes)}. Free up some space to use the AI features."
        )
        else -> Triple(
            Icons.Outlined.CheckCircle,
            MaterialTheme.colorScheme.secondary,
            "${phone.model.name} fits well. It's a one-time ${Sizes.format(phone.model.sizeBytes)} download over Wi-Fi."
        )
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    "This phone: ${Sizes.ramLabel(phone.ramGb)} memory · ${Sizes.format(phone.freeBytes)} free",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(Spacing.md))
            Row(verticalAlignment = Alignment.Top) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(Spacing.sm))
                Text(verdict, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

