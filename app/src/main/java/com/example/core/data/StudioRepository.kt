package com.example.core.data

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.core.apk.ApkAnalysisResult
import com.example.core.apk.ApkAnalyzer
import com.example.core.apk.ApkRebuilder
import com.example.core.model.ProjectType
import com.example.core.model.StorageStats
import com.example.core.signing.ApkSigner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class StudioRepository(private val context: Context) {

    private val db = StudioDatabase.getInstance(context)
    private val projectDao = db.projectDao()
    private val profileDao = db.modProfileDao()

    val settingsStore = SettingsDataStore(context)
    val apkSigner = ApkSigner(context)
    val apkAnalyzer = ApkAnalyzer(context, apkSigner)
    val apkRebuilder = ApkRebuilder(apkSigner)

    private val workspacesRoot: File
        get() = File(context.filesDir, "workspaces").apply { mkdirs() }

    private val exportsRoot: File
        get() = File(context.filesDir, "exports").apply { mkdirs() }

    val allProjects: Flow<List<ProjectEntity>> = projectDao.observeAllProjects()
    val recentProjects: Flow<List<ProjectEntity>> = projectDao.observeRecentProjects(6)
    val modProfiles: Flow<List<ModProfileEntity>> = profileDao.observeAllProfiles()

    suspend fun ensureDefaultProfilesIfEmpty() = withContext(Dispatchers.IO) {
        val current = profileDao.observeAllProfiles().first()
        if (current.isEmpty()) {
            val now = System.currentTimeMillis()
            profileDao.upsertProfile(
                ModProfileEntity(
                    id = "profile_clean_resign",
                    name = "Clean Metadata & v1+v2 Sign",
                    description = "Strips redundant Kotlin metadata & signs rebuilt APK with both JAR v1 and APK v2.",
                    targetAppName = "",
                    cleanMetadata = true,
                    stripUnusedLocales = false,
                    signV1 = true,
                    signV2 = true,
                    createdAt = now,
                    lastUsedAt = now
                )
            )
            profileDao.upsertProfile(
                ModProfileEntity(
                    id = "profile_brand_kit",
                    name = "White-Label Brand Refresh",
                    description = "Rebrands display name and prepares clean v1+v2 signature output without altering source APK.",
                    targetAppName = "My Custom App",
                    cleanMetadata = false,
                    stripUnusedLocales = false,
                    signV1 = true,
                    signV2 = true,
                    createdAt = now,
                    lastUsedAt = now - 1000L
                )
            )
        }
    }

    suspend fun getProjectById(id: String): ProjectEntity? = withContext(Dispatchers.IO) {
        projectDao.getProjectById(id)
    }

    suspend fun touchProject(id: String) = withContext(Dispatchers.IO) {
        projectDao.touchProject(id)
    }

    suspend fun updateProjectStagedCount(id: String, count: Int) = withContext(Dispatchers.IO) {
        val project = projectDao.getProjectById(id) ?: return@withContext
        val dirSize = calculateDirectorySize(File(project.workspacePath))
        projectDao.updateStagedCount(id, count, dirSize)
    }

    suspend fun importApkFromUri(uri: Uri): Pair<ProjectEntity, ApkAnalysisResult> =
        withContext(Dispatchers.IO) {
            val id = "apk_${UUID.randomUUID().toString().take(8)}"
            val workspaceDir = File(workspacesRoot, id).apply { mkdirs() }
            File(workspaceDir, "staged").mkdirs()
            File(workspaceDir, "build").mkdirs()

            val displayName = resolveDisplayName(uri) ?: "imported_app.apk"
            val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val destApk = File(workspaceDir, "original.apk")

            context.contentResolver.openInputStream(uri)?.use { input ->
                destApk.outputStream().buffered().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("Unable to open selected APK file stream.")

            if (destApk.length() < 64) {
                workspaceDir.deleteRecursively()
                throw IllegalStateException("Selected file is too small or empty to be a valid APK.")
            }

            val analysis = apkAnalyzer.analyze(id, destApk)
            val now = System.currentTimeMillis()
            val entity = ProjectEntity(
                id = id,
                name = analysis.appLabel,
                type = ProjectType.APK_MOD.name,
                packageName = analysis.packageName,
                versionName = "${analysis.versionName} (${analysis.versionCode})",
                originalApkName = safeName,
                workspacePath = workspaceDir.absolutePath,
                sizeBytes = calculateDirectorySize(workspaceDir),
                createdAt = now,
                lastOpenedAt = now,
                stagedEditsCount = 0,
                notes = "${analysis.entries.size} ZIP entries • Min SDK ${analysis.minSdk}"
            )
            projectDao.upsertProject(entity)
            entity to analysis
        }

    suspend fun createCodingProject(
        name: String,
        type: ProjectType,
        packageName: String
    ): ProjectEntity = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifBlank { "StudioProject" }
        val cleanPkg = packageName.trim().ifBlank { "com.vikku.project" }
        val id = "code_${UUID.randomUUID().toString().take(8)}"
        val workspaceDir = File(workspacesRoot, id).apply { mkdirs() }
        val srcDir = File(workspaceDir, "src").apply { mkdirs() }

        when (type) {
            ProjectType.KOTLIN -> {
                File(srcDir, "Main.kt").writeText(
                    """
                    package $cleanPkg

                    /**
                     * $cleanName — Created in VIKKU Studio
                     */
                    data class StudioModule(
                        val name: String,
                        val version: String = "1.0.0"
                    )

                    fun main() {
                        val module = StudioModule(name = "$cleanName")
                        println("Initialized ${'$'}{module.name} v${'$'}{module.version}")
                    }
                    """.trimIndent() + "\n"
                )
                File(srcDir, "Utils.kt").writeText(
                    """
                    package $cleanPkg

                    object StringHelpers {
                        fun slugify(input: String): String =
                            input.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    }
                    """.trimIndent() + "\n"
                )
                File(workspaceDir, "project.json").writeText(
                    """
                    {
                      "name": "$cleanName",
                      "package": "$cleanPkg",
                      "language": "kotlin",
                      "createdBy": "VIKKU Studio"
                    }
                    """.trimIndent() + "\n"
                )
            }
            ProjectType.JAVA -> {
                File(srcDir, "Main.java").writeText(
                    """
                    package $cleanPkg;

                    public class Main {
                        public static void main(String[] args) {
                            System.out.println("VIKKU Studio — $cleanName ready");
                        }
                    }
                    """.trimIndent() + "\n"
                )
                File(workspaceDir, "README.md").writeText("# $cleanName\n\nOffline Java workspace.\n")
            }
            ProjectType.ANDROID_XML -> {
                File(workspaceDir, "AndroidManifest.xml").writeText(
                    """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                        package="$cleanPkg">
                        <application
                            android:label="@string/app_name"
                            android:supportsRtl="true">
                            <activity android:name=".MainActivity" android:exported="true" />
                        </application>
                    </manifest>
                    """.trimIndent() + "\n"
                )
                val valuesDir = File(workspaceDir, "res/values").apply { mkdirs() }
                File(valuesDir, "strings.xml").writeText(
                    """
                    <resources>
                        <string name="app_name">$cleanName</string>
                        <string name="tagline">Built offline with VIKKU Studio</string>
                    </resources>
                    """.trimIndent() + "\n"
                )
                File(valuesDir, "colors.xml").writeText(
                    """
                    <resources>
                        <color name="studio_accent">#8B5CF6</color>
                        <color name="studio_bg">#07090E</color>
                    </resources>
                    """.trimIndent() + "\n"
                )
            }
            ProjectType.WEB_BUNDLE -> {
                File(workspaceDir, "index.html").writeText(
                    """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                      <meta charset="UTF-8" />
                      <title>$cleanName</title>
                      <link rel="stylesheet" href="styles.css" />
                    </head>
                    <body>
                      <main class="card">
                        <h1>$cleanName</h1>
                        <p>Authored offline in VIKKU Studio.</p>
                      </main>
                      <script src="app.js"></script>
                    </body>
                    </html>
                    """.trimIndent() + "\n"
                )
                File(workspaceDir, "styles.css").writeText(
                    """
                    body {
                      background: #07090e;
                      color: #f3f6fc;
                      font-family: sans-serif;
                      padding: 24px;
                    }
                    .card {
                      border: 1px solid #8b5cf6;
                      border-radius: 16px;
                      padding: 20px;
                    }
                    """.trimIndent() + "\n"
                )
                File(workspaceDir, "app.js").writeText(
                    """
                    const appInfo = { name: "$cleanName", mode: "offline" };
                    console.log("Loaded", appInfo.name);
                    """.trimIndent() + "\n"
                )
            }
            ProjectType.SMALI -> {
                File(srcDir, "StudioSample.smali").writeText(
                    """
                    .class public L${cleanPkg.replace('.', '/')}/StudioSample;
                    .super Ljava/lang/Object;
                    .source "StudioSample.kt"

                    .method public static getStudioTag()Ljava/lang/String;
                        .locals 1
                        const-string v0, "VIKKU Studio"
                        return-object v0
                    .end method
                    """.trimIndent() + "\n"
                )
                File(workspaceDir, "README.md").writeText("# $cleanName (Smali)\n\nDalvik bytecode reference workspace.\n")
            }
            ProjectType.DATA_DOCS, ProjectType.APK_MOD -> {
                File(workspaceDir, "config.json").writeText(
                    """
                    {
                      "project": "$cleanName",
                      "version": "1.0.0",
                      "features": ["offline", "modular", "portable"]
                    }
                    """.trimIndent() + "\n"
                )
                File(workspaceDir, "README.md").writeText(
                    "# $cleanName\n\nCreated in **VIKKU Studio**.\n\n- Zero cloud dependency\n- Local storage\n"
                )
            }
        }

        val now = System.currentTimeMillis()
        val entity = ProjectEntity(
            id = id,
            name = cleanName,
            type = type.name,
            packageName = cleanPkg,
            versionName = "1.0.0",
            originalApkName = null,
            workspacePath = workspaceDir.absolutePath,
            sizeBytes = calculateDirectorySize(workspaceDir),
            createdAt = now,
            lastOpenedAt = now,
            stagedEditsCount = 0,
            notes = "${type.label} workspace"
        )
        projectDao.upsertProject(entity)
        entity
    }

    suspend fun deleteProject(project: ProjectEntity) = withContext(Dispatchers.IO) {
        runCatching { File(project.workspacePath).deleteRecursively() }
        projectDao.deleteProjectById(project.id)
    }

    suspend fun duplicateProject(project: ProjectEntity): ProjectEntity = withContext(Dispatchers.IO) {
        val newId = "${project.id.substringBefore('_')}_${UUID.randomUUID().toString().take(8)}"
        val srcDir = File(project.workspacePath)
        val dstDir = File(workspacesRoot, newId).apply { mkdirs() }
        if (srcDir.exists()) {
            srcDir.copyRecursively(dstDir, overwrite = true)
        }
        val now = System.currentTimeMillis()
        val copy = project.copy(
            id = newId,
            name = "${project.name} Copy",
            workspacePath = dstDir.absolutePath,
            createdAt = now,
            lastOpenedAt = now,
            sizeBytes = calculateDirectorySize(dstDir)
        )
        projectDao.upsertProject(copy)
        copy
    }

    suspend fun exportWorkspaceToZipUri(project: ProjectEntity, destUri: Uri): Long =
        withContext(Dispatchers.IO) {
            val root = File(project.workspacePath)
            val tempZip = File(exportsRoot, "${project.id}_export.zip")
            ZipOutputStream(tempZip.outputStream().buffered()).use { zos ->
                root.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = file.relativeTo(root).path
                    zos.putNextEntry(ZipEntry(rel))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                tempZip.inputStream().use { it.copyTo(out) }
            } ?: throw IllegalStateException("Could not open destination URI for ZIP export.")
            val bytes = tempZip.length()
            tempZip.delete()
            bytes
        }

    suspend fun exportFileToUri(sourceFile: File, destUri: Uri): Long =
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                sourceFile.inputStream().buffered().use { it.copyTo(out) }
            } ?: throw IllegalStateException("Could not open destination URI for export.")
            sourceFile.length()
        }

    suspend fun saveModProfile(profile: ModProfileEntity) = withContext(Dispatchers.IO) {
        profileDao.upsertProfile(profile)
    }

    suspend fun deleteModProfile(id: String) = withContext(Dispatchers.IO) {
        profileDao.deleteProfileById(id)
    }

    suspend fun listWorkspaceFiles(workspacePath: String): List<File> = withContext(Dispatchers.IO) {
        val root = File(workspacePath)
        if (!root.exists()) return@withContext emptyList()
        root.walkTopDown()
            .filter { it.isFile }
            .sortedBy { it.relativeTo(root).path }
            .toList()
    }

    suspend fun clearAppCaches(): Long = withContext(Dispatchers.IO) {
        val before = calculateDirectorySize(context.cacheDir) + calculateDirectorySize(exportsRoot)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        exportsRoot.listFiles()?.forEach { it.deleteRecursively() }
        before
    }

    suspend fun getStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val stat = StatFs(context.filesDir.absolutePath)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val workspaces = calculateDirectorySize(workspacesRoot)
        val exports = calculateDirectorySize(exportsRoot)
        val cache = calculateDirectorySize(context.cacheDir)
        val count = projectDao.observeAllProjects().first().size
        StorageStats(
            totalDeviceBytes = total,
            freeDeviceBytes = free,
            workspacesBytes = workspaces,
            exportsBytes = exports,
            cacheBytes = cache,
            projectCount = count
        )
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    fun calculateDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        var size = 0L
        dir.walkTopDown().forEach {
            if (it.isFile) size += it.length()
        }
        return size
    }
}
