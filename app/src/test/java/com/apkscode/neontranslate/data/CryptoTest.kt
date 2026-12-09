package com.apkscode.neontranslate.data

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CryptoTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `sha256 matches the known digest of abc`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Crypto.sha256("abc".toByteArray()),
        )
    }

    @Test
    fun `sha256 of a file matches the in memory digest`() {
        val file = folder.newFile("modelo.bin")
        val bytes = ByteArray(128 * 1024) { (it % 251).toByte() }
        file.writeBytes(bytes)
        assertEquals(Crypto.sha256(bytes), Crypto.sha256(file))
    }
}
