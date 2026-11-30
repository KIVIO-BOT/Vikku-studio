package com.example.feature.apkstudio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.apk.ApkAnalysisResult
import com.example.core.apk.ApkEntryCategory
import com.example.ui.components.AnimatedEmptyState
import com.example.ui.components.FormatUtils
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVikkuColors

@Composable
fun ApkStudioScreen(
    uiState: ApkStudioUiState,
    animationsEnabled: Boolean,
    onImportApkClick: () -> Unit,
    onSelectTab: (ApkStudioTab) -> Unit,
    onStageAppName: (String) -> Unit,
    onPickAppIcon: () -> Unit,
    onPickImageForEntry: (String) -> Unit,
    onOpenEntryPreview: (com.example.core.apk.ApkZipEntryInfo) -> Unit,
    onCloseEntryPreview: () -> Unit,
    onStageTextReplacement: (String, String) -> Unit,
    onStageArscString: (Int, String) -> Unit,
    onToggleCleanup: (String) -> Unit,
    onCleanupAllCandidates: () -> Unit,
    onUpdateQueries: (String?, String?) -> Unit,
    onSetSigningOptions: (Boolean, Boolean) -> Unit,
    onRebuildAndSign: () -> Unit,
    onExportRebuiltApk: () -> Unit,
    onRestoreOriginal: () -> Unit
) {
    val ext = LocalVikkuColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.elevatedSurface)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = uiState.progressMessage.ifBlank { "Processing APK..." },
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.accentCyan
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { uiState.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = ext.accentPrimary
                )
            }
        }

        uiState.errorMessage?.let { err ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = ext.error.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, ext.error.copy(alpha = 0.5f))
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.error,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        val analysis = uiState.analysis
        if (analysis == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedEmptyState(
                    title = "APK Studio Workspace",
                    subtitle = "Import any .apk file using Android's Storage Access Framework to inspect Manifest, DEX, resources, branding, and rebuild with local v1+v2 signing.",
                    icon = Icons.Rounded.Android,
                    actionLabel = "Import APK File",
                    actionTag = "apk_studio_import_button",
                    animationsEnabled = animationsEnabled,
                    onAction = onImportApkClick
                )
            }
            return
        }

        // Compact APK Identity Header
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(16.dp),
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.borderSubtle)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ext.elevatedSurface),
                    contentAlignment = Alignment.Center
                ) {
                    if (analysis.appIconBitmap != null) {
                        Image(
                            bitmap = analysis.appIconBitmap.asImageBitmap(),
                            contentDescription = "APK icon",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(Icons.Rounded.Android, contentDescription = null, tint = ext.accentPrimary)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.stagedMod.newAppName ?: analysis.appLabel,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${analysis.packageName} • v${analysis.versionName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (uiState.stagedMod.totalEditsCount > 0) {
                    StudioBadge("${uiState.stagedMod.totalEditsCount} staged", ext.warning)
                }
                OutlinedButton(
                    onClick = onImportApkClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("apk_switch_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Switch", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = ApkStudioTab.entries.indexOf(uiState.selectedTab),
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            divider = {}
        ) {
            ApkStudioTab.entries.forEach { tab ->
                Tab(
                    selected = uiState.selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    text = { Text(tab.label) },
                    modifier = Modifier.testTag("apk_tab_${tab.name}")
                )
            }
        }

        when (uiState.selectedTab) {
            ApkStudioTab.ANALYZER -> ApkAnalyzerTab(analysis = analysis)
            ApkStudioTab.BRANDING -> ApkBrandingTab(
                analysis = analysis,
                stagedMod = uiState.stagedMod,
                onStageAppName = onStageAppName,
                onPickAppIcon = onPickAppIcon,
                onPickImageForEntry = onPickImageForEntry
            )
            ApkStudioTab.RESOURCES -> ApkResourcesTab(
                analysis = analysis,
                stagedMod = uiState.stagedMod,
                resourceQuery = uiState.resourceSearchQuery,
                stringQuery = uiState.stringSearchQuery,
                onUpdateQueries = onUpdateQueries,
                onOpenEntryPreview = onOpenEntryPreview,
                onPickImageForEntry = onPickImageForEntry,
                onStageArscString = onStageArscString,
                onToggleCleanup = onToggleCleanup,
                onCleanupAllCandidates = onCleanupAllCandidates
            )
            ApkStudioTab.VIEWER -> ApkCodeViewerTab(analysis = analysis)
            ApkStudioTab.BUILD -> ApkBuildAndSignTab(
                uiState = uiState,
                onSetSigningOptions = onSetSigningOptions,
                onRebuildAndSign = onRebuildAndSign,
                onExportRebuiltApk = onExportRebuiltApk,
                onRestoreOriginal = onRestoreOriginal
            )
        }
    }

    // Entry Preview / Editor Modal
    uiState.previewEntry?.let { entry ->
        var editableText by remember(entry.path, uiState.previewText) {
            mutableStateOf(uiState.previewText.orEmpty())
        }
        val canEditText = entry.isTextOrXml && !entry.path.startsWith("res/") && entry.path != "AndroidManifest.xml"
        AlertDialog(
            onDismissRequest = onCloseEntryPreview,
            title = {
                Text(
                    entry.path.substringAfterLast('/'),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${entry.path} (${FormatUtils.formatBytes(entry.uncompressedSize)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (uiState.previewBitmap != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ext.codeBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = uiState.previewBitmap.asImageBitmap(),
                                contentDescription = entry.path,
                                modifier = Modifier.size(140.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                    } else if (canEditText) {
                        OutlinedTextField(
                            value = editableText,
                            onValueChange = { editableText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.codeBackground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        ) {
                            Text(
                                text = uiState.previewText.orEmpty().take(6000),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                modifier = Modifier
                                    .padding(10.dp)
                                    .horizontalScroll(rememberScrollState())
                            )
                        }
                    }
                }
            },
            confirmButton = {
                when {
                    entry.isImage -> {
                        Button(onClick = {
                            onCloseEntryPreview()
                            onPickImageForEntry(entry.path)
                        }) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Replace Image")
                        }
                    }
                    canEditText -> {
                        Button(onClick = {
                            onStageTextReplacement(entry.path, editableText)
                            onCloseEntryPreview()
                        }) {
                            Text("Stage Text Edit")
                        }
                    }
                    else -> {
                        Button(onClick = onCloseEntryPreview) { Text("Done") }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onCloseEntryPreview) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ApkAnalyzerTab(analysis: ApkAnalysisResult) {
    val ext = LocalVikkuColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StudioCard {
                Text("APK Metadata", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                MetaRow("App Label", analysis.appLabel)
                MetaRow("Package Name", analysis.packageName)
                MetaRow("Version", "${analysis.versionName} (${analysis.versionCode})")
                MetaRow("SDK Range", "Min ${analysis.minSdk} • Target ${analysis.targetSdk}")
                MetaRow("Archive Size", FormatUtils.formatBytes(analysis.fileSizeBytes))
                MetaRow("ZIP Entries", "${analysis.entries.size} files")
                MetaRow(
                    "Components",
                    "${analysis.activities.size} Activities • ${analysis.services.size} Services • ${analysis.receivers.size} Receivers"
                )
            }
        }

        item {
            StudioCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = ext.accentCyan)
                    Text("Signature Verification", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioBadge(
                        text = if (analysis.signatureInfo.hasV1) "v1 JAR ✓" else "v1 Missing",
                        color = if (analysis.signatureInfo.hasV1) ext.success else ext.warning
                    )
                    StudioBadge(
                        text = if (analysis.signatureInfo.hasV2) "v2 SigBlock ✓" else "v2 Missing",
                        color = if (analysis.signatureInfo.hasV2) ext.success else ext.warning
                    )
                    if (analysis.signatureInfo.hasV3) {
                        StudioBadge("v3 ✓", ext.accentCyan)
                    }
                }
                if (analysis.signatureInfo.signerSubjects.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Signer: ${analysis.signatureInfo.signerSubjects.first()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (analysis.signatureInfo.sha256Fingerprints.isNotEmpty()) {
                    Text(
                        "SHA-256: ${analysis.signatureInfo.sha256Fingerprints.first().take(47)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            StudioCard {
                Text("Archive Breakdown", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                val total = analysis.categorySizes.values.sum().coerceAtLeast(1L)
                ApkEntryCategory.entries.forEach { cat ->
                    val sz = analysis.categorySizes[cat] ?: 0L
                    if (sz > 0L) {
                        val frac = (sz.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cat.label, style = MaterialTheme.typography.bodySmall)
                            Text(FormatUtils.formatBytes(sz), style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = ext.accentPrimary,
                            trackColor = ext.elevatedSurface
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        item {
            StudioCard {
                Text(
                    "Declared Permissions (${analysis.permissions.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                if (analysis.permissions.isEmpty()) {
                    Text("No requested permissions.", style = MaterialTheme.typography.bodySmall)
                } else {
                    analysis.permissions.take(40).forEach { perm ->
                        Text(
                            text = "• ${perm.removePrefix("android.permission.")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkBuildAndSignTab(
    uiState: ApkStudioUiState,
    onSetSigningOptions: (Boolean, Boolean) -> Unit,
    onRebuildAndSign: () -> Unit,
    onExportRebuiltApk: () -> Unit,
    onRestoreOriginal: () -> Unit
) {
    val ext = LocalVikkuColors.current
    val staged = uiState.stagedMod

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StudioCard(highlightBorder = staged.totalEditsCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Staged Modifications Preview", style = MaterialTheme.typography.titleMedium)
                    StudioBadge(
                        text = "${staged.totalEditsCount} change(s)",
                        color = if (staged.totalEditsCount > 0) ext.warning else ext.accentCyan
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (staged.totalEditsCount == 0) {
                    Text(
                        "No edits staged yet. You can still rebuild & re-sign with your local VIKKU Studio certificate, or stage edits in Branding/Resources.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (!staged.newAppName.isNullOrBlank() && staged.newAppName != staged.originalAppName) {
                        Text("• App Name: '${staged.originalAppName}' → '${staged.newAppName}'", style = MaterialTheme.typography.bodySmall)
                    }
                    if (staged.arscStringPatches.isNotEmpty()) {
                        Text("• resources.arsc string edits: ${staged.arscStringPatches.size}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (staged.replacedFiles.isNotEmpty()) {
                        Text("• Replaced image/binary files: ${staged.replacedFiles.size}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (staged.replacedTextEntries.isNotEmpty()) {
                        Text("• Edited text assets: ${staged.replacedTextEntries.size}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (staged.removedEntries.isNotEmpty()) {
                        Text("• Cleaned/excluded entries: ${staged.removedEntries.size}", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRestoreOriginal,
                        modifier = Modifier.testTag("apk_restore_original_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore Original Resources")
                    }
                }
            }
        }

        item {
            StudioCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = ext.accentPrimary)
                    Text("Local Signing Options", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("APK v1 (JAR Signature)", style = MaterialTheme.typography.bodyMedium)
                        Text("MANIFEST.MF + VIKKU.SF + VIKKU.RSA", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = uiState.signV1,
                        onCheckedChange = { onSetSigningOptions(it, uiState.signV2) }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("APK Signature Scheme v2", style = MaterialTheme.typography.bodyMedium)
                        Text("APK Sig Block 42 (Required on Android 11+)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = uiState.signV2,
                        onCheckedChange = { onSetSigningOptions(uiState.signV1, it) }
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onRebuildAndSign,
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("apk_rebuild_sign_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary)
                ) {
                    Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Rebuild & Sign APK")
                }
            }
        }

        uiState.rebuildResult?.let { result ->
            item {
                StudioCard(highlightBorder = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.success)
                        Text("Signed APK Ready", style = MaterialTheme.typography.titleMedium, color = ext.success)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${result.outputApk.name} • ${FormatUtils.formatBytes(result.outputApk.length())} • ${result.entriesWritten} entries packed (${result.modificationsApplied} edits applied)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onExportRebuiltApk,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("apk_export_signed_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.success)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Signed APK (SAF)")
                    }
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.codeBackground,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            result.logs.forEach { log ->
                                Text(
                                    "› $log",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
