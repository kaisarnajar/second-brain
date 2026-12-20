package com.kaisarnajar.secondbrain.security

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts files in pieces of 64 KB, each sealed with AES-GCM, so a large PDF is never held
 * in memory whole and any change to the file is caught.
 *
 * Layout: "SBE1", a 7-byte random prefix, then the pieces. Each piece's nonce is the prefix,
 * its number, and a last-piece flag, so pieces can't be dropped, reordered or cut off unseen.
 */
object FileCipher {

    private val MAGIC = "SBE1".toByteArray(Charsets.US_ASCII)
    private const val PREFIX = 7
    private const val PIECE = 64 * 1024
    private const val TAG = 16
    const val HEADER = 4 + PREFIX

    fun isEncrypted(file: File): Boolean {
        if (file.length() < HEADER) return false
        val head = ByteArray(MAGIC.size)
        file.inputStream().use { if (it.read(head) != head.size) return false }
        return head.contentEquals(MAGIC)
    }

    /** Encrypts all of [input] into [output]. Returns the number of plain bytes. */
    fun encrypt(key: ByteArray, input: InputStream, output: OutputStream): Long {
        val prefix = ByteArray(PREFIX).also { SecureRandom().nextBytes(it) }
        output.write(MAGIC)
        output.write(prefix)
        val source = PushbackInputStream(input, 1)
        val buffer = ByteArray(PIECE)
        var index = 0
        var total = 0L
        while (true) {
            val n = readFully(source, buffer)
            val last = isAtEnd(source)
            output.write(cipher(Cipher.ENCRYPT_MODE, key, prefix, index, last).doFinal(buffer, 0, n))
            total += n
            if (last) return total
            index++
        }
    }

    /** A stream of [input]'s plain bytes. Throws IOException if the file was changed or cut short. */
    fun decrypt(key: ByteArray, input: InputStream): InputStream {
        val head = ByteArray(HEADER)
        if (readFully(input, head) != HEADER || !head.copyOf(MAGIC.size).contentEquals(MAGIC)) {
            throw IOException("Not an encrypted file")
        }
        val prefix = head.copyOfRange(MAGIC.size, HEADER)
        val source = PushbackInputStream(input, 1)
        return object : InputStream() {
            private val sealed = ByteArray(PIECE + TAG)
            private var plain = ByteArray(0)
            private var pos = 0
            private var index = 0
            private var done = false

            private fun fill(): Boolean {
                while (pos >= plain.size) {
                    if (done) return false
                    val n = readFully(source, sealed)
                    val last = isAtEnd(source)
                    if (n < TAG) throw IOException("File was cut short")
                    plain = try {
                        cipher(Cipher.DECRYPT_MODE, key, prefix, index, last).doFinal(sealed, 0, n)
                    } catch (e: Exception) {
                        throw IOException("File was changed or cut short", e)
                    }
                    pos = 0
                    index++
                    done = last
                }
                return true
            }

            override fun read(): Int = if (fill()) plain[pos++].toInt() and 0xFF else -1

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len == 0) return 0
                if (!fill()) return -1
                val n = minOf(len, plain.size - pos)
                System.arraycopy(plain, pos, b, off, n)
                pos += n
                return n
            }

            override fun close() = input.close()
        }
    }

    private fun cipher(mode: Int, key: ByteArray, prefix: ByteArray, index: Int, last: Boolean): Cipher {
        val nonce = ByteBuffer.allocate(12).put(prefix).putInt(index).put(if (last) 1 else 0).array()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG * 8, nonce))
        }
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Int {
        var n = 0
        while (n < buffer.size) {
            val r = input.read(buffer, n, buffer.size - n)
            if (r < 0) break
            n += r
        }
        return n
    }

    private fun isAtEnd(input: PushbackInputStream): Boolean {
        val b = input.read()
        if (b < 0) return true
        input.unread(b)
        return false
    }
}
