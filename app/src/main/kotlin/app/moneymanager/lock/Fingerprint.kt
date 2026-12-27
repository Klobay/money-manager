package app.moneymanager.lock

import android.app.Activity
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

object Fingerprint {
    fun available(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < 28 || !activity.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) && Build.VERSION.SDK_INT < 29) return false
        if (Build.VERSION.SDK_INT < 29) return true
        val manager = activity.getSystemService(BiometricManager::class.java) ?: return false
        val result = if (Build.VERSION.SDK_INT >= 30) manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        else @Suppress("DEPRECATION") manager.canAuthenticate()
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun ask(activity: Activity, title: String, cancel: String, onDone: (Boolean) -> Unit): CancellationSignal? {
        if (Build.VERSION.SDK_INT < 28) return null
        val signal = CancellationSignal()
        val builder = BiometricPrompt.Builder(activity).setTitle(title).setNegativeButton(cancel, activity.mainExecutor) { _, _ -> onDone(false) }
        if (Build.VERSION.SDK_INT >= 29) builder.setConfirmationRequired(false)
        if (Build.VERSION.SDK_INT >= 30) builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        builder.build().authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onDone(true)
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onDone(false)
        })
        return signal
    }
}
