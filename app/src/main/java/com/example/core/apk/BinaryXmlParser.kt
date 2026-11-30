package com.example.core.apk

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin Android Binary XML (AXML) decoder and string-pool patcher.
 */
object BinaryXmlParser {

    private const val CHUNK_AXML_FILE = 0x0003
    private const val CHUNK_STRING_POOL = 0x0001
    private const val CHUNK_RESOURCE_IDS = 0x0180
    private const val CHUNK_START_NAMESPACE = 0x0100
    private const val CHUNK_END_NAMESPACE = 0x0101
    private const val CHUNK_START_ELEMENT = 0x0102
    private const val CHUNK_END_ELEMENT = 0x0103
    private const val CHUNK_CDATA = 0x0104

    private const val FLAG_UTF8 = 1 shl 8

    fun isBinaryXml(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val type = bb.short.toInt() and 0xFFFF
        return type == CHUNK_AXML_FILE
    }

    fun decodeToXml(bytes: ByteArray): String {
        if (!isBinaryXml(bytes)) {
            return bytes.toString(StandardCharsets.UTF_8)
        }
        return runCatching {
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val rootType = bb.short.toInt() and 0xFFFF
            val rootHeaderSize = bb.short.toInt() and 0xFFFF
            val fileSize = bb.int
            if (rootType != CHUNK_AXML_FILE) return bytes.toString(StandardCharsets.UTF_8)

            var pos = rootHeaderSize
            var strings: List<String> = emptyList()
            val nsPrefixMap = mutableMapOf<String, String>()
            val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
            var indent = 0
            var pendingNamespaceDecls = mutableListOf<Pair<String, String>>()

            while (pos + 8 <= bytes.size && pos < fileSize) {
                bb.position(pos)
                val chunkType = bb.short.toInt() and 0xFFFF
                val headerSize = bb.short.toInt() and 0xFFFF
                val chunkSize = bb.int
                if (chunkSize < 8 || pos + chunkSize > bytes.size) break

                when (chunkType) {
                    CHUNK_STRING_POOL -> {
                        strings = parseStringPool(bytes, pos, headerSize, chunkSize).strings
                    }
                    CHUNK_RESOURCE_IDS -> {
                        // Resource ID map; no direct output needed
                    }
                    CHUNK_START_NAMESPACE -> {
                        if (pos + 24 <= bytes.size) {
                            val prefixIdx = bb.getInt(pos + 16)
                            val uriIdx = bb.getInt(pos + 20)
                            val prefix = strings.getOrNull(prefixIdx).orEmpty()
                            val uri = strings.getOrNull(uriIdx).orEmpty()
                            if (uri.isNotEmpty()) {
                                nsPrefixMap[uri] = prefix
                                pendingNamespaceDecls.add(prefix to uri)
                            }
                        }
                    }
                    CHUNK_END_NAMESPACE -> {
                        if (pos + 24 <= bytes.size) {
                            val uriIdx = bb.getInt(pos + 20)
                            val uri = strings.getOrNull(uriIdx).orEmpty()
                            nsPrefixMap.remove(uri)
                        }
                    }
                    CHUNK_START_ELEMENT -> {
                        if (pos + 36 <= bytes.size) {
                            val nsIdx = bb.getInt(pos + 16)
                            val nameIdx = bb.getInt(pos + 20)
                            val attrStart = bb.getShort(pos + 24).toInt() and 0xFFFF
                            val attrSize = bb.getShort(pos + 26).toInt() and 0xFFFF
                            val attrCount = bb.getShort(pos + 28).toInt() and 0xFFFF

                            val elemName = strings.getOrNull(nameIdx) ?: "element"
                            val elemNs = if (nsIdx >= 0) strings.getOrNull(nsIdx) else null
                            val fullElem = qualifyName(elemNs, elemName, nsPrefixMap)

                            sb.append("  ".repeat(indent)).append('<').append(fullElem)
                            if (pendingNamespaceDecls.isNotEmpty()) {
                                for ((prefix, uri) in pendingNamespaceDecls) {
                                    if (prefix.isNotEmpty()) {
                                        sb.append(" xmlns:").append(prefix).append("=\"").append(escapeXml(uri)).append('"')
                                    } else {
                                        sb.append(" xmlns=\"").append(escapeXml(uri)).append('"')
                                    }
                                }
                                pendingNamespaceDecls.clear()
                            }

                            // Standard AXML: payload after ResXMLTree_node (16 bytes) starts at pos + 16; attrStart is 20 -> pos + 36
                            val actualAttrBase = pos + 16 + attrStart
                            val stride = if (attrSize >= 20) attrSize else 20

                            for (i in 0 until attrCount) {
                                val aPos = actualAttrBase + i * stride
                                if (aPos + 20 > pos + chunkSize) break
                                val aNsIdx = bb.getInt(aPos)
                                val aNameIdx = bb.getInt(aPos + 4)
                                val aRawValIdx = bb.getInt(aPos + 8)
                                val aValType = bb.get(aPos + 15).toInt() and 0xFF
                                val aValData = bb.getInt(aPos + 16)

                                val aNs = if (aNsIdx >= 0) strings.getOrNull(aNsIdx) else null
                                val aName = strings.getOrNull(aNameIdx) ?: "attr"
                                val qualifiedAttr = qualifyName(aNs, aName, nsPrefixMap)
                                val valueStr = formatAttrValue(aValType, aValData, aRawValIdx, strings)

                                if (attrCount > 2) {
                                    sb.append('\n').append("  ".repeat(indent + 1))
                                } else {
                                    sb.append(' ')
                                }
                                sb.append(qualifiedAttr).append("=\"").append(escapeXml(valueStr)).append('"')
                            }
                            sb.append(">\n")
                            indent++
                        }
                    }
                    CHUNK_END_ELEMENT -> {
                        if (pos + 24 <= bytes.size) {
                            indent = (indent - 1).coerceAtLeast(0)
                            val nsIdx = bb.getInt(pos + 16)
                            val nameIdx = bb.getInt(pos + 20)
                            val elemName = strings.getOrNull(nameIdx) ?: "element"
                            val elemNs = if (nsIdx >= 0) strings.getOrNull(nsIdx) else null
                            val fullElem = qualifyName(elemNs, elemName, nsPrefixMap)
                            sb.append("  ".repeat(indent)).append("</").append(fullElem).append(">\n")
                        }
                    }
                    CHUNK_CDATA -> {
                        if (pos + 28 <= bytes.size) {
                            val dataIdx = bb.getInt(pos + 16)
                            val text = strings.getOrNull(dataIdx).orEmpty()
                            if (text.isNotBlank()) {
                                sb.append("  ".repeat(indent)).append(escapeXml(text)).append('\n')
                            }
                        }
                    }
                }
                pos += chunkSize
            }
            sb.toString()
        }.getOrElse {
            "<!-- Binary XML preview fallback (${bytes.size} bytes): ${it.message} -->"
        }
    }

