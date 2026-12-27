package app.moneymanager.work

import app.moneymanager.data.AppLanguage
import app.moneymanager.data.Prefs
import app.moneymanager.ui.i18n.translate
import java.util.Locale

class Words(val arabic: Boolean) {
    constructor(prefs: Prefs) : this(
        when (prefs.language) {
            AppLanguage.SYSTEM -> Locale.getDefault().language == "ar"
            AppLanguage.ARABIC -> true
            AppLanguage.ENGLISH -> false
        }
    )

    operator fun invoke(text: String): String = if (arabic) translate(text) else text
}
