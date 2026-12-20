package com.kaisarnajar.secondbrain.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.random.Random

class FileCipherTest {

    @get:Rule val temp = TemporaryFolder()

    private val key = ByteArray(32) { it.toByte() }

    private fun seal(plain: ByteArray): ByteArray =
        ByteArrayOutputStream().also { assertEquals(plain.size.toLong(), FileCipher.encrypt(key, ByteArrayInputStream(plain), it)) }.toByteArray()

    private fun open(sealed: ByteArray, k: ByteArray = key): ByteArray =
        FileCipher.decrypt(k, ByteArrayInputStream(sealed)).readBytes()

    @Test
    fun roundTripsEverySize() {
        for (size in listOf(0, 1, 100, 64 * 1024 - 1, 64 * 1024, 64 * 1024 + 1, 300_000)) {
            val plain = Random(size).nextBytes(size)
            val sealed = seal(plain)
            assertFalse("No plain text in the file", size > 50 && String(sealed, Charsets.ISO_8859_1).contains(String(plain.copyOf(50), Charsets.ISO_8859_1)))
            assertArrayEquals("size $size", plain, open(sealed))
        }
    }

    @Test
    fun knowsEncryptedFiles() {
        val plain = temp.newFile("a.txt").apply { writeText("hello there, plain file") }
        val sealed = temp.newFile("a.sbe").apply { writeBytes(seal("hello".toByteArray())) }
        assertFalse(FileCipher.isEncrypted(plain))
        assertTrue(FileCipher.isEncrypted(sealed))
    }

    @Test
    fun catchesChangesWrongKeysAndCutFiles() {
        val sealed = seal(Random(1).nextBytes(200_000))
        val changed = sealed.copyOf().also { it[70_000] = (it[70_000] + 1).toByte() }
        val cut = sealed.copyOf(64 * 1024 + 16 + FileCipher.HEADER) // only the first piece
        for ((what, bytes, k) in listOf(
            Triple("changed", changed, key),
            Triple("cut short", cut, key),
            Triple("wrong key", sealed, ByteArray(32) { 9 })
        )) {
            try {
                open(bytes, k)
                fail("Read a $what file")
            } catch (_: IOException) {
            }
        }
    }
}
