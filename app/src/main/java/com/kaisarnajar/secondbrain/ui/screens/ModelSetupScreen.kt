package com.kaisarnajar.secondbrain.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.kaisarnajar.secondbrain.ai.InstallState
import com.kaisarnajar.secondbrain.ai.ModelCatalog
import com.kaisarnajar.secondbrain.ai.download.DownloadState
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.util.DownloadSpeed
import com.kaisarnajar.secondbrain.util.Sizes
import com.kaisarnajar.secondbrain.viewmodel.ModelSetupState
import com.kaisarnajar.secondbrain.viewmodel.ModelSetupViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSetupScreen(
    onBack: () -> Unit,
    viewModel: ModelSetupViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    // Ask once for notifications so the download's progress shows outside the app; go ahead either way.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.start() }
    val startDownload = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.start()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screen)
            ) {
                Box(
                    Modifier
                        .size(64.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.large),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
                Text("Set up ${state.model.name}", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    state.model.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(Spacing.lg))
                Facts(state)
                Spacer(Modifier.height(Spacing.xl))
                StatusCard(state)
                if (!state.installed && !state.model.gated) {
                    Spacer(Modifier.height(Spacing.lg))
                    MobileDataRow(state.allowMobileData, viewModel::setAllowMobileData)
                }
                if (!state.installed) {
                    Spacer(Modifier.height(Spacing.lg))
                    Text(
                        "You can keep using Second Brain while it downloads. Pausing keeps what's already downloaded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = Spacing.screen, vertical = Spacing.lg)
            ) {
                val buttonModifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                when {
                    state.installed -> Button(onClick = onBack, modifier = buttonModifier) {
                        Text("Done", style = MaterialTheme.typography.titleMedium)
                    }
                    state.active -> OutlinedButton(onClick = viewModel::pause, modifier = buttonModifier) {
                        Text("Pause", style = MaterialTheme.typography.titleMedium)
                    }
                    else -> Button(
                        onClick = startDownload,
                        enabled = state.enoughSpace && !state.model.gated,
                        modifier = buttonModifier
                    ) {
                        val label = when {
                            state.status.state != InstallState.PARTIAL -> "Download · ${Sizes.format(state.model.sizeBytes)}"
                            state.status.bytesRemaining == 0L -> "Finish setup"
                            else -> "Resume · ${Sizes.format(state.status.bytesRemaining)} left"
                        }
                        Text(label, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Facts(state: ModelSetupState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Fact(Icons.Outlined.SdStorage, Sizes.format(state.model.sizeBytes))
        Fact(Icons.Outlined.Memory, "Needs ${state.model.minRamGb} GB memory")
        Fact(Icons.Outlined.CloudOff, "Works offline")
        if (state.withSearchModel) {
            Fact(Icons.Outlined.ManageSearch, "+ ${Sizes.format(ModelCatalog.EMBEDDING_GEMMA.sizeBytes)} search model")
        }
    }
}

@Composable
private fun Fact(icon: ImageVector, text: String) {
    Row(
        Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small)
            .padding(horizontal = Spacing.md, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatusCard(state: ModelSetupState) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(Spacing.lg).fillMaxWidth()) {
            val download = state.download
            when {
                state.installed -> StatusLine(Icons.Outlined.CheckCircle, MaterialTheme.colorScheme.secondary, "Ready to use", "Stored privately on this phone.")
                state.model.gated -> StatusLine(
                    Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.tertiary,
                    "Needs a license on Hugging Face",
                    "Accept the license, download the files yourself, then import them in Settings → Models."
                )
                !state.enoughSpace -> StatusLine(
                    Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.error,
                    "Not enough space",
                    "Free up ${Sizes.format(state.status.bytesRemaining)} plus a little extra, then try again."
                )
                download is DownloadState.Running && download.verifying -> {
                    Text("Checking the download…", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(Spacing.md))
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp), strokeCap = StrokeCap.Round)
                }
                download is DownloadState.Running -> {
                    Row {
                        Text(
                            "${Sizes.format(download.bytes)} of ${Sizes.format(download.total)}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${(download.fraction * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(Spacing.md))
                    LinearProgressIndicator(
                        progress = { download.fraction },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {}
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    val speed = state.bytesPerSecond?.let { "${Sizes.format(it.toLong())}/s" }
                    val left = state.secondsLeft?.let { DownloadSpeed.timeLeftLabel(it) }
                    Text(
                        listOfNotNull(speed, left).joinToString(" · ").ifEmpty { "Starting…" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                download is DownloadState.Starting -> {
                    Text("Starting…", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(Spacing.md))
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp), strokeCap = StrokeCap.Round)
                }
                download is DownloadState.Waiting -> {
                    Text(
                        if (state.allowMobileData) "Waiting for a connection…" else "Waiting for Wi-Fi…",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(Spacing.md))
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp), strokeCap = StrokeCap.Round)
                }
                download is DownloadState.Failed -> StatusLine(
                    Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.error,
                    "Download stopped", download.message
                )
                state.status.state == InstallState.PARTIAL -> {
                    val fraction = (state.status.bytesOnDisk.toDouble() / state.model.sizeBytes).toFloat()
                    Text(
                        "Paused · ${Sizes.format(state.status.bytesOnDisk)} of ${Sizes.format(state.model.sizeBytes)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(Spacing.md))
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {}
                    )
                }
                else -> StatusLine(
                    Icons.Outlined.SdStorage, MaterialTheme.colorScheme.onSurfaceVariant,
                    "Not downloaded yet",
                    "A one-time download. After that, everything runs on this phone."
                )
            }
        }
    }
}

@Composable
private fun StatusLine(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(Spacing.md))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MobileDataRow(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Use mobile data", style = MaterialTheme.typography.titleSmall)
            Text(
                "Off: waits for Wi-Fi so it doesn't use your data plan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(Spacing.md))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
