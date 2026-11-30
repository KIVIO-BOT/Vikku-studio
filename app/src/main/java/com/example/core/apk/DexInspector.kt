package com.example.core.apk

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

data class DexSummary(
    val entryName: String,
    val version: String,
    val fileSize: Int,
    val checksumHex: String,
    val sha1Hex: String,
    val stringCount: Int,
    val typeCount: Int,
    val fieldCount: Int,
    val methodCount: Int,
    val classCount: Int,
    val sampleClasses: List<String>,
    val sampleStrings: List<String>
)

/**
 * Pure-Kotlin DEX header, class descriptor, and string table inspector.
 */
object DexInspector {

    fun inspect(entryName: String, bytes: ByteArray): DexSummary? {
        if (bytes.size < 112) return null
        if (bytes[0] != 'd'.code.toByte() || bytes[1] != 'e'.code.toByte() || bytes[2] != 'x'.code.toByte()) {
            return null
        }

        val version = String(bytes, 4, 3, StandardCharsets.US_ASCII)
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val checksum = bb.getInt(8)
        val sha1 = bytes.copyOfRange(12, 32).joinToString("") { "%02x".format(it) }
        val fileSize = bb.getInt(32)
        val stringIdsSize = bb.getInt(56).coerceAtLeast(0)
        val stringIdsOff = bb.getInt(60)
        val typeIdsSize = bb.getInt(64).coerceAtLeast(0)
        val typeIdsOff = bb.getInt(68)
        val fieldIdsSize = bb.getInt(80).coerceAtLeast(0)
        val methodIdsSize = bb.getInt(88).coerceAtLeast(0)
        val classDefsSize = bb.getInt(96).coerceAtLeast(0)
        val classDefsOff = bb.getInt(100)

        fun readStringAtId(id: Int): String? {
            if (id < 0 || id >= stringIdsSize) return null
            val offPos = stringIdsOff + id * 4
            if (offPos + 4 > bytes.size) return null
            val dataOff = bb.getInt(offPos)
            if (dataOff < 0 || dataOff >= bytes.size) return null
            var p = dataOff
            // Skip ULEB128 utf16_size
            while (p < bytes.size) {
                val b = bytes[p++].toInt() and 0xFF
                if ((b and 0x80) == 0) break
            }
            val start = p
            while (p < bytes.size && bytes[p].toInt() != 0 && (p - start) < 256) {
                p++
            }
            return String(bytes, start, p - start, StandardCharsets.UTF_8)
        }

        val classes = ArrayList<String>()
        val maxClasses = classDefsSize.coerceAtMost(250)
        for (i in 0 until maxClasses) {
            val defOff = classDefsOff + i * 32
            if (defOff + 4 > bytes.size) break
            val classTypeIdx = bb.getInt(defOff)
            val typeOff = typeIdsOff + classTypeIdx * 4
            if (classTypeIdx in 0 until typeIdsSize && typeOff + 4 <= bytes.size) {
                val descriptorIdx = bb.getInt(typeOff)
                val desc = readStringAtId(descriptorIdx)
                if (!desc.isNullOrBlank()) {
                    val human = desc
                        .removePrefix("L")
                        .removeSuffix(";")
                        .replace('/', '.')
                    classes.add(human)
                }
            }
        }

        val sampleStrings = ArrayList<String>()
        val step = (stringIdsSize / 160).coerceAtLeast(1)
        var idx = 0
        while (idx < stringIdsSize && sampleStrings.size < 160) {
            val str = readStringAtId(idx)
            if (!str.isNullOrBlank() && str.length in 3..120 && str.all { !it.isISOControl() }) {
                sampleStrings.add(str)
            }
            idx += step
        }

        return DexSummary(
            entryName = entryName,
            version = version,
            fileSize = fileSize,
            checksumHex = checksum.toUInt().toString(16).padStart(8, '0'),
            sha1Hex = sha1,
            stringCount = stringIdsSize,
            typeCount = typeIdsSize,
            fieldCount = fieldIdsSize,
            methodCount = methodIdsSize,
            classCount = classDefsSize,
            sampleClasses = classes,
            sampleStrings = sampleStrings
        )
    }
}
