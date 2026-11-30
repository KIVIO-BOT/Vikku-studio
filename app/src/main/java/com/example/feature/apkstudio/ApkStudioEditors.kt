package com.example.feature.apkstudio

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.apk.ApkAnalysisResult
import com.example.core.apk.ApkEntryCategory
import com.example.core.apk.ApkZipEntryInfo
import com.example.core.apk.ArscStringEntry
import com.example.core.apk.StagedApkMod
import com.example.core.code.SyntaxHighlighter
import com.example.core.code.SyntaxPalette
import com.example.core.model.CodeLanguage
import com.example.ui.components.FormatUtils
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVikkuColors

@Composable
fun ApkBrandingTab(
    analysis: ApkAnalysisResult,
    stagedMod: StagedApkMod,
    onStageAppName: (String) -> Unit,
    onPickAppIcon: () -> Unit,
    onPickImageForEntry: (String) -> Unit
) {
    val ext = LocalVikkuColors.current
    var nameInput by remember(analysis.workspaceId, stagedMod.newAppName) {
        mutableStateOf(stagedMod.newAppName ?: analysis.appLabel)
    }

    val logoCandidates = remember(analysis.entries) {
        analysis.entries.filter {
            it.isImage && (
                it.path.contains("logo", ignoreCase = true) ||
                    it.path.contains("brand", ignoreCase = true) ||
                    it.path.contains("ic_launcher", ignoreCase = true)
                )
        }.take(12)
    }

    val splashCandidates = remember(analysis.entries) {
        analysis.entries.filter {
            it.isImage && (
                it.path.contains("splash", ignoreCase = true) ||
                    it.path.contains("launch", ignoreCase = true) ||
                    it.path.contains("banner", ignoreCase = true) ||
                    it.path.contains("bg", ignoreCase = true)
                )
        }.take(12)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.TextFields, contentDescription = null, tint = ext.accentPrimary)
                    Text("App Name Editor", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Patches matching label strings in resources.arsc and AndroidManifest.xml without touching original.apk.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Display App Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apk_app_name_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { onStageAppName(nameInput) },
                        modifier = Modifier.testTag("apk_apply_name_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary)
                    ) {
                        Text("Stage Name Change")
                    }
                }
            }
        }

        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ext.elevatedSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (analysis.appIconBitmap != null) {
                            Image(
                                bitmap = analysis.appIconBitmap.asImageBitmap(),
                                contentDescription = "Current APK icon",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = ext.accentSecondary)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App Icon Editor", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Select a new square PNG/JPG via Android Photo Picker to replace raster ic_launcher assets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onPickAppIcon,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("apk_replace_icon_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentSecondary)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pick New App Icon")
                }
            }
        }

        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Text("Logo & Splash Screen Assets", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Detected ${logoCandidates.size} logo/launcher and ${splashCandidates.size} splash/banner image assets. Tap any item to replace it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                val combined = (logoCandidates + splashCandidates).distinctBy { it.path }
                if (combined.isEmpty()) {
                    Text(
                        "No dedicated raster logo/splash filenames detected; open the Resources tab to replace any drawable or mipmap image.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.warning
                    )
                } else {
                    combined.forEach { entry ->
                        val isStaged = stagedMod.replacedFiles.containsKey(entry.path)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPickImageForEntry(entry.path) }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = ext.accentCyan)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    entry.path.substringAfterLast('/'),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    entry.path,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isStaged) {
                                StudioBadge("Staged", ext.success)
                            } else {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = "Replace asset", tint = ext.accentPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ApkResourcesTab(
    analysis: ApkAnalysisResult,
    stagedMod: StagedApkMod,
    resourceQuery: String,
    stringQuery: String,
    onUpdateQueries: (resourceQuery: String?, stringQuery: String?) -> Unit,
    onOpenEntryPreview: (ApkZipEntryInfo) -> Unit,
    onPickImageForEntry: (String) -> Unit,
    onStageArscString: (Int, String) -> Unit,
    onToggleCleanup: (String) -> Unit,
    onCleanupAllCandidates: () -> Unit
) {
    val ext = LocalVikkuColors.current
    var subMode by remember { mutableIntStateOf(0) } // 0 = Files, 1 = ARSC Strings, 2 = Cleanup
    var categoryFilter by remember { mutableStateOf<ApkEntryCategory?>(null) }
    var editingArscEntry by remember { mutableStateOf<ArscStringEntry?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = subMode == 0,
                onClick = { subMode = 0 },
                label = { Text("Files (${analysis.entries.size})") }
            )
            FilterChip(
                selected = subMode == 1,
                onClick = { subMode = 1 },
                label = { Text("Text (${analysis.arscStrings.size})") }
            )
            FilterChip(
                selected = subMode == 2,
                onClick = { subMode = 2 },
                label = { Text("Cleanup (${analysis.cleanupCandidates.size})") }
            )
        }

        when (subMode) {
            0 -> {
                OutlinedTextField(
                    value = resourceQuery,
                    onValueChange = { onUpdateQueries(it, null) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Filter APK entries (e.g. res/, assets/, .png)...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { categoryFilter = null },
                        label = { Text("All") }
                    )
                    ApkEntryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                val filteredEntries = remember(analysis.entries, resourceQuery, categoryFilter) {
                    analysis.entries.filter { e ->
                        (categoryFilter == null || e.category == categoryFilter) &&
                            (resourceQuery.isBlank() || e.path.contains(resourceQuery, ignoreCase = true))
                    }.take(300)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredEntries, key = { it.path }) { entry ->
                        val isReplaced = stagedMod.replacedFiles.containsKey(entry.path) ||
                            stagedMod.replacedTextEntries.containsKey(entry.path)
                        val isRemoved = entry.path in stagedMod.removedEntries
                        StudioCard(
                            onClick = { onOpenEntryPreview(entry) },
                            contentPadding = PaddingValues(12.dp),
                            highlightBorder = isReplaced
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        entry.isImage -> Icons.Rounded.Image
                                        entry.isTextOrXml -> Icons.Rounded.Description
                                        else -> Icons.Rounded.Code
                                    },
                                    contentDescription = null,
                                    tint = if (entry.isImage) ext.accentCyan else ext.accentPrimary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        entry.path,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${entry.category.label} • ${FormatUtils.formatBytes(entry.uncompressedSize)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isRemoved) {
                                    StudioBadge("Removed", ext.error)
                                } else if (isReplaced) {
                                    StudioBadge("Edited", ext.success)
                                } else if (entry.isImage) {
                                    IconButton(onClick = { onPickImageForEntry(entry.path) }) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Replace image", tint = ext.accentSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                OutlinedTextField(
                    value = stringQuery,
                    onValueChange = { onUpdateQueries(null, it) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search resources.arsc strings...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(8.dp))
                val filteredStrings = remember(analysis.arscStrings, stringQuery) {
                    analysis.arscStrings.filter { s ->
                        stringQuery.isBlank() || s.value.contains(stringQuery, ignoreCase = true)
                    }.take(250)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredStrings, key = { it.index }) { entry ->
                        val stagedVal = stagedMod.arscStringPatches[entry.index]
                        StudioCard(
                            onClick = { editingArscEntry = entry },
                            contentPadding = PaddingValues(12.dp),
                            highlightBorder = stagedVal != null
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "#${entry.index}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.accentCyan
                                    )
                                    Text(
                                        stagedVal ?: entry.value,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (stagedVal != null) {
                                        Text(
                                            "Original: ${entry.value}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit string", tint = ext.accentPrimary)
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        StudioCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Resource Cleanup", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Safely exclude redundant Kotlin/META-INF metadata files during APK rebuild.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = onCleanupAllCandidates) {
                                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Select All")
                                }
                            }
                        }
                    }
                    if (analysis.cleanupCandidates.isEmpty()) {
                        item {
                            StudioCard {
                                Text(
                                    "No redundant metadata entries detected in this APK.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(analysis.cleanupCandidates, key = { it.path }) { item ->
                            val checked = item.path in stagedMod.removedEntries
                            StudioCard(
                                onClick = { onToggleCleanup(item.path) },
                                contentPadding = PaddingValues(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { onToggleCleanup(item.path) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.path, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(FormatUtils.formatBytes(item.uncompressedSize), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingArscEntry?.let { entry ->
        var editedText by remember(entry.index) {
            mutableStateOf(stagedMod.arscStringPatches[entry.index] ?: entry.value)
        }
        AlertDialog(
            onDismissRequest = { editingArscEntry = null },
            title = { Text("Edit String #${entry.index}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Updates the resources.arsc string pool safely while keeping all resource table IDs intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editedText,
                        onValueChange = { editedText = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onStageArscString(entry.index, editedText)
                    editingArscEntry = null
                }) {
                    Text("Stage Edit")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingArscEntry = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ApkCodeViewerTab(
    analysis: ApkAnalysisResult
) {
    val ext = LocalVikkuColors.current
    var mode by remember { mutableIntStateOf(0) } // 0 = Manifest XML, 1 = DEX Inspector
    val palette = remember(ext.isDark) { SyntaxPalette.forTheme(ext.isDark) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                label = { Text("AndroidManifest.xml") }
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                label = { Text("DEX Inspector (${analysis.dexSummaries.size})") }
            )
        }

        if (mode == 0) {
            val highlighted = remember(analysis.manifestXml, ext.isDark) {
                SyntaxHighlighter.highlight(analysis.manifestXml, CodeLanguage.XML, palette)
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.codeBackground),
                contentPadding = PaddingValues(14.dp)
            ) {
                item {
                    Text(
                        text = highlighted,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        ),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(analysis.dexSummaries, key = { it.entryName }) { dex ->
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(dex.entryName, style = MaterialTheme.typography.titleMedium)
                            StudioBadge("DEX v${dex.version}", ext.accentCyan)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Classes: ${dex.classCount} • Methods: ${dex.methodCount} • Fields: ${dex.fieldCount} • Strings: ${dex.stringCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Checksum: 0x${dex.checksumHex} • Size: ${FormatUtils.formatBytes(dex.fileSize.toLong())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.accentPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Sample Classes", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.codeBackground
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                dex.sampleClasses.take(20).forEach { cls ->
                                    Text(
                                        cls,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
