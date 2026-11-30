package com.example.core.apk

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import com.example.core.signing.ApkSignatureVerification
import com.example.core.signing.ApkSigner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipFile

enum class ApkEntryCategory(val label: String) {
    MANIFEST("Manifest"),
    DEX("DEX Bytecode"),
    RESOURCES("Resources"),
    NATIVE_LIBS("Native Libs"),
    ASSETS("Assets"),
    SIGNING("Signatures"),
    OTHER("Other")
}

data class ApkZipEntryInfo(
    val path: String,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val crc: Long,
    val isStored: Boolean,
    val category: ApkEntryCategory
) {
    val isImage: Boolean
        get() {
            val lower = path.lowercase(Locale.US)
            return lower.endsWith(".png") || lower.endsWith(".jpg") ||
                lower.endsWith(".jpeg") || lower.endsWith(".webp")
        }

    val isTextOrXml: Boolean
        get() {
            val lower = path.lowercase(Locale.US)
            return lower.endsWith(".xml") || lower.endsWith(".json") ||
                lower.endsWith(".txt") || lower.endsWith(".html") ||
                lower.endsWith(".css") || lower.endsWith(".js") ||
                lower.endsWith(".properties") || lower.endsWith(".mf") ||
                lower.endsWith(".sf") || lower.endsWith(".pro")
        }
}

data class ApkAnalysisResult(
    val workspaceId: String,
    val apkFile: File,
    val fileSizeBytes: Long,
    val appLabel: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val appIconBitmap: Bitmap?,
    val permissions: List<String>,
    val activities: List<String>,
    val services: List<String>,
    val receivers: List<String>,
    val entries: List<ApkZipEntryInfo>,
    val categorySizes: Map<ApkEntryCategory, Long>,
    val manifestXml: String,
    val arscStrings: List<ArscStringEntry>,
    val dexSummaries: List<DexSummary>,
    val signatureInfo: ApkSignatureVerification,
    val cleanupCandidates: List<ApkZipEntryInfo>
)