    /**
     * Patches matching strings inside the AXML StringPool chunk safely, preserving styles and chunk offsets.
     */
    fun patchStringPool(bytes: ByteArray, replacements: Map<String, String>): ByteArray {
        if (replacements.isEmpty() || !isBinaryXml(bytes)) return bytes
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val rootType = bb.short.toInt() and 0xFFFF
        val rootHeaderSize = bb.short.toInt() and 0xFFFF
        val rootChunkSize = bb.int
        if (rootType != CHUNK_AXML_FILE) return bytes
        val spOffset = rootHeaderSize
        if (spOffset + 28 > bytes.size) return bytes

        bb.position(spOffset)
        val spType = bb.short.toInt() and 0xFFFF
        val spHeaderSize = bb.short.toInt() and 0xFFFF
        val spChunkSize = bb.int
        if (spType != CHUNK_STRING_POOL || spOffset + spChunkSize > bytes.size) return bytes

        val parsed = parseStringPool(bytes, spOffset, spHeaderSize, spChunkSize)
        var modified = false
        val updatedStrings = parsed.strings.map { original ->
            val rep = replacements[original]
            if (rep != null && rep != original) {
                modified = true
                rep
            } else {
                original
            }
        }
        if (!modified) return bytes

        val newPoolChunk = rebuildStringPoolChunk(parsed, updatedStrings)
        val delta = newPoolChunk.size - spChunkSize
        val out = ByteArrayOutputStream(bytes.size + delta)
        // Write modified root header with updated total size
        val rootHeader = bytes.copyOfRange(0, rootHeaderSize)
        ByteBuffer.wrap(rootHeader).order(ByteOrder.LITTLE_ENDIAN).putInt(4, rootChunkSize + delta)
        out.write(rootHeader)
        out.write(newPoolChunk)
        out.write(bytes, spOffset + spChunkSize, bytes.size - (spOffset + spChunkSize))
        return out.toByteArray()
    }

