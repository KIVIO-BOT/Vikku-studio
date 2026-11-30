package com.example.core.signing

import android.content.Context
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class KeystoreInfo(
    val alias: String,
    val subject: String,
    val sha256Fingerprint: String,
    val validUntil: String,
    val keySizeBits: Int,
    val exists: Boolean
)

data class ApkSignatureVerification(
    val hasV1: Boolean,
    val hasV2: Boolean,
    val hasV3: Boolean,
    val signerSubjects: List<String>,
    val sha256Fingerprints: List<String>
)

/**
 * Pure-Kotlin local APK Keystore manager and v1 (JAR) + v2 (APK Sig Block 42) signer.
 */
class ApkSigner(private val context: Context) {

    private val keystoreFile: File
        get() = File(context.filesDir, "keystore/vikku_studio.p12").apply {
            parentFile?.mkdirs()
        }

    private val storePassword = "vikku_offline_keystore".toCharArray()

    fun getKeystoreInfo(alias: String): KeystoreInfo {
        val file = keystoreFile
        if (!file.exists()) {
            return KeystoreInfo(
                alias = alias,
                subject = "Not generated yet (auto-created on first sign)",
                sha256Fingerprint = "—",
                validUntil = "—",
                keySizeBits = 2048,
                exists = false
            )
        }
        return runCatching {
            val ks = KeyStore.getInstance("PKCS12")
            file.inputStream().use { ks.load(it, storePassword) }
            val actualAlias = if (ks.containsAlias(alias)) alias else ks.aliases().toList().firstOrNull()
            val cert = actualAlias?.let { ks.getCertificate(it) as? X509Certificate }
            if (cert == null) {
                KeystoreInfo(alias, "Empty keystore", "—", "—", 2048, false)
            } else {
                val fp = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
                    .joinToString(":") { "%02X".format(it) }
                val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                KeystoreInfo(
                    alias = actualAlias,
                    subject = cert.subjectX500Principal.name,
                    sha256Fingerprint = fp,
                    validUntil = df.format(cert.notAfter),
                    keySizeBits = 2048,
                    exists = true
                )
            }
        }.getOrElse {
            KeystoreInfo(alias, "Error reading keystore: ${it.message}", "—", "—", 2048, false)
        }
    }

    fun regenerateKeystore(alias: String, commonName: String): KeystoreInfo {
        if (keystoreFile.exists()) {
            keystoreFile.delete()
        }
        ensureKeyAndCert(alias, commonName)
        return getKeystoreInfo(alias)
    }

    fun ensureKeyAndCert(alias: String, commonName: String): Pair<PrivateKey, X509Certificate> {
        val ks = KeyStore.getInstance("PKCS12")
        if (keystoreFile.exists()) {
            val loaded = runCatching {
                keystoreFile.inputStream().use { ks.load(it, storePassword) }
                val useAlias = if (ks.containsAlias(alias)) alias else ks.aliases().toList().firstOrNull()
                if (useAlias != null) {
                    val key = ks.getKey(useAlias, storePassword) as? PrivateKey
                    val cert = ks.getCertificate(useAlias) as? X509Certificate
                    if (key != null && cert != null) return key to cert
                }
                false
            }.getOrDefault(false)
            if (loaded == true) {
                // unreachable
            }
        }

        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048)
        val keyPair = kpg.generateKeyPair()
        val serial = BigInteger.valueOf(System.currentTimeMillis().coerceAtLeast(1L))
        val certBytes = DerBuilder.buildSelfSignedCert(
            commonName = commonName.ifBlank { "VIKKU Studio Local" },
            orgName = "VIKKU Studio",
            serial = serial,
            publicKeyEncoded = keyPair.public.encoded,
            privateKey = keyPair.private
        )
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate

