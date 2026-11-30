package com.example.feature.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.ModProfileEntity
import com.example.feature.apkstudio.ApkStudioTab
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.LocalVikkuColors

enum class ModToolAction {
    RENAME_APP,
    CHANGE_ICON,
    REPLACE_LOGO,
    EDIT_TEXT,
    REPLACE_IMAGES,
    RESOURCE_CLEANUP,
    APK_ANALYZER,
    APK_SIGNER,
    APK_REBUILDER,
    PROJECT_BACKUP,
    RESTORE_ORIGINAL
}

private data class ToolboxEntry(
    val action: ModToolAction,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tintIndex: Int
)

@Composable
fun ToolsScreen(
    hasActiveApk: Boolean,
    activeApkName: String?,
    modProfiles: List<ModProfileEntity>,
    onInvokeTool: (ModToolAction) -> Unit,
    onApplyProfile: (ModProfileEntity) -> Unit,
    onSaveProfile: (name: String, desc: String, targetName: String, cleanMeta: Boolean, v1: Boolean, v2: Boolean) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    val ext = LocalVikkuColors.current
    var showCreateProfile by remember { mutableStateOf(false) }

    val tools = remember {
        listOf(
            ToolboxEntry(ModToolAction.RENAME_APP, "Rename App", "Edit label in ARSC & Manifest", Icons.Rounded.TextFields, 0),
            ToolboxEntry(ModToolAction.CHANGE_ICON, "Change Icon", "Replace launcher mipmaps", Icons.Rounded.PhotoLibrary, 1),
            ToolboxEntry(ModToolAction.REPLACE_LOGO, "Replace Logo", "Swap brand & splash graphics", Icons.Rounded.Palette, 2),
            ToolboxEntry(ModToolAction.EDIT_TEXT, "Edit Text", "Modify resources.arsc strings", Icons.Rounded.AutoFixHigh, 0),
            ToolboxEntry(ModToolAction.REPLACE_IMAGES, "Replace Images", "Swap drawable & asset images", Icons.Rounded.Image, 1),
            ToolboxEntry(ModToolAction.RESOURCE_CLEANUP, "Resource Cleanup", "Remove redundant metadata", Icons.Rounded.CleaningServices, 2),
            ToolboxEntry(ModToolAction.APK_ANALYZER, "APK Analyzer", "Inspect Manifest, DEX & certs", Icons.Rounded.Android, 0),
            ToolboxEntry(ModToolAction.APK_SIGNER, "APK Signer", "Apply v1 JAR + v2 SigBlock", Icons.Rounded.VerifiedUser, 3),
            ToolboxEntry(ModToolAction.APK_REBUILDER, "APK Rebuilder", "Pack staged edits into APK", Icons.Rounded.Build, 1),
            ToolboxEntry(ModToolAction.PROJECT_BACKUP, "Project Backup", "Export workspace archive ZIP", Icons.Rounded.Archive, 2),
            ToolboxEntry(ModToolAction.RESTORE_ORIGINAL, "Restore Original", "Discard staged edits safely", Icons.Rounded.Restore, 3)
        )
    }

    val tints = listOf(ext.accentPrimary, ext.accentSecondary, ext.accentCyan, ext.success)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 680.dp) 3 else 2
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StudioCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Modding Toolbox", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (hasActiveApk) {
                                    "Active APK: $activeApkName"
                                } else {
                                    "Import an APK to unlock direct branding, resource & signing tools"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StudioBadge(
                            text = if (hasActiveApk) "READY" else "IMPORT APK",
                            color = if (hasActiveApk) ext.success else ext.warning
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tools.chunked(columns).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { entry ->
                                val tint = tints[entry.tintIndex % tints.size]
                                StudioCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_${entry.action.name}"),
                                    onClick = { onInvokeTool(entry.action) },
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(tint.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(entry.icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        entry.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        entry.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item {
                StudioSectionHeader(
                    title = "Modification Profiles",
                    subtitle = "Reusable offline customization presets",
                    actionLabel = "New Profile",
                    actionTag = "tools_new_profile_button",
                    onAction = { showCreateProfile = true }
                )
            }

            items(modProfiles, key = { it.id }) { profile ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                profile.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (profile.cleanMetadata) StudioBadge("Cleanup", ext.accentCyan)
                                if (profile.signV1) StudioBadge("v1", ext.accentPrimary)
                                if (profile.signV2) StudioBadge("v2", ext.accentSecondary)
                                if (profile.targetAppName.isNotBlank()) StudioBadge("Name: ${profile.targetAppName}", ext.success)
                            }
                        }
                        IconButton(onClick = { onDeleteProfile(profile.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete profile", tint = ext.error)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onApplyProfile(profile) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (hasActiveApk) "Apply to Active APK" else "Import APK & Apply Profile")
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.elevatedSurface,
                    border = BorderStroke(1.dp, ext.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = ext.accentCyan)
                        Column {
                            Text("Responsible Offline Studio Policy", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "VIKKU Studio supports legitimate branding, localization, UI/resource customization, analysis, and local signing. It does not support DRM removal, payment bypasses, or unauthorized unlocking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateProfile) {
        CreateModProfileDialog(
            onDismiss = { showCreateProfile = false },
            onSave = { name, desc, targetName, clean, v1, v2 ->
                showCreateProfile = false
                onSaveProfile(name, desc, targetName, clean, v1, v2)
            }
        )
    }
}

@Composable
private fun CreateModProfileDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean, Boolean, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var targetAppName by remember { mutableStateOf("") }
    var cleanMetadata by remember { mutableStateOf(true) }
    var signV1 by remember { mutableStateOf(true) }
    var signV2 by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Modification Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetAppName,
                    onValueChange = { targetAppName = it },
                    label = { Text("Optional Target App Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = cleanMetadata, onCheckedChange = { cleanMetadata = it })
                    Text("Clean redundant metadata entries", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = signV1, onCheckedChange = { signV1 = it })
                    Text("Sign v1 (JAR)", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(12.dp))
                    Checkbox(checked = signV2, onCheckedChange = { signV2 = it })
                    Text("Sign v2 (SigBlock)", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, desc, targetAppName, cleanMetadata, signV1, signV2) }) {
                Text("Save Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
