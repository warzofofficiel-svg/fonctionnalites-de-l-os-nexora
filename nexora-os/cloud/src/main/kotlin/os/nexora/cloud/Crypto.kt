package os.nexora.cloud

import java.io.DataInputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private val random = SecureRandom()
fun randomBytes(n: Int) = ByteArray(n).also(random::nextBytes)
fun newToken(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes(32))
fun sha256(b: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(b)
fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

/** Les jetons sont aléatoires (256 bits) : une empreinte simple suffit, la base ne contient jamais le jeton. */
fun tokenHash(t: String) = sha256(t.toByteArray()).hex()

/** Mots de passe : PBKDF2-HMAC-SHA256, sel aléatoire, coût enregistré pour pouvoir l'augmenter plus tard. */
class Passwords(private val iterations: Int) {
    private val decoy = hash("nexora-decoy")
    private fun derive(p: String, salt: ByteArray, n: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(p.toCharArray(), salt, n, 256)).encoded

    fun hash(p: String): String {
        val salt = randomBytes(16)
        return "$iterations:${salt.b64()}:${derive(p, salt, iterations).b64()}"
    }

    /** Compte inconnu : on calcule quand même, pour que le temps de réponse ne révèle pas qui a un compte. */
    fun verify(p: String, stored: String?): Boolean {
        val (n, salt, h) = (stored ?: decoy).split(":")
        val same = MessageDigest.isEqual(derive(p, salt.unb64(), n.toInt()), h.unb64())
        return same && stored != null
    }
}
private fun ByteArray.b64() = Base64.getEncoder().encodeToString(this)
private fun String.unb64() = Base64.getDecoder().decode(this)

/** Chiffrement au repos AES-256-GCM. Le contexte (compte, identifiant) est authentifié : un bloc déplacé est refusé. */
class Vault(key: ByteArray) {
    init { require(key.size == 32) { "La clé maître doit faire 32 octets" } }
    private val key = SecretKeySpec(key, "AES")
    private fun cipher(mode: Int, iv: ByteArray, aad: String) = Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode, key, GCMParameterSpec(128, iv)); updateAAD(aad.toByteArray())
    }
    fun seal(b: ByteArray, aad: String): ByteArray = randomBytes(12).let { it + cipher(Cipher.ENCRYPT_MODE, it, aad).doFinal(b) }
    fun open(b: ByteArray, aad: String): ByteArray = cipher(Cipher.DECRYPT_MODE, b.copyOf(12), aad).doFinal(b, 12, b.size - 12)

    /** Gros fichiers : blocs de 1 Mo indépendants. Le numéro et la fin sont authentifiés (ni inversion, ni troncature). */
    fun sealStream(input: InputStream, out: OutputStream, aad: String, onBlock: (ByteArray) -> Unit) {
        var i = 0
        var block = input.readNBytes(BLOCK)
        while (true) {
            val next = if (block.size == BLOCK) input.readNBytes(BLOCK) else ByteArray(0)
            onBlock(block)
            val sealed = seal(block, "$aad:${i++}:${next.isEmpty()}")
            out.write(ByteBuffer.allocate(5).putInt(sealed.size).put(if (next.isEmpty()) 1 else 0).array())
            out.write(sealed)
            if (next.isEmpty()) return
            block = next
        }
    }
    fun openStream(input: InputStream, out: OutputStream, aad: String) {
        val d = DataInputStream(input)
        var i = 0
        do {
            val size = d.readInt(); val last = d.readByte().toInt() == 1
            require(size in 28..BLOCK + 28) { "Bloc invalide" }
            out.write(open(ByteArray(size).also(d::readFully), "$aad:${i++}:$last"))
        } while (!last)
    }
    private companion object { const val BLOCK = 1 shl 20 }
}
