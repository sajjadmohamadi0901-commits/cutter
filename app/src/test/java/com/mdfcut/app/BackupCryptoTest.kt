package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCryptoTest {
    private val original = """{"format":"MDFCutBackup","formatVersion":1,"projects":[{"name":"Kitchen"}],"offcuts":[]}"""

    @Test fun encryptedBackupRoundTripsWithTheCorrectPassword() {
        val envelope = BackupCrypto.encrypt(original, "correct horse 42")
        assertEquals(BackupCrypto.HEADER, envelope.lineSequence().first())
        assertEquals(original, BackupCrypto.decrypt(envelope, "correct horse 42"))
    }

    @Test fun eachEncryptionUsesFreshSaltAndInitializationVector() {
        val first = BackupCrypto.encrypt(original, "a long password 123")
        val second = BackupCrypto.encrypt(original, "a long password 123")
        assertNotEquals(first, second)
    }

    @Test fun wrongPasswordCannotDecryptTheBackup() {
        val envelope = BackupCrypto.encrypt(original, "correct horse 42")
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.decrypt(envelope, "incorrect horse 42")
        }
    }

    @Test fun modifiedCiphertextIsDetected() {
        val envelope = BackupCrypto.encrypt(original, "correct horse 42")
        val lines = envelope.trimEnd().split('\n').toMutableList()
        val last = lines.last()
        lines[lines.lastIndex] = last.dropLast(1) + if (last.last() == 'A') "B" else "A"
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.decrypt(lines.joinToString("\n"), "correct horse 42")
        }
    }

    @Test fun tooShortPasswordIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.encrypt(original, "123456789")
        }
    }
}
