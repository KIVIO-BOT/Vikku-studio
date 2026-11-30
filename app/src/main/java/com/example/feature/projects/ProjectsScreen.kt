package com.example.feature.projects

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.ProjectEntity
import com.example.core.model.ProjectType
import com.example.feature.home.NewCodeProjectDialog
import com.example.ui.components.AnimatedEmptyState
import com.example.ui.components.FormatUtils
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.LocalVikkuColors

private enum class ProjectFilter(val label: String) {
    ALL("All"),
    APK("APK Projects"),
    CODE("Code Projects")
}

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    animationsEnabled: Boolean,
    onImportApkClick: () -> Unit,
    onCreateCodeProject: (String, ProjectType, String) -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onBackupProjectZip: (ProjectEntity) -> Unit,
    onDuplicateProject: (ProjectEntity) -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit
) {
    val ext = LocalVikkuColors.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ProjectFilter.ALL) }
    var showNewDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProjectEntity?>(null) }

    val filtered = remember(projects, search, filter) {
        projects.filter { p ->
            val matchesFilter = when (filter) {
                ProjectFilter.ALL -> true
                ProjectFilter.APK -> p.type == ProjectType.APK_MOD.name
                ProjectFilter.CODE -> p.type != ProjectType.APK_MOD.name
            }
            val matchesQuery = search.isBlank() ||
                p.name.contains(search, ignoreCase = true) ||
                p.packageName.contains(search, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onImportApkClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("projects_import_apk_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary)
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import APK")
                    }
                    OutlinedButton(
                        onClick = { showNewDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("projects_new_code_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Project")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search projects or packages...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("projects_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ProjectFilter.entries) { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) },
                            modifier = Modifier.testTag("filter_${f.name}")
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    AnimatedEmptyState(
                        title = if (projects.isEmpty()) "No Projects Yet" else "No Matching Projects",
                        subtitle = if (projects.isEmpty()) {
                            "Import an APK or create a local coding project to manage workspaces, backups, and builds."
                        } else {
                            "Try clearing your search query or switching filter chips."
                        },
                        icon = Icons.Rounded.FolderOpen,
                        actionLabel = if (projects.isEmpty()) "New Coding Project" else null,
                        animationsEnabled = animationsEnabled,
                        onAction = { showNewDialog = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { project ->
                    val isApk = project.type == ProjectType.APK_MOD.name
                    StudioCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("project_card_${project.id}"),
                        onClick = { onOpenProject(project) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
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
                                Text(
                                    text = "${project.notes} • ${FormatUtils.formatBytes(project.sizeBytes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StudioBadge(
                                text = if (isApk) "APK" else project.type,
                                color = if (isApk) ext.accentPrimary else ext.accentCyan
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Opened ${FormatUtils.formatTimestamp(project.lastOpenedAt)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row {
                                IconButton(
                                    onClick = { onBackupProjectZip(project) },
                                    modifier = Modifier.testTag("backup_project_${project.id}")
                                ) {
                                    Icon(Icons.Rounded.Archive, contentDescription = "Backup project ZIP")
                                }
                                IconButton(
                                    onClick = { onDuplicateProject(project) },
                                    modifier = Modifier.testTag("duplicate_project_${project.id}")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate project")
                                }
                                IconButton(
                                    onClick = { pendingDelete = project },
                                    modifier = Modifier.testTag("delete_project_${project.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete project",
                                        tint = ext.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewCodeProjectDialog(
            onDismiss = { showNewDialog = false },
            onCreate = { name, type, pkg ->
                showNewDialog = false
                onCreateCodeProject(name, type, pkg)
            }
        )
    }

    pendingDelete?.let { proj ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Workspace?") },
            text = {
                Text("This permanently deletes '${proj.name}' and its local workspace copy. Your original external APK files are never modified.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(proj)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
