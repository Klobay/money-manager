package app.moneymanager.work

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.moneymanager.MainActivity
import app.moneymanager.ui.screens.EntryMode

class Shortcut(val route: String?, val add: EntryMode?) {
    companion object {
        private const val ROUTE = "app.moneymanager.ROUTE"
        private const val ADD = "app.moneymanager.ADD"
        private val routes = setOf("debts", "budgets", "repeating", "transactions")

        fun from(intent: Intent?): Shortcut? {
            val route = intent?.getStringExtra(ROUTE)?.takeIf { it in routes }
            val add = intent?.getStringExtra(ADD)?.let { name -> EntryMode.entries.firstOrNull { it.name == name } }
            return if (route == null && add == null) null else Shortcut(route, add)
        }

        fun clear(intent: Intent?) {
            intent?.removeExtra(ROUTE)
            intent?.removeExtra(ADD)
        }

        fun pending(context: Context, route: String? = null, add: EntryMode? = null): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            route?.let { intent.putExtra(ROUTE, it) }
            add?.let { intent.putExtra(ADD, it.name) }
            return PendingIntent.getActivity(context, (route.orEmpty() + add?.name.orEmpty()).hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
