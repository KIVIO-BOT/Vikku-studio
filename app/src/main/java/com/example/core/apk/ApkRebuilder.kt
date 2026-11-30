package com.example.core.apk

import com.example.core.signing.ApkSigner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class StagedApkMod(
    val newAppName: String? = null,
    val originalAppName: String? = null,
    val arscStringPatches: Map<Int, String> = emptyMap(),
    val replacedFiles: Map<String, File> = emptyMap(),
    val replacedTextEntries: Map<String, String> = emptyMap(),
    val removedEntries: Set<String> = emptySet()
) {
    val totalEditsCount: Int
        get() = (if (!newAppName.isNullOrBlank() && newAppName != originalAppName) 1 else 0) +
            arscStringPatches.size +
            replacedFiles.size +
            replacedTextEntries.size +
            removedEntries.size
}

data class ApkRebuildResult(
    val outputApk: File,
    val entriesWritten: Int,
    val modificationsApplied: Int,
    val logs: List<String>
)

/**
 * Rebuilds an imported APK safely into a new signed APK without touching original.apk.
 */
class ApkRebuilder(private val apkSigner: ApkSigner) {

    suspend fun rebuildAndSign(
        originalApk: File,
        workspaceDir: File,
        stagedMod: StagedApkMod,
        keystoreAlias: String,
        keystoreCn: String,
        signV1: Boolean = true,
        signV2: Boolean = true,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): ApkRebuildResult = withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        val unsignedApk = File(workspaceDir, "build/unsigned_rebuild.apk").apply {
            parentFile?.mkdirs()
            if (exists()) delete()
        }
        val signedApk = File(workspaceDir, "build/rebuilt_signed.apk").apply {
            parentFile?.mkdirs()
            if (exists()) delete()
        }

        val arscPatches = stagedMod.arscStringPatches.toMutableMap()
        val manifestReplacements = mutableMapOf<String, String>()

        if (!stagedMod.newAppName.isNullOrBlank() &&
            !stagedMod.originalAppName.isNullOrBlank() &&
            stagedMod.newAppName != stagedMod.originalAppName
        ) {
            manifestReplacements[stagedMod.originalAppName] = stagedMod.newAppName
        }

        var writtenCount = 0
        var modsApplied = 0

        onProgress(0.1f, "Opening original APK archive...")
        logs.add("Source APK: ${originalApk.name} (${originalApk.length()} bytes)")