        ks.load(null, storePassword)
        ks.setKeyEntry(alias, keyPair.private, storePassword, arrayOf(cert))
        keystoreFile.outputStream().use { ks.store(it, storePassword) }
        return keyPair.private to cert
    }

    /**
     * Signs an unsigned (or previously signed) APK file with both v1 (JAR) and v2 (APK Sig Block 42).
     */
    fun signApk(
        inputApk: File,
        outputApk: File,
        alias: String,
        commonName: String,
        enableV1: Boolean = true,
        enableV2: Boolean = true,
        onProgress: (String) -> Unit = {}
    ) {
        val (privateKey, cert) = ensureKeyAndCert(alias, commonName)
        val tempV1File = File(outputApk.parentFile, "${outputApk.name}.tmp_v1")
        if (tempV1File.exists()) tempV1File.delete()

        onProgress("Computing SHA-256 entry manifests...")
        val entryDigests = LinkedHashMap<String, String>()
        ZipFile(inputApk).use { zipIn ->
            ZipOutputStream(tempV1File.outputStream().buffered()).use { zipOut ->
                val entries = zipIn.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val name = entry.name
                    if (isSignatureEntry(name)) continue

                    val data = zipIn.getInputStream(entry).use { it.readBytes() }
                    val sha256B64 = Base64.getEncoder().encodeToString(
                        MessageDigest.getInstance("SHA-256").digest(data)
                    )
                    entryDigests[name] = sha256B64

                    val newEntry = ZipEntry(name)
                    if (entry.method == ZipEntry.STORED) {
                        newEntry.method = ZipEntry.STORED
                        newEntry.size = data.size.toLong()
                        newEntry.compressedSize = data.size.toLong()
                        newEntry.crc = entry.crc
                        if (entry.extra != null) newEntry.extra = entry.extra
                    } else {
                        newEntry.method = ZipEntry.DEFLATED
                    }
                    zipOut.putNextEntry(newEntry)
                    zipOut.write(data)
                    zipOut.closeEntry()
                }

                if (enableV1) {
                    onProgress("Writing v1 JAR signature (MANIFEST.MF, VIKKU.SF, VIKKU.RSA)...")
                    val manifestBytes = buildManifestMf(entryDigests)
                    writeDeflatedEntry(zipOut, "META-INF/MANIFEST.MF", manifestBytes)

                    val sfBytes = buildSignatureFile(manifestBytes, entryDigests)
                    writeDeflatedEntry(zipOut, "META-INF/VIKKU.SF", sfBytes)

                    val pkcs7Bytes = DerBuilder.buildPkcs7SignedData(sfBytes, cert, privateKey)
                    writeDeflatedEntry(zipOut, "META-INF/VIKKU.RSA", pkcs7Bytes)
                }
            }
        }

        if (enableV2) {
            onProgress("Injecting APK Signature Scheme v2 block...")
            applyApkSignatureV2(tempV1File, outputApk, privateKey, cert)
            tempV1File.delete()
        } else {
            if (outputApk.exists()) outputApk.delete()
            tempV1File.renameTo(outputApk)
        }
    }

    fun verifyApkSignatures(apkFile: File): ApkSignatureVerification {
        var hasV1 = false
        val subjects = mutableListOf<String>()
        val fps = mutableListOf<String>()
        runCatching {
            ZipFile(apkFile).use { zip ->
                val entries = zip.entries()
                val cf = CertificateFactory.getInstance("X.509")
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    val upper = e.name.uppercase(Locale.US)
                    if (upper.startsWith("META-INF/") &&
                        (upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC"))
                    ) {
                        hasV1 = true
                        val bytes = zip.getInputStream(e).use { it.readBytes() }
                        runCatching {
                            val certs = cf.generateCertificates(ByteArrayInputStream(bytes))
                            for (c in certs) {
                                if (c is X509Certificate) {
                                    subjects.add(c.subjectX500Principal.name)
                                    val fp = MessageDigest.getInstance("SHA-256").digest(c.encoded)
                                        .joinToString(":") { "%02X".format(it) }
                                    fps.add(fp)
                                }
                            }
                        }
                    }
                }
            }
        }

        val (hasV2, hasV3) = detectApkSigBlock(apkFile)
        return ApkSignatureVerification(
            hasV1 = hasV1,
            hasV2 = hasV2,
            hasV3 = hasV3,
            signerSubjects = subjects.distinct(),
            sha256Fingerprints = fps.distinct()
        )
    }

    private fun detectApkSigBlock(apkFile: File): Pair<Boolean, Boolean> {
        return runCatching {
            RandomAccessFile(apkFile, "r").use { raf ->
                val eocdOffset = findEocdOffset(raf) ?: return false to false
                raf.seek(eocdOffset + 16)
                val cdOffset = Integer.reverseBytes(raf.readInt()).toLong() and 0xFFFFFFFFL
                if (cdOffset < 32 || cdOffset > raf.length()) return false to false
                raf.seek(cdOffset - 16)
                val magic = ByteArray(16)
                raf.readFully(magic)
                if (!magic.contentEquals("APK Sig Block 42".toByteArray(StandardCharsets.US_ASCII))) {
                    return false to false
                }
                raf.seek(cdOffset - 24)
                val sizeBottom = java.lang.Long.reverseBytes(raf.readLong())
                val blockStart = cdOffset - sizeBottom - 8
                if (blockStart < 0 || blockStart >= cdOffset - 24) return false to false

                var pos = blockStart + 8
                var v2 = false
                var v3 = false
                while (pos + 12 <= cdOffset - 24) {
                    raf.seek(pos)
                    val pairLen = java.lang.Long.reverseBytes(raf.readLong())
                    val id = Integer.reverseBytes(raf.readInt())
                    if (id == 0x7109871a) v2 = true
                    if (id == 0xf05368c0.toInt()) v3 = true
                    if (pairLen < 4) break
                    pos += 8 + pairLen
                }
                v2 to v3
            }
        }.getOrDefault(false to false)
    }

    private fun applyApkSignatureV2(
        sourceZip: File,
        destApk: File,
        privateKey: PrivateKey,
        cert: X509Certificate
    ) {
        val raw = sourceZip.readBytes()
        val eocdOffset = findEocdOffsetInBytes(raw)
            ?: throw IllegalStateException("Invalid ZIP: EoCD not found")
        val bbEocd = ByteBuffer.wrap(raw, eocdOffset, raw.size - eocdOffset)
            .order(ByteOrder.LITTLE_ENDIAN)
        val cdOffset = bbEocd.getInt(16).toLong() and 0xFFFFFFFFL
        val section1Len = cdOffset.toInt()
        val section3Len = eocdOffset - section1Len
        val section4 = raw.copyOfRange(eocdOffset, raw.size)

        // Section 4 already has cdOffset == section1Len (before inserting APK Sig Block)
        val contentDigest = computeV2Digest(
            section1 = raw,
            section1Len = section1Len,
            section3Offset = section1Len,
            section3Len = section3Len,
            section4 = section4
        )

        val sigBlock = buildV2SigningBlock(contentDigest, privateKey, cert)
        val newCdOffset = section1Len + sigBlock.size
        val updatedEocd = section4.copyOf()
        ByteBuffer.wrap(updatedEocd).order(ByteOrder.LITTLE_ENDIAN).putInt(16, newCdOffset)

        destApk.outputStream().buffered().use { out ->
            out.write(raw, 0, section1Len)
            out.write(sigBlock)
            out.write(raw, section1Len, section3Len)
            out.write(updatedEocd)
        }
    }

    private fun computeV2Digest(
        section1: ByteArray,
        section1Len: Int,
        section3Offset: Int,
        section3Len: Int,
        section4: ByteArray
    ): ByteArray {
        val chunkDigests = ArrayList<ByteArray>()
        val md = MessageDigest.getInstance("SHA-256")
        val maxChunk = 1024 * 1024

        fun processRange(buf: ByteArray, start: Int, len: Int) {
            var offset = start
            val end = start + len
            while (offset < end) {
                val chunkLen = (end - offset).coerceAtMost(maxChunk)
                md.reset()
                md.update(0xA5.toByte())
                md.update(intToLe(chunkLen))
                md.update(buf, offset, chunkLen)
                chunkDigests.add(md.digest())
                offset += chunkLen
            }
        }

        processRange(section1, 0, section1Len)
        processRange(section1, section3Offset, section3Len)
        processRange(section4, 0, section4.size)

        md.reset()
        md.update(0x5A.toByte())
        md.update(intToLe(chunkDigests.size))
        for (d in chunkDigests) {
            md.update(d)
        }
        return md.digest()
    }

    private fun buildV2SigningBlock(
        digestBytes: ByteArray,
        privateKey: PrivateKey,
        cert: X509Certificate
    ): ByteArray {
        val sigAlgId = 0x0103 // RSA PKCS#1 v1.5 with SHA-256
        val digestEntry = lenPrefixed(
            intToLe(sigAlgId) + lenPrefixed(digestBytes)
        )
        val digestsSeq = lenPrefixed(digestEntry)
        val certsSeq = lenPrefixed(lenPrefixed(cert.encoded))
        val attrsSeq = lenPrefixed(ByteArray(0))
        val signedData = digestsSeq + certsSeq + attrsSeq

        val sig = Signature.getInstance("SHA256withRSA")
        sig.initSign(privateKey)
        sig.update(signedData)
        val sigBytes = sig.sign()

        val sigEntry = lenPrefixed(intToLe(sigAlgId) + lenPrefixed(sigBytes))
        val signaturesSeq = lenPrefixed(sigEntry)
        val pubKeySpki = cert.publicKey.encoded

        val signer = lenPrefixed(signedData) + lenPrefixed(signaturesSeq) + lenPrefixed(pubKeySpki)
        val signersSeq = lenPrefixed(lenPrefixed(signer))

        val pairId = intToLe(0x7109871a)
        val pairPayload = pairId + signersSeq
        val pairLen = longToLe(pairPayload.size.toLong())

        // Pad block to multiple of 4096 bytes if desired, or exact multiple of 8
        val rawContentLen = 8 + pairPayload.size
        val totalSizeField = (rawContentLen + 24).toLong() // inner pairs + 8(bottom size) + 16(magic)

        val out = ByteArrayOutputStream()
        out.write(longToLe(totalSizeField))
        out.write(pairLen)
        out.write(pairPayload)
        out.write(longToLe(totalSizeField))
        out.write("APK Sig Block 42".toByteArray(StandardCharsets.US_ASCII))
        return out.toByteArray()
    }

    private fun buildManifestMf(entryDigests: Map<String, String>): ByteArray {
        val sb = StringBuilder()
        sb.append("Manifest-Version: 1.0\r\n")
        sb.append("Created-By: VIKKU Studio Offline Signer\r\n\r\n")
        for ((name, digest) in entryDigests) {
            sb.append("Name: ").append(name).append("\r\n")
            sb.append("SHA-256-Digest: ").append(digest).append("\r\n\r\n")
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun buildSignatureFile(
        manifestBytes: ByteArray,
        entryDigests: Map<String, String>
    ): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        val manifestB64 = Base64.getEncoder().encodeToString(md.digest(manifestBytes))
        val sb = StringBuilder()
        sb.append("Signature-Version: 1.0\r\n")
        sb.append("Created-By: VIKKU Studio Offline Signer\r\n")
        sb.append("SHA-256-Digest-Manifest: ").append(manifestB64).append("\r\n")
        sb.append("X-Android-APK-Signed: 2\r\n\r\n")

        for ((name, digest) in entryDigests) {
            val sectionText = "Name: $name\r\nSHA-256-Digest: $digest\r\n\r\n"
            val secB64 = Base64.getEncoder().encodeToString(
                md.digest(sectionText.toByteArray(StandardCharsets.UTF_8))
            )
            sb.append("Name: ").append(name).append("\r\n")
            sb.append("SHA-256-Digest: ").append(secB64).append("\r\n\r\n")
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun writeDeflatedEntry(zipOut: ZipOutputStream, name: String, data: ByteArray) {
        val entry = ZipEntry(name).apply { method = ZipEntry.DEFLATED }
        zipOut.putNextEntry(entry)
        zipOut.write(data)
        zipOut.closeEntry()
    }

    private fun isSignatureEntry(name: String): Boolean {
        val u = name.uppercase(Locale.US)
        return u.startsWith("META-INF/") && (
            u == "META-INF/MANIFEST.MF" ||
                u.endsWith(".SF") ||
                u.endsWith(".RSA") ||
                u.endsWith(".DSA") ||
                u.endsWith(".EC") ||
                u.endsWith(".SIG")
            )
    }

    private fun findEocdOffset(raf: RandomAccessFile): Long? {
        val len = raf.length()
        val maxSearch = len.coerceAtMost(65557L).toInt()
        val buf = ByteArray(maxSearch)
        raf.seek(len - maxSearch)
        raf.readFully(buf)
        val rel = findEocdOffsetInBytes(buf) ?: return null
        return (len - maxSearch) + rel
    }

    private fun findEocdOffsetInBytes(bytes: ByteArray): Int? {
        val min = (bytes.size - 65557).coerceAtLeast(0)
        for (i in bytes.size - 22 downTo min) {
            if (bytes[i] == 0x50.toByte() &&
                bytes[i + 1] == 0x4B.toByte() &&
                bytes[i + 2] == 0x05.toByte() &&
                bytes[i + 3] == 0x06.toByte()
            ) {
                return i
            }
        }
        return null
    }

    private fun lenPrefixed(data: ByteArray): ByteArray {
        val res = ByteArray(4 + data.size)
        ByteBuffer.wrap(res).order(ByteOrder.LITTLE_ENDIAN).putInt(data.size)
        System.arraycopy(data, 0, res, 4, data.size)
        return res
    }

    private fun intToLe(value: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

    private fun longToLe(value: Long): ByteArray =
        ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(value).array()

    /**
     * Minimal ASN.1 DER encoder for self-signed X.509 v3 certificates and PKCS#7 SignedData.
     */
    private object DerBuilder {
        private val OID_SHA256_WITH_RSA = intArrayOf(1, 2, 840, 113549, 1, 1, 11)
        private val OID_RSA_ENCRYPTION = intArrayOf(1, 2, 840, 113549, 1, 1, 1)
        private val OID_SHA256 = intArrayOf(2, 16, 840, 1, 101, 3, 4, 2, 1)
        private val OID_PKCS7_DATA = intArrayOf(1, 2, 840, 113549, 1, 7, 1)
        private val OID_PKCS7_SIGNED_DATA = intArrayOf(1, 2, 840, 113549, 1, 7, 2)
        private val OID_CN = intArrayOf(2, 5, 4, 3)
        private val OID_O = intArrayOf(2, 5, 4, 10)

        fun buildSelfSignedCert(
            commonName: String,
            orgName: String,
            serial: BigInteger,
            publicKeyEncoded: ByteArray,
            privateKey: PrivateKey
        ): ByteArray {
            val version = tag(0xA0, integer(BigInteger.valueOf(2)))
            val serialDer = integer(serial)
            val sigAlg = seq(oid(OID_SHA256_WITH_RSA) + nullVal())
            val dn = seq(
                set(seq(oid(OID_CN) + utf8(commonName))) +
                    set(seq(oid(OID_O) + utf8(orgName)))
            )
            val utcFmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val now = Date(System.currentTimeMillis() - 86_400_000L)
            val exp = Date(System.currentTimeMillis() + 20L * 365L * 86_400_000L)
            val validity = seq(utcTime(utcFmt.format(now)) + utcTime(utcFmt.format(exp)))

            val tbs = seq(version + serialDer + sigAlg + dn + validity + dn + publicKeyEncoded)

            val signer = Signature.getInstance("SHA256withRSA")
            signer.initSign(privateKey)
            signer.update(tbs)
            val sigBytes = signer.sign()

            return seq(tbs + sigAlg + bitString(sigBytes))
        }

        fun buildPkcs7SignedData(
            sfBytes: ByteArray,
            cert: X509Certificate,
            privateKey: PrivateKey
        ): ByteArray {
            val signer = Signature.getInstance("SHA256withRSA")
            signer.initSign(privateKey)
            signer.update(sfBytes)
            val sigBytes = signer.sign()

            val sha256Alg = seq(oid(OID_SHA256) + nullVal())
            val rsaAlg = seq(oid(OID_RSA_ENCRYPTION) + nullVal())
            val issuerAndSerial = seq(cert.issuerX500Principal.encoded + integer(cert.serialNumber))

            val signerInfo = seq(
                integer(BigInteger.ONE) +
                    issuerAndSerial +
                    sha256Alg +
                    rsaAlg +
                    octetString(sigBytes)
            )

            val signedData = seq(
                integer(BigInteger.ONE) +
                    set(sha256Alg) +
                    seq(oid(OID_PKCS7_DATA)) +
                    tag(0xA0, cert.encoded) +
                    set(signerInfo)
            )

            return seq(oid(OID_PKCS7_SIGNED_DATA) + tag(0xA0, signedData))
        }

        private fun seq(content: ByteArray) = tag(0x30, content)
        private fun set(content: ByteArray) = tag(0x31, content)
        private fun nullVal() = byteArrayOf(0x05, 0x00)
        private fun utf8(s: String) = tag(0x0C, s.toByteArray(StandardCharsets.UTF_8))
        private fun utcTime(s: String) = tag(0x17, s.toByteArray(StandardCharsets.US_ASCII))
        private fun octetString(b: ByteArray) = tag(0x04, b)
        private fun bitString(b: ByteArray) = tag(0x03, byteArrayOf(0x00) + b)
        private fun integer(v: BigInteger) = tag(0x02, v.toByteArray())

        private fun oid(arcs: IntArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(arcs[0] * 40 + arcs[1])
            for (i in 2 until arcs.size) {
                var v = arcs[i]
                if (v < 128) {
                    out.write(v)
                } else {
                    val stack = ArrayList<Int>()
                    stack.add(v and 0x7F)
                    v = v ushr 7
                    while (v > 0) {
                        stack.add((v and 0x7F) or 0x80)
                        v = v ushr 7
                    }
                    for (j in stack.size - 1 downTo 0) {
                        out.write(stack[j])
                    }
                }
            }
            return tag(0x06, out.toByteArray())
        }

        private fun tag(tagByte: Int, content: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(tagByte)
            val len = content.size
            if (len < 128) {
                out.write(len)
            } else {
                val bytes = ArrayList<Int>()
                var l = len
                while (l > 0) {
                    bytes.add(l and 0xFF)
                    l = l ushr 8
                }
                out.write(0x80 or bytes.size)
                for (i in bytes.size - 1 downTo 0) {
                    out.write(bytes[i])
                }
            }
            out.write(content)
            return out.toByteArray()
        }
    }
}
