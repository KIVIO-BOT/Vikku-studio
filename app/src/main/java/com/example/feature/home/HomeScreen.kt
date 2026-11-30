package com.example.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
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
import androidx.compose.ui.unit.dp
import com.example.core.data.ProjectEntity
import com.example.core.model.ProjectType
import com.example.core.model.StorageStats
import com.example.core.model.StudioSettings
import com.example.feature.apkstudio.ApkStudioTab
import com.example.feature.pets.PetCompanionBanner
import com.example.ui.components.AnimatedEmptyState
import com.example.ui.components.FormatUtils
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.VikkuLogoEmblem
import com.example.ui.theme.LocalVikkuColors

@Composable
fun HomeScreen(
    settings: StudioSettings,
    recentProjects: List<ProjectEntity>,
    storageStats: StorageStats,
    onImportApkClick: () -> Unit,
    onCreateCodeProject: (name: String, type: ProjectType, pkg: String) -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onSeeAllProjects: () -> Unit,
    onQuickNavigateApkTab: (ApkStudioTab) -> Unit,
    onOpenCodeStudio: () -> Unit,
    onOpenTools: () -> Unit
) {
    val ext = LocalVikkuColors.current
    var showNewProjectDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Studio Banner
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(
                        1.dp,
                        Brush.linearGradient(
                            listOf(
                                ext.accentPrimary.copy(alpha = 0.55f),
                                ext.accentSecondary.copy(alpha = 0.45f)
                            )
                        )
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        ext.accentPrimary.copy(alpha = 0.14f),
                                        ext.accentSecondary.copy(alpha = 0.08f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                VikkuLogoEmblem(size = 46.dp, glowEnabled = true)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "VIKKU Studio",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Create. Customize. Build.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.accentCyan
                                    )
                                }
                                StudioBadge(text = "OFFLINE", color = ext.success)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onImportApkClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("home_import_apk_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary)
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Import APK", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                OutlinedButton(
                                    onClick = { showNewProjectDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("home_new_code_project_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ext.accentSecondary.copy(alpha = 0.7f))
                                ) {
                                    Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("New Code", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Animated Pet Companion
            if (settings.petType.name != "NONE") {
                item {
                    PetCompanionBanner(
                        petType = settings.petType,
                        animationsEnabled = settings.animationsEnabled
                    )
                }
            }

            // Recent Projects Section
            item {
                StudioSectionHeader(
                    title = "Recent Projects",
                    subtitle = "${recentProjects.size} local workspace(s)",
                    actionLabel = if (recentProjects.isNotEmpty()) "All Projects" else null,
                    actionTag = "home_see_all_projects",
                    onAction = onSeeAllProjects
                )
            }

            if (recentProjects.isEmpty()) {
                item {
                    AnimatedEmptyState(
                        title = "Your Studio Workspace Is Ready",
                        subtitle = "Import an APK via Android Storage Access Framework or spin up a local Kotlin, Java, XML, Web, or Smali coding project.",
                        icon = Icons.Rounded.FolderOpen,
                        actionLabel = "Create First Project",
                        actionTag = "home_empty_create_button",
                        animationsEnabled = settings.animationsEnabled,
                        onAction = { showNewProjectDialog = true }
                    )
                }
            } else {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentProjects, key = { it.id }) { project ->
                            RecentProjectCard(
                                project = project,
                                onClick = { onOpenProject(project) }
                            )
                        }
                    }
                }
            }

            // Quick Tools Section
            item {
                StudioSectionHeader(
                    title = "Quick Tools",
                    subtitle = "Jump directly into offline studio modules",
                    actionLabel = "Toolbox",
                    actionTag = "home_open_toolbox",
                    onAction = onOpenTools
                )
            }

            item {
                val quickTools = listOf(
                    QuickToolItem(
                        title = "APK Analyzer",
                        subtitle = "Manifest, DEX & permissions",
                        icon = Icons.Rounded.Android,
                        tint = ext.accentPrimary,
                        tag = "quick_tool_analyzer",
                        onClick = { onQuickNavigateApkTab(ApkStudioTab.ANALYZER) }
                    ),
                    QuickToolItem(
                        title = "Brand & Icon",
                        subtitle = "App name, icon & splash",
                        icon = Icons.Rounded.Palette,
                        tint = ext.accentSecondary,
                        tag = "quick_tool_branding",
                        onClick = { onQuickNavigateApkTab(ApkStudioTab.BRANDING) }
                    ),
                    QuickToolItem(
                        title = "Code Studio",
                        subtitle = "9-language syntax IDE",
                        icon = Icons.Rounded.Code,
                        tint = ext.accentCyan,
                        tag = "quick_tool_code",
                        onClick = onOpenCodeStudio
                    ),
                    QuickToolItem(
                        title = "APK Signer",
                        subtitle = "Rebuild & v1/v2 sign",
                        icon = Icons.Rounded.VerifiedUser,
                        tint = ext.success,
                        tag = "quick_tool_signer",
                        onClick = { onQuickNavigateApkTab(ApkStudioTab.BUILD) }
                    )
                )

                val columns = if (isWide) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    quickTools.chunked(columns).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { item ->
                                QuickToolCard(
                                    item = item,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Local Storage Breakdown Card
            item {
                StorageInfoCard(stats = storageStats)
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showNewProjectDialog) {
        NewCodeProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onCreate = { name, type, pkg ->
                showNewProjectDialog = false
                onCreateCodeProject(name, type, pkg)
            }
        )
    }
}

@Composable
private fun RecentProjectCard(
    project: ProjectEntity,
    onClick: () -> Unit
) {
    val ext = LocalVikkuColors.current
    val isApk = project.type == ProjectType.APK_MOD.name
    StudioCard(
        modifier = Modifier
            .width(235.dp)
            .testTag("recent_project_${project.id}"),
        onClick = onClick,
        highlightBorder = project.stagedEditsCount > 0
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        (if (isApk) ext.accentPrimary else ext.accentSecondary).copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isApk) Icons.Rounded.Android else Icons.Rounded.Terminal,
                    contentDescription = null,
                    tint = if (isApk) ext.accentPrimary else ext.accentSecondary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = project.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioBadge(
                text = if (isApk) "APK" else project.type,
                color = if (isApk) ext.accentPrimary else ext.accentCyan
            )
            Text(
                text = "${FormatUtils.formatBytes(project.sizeBytes)} • ${FormatUtils.formatTimestamp(project.lastOpenedAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (project.stagedEditsCount > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${project.stagedEditsCount} staged modification(s)",
                style = MaterialTheme.typography.labelMedium,
                color = ext.warning
            )
        }
    }
}

private data class QuickToolItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
private fun QuickToolCard(
    item: QuickToolItem,
    modifier: Modifier = Modifier
) {
    StudioCard(
        modifier = modifier.testTag(item.tag),
        onClick = item.onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(item.tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = item.tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StorageInfoCard(stats: StorageStats) {
    val ext = LocalVikkuColors.current
    val usedTotal = (stats.workspacesBytes + stats.exportsBytes + stats.cacheBytes).coerceAtLeast(0L)
    val usedDeviceFraction = if (stats.totalDeviceBytes > 0) {
        ((stats.totalDeviceBytes - stats.freeDeviceBytes).toFloat() / stats.totalDeviceBytes).coerceIn(0f, 1f)
    } else 0f

    StudioCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ext.accentSecondary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = ext.accentSecondary)
                }
                Column {
                    Text("Local Storage", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${stats.projectCount} workspace(s) • ${FormatUtils.formatBytes(usedTotal)} studio data",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StudioBadge(
                text = "${FormatUtils.formatBytes(stats.freeDeviceBytes)} free",
                color = ext.accentCyan
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { usedDeviceFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = ext.accentPrimary,
            trackColor = ext.elevatedSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Workspaces: ${FormatUtils.formatBytes(stats.workspacesBytes)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Cache: ${FormatUtils.formatBytes(stats.cacheBytes)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun NewCodeProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, type: ProjectType, pkg: String) -> Unit
) {
    var projectName by remember { mutableStateOf("StudioApp") }
    var packageName by remember { mutableStateOf("com.vikku.studioapp") }
    var selectedType by remember { mutableStateOf(ProjectType.KOTLIN) }

    val codeTypes = listOf(
        ProjectType.KOTLIN,
        ProjectType.JAVA,
        ProjectType.ANDROID_XML,
        ProjectType.WEB_BUNDLE,
        ProjectType.SMALI,
        ProjectType.DATA_DOCS
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("New Local Coding Project", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_name_input")
                )
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text("Package / Namespace") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_package_input")
                )
                Text(
                    "Template",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    codeTypes.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { t ->
                                val selected = selectedType == t
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedType = t }
                                        .testTag("template_${t.name}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                    )
                                ) {
                                    Text(
                                        text = t.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(projectName, selectedType, packageName) },
                modifier = Modifier.testTag("confirm_create_project_button")
            ) {
                Text("Create Project")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
