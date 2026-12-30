package com.chesstrainer.app.ui.engines

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chesstrainer.app.engine.EngineSourceType
import com.chesstrainer.app.ui.theme.AmberWarning
import com.chesstrainer.app.ui.theme.AppThemeMode
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.CoralError
import com.chesstrainer.app.ui.theme.EmeraldPrimary
import kotlin.math.roundToInt

@Composable
fun EnginesScreen(viewModel: EnginesViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddTcpDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Offline DB info card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Çevrimdışı Veri Paketi",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${state.puzzleCount} bulmaca • ${state.openingCount} ECO açılışı yerel SQLite veritabanından yükleniyor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Appearance theme switcher (OLED True Black / Charcoal Dark)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = EmeraldPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Görünüm Teması",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }

                Text(
                    text = "Tahta Teması",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BoardTheme.entries.forEach { bt ->
                        FilterChip(
                            selected = state.boardTheme == bt,
                            onClick = { viewModel.setBoardTheme(bt) },
                            leadingIcon = {
                                Row {
                                    Box(Modifier.size(10.dp).background(bt.lightSquare))
                                    Box(Modifier.size(10.dp).background(bt.darkSquare))
                                }
                            },
                            label = { Text(bt.label) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Ses Efektleri", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = state.soundEnabled,
                        onCheckedChange = viewModel::setSoundEnabled,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Haptik Titreşim", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = state.hapticsEnabled,
                        onCheckedChange = viewModel::setHapticsEnabled,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Oyna Ekranında Eval Bar", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Süresiz antrenman maçlarında avantaj çubuğunu gösterir.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.showEvalBarInPlay,
                        onCheckedChange = viewModel::setShowEvalBarInPlay,
                    )
                }
            }
        }

        // Engine settings card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = EmeraldPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Mobil Motor Ayarları",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Column {
                    Text(
                        text = "İş Parçacığı (Threads): ${state.threads}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Slider(
                        value = state.threads.toFloat(),
                        onValueChange = { viewModel.setThreads(it.roundToInt()) },
                        valueRange = 1f..4f,
                        steps = 2,
                    )
                    Text(
                        text = "Pil ve ısınma dengesi için 2 önerilir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column {
                    Text(
                        text = "Bellek (Hash): ${state.hashMb} MB",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(16, 32, 64, 128).forEach { mb ->
                            FilterChip(
                                selected = state.hashMb == mb,
                                onClick = { viewModel.setHashMb(mb) },
                                label = { Text("${mb}MB") },
                            )
                        }
                    }
                }
            }
        }

        // Installed engines header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "UCI Motorları (${state.engines.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { showAddTcpDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Harici Motor Ekle")
                }
                IconButton(onClick = viewModel::refreshEngines) {
                    Icon(Icons.Default.Refresh, contentDescription = "Yenile")
                }
            }
        }

        state.engines.forEach { engine ->
            val health = state.healthResults[engine.id]
            val isTesting = state.testingEngineId == engine.id

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = engine.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = engine.sourceType.badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = engine.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = engine.fileName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (engine.sourceType == EngineSourceType.TCP && engine.customDbId != null) {
                                IconButton(onClick = { viewModel.deleteTcpEngine(engine.customDbId) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Motoru Sil",
                                        tint = CoralError,
                                    )
                                }
                            }
                            if (engine.isInstalled) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Kurulu",
                                    tint = EmeraldPrimary,
                                )
                            } else {
                                Icon(
                                    Icons.Default.Error,
                                    contentDescription = "Eksik",
                                    tint = AmberWarning,
                                )
                            }
                        }
                    }

                    if (!engine.isInstalled) {
                        Text(
                            text = "Eksik: ${engine.fileName} dosyası app/src/main/jniLibs/arm64-v8a/ klasörüne eklenmeli (README.md içindeki NDK komutlarına bakın).",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarning,
                        )
                    }

                    Button(
                        onClick = { viewModel.runHealthTest(engine) },
                        enabled = !isTesting && state.testingEngineId == null,
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Test ediliyor (d8)...")
                        } else {
                            Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("UCI Sağlık Testi")
                        }
                    }

                    health?.let { res ->
                        Surface(
                            color = if (res.success) EmeraldPrimary.copy(alpha = 0.14f) else CoralError.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (res.success) {
                                        "${res.reportedName} • d${res.depth} • ${res.scoreLabel} • ${res.bestMove}"
                                    } else {
                                        res.message
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (res.success) EmeraldPrimary else CoralError,
                                )
                                if (res.success) {
                                    Text(
                                        text = "Hız: ${res.nps / 1000} kN/s • Süre: ${res.elapsedMs} ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showAddTcpDialog) {
        AddTcpEngineDialog(
            onAdd = { name, host, port ->
                viewModel.addTcpEngine(name, host, port)
                showAddTcpDialog = false
            },
            onDismiss = { showAddTcpDialog = false },
        )
    }
}

@Composable
private fun AddTcpEngineDialog(
    onAdd: (name: String, host: String, port: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("127.0.0.1") }
    var portText by remember { mutableStateOf("9000") }
    val portVal = portText.trim().toIntOrNull()
    val valid = name.isNotBlank() && host.isNotBlank() && portVal != null && portVal in 1..65535

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Harici TCP UCI Motoru Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Termux örneği:\nsocat TCP-LISTEN:9000,reuseaddr,fork EXEC:./motor",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Motor Adı") },
                    placeholder = { Text("Örn. Berserk Termux") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Host / IP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Port (1–65535)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { portVal?.let { onAdd(name, host, it) } },
                enabled = valid,
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("İptal") }
        },
    )
}
