package com.example.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.AccentPreset
import com.example.core.model.PetType
import com.example.core.model.StorageStats
import com.example.core.model.StudioSettings
import com.example.core.model.ThemePreference
import com.example.core.signing.KeystoreInfo
import com.example.ui.components.FormatUtils
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import com.example.ui.components.VikkuLogoEmblem
import com.example.ui.theme.LocalVikkuColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    keystoreInfo: KeystoreInfo,
    storageStats: StorageStats,
    onSetTheme: (ThemePreference) -> Unit,
    onSetAccent: (AccentPreset) -> Unit,
    onSetPetType: (PetType) -> Unit,
    onSetAnimations: (Boolean) -> Unit,
    onSetParticles: (Boolean) -> Unit,
    onSetAutosave: (Boolean) -> Unit,
    onSetLineNumbers: (Boolean) -> Unit,
    onSetFontSize: (Int) -> Unit,
    onRegenerateKeystore: (String, String) -> Unit,
    onClearCaches: () -> Unit
) {
    val ext = LocalVikkuColors.current
    var showKeystoreDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Appearance & Theme
            item {
                StudioCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = ext.accentPrimary)
                        Text("Appearance & Branding", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = settings.themePreference == pref,
                                onClick = { onSetTheme(pref) },
                                label = { Text(pref.label) },
                                modifier = Modifier.testTag("theme_${pref.name}")
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Accent Style", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.accentPreset == preset,
                                onClick = { onSetAccent(preset) },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                }
            }

            // Animated Pet Companion & Particles
            item {
                StudioCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Pets, contentDescription = null, tint = ext.accentCyan)
                        Text("Pet Companion & Motion", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Character", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PetType.entries.forEach { pet ->
                            FilterChip(
                                selected = settings.petType == pet,
                                onClick = { onSetPetType(pet) },
                                label = { Text(pet.displayName) },
                                modifier = Modifier.testTag("pet_${pet.name}")
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "Enable Animations",
                        subtitle = "Pet blinking, walking, jumping & empty-state motion",
                        checked = settings.animationsEnabled,
                        tag = "setting_animations_switch",
                        onCheckedChange = onSetAnimations
                    )
                    SettingSwitchRow(
                        title = "Floating Bubbles & Particles",
                        subtitle = "Subtle lightweight ambient background layer",
                        checked = settings.particlesEnabled,
                        tag = "setting_particles_switch",
                        onCheckedChange = onSetParticles
                    )
                }
            }

            // Code Studio Preferences
            item {
                StudioCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = ext.accentSecondary)
                        Text("Code Studio Editor", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "Autosave",
                        subtitle = "Automatically write edits to local workspace after 750ms",
                        checked = settings.autosaveEnabled,
                        tag = "setting_autosave_switch",
                        onCheckedChange = onSetAutosave
                    )
                    SettingSwitchRow(
                        title = "Show Line Numbers",
                        subtitle = "Display monospace line gutter alongside editor",
                        checked = settings.showLineNumbers,
                        tag = "setting_linenumbers_switch",
                        onCheckedChange = onSetLineNumbers
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Editor Font Size: ${settings.editorFontSizeSp} sp",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = settings.editorFontSizeSp.toFloat(),
                        onValueChange = { onSetFontSize(it.roundToInt()) },
                        valueRange = 10f..20f,
                        steps = 9
                    )
                }
            }

            // Local Signing Keystore
            item {
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = ext.accentPrimary)
                            Text("Local Signing Certificate", style = MaterialTheme.typography.titleMedium)
                        }
                        StudioBadge(
                            text = if (keystoreInfo.exists) "RSA 2048" else "AUTO",
                            color = if (keystoreInfo.exists) ext.success else ext.accentCyan
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Alias: ${keystoreInfo.alias}", style = MaterialTheme.typography.bodySmall)
                    Text("Subject: ${keystoreInfo.subject}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Valid Until: ${keystoreInfo.validUntil}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showKeystoreDialog = true },
                        modifier = Modifier.testTag("settings_regenerate_keystore_button")
                    ) {
                        Text("Configure / Regenerate Keystore")
                    }
                }
            }

            // Cache & Storage Cleanup
            item {
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Workspace & Cache", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Workspaces: ${FormatUtils.formatBytes(storageStats.workspacesBytes)} • Cache: ${FormatUtils.formatBytes(storageStats.cacheBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = onClearCaches) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Cache")
                        }
                    }
                }
            }

            // About & Offline Capabilities Transparency
            item {
                StudioCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VikkuLogoEmblem(size = 38.dp, glowEnabled = false)
                        Column {
                            Text("VIKKU Studio v1.0", style = MaterialTheme.typography.titleMedium)
                            Text("Create. Customize. Build.", style = MaterialTheme.typography.bodySmall, color = ext.accentCyan)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "100% Offline Architecture: All APK inspection, binary XML/ARSC patching, DEX symbol inspection, resource replacement, syntax validation, and v1+v2 APK signing execute locally on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Toolchain Transparency: Full Kotlin/Java/Compose/D8/AAPT2 compilation from raw source requires a desktop Gradle SDK; use Code Studio for local static validation & ZIP export, and APK Studio for genuine on-device APK customization and signing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showKeystoreDialog) {
        var alias by remember { mutableStateOf(settings.keystoreAlias) }
        var cn by remember { mutableStateOf(settings.keystoreCn) }
        AlertDialog(
            onDismissRequest = { showKeystoreDialog = false },
            title = { Text("Generate Local Keystore") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Creates a fresh 2048-bit RSA self-signed PKCS12 certificate stored privately on your device.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = alias,
                        onValueChange = { alias = it },
                        label = { Text("Key Alias") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cn,
                        onValueChange = { cn = it },
                        label = { Text("Certificate Common Name (CN)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRegenerateKeystore(alias, cn)
                        showKeystoreDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary)
                ) {
                    Text("Generate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showKeystoreDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