class ApkAnalyzer(
    private val context: Context,
    private val apkSigner: ApkSigner
) {
    suspend fun analyze(workspaceId: String, apkFile: File): ApkAnalysisResult = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val flags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS

        @Suppress("DEPRECATION")
        val pkgInfo: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        }

        pkgInfo?.applicationInfo?.let { appInfo ->
            appInfo.sourceDir = apkFile.absolutePath
            appInfo.publicSourceDir = apkFile.absolutePath
        }

        val appLabel = pkgInfo?.applicationInfo?.loadLabel(pm)?.toString()
            ?.takeIf { it.isNotBlank() } ?: apkFile.nameWithoutExtension
        val packageName = pkgInfo?.packageName ?: "unknown.package"
        val versionName = pkgInfo?.versionName ?: "1.0"
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo?.longVersionCode ?: 1L
        } else {
            @Suppress("DEPRECATION")
            pkgInfo?.versionCode?.toLong() ?: 1L
        }
        val minSdk = pkgInfo?.applicationInfo?.minSdkVersion ?: 24
        val targetSdk = pkgInfo?.applicationInfo?.targetSdkVersion ?: 34
        val iconBitmap = runCatching {
            pkgInfo?.applicationInfo?.loadIcon(pm)?.toBitmap(144, 144)
        }.getOrNull()

        val permissions = pkgInfo?.requestedPermissions?.toList() ?: emptyList()
        val activities = pkgInfo?.activities?.map { it.name } ?: emptyList()
        val services = pkgInfo?.services?.map { it.name } ?: emptyList()
        val receivers = pkgInfo?.receivers?.map { it.name } ?: emptyList()

        val entries = ArrayList<ApkZipEntryInfo>()
        val categorySizes = ApkEntryCategory.entries.associateWith { 0L }.toMutableMap()
        var manifestXml = ""
        var arscStrings: List<ArscStringEntry> = emptyList()
        val dexSummaries = ArrayList<DexSummary>()
        val cleanupCandidates = ArrayList<ApkZipEntryInfo>()

        ZipFile(apkFile).use { zip ->
            val enumEntries = zip.entries()
            while (enumEntries.hasMoreElements()) {
                val ze = enumEntries.nextElement()
                if (ze.isDirectory) continue
                val path = ze.name
                val cat = categorize(path)
                val uSize = ze.size.coerceAtLeast(0L)
                val cSize = ze.compressedSize.coerceAtLeast(0L)
                val info = ApkZipEntryInfo(
                    path = path,
                    compressedSize = cSize,
                    uncompressedSize = uSize,
                    crc = ze.crc,
                    isStored = ze.method == java.util.zip.ZipEntry.STORED,
                    category = cat
                )
                entries.add(info)
                categorySizes[cat] = (categorySizes[cat] ?: 0L) + uSize

                if (isCleanupCandidate(path)) {
                    cleanupCandidates.add(info)
                }

                when {
                    path == "AndroidManifest.xml" -> {
                        val bytes = zip.getInputStream(ze).use { it.readBytes() }
                        manifestXml = BinaryXmlParser.decodeToXml(bytes)
                    }
                    path == "resources.arsc" -> {
                        if (uSize <= 24 * 1024 * 1024) {
                            val bytes = zip.getInputStream(ze).use { it.readBytes() }
                            arscStrings = ArscParser.extractGlobalStrings(bytes)
                        }
                    }
                    path.endsWith(".dex") && !path.contains("/") -> {
                        if (uSize <= 24 * 1024 * 1024 && dexSummaries.size < 4) {
                            val bytes = zip.getInputStream(ze).use { it.readBytes() }
                            DexInspector.inspect(path, bytes)?.let { dexSummaries.add(it) }
                        }
                    }
                }
            }
        }

        val sigInfo = apkSigner.verifyApkSignatures(apkFile)

        ApkAnalysisResult(
            workspaceId = workspaceId,
            apkFile = apkFile,
            fileSizeBytes = apkFile.length(),
            appLabel = appLabel,
            packageName = packageName,
            versionName = versionName,
            versionCode = versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            appIconBitmap = iconBitmap,
            permissions = permissions,
            activities = activities,
            services = services,
            receivers = receivers,
            entries = entries.sortedBy { it.path },
            categorySizes = categorySizes,
            manifestXml = manifestXml,
            arscStrings = arscStrings,
            dexSummaries = dexSummaries,
            signatureInfo = sigInfo,
            cleanupCandidates = cleanupCandidates
        )
    }

    suspend fun readEntryPreviewText(apkFile: File, entryPath: String, maxBytes: Int = 256 * 1024): String =
        withContext(Dispatchers.IO) {
            ZipFile(apkFile).use { zip ->
                val ze = zip.getEntry(entryPath) ?: return@withContext "Entry not found: $entryPath"
                val bytes = zip.getInputStream(ze).use { input ->
                    val buf = ByteArray(maxBytes)
                    val read = input.read(buf)
                    if (read <= 0) ByteArray(0) else buf.copyOf(read)
                }
                if (BinaryXmlParser.isBinaryXml(bytes)) {
                    BinaryXmlParser.decodeToXml(bytes)
                } else {
                    bytes.toString(StandardCharsets.UTF_8)
                }
            }
        }

    suspend fun readEntryBitmap(apkFile: File, entryPath: String): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                ZipFile(apkFile).use { zip ->
                    val ze = zip.getEntry(entryPath) ?: return@withContext null
                    zip.getInputStream(ze).use { BitmapFactory.decodeStream(it) }
                }
            }.getOrNull()
        }

    private fun categorize(path: String): ApkEntryCategory {
        return when {
            path == "AndroidManifest.xml" -> ApkEntryCategory.MANIFEST
            path.endsWith(".dex") -> ApkEntryCategory.DEX
            path == "resources.arsc" || path.startsWith("res/") -> ApkEntryCategory.RESOURCES
            path.startsWith("lib/") -> ApkEntryCategory.NATIVE_LIBS
            path.startsWith("assets/") -> ApkEntryCategory.ASSETS
            path.startsWith("META-INF/") -> ApkEntryCategory.SIGNING
            else -> ApkEntryCategory.OTHER
        }
    }

    private fun isCleanupCandidate(path: String): Boolean {
        val lower = path.lowercase(Locale.US)
        return lower.endsWith(".kotlin_module") ||
            lower.endsWith(".kotlin_builtins") ||
            lower.endsWith(".version") ||
            lower.startsWith("debug-info/") ||
            lower.contains("readme") ||
            lower.endsWith(".txt") && lower.startsWith("meta-inf/")
    }
}
