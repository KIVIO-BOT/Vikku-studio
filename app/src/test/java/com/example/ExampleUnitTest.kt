package com.example

import com.example.core.apk.ArscParser
import com.example.core.apk.BinaryXmlParser
import com.example.core.code.CodeValidator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files

class ExampleUnitTest {

    @Test
    fun `code validator catches syntax errors and validates clean projects`() {
        runBlocking {
            val projDir = Files.createTempDirectory("vikku_code_test").toFile()
            try {
                File(projDir, "Main.kt").writeText("fun main() { println(\"ok\") }\n")
                File(projDir, "config.json").writeText("{\"name\": \"VIKKU Studio\"}\n")
                val passReport = CodeValidator.validateProject("ValidProj", projDir)
                assertTrue(passReport.succeeded)

                File(projDir, "Broken.kt").writeText("fun broken() { if (true) { }\n")
                val failReport = CodeValidator.validateProject("BrokenProj", projDir)
                assertFalse(failReport.succeeded)
                assertTrue(failReport.diagnostics.any { it.file == "Broken.kt" })
            } finally {
                projDir.deleteRecursively()
            }
        }
    }

    @Test
    fun `binary xml string pool patcher preserves structure and updates label`() {
        // Minimal valid AXML header + UTF-16 StringPool with 1 string ("OldApp")
        val str = "OldApp"
        val utf16 = str.toByteArray(StandardCharsets.UTF_16LE)
        val poolDataSize = 2 + utf16.size + 2
        val paddedDataSize = (poolDataSize + 3) and 3.inv()
        val poolChunkSize = 28 + 4 + paddedDataSize
        val totalSize = 8 + poolChunkSize

        val bb = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        // Root RES_XML_TYPE
        bb.putShort(0x0003.toShort())
        bb.putShort(8.toShort())
        bb.putInt(totalSize)
        // StringPool header
        bb.putShort(0x0001.toShort())
        bb.putShort(28.toShort())
        bb.putInt(poolChunkSize)
        bb.putInt(1) // stringCount
        bb.putInt(0) // styleCount
        bb.putInt(0) // UTF-16 flags
        bb.putInt(32) // stringsStart
        bb.putInt(0) // stylesStart
        bb.putInt(0) // offset[0]
        bb.putShort(str.length.toShort())
        bb.put(utf16)
        bb.putShort(0)

        val origBytes = bb.array()
        val patched = BinaryXmlParser.patchStringPool(origBytes, mapOf("OldApp" to "VIKKU Studio"))
        val parsed = BinaryXmlParser.parseStringPool(
            patched,
            8,
            28,
            ByteBuffer.wrap(patched).order(ByteOrder.LITTLE_ENDIAN).getInt(12)
        )
        assertEquals(listOf("VIKKU Studio"), parsed.strings)
    }

    @Test
    fun `arsc parser extracts and patches global strings`() {
        val str = "SampleApp"
        val utf16 = str.toByteArray(StandardCharsets.UTF_16LE)
        val poolDataSize = 2 + utf16.size + 2
        val paddedDataSize = (poolDataSize + 3) and 3.inv()
        val poolChunkSize = 28 + 4 + paddedDataSize
        val totalSize = 12 + poolChunkSize

        val bb = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(0x0002.toShort()) // RES_TABLE_TYPE
        bb.putShort(12.toShort())
        bb.putInt(totalSize)
        bb.putInt(1) // packageCount
        // StringPool
        bb.putShort(0x0001.toShort())
        bb.putShort(28.toShort())
        bb.putInt(poolChunkSize)
        bb.putInt(1)
        bb.putInt(0)
        bb.putInt(0)
        bb.putInt(32)
        bb.putInt(0)
        bb.putInt(0)
        bb.putShort(str.length.toShort())
        bb.put(utf16)
        bb.putShort(0)

        val arsc = bb.array()
        val extracted = ArscParser.extractGlobalStrings(arsc)
        assertEquals(1, extracted.size)
        assertEquals("SampleApp", extracted.first().value)

        val patched = ArscParser.patchGlobalStrings(arsc, mapOf(0 to "VIKKU Brand"))
        val after = ArscParser.extractGlobalStrings(patched)
        assertEquals("VIKKU Brand", after.first().value)
    }
}
