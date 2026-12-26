package app.reczi.pgp.core

import org.pgpainless.PGPainless
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * 1.7: testar um backup completo sem o restaurar ([Vault.inspectBackup]). É o ensaio do restauro
 * que estava em aberto no `THREAT_MODEL.md` (secção 6): saber que o backup abre, e o que tem, antes
 * de ele fazer falta.
 */
class InspectBackupTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val backupPass = "outra frase só para o backup".toCharArray()

    private fun anaWithEverything(): Vault {
        val ana = Vault(MemoryStore())
        val anaKey = Pgp.generate("Ana", "ana@exemplo.pt", pass).also { ana.addMyKey(it) }
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        val eva = Pgp.generate("Eva", "eva@exemplo.pt", pass)
        ana.importContacts(listOf(Pgp.certificateOf(rui), Pgp.certificateOf(eva)))
        ana.setVerified(Pgp.fingerprint(rui), true)
        ana.setCode(Pgp.fingerprint(rui), "o gato comeu a sardinha".toCharArray())
        ana.saveNote(null, "Códigos", "PIN 1234")
        assertEquals(1, ana.myKeys().size, Pgp.fingerprint(anaKey))
        return ana
    }

    /** Um backup bom diz o que tem, e é o mesmo que um restauro traria. */
    @Test
    fun aGoodBackupSaysWhatItHas() {
        val file = anaWithEverything().exportBackup(backupPass)
        val seen = Vault.inspectBackup(file, backupPass)
        assertEquals(BackupContents(keys = listOf("Ana <ana@exemplo.pt>"), contacts = 2, codes = 1, notes = 1), seen)
        val restored = Vault(MemoryStore()).importBackup(file, backupPass)
        assertEquals(RestoreResult(keys = 1, contacts = 2, notes = 1, codes = 1), restored)
        assertEquals(listOf(seen.keys.size, seen.contacts, seen.codes, seen.notes), listOf(restored.keys, restored.contacts, restored.codes, restored.notes))
    }

    /** Palavra-passe errada, um byte trocado em qualquer sítio, ou um ficheiro que não é backup: "não abre". */
    @Test
    fun aBadBackupDoesNotOpen() {
        val file = anaWithEverything().exportBackup(backupPass)
        assertFailsWith<PgpError> { Vault.inspectBackup(file, "palavra-passe errada".toCharArray()) }
        for (i in listOf(file.size / 3, file.size / 2, file.size - 5)) {
            val damaged = file.copyOf().also { it[i] = (it[i].toInt() xor 1).toByte() }
            assertFailsWith<PgpError>("byte $i") { Vault.inspectBackup(damaged, backupPass) }
        }
        assertFailsWith<PgpError> { Vault.inspectBackup(file.copyOf(file.size - 1), backupPass) }
        assertFailsWith<PgpError> { Vault.inspectBackup("isto não é um backup".toByteArray(), backupPass) }
        assertFailsWith<PgpError> { Vault.inspectBackup(ByteArray(0), backupPass) }
    }

    /**
     * Só conta o que um restauro traria: as entradas inventadas, com o nome errado, ou uma chave
     * sem palavra-passe (que o cofre recusa guardar) ficam de fora, como em [Vault.importBackup].
     */
    @Test
    fun onlyWhatARestoreWouldBringCounts() {
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        val ruiFpr = Pgp.fingerprint(rui)
        val open = PGPainless.generateKeyRing().modernKeyRing("Sem Palavra <sem@exemplo.pt>")
        val openFpr = Pgp.fingerprint(open)
        val forged = Backup.seal(
            mapOf(
                "pin" to ByteArray(48),
                "sec-" + "0".repeat(40) to "lixo".toByteArray(),
                "sec-$ruiFpr" to Pgp.generate("Outro", "outro@exemplo.pt", pass).encoded, // nome de outra chave
                "sec-$openFpr" to open.encoded,
                "pub-" + "0".repeat(40) to Pgp.certificateOf(rui).encoded,
                "code-" + "1".repeat(40) to ByteArray(32), // contacto que não vem no backup
                "code-$ruiFpr" to ByteArray(31),
                "codepair-$ruiFpr" to "RCP2lixo".toByteArray(),
                "note-xyz" to "1\nx\ny".toByteArray(),
                "note-" + "A".repeat(40) to "não é data\ntítulo\n-----BEGIN PGP MESSAGE-----".toByteArray(),
                "verified" to "0".repeat(40).toByteArray(),
            ),
            backupPass,
        )
        assertEquals(BackupContents(emptyList(), 0, 0, 0), Vault.inspectBackup(forged, backupPass))
        assertEquals(RestoreResult(0, 0, 0, 0), Vault(MemoryStore()).importBackup(forged, backupPass))

        // E o que está bem conta, mesmo ao lado do que está mal.
        val mixed = Backup.seal(
            mapOf(
                "sec-${Pgp.fingerprint(rui)}" to rui.encoded,
                "sec-$openFpr" to open.encoded,
                "note-" + "B".repeat(40) to "1700000000000\ntítulo\n-----BEGIN PGP MESSAGE-----\n...".toByteArray(),
            ),
            backupPass,
        )
        assertEquals(BackupContents(listOf("Rui <rui@exemplo.pt>"), 0, 0, 1), Vault.inspectBackup(mixed, backupPass))
    }
}
