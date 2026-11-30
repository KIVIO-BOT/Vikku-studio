package com.example.feature.codestudio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.code.SyntaxHighlighter
import com.example.core.code.SyntaxPalette
import com.example.core.data.ProjectEntity
import com.example.core.model.DiagnosticSeverity
import com.example.core.model.ProjectType
import com.example.core.model.StudioSettings
import com.example.feature.home.NewCodeProjectDialog
import com.example.ui.components.AnimatedEmptyState
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVikkuColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeStudioScreen(
    uiState: CodeStudioUiState,
    settings: StudioSettings,
    availableCodeProjects: List<ProjectEntity>,
    onCreateProject: (String, ProjectType, String) -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onSelectFile: (File) -> Unit,
    onEditorTextChange: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSaveNow: () -> Unit,
    onCreateFile: (String) -> Unit,
    onDeleteFile: (File) -> Unit,
    onToggleSearch: () -> Unit,
    onUpdateSearch: (String, String) -> Unit,
    onReplaceNext: () -> Unit,
    onReplaceAll: () -> Unit,
    onRunValidation: () -> Unit,
    onDismissBuildLogs: () -> Unit,
    onExportZip: () -> Unit
) {
    val ext = LocalVikkuColors.current
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showFileBrowserSheet by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }

    val project = uiState.activeProject
    if (project == null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AnimatedEmptyState(
                    title = "Code Studio IDE",
                    subtitle = "Create a local Kotlin, Java, XML, HTML/CSS/JS, JSON, Markdown, or Smali project with syntax highlighting, search & replace, undo/redo, and autosave.",
                    icon = Icons.Rounded.Code,
                    actionLabel = "New Coding Project",
                    actionTag = "code_studio_new_project_button",
                    animationsEnabled = settings.animationsEnabled,
                    onAction = { showNewProjectDialog = true }
                )
            }
            if (availableCodeProjects.isNotEmpty()) {
                item {
                    Text(
                        "Existing Coding Workspaces",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(availableCodeProjects, key = { it.id }) { item ->
                    StudioCard(onClick = { onOpenProject(item) }) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${item.type} • ${item.packageName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StudioBadge(item.type, ext.accentSecondary)
                        }
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            // Project + File Header Bar
            Surface(
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showFileBrowserSheet = true }
                                .padding(4.dp)
                                .testTag("code_open_file_browser")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = ext.accentPrimary, modifier = Modifier.size(20.dp))
                            Column {
                                Text(
                                    text = project.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${uiState.activeFile?.name ?: "No file"} • ${uiState.lastSavedLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (uiState.isDirty) ext.warning else ext.success,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StudioBadge(uiState.activeLanguage.displayName, ext.accentCyan)
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                onClick = { showNewProjectDialog = true },
                                modifier = Modifier.testTag("code_new_project_icon")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "New coding project")
                            }
                        }
                    }

                    // Horizontal Open File Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        items(uiState.files, key = { it.absolutePath }) { file ->
                            val isSelected = file == uiState.activeFile
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectFile(file) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) ext.accentPrimary.copy(alpha = 0.22f) else ext.elevatedSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) ext.accentPrimary else ext.borderSubtle
                                )
                            ) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) ext.accentPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // IDE Action Toolbar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row {
                            IconButton(
                                onClick = onUndo,
                                enabled = uiState.undoStack.isNotEmpty(),
                                modifier = Modifier.testTag("code_undo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                            }
                            IconButton(
                                onClick = onRedo,
                                enabled = uiState.redoStack.isNotEmpty(),
                                modifier = Modifier.testTag("code_redo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                            }
                            IconButton(
                                onClick = onToggleSearch,
                                modifier = Modifier.testTag("code_search_toggle")
                            ) {
                                Icon(Icons.Rounded.FindReplace, contentDescription = "Search and replace")
                            }
                            IconButton(
                                onClick = onSaveNow,
                                modifier = Modifier.testTag("code_save_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = "Save file")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = onExportZip,
                                modifier = Modifier.testTag("code_export_zip_button")
                            ) {
                                Icon(Icons.Rounded.Archive, contentDescription = "Export project ZIP", tint = ext.accentSecondary)
                            }
                            Button(
                                onClick = onRunValidation,
                                enabled = !uiState.isValidating,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.accentPrimary),
                                modifier = Modifier.testTag("code_validate_build_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Check", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Collapsible Search & Replace Panel
            AnimatedVisibility(visible = uiState.showSearchBar) {
                Surface(
                    color = ext.elevatedSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = { onUpdateSearch(it, uiState.replaceQuery) },
                                label = { Text("Find") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = uiState.replaceQuery,
                                onValueChange = { onUpdateSearch(uiState.searchQuery, it) },
                                label = { Text("Replace") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onReplaceNext) { Text("Replace Next") }
                            TextButton(onClick = onReplaceAll) { Text("Replace All") }
                        }
                    }
                }
            }

            // Code Editor Area with Line Numbers & Live Syntax Highlighting
            val palette = remember(ext.isDark) { SyntaxPalette.forTheme(ext.isDark) }
            val visualTransformation = remember(uiState.activeLanguage, ext.isDark, uiState.searchQuery) {
                VisualTransformation { text ->
                    TransformedText(
                        SyntaxHighlighter.highlight(
                            code = text.text,
                            language = uiState.activeLanguage,
                            palette = palette,
                            searchQuery = uiState.searchQuery
                        ),
                        OffsetMapping.Identity
                    )
                }
            }

            val verticalScroll = rememberScrollState()
            val horizontalScroll = rememberScrollState()
            val lineCount = remember(uiState.editorText) {
                uiState.editorText.count { it == '\n' } + 1
            }

            val codeTextStyle = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = settings.editorFontSizeSp.sp,
                lineHeight = (settings.editorFontSizeSp + 6).sp,
                color = palette.defaultText
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ext.codeBackground)
                    .verticalScroll(verticalScroll)
            ) {
                if (settings.showLineNumbers) {
                    val gutterText = remember(lineCount) {
                        (1..lineCount).joinToString("\n")
                    }
                    Text(
                        text = gutterText,
                        style = codeTextStyle.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier
                            .background(ext.codeGutter)
                            .padding(horizontal = 10.dp, vertical = 14.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(horizontalScroll)
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    BasicTextField(
                        value = uiState.editorText,
                        onValueChange = onEditorTextChange,
                        textStyle = codeTextStyle,
                        cursorBrush = SolidColor(ext.accentCyan),
                        visualTransformation = visualTransformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("code_editor_textfield")
                    )
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewCodeProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onCreate = { name, type, pkg ->
                showNewProjectDialog = false
                onCreateProject(name, type, pkg)
            }
        )
    }

    if (showFileBrowserSheet && project != null) {
        ModalBottomSheet(onDismissRequest = { showFileBrowserSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Workspace Files", style = MaterialTheme.typography.titleLarge)
                    Button(onClick = { showNewFileDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New File")
                    }
                }
                val rootDir = File(project.workspacePath)
                uiState.files.forEach { file ->
                    val rel = runCatching { file.relativeTo(rootDir).path }.getOrDefault(file.name)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSelectFile(file)
                                showFileBrowserSheet = false
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = ext.accentCyan)
                            Text(rel, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (uiState.files.size > 1) {
                            IconButton(onClick = { onDeleteFile(file) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete file", tint = ext.error)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showNewFileDialog) {
        var newFileName by remember { mutableStateOf("src/Helper.kt") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create Source File") },
            text = {
                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    label = { Text("Relative path (e.g. src/Helper.kt, style.css)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateFile(newFileName)
                    showNewFileDialog = false
                    showFileBrowserSheet = false
                }) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (uiState.showBuildLogsSheet && uiState.buildReport != null) {
        val report = uiState.buildReport
        ModalBottomSheet(onDismissRequest = onDismissBuildLogs) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (report.succeeded) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (report.succeeded) ext.success else ext.error
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (report.succeeded) "Local Analysis Passed" else "Syntax Errors Found",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(report.summary, style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (report.diagnostics.isNotEmpty()) {
                    Text("Diagnostics", style = MaterialTheme.typography.titleSmall)
                    report.diagnostics.take(20).forEach { diag ->
                        val color = when (diag.severity) {
                            DiagnosticSeverity.ERROR -> ext.error
                            DiagnosticSeverity.WARNING -> ext.warning
                            else -> ext.accentCyan
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = color.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (diag.severity == DiagnosticSeverity.ERROR) Icons.Rounded.ErrorOutline else Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = color,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        "${diag.file}${diag.line?.let { ":$it" } ?: ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = color
                                    )
                                    Text(diag.message, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                Text("Build & Toolchain Logs", style = MaterialTheme.typography.titleSmall)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.codeBackground,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        report.logs.forEach { log ->
                            Text(
                                "› $log",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }

                Button(
                    onClick = {
                        onDismissBuildLogs()
                        onExportZip()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentSecondary)
                ) {
                    Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export Source Project (.zip)")
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
