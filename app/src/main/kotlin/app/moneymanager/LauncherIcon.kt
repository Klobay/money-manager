package app.moneymanager

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import app.moneymanager.data.AppAccent

object LauncherIcon {
    private fun component(context: Context, accent: AppAccent) =
        ComponentName(context.packageName, "app.moneymanager.Icon" + accent.name.lowercase().replaceFirstChar { it.uppercase() })

    fun apply(context: Context, accent: AppAccent) {
        val pm = context.packageManager
        pm.setComponentEnabledSetting(component(context, accent), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        AppAccent.entries.filter { it != accent }.forEach {
            pm.setComponentEnabledSetting(component(context, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