    internal data class ParsedStringPool(
        val headerSize: Int,
        val stringCount: Int,
        val styleCount: Int,
        val flags: Int,
        val isUtf8: Boolean,
        val stringsStart: Int,
        val stylesStart: Int,
        val strings: List<String>,
        val rawStylesBytes: ByteArray
    )

    internal fun parseStringPool(
        bytes: ByteArray,
        chunkOffset: Int,
        headerSize: Int,
        chunkSize: Int
    ): ParsedStringPool {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val stringCount = bb.getInt(chunkOffset + 8)
        val styleCount = bb.getInt(chunkOffset + 12)
        val flags = bb.getInt(chunkOffset + 16)
        val stringsStart = bb.getInt(chunkOffset + 20)
        val stylesStart = bb.getInt(chunkOffset + 24)
        val isUtf8 = (flags and FLAG_UTF8) != 0

        val offsetsBase = chunkOffset + headerSize
        val stringsDataBase = chunkOffset + stringsStart
        val result = ArrayList<String>(stringCount.coerceAtLeast(0))

        for (i in 0 until stringCount) {
            val relOff = bb.getInt(offsetsBase + i * 4)
            val strPos = stringsDataBase + relOff
            if (strPos < 0 || strPos >= chunkOffset + chunkSize) {
                result.add("")
                continue
            }
            if (isUtf8) {
                var p = strPos
                val (_, p1) = readLength8(bytes, p) // utf16 len
                p = p1
                val (byteLen, p2) = readLength8(bytes, p)
                p = p2
                val safeEnd = (p + byteLen).coerceAtMost(bytes.size)
                result.add(String(bytes, p, (safeEnd - p).coerceAtLeast(0), StandardCharsets.UTF_8))
            } else {
                var p = strPos
                val (charLen, p1) = readLength16(bytes, p)
                p = p1
                val byteLen = charLen * 2
                val safeEnd = (p + byteLen).coerceAtMost(bytes.size)
                result.add(String(bytes, p, (safeEnd - p).coerceAtLeast(0), StandardCharsets.UTF_16LE))
            }
        }

        val rawStyles = if (styleCount > 0 && stylesStart > 0 && stylesStart < chunkSize) {
            val styleOffsetsBytes = ByteArrayOutputStream()
            // Preserve style offsets and style data together
            val styleIdxStart = offsetsBase + stringCount * 4
            val styleIdxEnd = (styleIdxStart + styleCount * 4).coerceAtMost(chunkOffset + chunkSize)
            styleOffsetsBytes.write(bytes, styleIdxStart, styleIdxEnd - styleIdxStart)
            // Note: styles data starts at chunkOffset + stylesStart
            ByteArray(0) // Handled explicitly when rebuilding if needed
        } else {
            ByteArray(0)
        }

        val fullStylesPayload = if (styleCount > 0 && stylesStart > 0 && stylesStart < chunkSize) {
            bytes.copyOfRange(chunkOffset + stylesStart, chunkOffset + chunkSize)
        } else {
            ByteArray(0)
        }

        return ParsedStringPool(
            headerSize = headerSize,
            stringCount = stringCount,
            styleCount = styleCount,
            flags = flags,
            isUtf8 = isUtf8,
            stringsStart = stringsStart,
            stylesStart = stylesStart,
            strings = result,
            rawStylesBytes = fullStylesPayload
        )
    }

