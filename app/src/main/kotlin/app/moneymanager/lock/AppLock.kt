package app.moneymanager.lock

import android.os.SystemClock
import app.moneymanager.data.SettingsStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface PinCheck {
    data object Right : PinCheck
    data object Wrong : PinCheck
    data class Blocked(val until: Long) : PinCheck
}

class AppLock(private val settings: SettingsStore) {
    val locked = MutableStateFlow(true)
    private var leftAt = 0L
    private val mutex = Mutex()

    private fun hash(pin: String, salt: String): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt.toByteArray(), ROUNDS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
    }

    suspend fun set(pin: String) = withContext(Dispatchers.Default) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        locked.value = false
        settings.setPin(salt, hash(pin, salt))
    }

    suspend fun blockedUntil(): Long = settings.pin()?.blockedUntil?.takeIf { it > System.currentTimeMillis() } ?: 0L

    suspend fun check(pin: String): PinCheck = withContext(Dispatchers.Default) {
        mutex.withLock {
            val record = settings.pin() ?: return@withLock PinCheck.Right
            val now = System.currentTimeMillis()
            if (record.blockedUntil > now) return@withLock PinCheck.Blocked(record.blockedUntil)
            if (MessageDigest.isEqual(hash(pin, record.salt).toByteArray(), record.hash.toByteArray())) {
                if (record.misses > 0) settings.setPinMisses(0, 0L)
                return@withLock PinCheck.Right
            }
            val misses = record.misses + 1
            val until = if (misses < FREE_TRIES) 0L else now + (30_000L shl (misses - FREE_TRIES).coerceAtMost(5))
            settings.setPinMisses(misses, until)
            if (until > 0L) PinCheck.Blocked(until) else PinCheck.Wrong
        }
    }

    fun open() {
        locked.value = false
    }

    fun left() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun returned(afterSeconds: Int) {
        if (leftAt > 0L && SystemClock.elapsedRealtime() - leftAt >= afterSeconds * 1000L) locked.value = true
    }

    private companion object {
        const val ROUNDS = 120_000
        const val FREE_TRIES = 5
    }
}