        ZipFile(originalApk).use { zipIn ->
            val allEntries = zipIn.entries().toList().filter { !it.isDirectory }
            val total = allEntries.size.coerceAtLeast(1)

            ZipOutputStream(unsignedApk.outputStream().buffered()).use { zipOut ->
                allEntries.forEachIndexed { index, entry ->
                    val path = entry.name
                    if (index % 25 == 0) {
                        val frac = 0.1f + 0.55f * (index.toFloat() / total)
                        onProgress(frac, "Packing ${path.substringAfterLast('/')}...")
                    }

                    // Strip old signature metadata so new signature is clean
                    val upper = path.uppercase(Locale.US)
                    if (upper.startsWith("META-INF/") && (
                            upper == "META-INF/MANIFEST.MF" ||
                                upper.endsWith(".SF") ||
                                upper.endsWith(".RSA") ||
                                upper.endsWith(".DSA") ||
                                upper.endsWith(".EC")
                            )
                    ) {
                        return@forEachIndexed
                    }

                    if (path in stagedMod.removedEntries) {
                        modsApplied++
                        logs.add("Removed resource: $path")
                        return@forEachIndexed
                    }

                    val replacedFile = stagedMod.replacedFiles[path]
                    val replacedText = stagedMod.replacedTextEntries[path]

                    when {
                        replacedFile != null && replacedFile.exists() -> {
                            val bytes = replacedFile.readBytes()
                            val forceStored = shouldStoreUncompressed(path, entry.method == ZipEntry.STORED)
                            writeEntry(zipOut, path, bytes, forceStored)
                            modsApplied++
                            logs.add("Replaced binary/image resource: $path (${bytes.size} B)")
                        }
                        replacedText != null -> {
                            val bytes = replacedText.toByteArray(Charsets.UTF_8)
                            writeEntry(zipOut, path, bytes, false)
                            modsApplied++
                            logs.add("Updated text asset: $path (${bytes.size} B)")
                        }
                        path == "AndroidManifest.xml" && manifestReplacements.isNotEmpty() -> {
                            val origBytes = zipIn.getInputStream(entry).use { it.readBytes() }
                            val patched = BinaryXmlParser.patchStringPool(origBytes, manifestReplacements)
                            if (!patched.contentEquals(origBytes)) {
                                modsApplied++
                                logs.add("Patched AndroidManifest.xml string pool")
                            }
                            writeEntry(zipOut, path, patched, entry.method == ZipEntry.STORED)
                        }
                        path == "resources.arsc" && (arscPatches.isNotEmpty() || manifestReplacements.isNotEmpty()) -> {
                            val origBytes = zipIn.getInputStream(entry).use { it.readBytes() }
                            val resolvedMap = arscPatches.toMutableMap()
                            if (!stagedMod.newAppName.isNullOrBlank() && !stagedMod.originalAppName.isNullOrBlank()) {
                                val matchingEntries = ArscParser.extractGlobalStrings(origBytes)
                                    .filter { it.value == stagedMod.originalAppName }
                                for (m in matchingEntries) {
                                    resolvedMap.putIfAbsent(m.index, stagedMod.newAppName)
                                }
                            }
                            val patched = if (resolvedMap.isNotEmpty()) {
                                ArscParser.patchGlobalStrings(origBytes, resolvedMap)
                            } else {
                                origBytes
                            }
                            if (!patched.contentEquals(origBytes)) {
                                modsApplied++
                                logs.add("Patched resources.arsc (${resolvedMap.size} string entries)")
                            }
                            // resources.arsc MUST be stored uncompressed for Android 11+ (R+)
                            writeEntry(zipOut, path, patched, storeUncompressed = true)
                        }
                        else -> {
                            val bytes = zipIn.getInputStream(entry).use { it.readBytes() }
                            val forceStored = shouldStoreUncompressed(path, entry.method == ZipEntry.STORED)
                            writeEntry(zipOut, path, bytes, forceStored)
                        }
                    }
                    writtenCount++
                }
            }
        }

        onProgress(0.72f, "Signing APK (v1=${signV1}, v2=${signV2})...")
        apkSigner.signApk(
            inputApk = unsignedApk,
            outputApk = signedApk,
            alias = keystoreAlias,
            commonName = keystoreCn,
            enableV1 = signV1,
            enableV2 = signV2,
            onProgress = { msg -> logs.add(msg) }
        )
        unsignedApk.delete()
        onProgress(1.0f, "Rebuilt & signed APK ready!")
        logs.add("Output APK: ${signedApk.name} (${signedApk.length()} bytes)")

        ApkRebuildResult(
            outputApk = signedApk,
            entriesWritten = writtenCount,
            modificationsApplied = modsApplied,
            logs = logs
        )
    }

    private fun shouldStoreUncompressed(path: String, wasStored: Boolean): Boolean {
        return path == "resources.arsc" || path.endsWith(".so") || wasStored
    }

    private fun writeEntry(
        zipOut: ZipOutputStream,
        name: String,
        bytes: ByteArray,
        storeUncompressed: Boolean
    ) {
        val entry = ZipEntry(name)
        if (storeUncompressed) {
            val crc = CRC32().apply { update(bytes) }.value
            entry.method = ZipEntry.STORED
            entry.size = bytes.size.toLong()
            entry.compressedSize = bytes.size.toLong()
            entry.crc = crc
        } else {
            entry.method = ZipEntry.DEFLATED
        }
        zipOut.putNextEntry(entry)
        zipOut.write(bytes)
        zipOut.closeEntry()
    }
}