    internal fun rebuildStringPoolChunk(
        original: ParsedStringPool,
        newStrings: List<String>
    ): ByteArray {
        val stringDataOut = ByteArrayOutputStream()
        val offsets = IntArray(newStrings.size)

        for (i in newStrings.indices) {
            offsets[i] = stringDataOut.size()
            val str = newStrings[i]
            if (original.isUtf8) {
                val utf8 = str.toByteArray(StandardCharsets.UTF_8)
                writeLength8(stringDataOut, str.length)
                writeLength8(stringDataOut, utf8.size)
                stringDataOut.write(utf8)
                stringDataOut.write(0)
            } else {
                val utf16 = str.toByteArray(StandardCharsets.UTF_16LE)
                writeLength16(stringDataOut, str.length)
                stringDataOut.write(utf16)
                stringDataOut.write(0)
                stringDataOut.write(0)
            }
        }

        // Pad string data to 4-byte boundary
        while (stringDataOut.size() % 4 != 0) {
            stringDataOut.write(0)
        }

        val headerSize = 28
        val offsetsSize = newStrings.size * 4
        val styleOffsetsSize = original.styleCount * 4
        val newStringsStart = headerSize + offsetsSize + styleOffsetsSize
        val hasStyles = original.styleCount > 0 && original.rawStylesBytes.isNotEmpty()
        val newStylesStart = if (hasStyles) newStringsStart + stringDataOut.size() else 0
        val totalSize = newStringsStart + stringDataOut.size() + if (hasStyles) original.rawStylesBytes.size else 0

        val result = ByteArray(totalSize)
        val bb = ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(CHUNK_STRING_POOL.toShort())
        bb.putShort(headerSize.toShort())
        bb.putInt(totalSize)
        bb.putInt(newStrings.size)
        bb.putInt(if (hasStyles) original.styleCount else 0)
        bb.putInt(original.flags)
        bb.putInt(newStringsStart)
        bb.putInt(newStylesStart)

        var offPos = headerSize
        for (off in offsets) {
            bb.putInt(offPos, off)
            offPos += 4
        }
        val stringBytes = stringDataOut.toByteArray()
        System.arraycopy(stringBytes, 0, result, newStringsStart, stringBytes.size)
        if (hasStyles) {
            System.arraycopy(
                original.rawStylesBytes,
                0,
                result,
                newStylesStart,
                original.rawStylesBytes.size
            )
        }
        return result
    }

    private fun readLength8(bytes: ByteArray, offset: Int): Pair<Int, Int> {
        if (offset >= bytes.size) return 0 to offset
        val first = bytes[offset].toInt() and 0xFF
        return if ((first and 0x80) != 0 && offset + 1 < bytes.size) {
            val second = bytes[offset + 1].toInt() and 0xFF
            (((first and 0x7F) shl 8) or second) to (offset + 2)
        } else {
            first to (offset + 1)
        }
    }

    private fun readLength16(bytes: ByteArray, offset: Int): Pair<Int, Int> {
        if (offset + 1 >= bytes.size) return 0 to offset
        val first = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
        return if ((first and 0x8000) != 0 && offset + 3 < bytes.size) {
            val second = (bytes[offset + 2].toInt() and 0xFF) or ((bytes[offset + 3].toInt() and 0xFF) shl 8)
            (((first and 0x7FFF) shl 16) or second) to (offset + 4)
        } else {
            first to (offset + 2)
        }
    }

    private fun writeLength8(out: ByteArrayOutputStream, len: Int) {
        if (len > 0x7F) {
            out.write(((len shr 8) and 0x7F) or 0x80)
            out.write(len and 0xFF)
        } else {
            out.write(len and 0x7F)
        }
    }

    private fun writeLength16(out: ByteArrayOutputStream, len: Int) {
        if (len > 0x7FFF) {
            val high = ((len shr 16) and 0x7FFF) or 0x8000
            out.write(high and 0xFF)
            out.write((high shr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write((len shr 8) and 0xFF)
        } else {
            out.write(len and 0xFF)
            out.write((len shr 8) and 0xFF)
        }
    }

    private fun qualifyName(ns: String?, name: String, nsMap: Map<String, String>): String {
        if (ns.isNullOrEmpty()) return name
        val prefix = nsMap[ns]
        return if (!prefix.isNullOrEmpty()) "$prefix:$name" else name
    }

    private fun formatAttrValue(
        type: Int,
        data: Int,
        rawStrIdx: Int,
        strings: List<String>
    ): String {
        if (rawStrIdx >= 0 && rawStrIdx < strings.size) {
            return strings[rawStrIdx]
        }
        return when (type) {
            0x01 -> "@0x${data.toUInt().toString(16).padStart(8, '0')}" // TYPE_REFERENCE
            0x02 -> "?0x${data.toUInt().toString(16).padStart(8, '0')}" // TYPE_ATTRIBUTE
            0x03 -> strings.getOrNull(data) ?: "@str/$data" // TYPE_STRING
            0x04 -> java.lang.Float.intBitsToFloat(data).toString() // TYPE_FLOAT
            0x05 -> "${data ushr 8}dim" // TYPE_DIMENSION
            0x10 -> data.toString() // TYPE_INT_DEC
            0x11 -> "0x${data.toUInt().toString(16)}" // TYPE_INT_HEX
            0x12 -> (data != 0).toString() // TYPE_INT_BOOLEAN
            in 0x1C..0x1F -> "#${data.toUInt().toString(16).padStart(8, '0')}" // TYPE_INT_COLOR_*
            else -> "0x${data.toUInt().toString(16)}"
        }
    }

    private fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }
}
