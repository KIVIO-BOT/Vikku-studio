package com.example.core.apk

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ArscStringEntry(
    val index: Int,
    val value: String
)

/**
 * Pure-Kotlin parser and string-pool patcher for Android resources.arsc (RES_TABLE_TYPE).
 */
object ArscParser {

    private const val RES_TABLE_TYPE = 0x0002
    private const val RES_STRING_POOL_TYPE = 0x0001

    fun extractGlobalStrings(arscBytes: ByteArray): List<ArscStringEntry> {
        if (arscBytes.size < 16) return emptyList()
        val bb = ByteBuffer.wrap(arscBytes).order(ByteOrder.LITTLE_ENDIAN)
        val tableType = bb.short.toInt() and 0xFFFF
        val tableHeaderSize = bb.short.toInt() and 0xFFFF
        if (tableType != RES_TABLE_TYPE || tableHeaderSize >= arscBytes.size) return emptyList()

        bb.position(tableHeaderSize)
        val poolType = bb.short.toInt() and 0xFFFF
        val poolHeaderSize = bb.short.toInt() and 0xFFFF
        val poolChunkSize = bb.int
        if (poolType != RES_STRING_POOL_TYPE || tableHeaderSize + poolChunkSize > arscBytes.size) {
            return emptyList()
        }

        val parsed = BinaryXmlParser.parseStringPool(
            bytes = arscBytes,
            chunkOffset = tableHeaderSize,
            headerSize = poolHeaderSize,
            chunkSize = poolChunkSize
        )
        return parsed.strings.mapIndexedNotNull { idx, value ->
            if (value.isNotBlank() && value.length <= 400 && !value.startsWith("res/")) {
                ArscStringEntry(idx, value)
            } else {
                null
            }
        }
    }

    /**
     * Rebuilds the resources.arsc Global String Pool with updated string values at exact indices.
     * Indices are preserved so all resource table references stay intact.
     */
    fun patchGlobalStrings(
        arscBytes: ByteArray,
        replacementsByIndex: Map<Int, String>
    ): ByteArray {
        if (replacementsByIndex.isEmpty() || arscBytes.size < 16) return arscBytes
        val bb = ByteBuffer.wrap(arscBytes).order(ByteOrder.LITTLE_ENDIAN)
        val tableType = bb.short.toInt() and 0xFFFF
        val tableHeaderSize = bb.short.toInt() and 0xFFFF
        val tableChunkSize = bb.int
        if (tableType != RES_TABLE_TYPE || tableHeaderSize >= arscBytes.size) return arscBytes

        bb.position(tableHeaderSize)
        val poolType = bb.short.toInt() and 0xFFFF
        val poolHeaderSize = bb.short.toInt() and 0xFFFF
        val poolChunkSize = bb.int
        if (poolType != RES_STRING_POOL_TYPE || tableHeaderSize + poolChunkSize > arscBytes.size) {
            return arscBytes
        }

        val parsed = BinaryXmlParser.parseStringPool(
            bytes = arscBytes,
            chunkOffset = tableHeaderSize,
            headerSize = poolHeaderSize,
            chunkSize = poolChunkSize
        )

        var changed = false
        val updatedStrings = parsed.strings.mapIndexed { idx, old ->
            val replacement = replacementsByIndex[idx]
            if (replacement != null && replacement != old) {
                changed = true
                replacement
            } else {
                old
            }
        }
        if (!changed) return arscBytes

        val rebuiltPool = BinaryXmlParser.rebuildStringPoolChunk(parsed, updatedStrings)
        val delta = rebuiltPool.size - poolChunkSize

        val out = ByteArrayOutputStream(arscBytes.size + delta)
        val headerCopy = arscBytes.copyOfRange(0, tableHeaderSize)
        ByteBuffer.wrap(headerCopy).order(ByteOrder.LITTLE_ENDIAN).putInt(4, tableChunkSize + delta)
        out.write(headerCopy)
        out.write(rebuiltPool)
        val tailStart = tableHeaderSize + poolChunkSize
        out.write(arscBytes, tailStart, arscBytes.size - tailStart)
        return out.toByteArray()
    }
}
