package app.moneymanager.ui.i18n

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import java.util.Locale

val LocalArabic = compositionLocalOf { false }

fun appLocale(arabic: Boolean): Locale = if (arabic) Locale.forLanguageTag("ar-DZ-u-nu-latn") else Locale.getDefault()

/** Drop-in replacement for material3 Text that translates known English UI strings when Arabic is on. */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    style: TextStyle = LocalTextStyle.current
) {
    val ar = LocalArabic.current
    androidx.compose.material3.Text(
        text = if (ar) translate(text) else text, modifier = modifier, color = color, textAlign = textAlign,
        overflow = overflow, softWrap = softWrap, maxLines = maxLines, style = style
    )
}

private val cache = HashMap<String, String>()

fun translate(s: String): String {
    if (s.isBlank()) return s
    cache[s]?.let { return it }
    val r = dictionary[s] ?: patterns.firstNotNullOfOrNull { (re, f) -> re.matchEntire(s)?.let { m -> f(m.groupValues) } } ?: s
    if (cache.size > 3000) cache.clear()
    cache[s] = r
    return r
}

private fun t(s: String) = translate(s)

private val patterns: List<Pair<Regex, (List<String>) -> String>> = listOf(
    Regex("Remaining: (.+?)\\. This expense is (.+?) more\\. Record it anyway and allow a negative balance\\?") to { g -> "المتبقي: ${g[1]}. هذا المصروف يزيد بمقدار ${g[2]}. هل تريد تسجيله وقبول رصيد سالب؟" },
    Regex("From (.+)") to { g -> "من ${g[1]}" },
    Regex("Spent (.+) of (.+)") to { g -> "المصروف ${g[1]} من ${g[2]}" },
    Regex("(.+)% spent · received (.+)") to { g -> "${g[1]}% مصروف · استُلم في ${g[2]}" },
    Regex("(.+)% spent") to { g -> "${g[1]}% مصروف" },
    Regex("(.+)% used · (\\d+) days left \\((.+) – (.+)\\)") to { g -> "${g[1]}% مستخدم · باقي ${g[2]} يوم (${g[3]} – ${g[4]})" },
    Regex("Showing (\\d+) of (\\d+)") to { g -> "يظهر ${g[1]} من ${g[2]}" },
    Regex("(\\d+) of (\\d+) selected · You can change this later in Settings\\.") to { g -> "تم تحديد ${g[1]} من ${g[2]} · يمكنك تغيير ذلك لاحقًا من الإعدادات." },
    Regex("Remaining: (.+)") to { g -> "المتبقي: ${g[1]}" },
    Regex("Received: (.+)") to { g -> "استلام: ${g[1]}" },
    Regex("Overspent by (.+)") to { g -> "تجاوز بمقدار ${g[1]}" },
    Regex("Additional funding: (.+)") to { g -> "تمويل إضافي: ${g[1]}" },
    Regex("(.+) is still unspent\\.") to { g -> "${g[1]} لم يُصرف بعد." },
    Regex("Add to (.+)") to { g -> "إضافة إلى ${g[1]}" },
    Regex("Withdraw from (.+)") to { g -> "سحب من ${g[1]}" },
    Regex("Move to (.+)") to { g -> "نقل إلى ${g[1]}" },
    Regex("Due (.+)") to { g -> "الاستحقاق: ${g[1]}" },
    Regex("History \\((\\d+)\\)") to { g -> "السجل (${g[1]})" },
    Regex("(\\d+) active") to { g -> "${g[1]} نشط" },
    Regex("Passed (\\d+)% of budget") to { g -> "تجاوز ${g[1]}% من الميزانية" },
    Regex("Save about (.+) / month or (.+) / day") to { g -> "ادخر حوالي ${g[1]} شهريًا أو ${g[2]} يوميًا" },
    Regex("(.+) · added") to { g -> "${g[1]} · أُضيف" },
    Regex("(.+) · withdrawn") to { g -> "${g[1]} · سُحب" },
    Regex("(.+)% · by (.+)") to { g -> "${g[1]}% · قبل ${g[2]}" },
    Regex("In (.+?)  ·  Out (.+?)(?:  ·  From entrusted (.+))?") to { g ->
        "الداخل ${g[1]}  ·  الخارج ${g[2]}" + if (g[3].isNotEmpty()) "  ·  من الأمانات ${g[3]}" else ""
    },
    Regex("(\\w+): (.+?) spent \\(no spending last month to compare\\)") to { g -> "${g[1]}: ${g[2]} مصروف (لا يوجد إنفاق في الشهر الماضي للمقارنة)" },
    Regex("(\\w+): (.+?) vs (.+?) · (up|down) (.+)%") to { g -> "${g[1]}: ${g[2]} مقابل ${g[3]} · ${if (g[4] == "up") "ارتفاع" else "انخفاض"} ${g[5]}%" },
    Regex("Highest: (.+)") to { g -> "الأعلى: ${t(g[1])}" },
    Regex("(.+) \\(YYYY-MM-DD\\)") to { g -> "${t(g[1])} (سنة-شهر-يوم)" },
    Regex("(\\d{4}-\\d{2}-\\d{2}) to (\\d{4}-\\d{2}-\\d{2})") to { g -> "${g[1]} إلى ${g[2]}" },
    Regex("This backup has (\\d+) allocations and (\\d+) transactions\\. Everything currently in the app will be replaced\\. This cannot be undone\\.") to { g ->
        "تحتوي هذه النسخة على ${g[1]} مبلغًا مستلمًا و${g[2]} معاملة. سيتم استبدال كل ما في التطبيق حاليًا ولا يمكن التراجع."
    },
    Regex("This permanently deletes the allocation and all (\\d+) transactions linked to it\\. Consider archiving instead\\.") to { g ->
        "سيتم حذف المبلغ و${g[1]} معاملة مرتبطة به نهائيًا. فكّر في الأرشفة بدلًا من ذلك."
    },
    Regex("Backup failed: (.+)") to { g -> "فشل النسخ الاحتياطي: ${g[1]}" },
    Regex("Cannot restore: (.+)") to { g -> "تعذرت الاستعادة: ${g[1]}" },
    Regex("Could not read the file: (.+)") to { g -> "تعذرت قراءة الملف: ${g[1]}" },
    Regex("Restore failed, your previous data was kept: (.+)") to { g -> "فشلت الاستعادة، تم الاحتفاظ ببياناتك السابقة: ${g[1]}" },
    Regex("Export failed: (.+)") to { g -> "فشل التصدير: ${g[1]}" },
    Regex("Saved (.+)") to { g -> "تم الحفظ: ${g[1]}" },
    Regex("You only have (.+) saved here\\.") to { g -> "لديك ${g[1]} فقط مدخرة هنا." },
    Regex("This is more than the outstanding (.+)") to { g -> "هذا أكثر من المبلغ المتبقي ${g[1]}" },
    Regex("(.+) · (.+)") to { g -> "${t(g[1])} · ${t(g[2])}" }
)

private val dictionary: Map<String, String> = mapOf(
    "MONEY MANAGER" to "مدير المال",
    "YOUR FINANCES, IN FOCUS" to "أموالك بوضوح",
    "A clearer way to manage money" to "طريقة أوضح لإدارة أموالك",
    "Know what is yours, what is set aside, and what is left to spend. Let's make Money Manager feel like yours." to "اعرف ما تملكه وما خصصته وما تبقى للإنفاق. لنجهز مدير المال ليناسبك.",
    "Choose your language" to "اختر لغتك",
    "Pick the language you would like to use throughout the app. You can change it later in Settings." to "اختر اللغة التي تفضل استخدامها في التطبيق. يمكنك تغييرها لاحقًا من الإعدادات.",
    "Set your main currency" to "اختر عملتك الرئيسية",
    "This is the currency new entries will use by default. Every record keeps its own currency." to "ستُستخدم هذه العملة افتراضيًا للإدخالات الجديدة. يحتفظ كل سجل بعملته الخاصة.",
    "Choose currencies for Home" to "اختر العملات في الرئيسية",
    "Choose which balances you'd like to see together on your Home screen. Currencies are always kept separate." to "اختر الأرصدة التي تريد رؤيتها في الشاشة الرئيسية. تبقى العملات منفصلة دائمًا.",
    "Make the bottom bar yours" to "خصص الشريط السفلي",
    "Pin your favorite places for quick access. Home and More are always there; choose up to three shortcuts." to "ثبّت الصفحات المفضلة للوصول السريع. الرئيسية والمزيد ظاهرتان دائمًا؛ اختر حتى ثلاثة اختصارات.",
    "Quick labels, one tap" to "تسميات سريعة بلمسة واحدة",
    "Save frequent descriptions like coffee, groceries, or taxi. Choose one while recording an expense instead of typing it again." to "احفظ أوصافًا متكررة مثل القهوة أو البقالة أو سيارة الأجرة. اختر وصفًا عند تسجيل المصروف بدلًا من كتابته كل مرة.",
    "Categories keep things clear" to "الفئات توضح مصروفاتك",
    "Categories help you understand where your money goes. Use them to organize expenses and make reports more useful." to "تساعدك الفئات على معرفة أين تذهب أموالك. نظّم بها المصروفات واجعل التقارير أكثر فائدة.",
    "Your records, in Excel" to "سجلاتك في Excel",
    "Export your activity and summaries to an Excel workbook whenever you need a spreadsheet or a shareable record." to "صدّر نشاطك وملخصاتك إلى مصنف Excel عندما تحتاج إلى جدول أو سجل قابل للمشاركة.",
    "Your data stays in your hands" to "بياناتك تحت سيطرتك",
    "Create a backup to keep a copy of your records, or restore one on this device. Backup files are not encrypted, so store them somewhere private." to "أنشئ نسخة للاحتفاظ بنسخة من سجلاتك أو استعد نسخة على هذا الجهاز. ملفات النسخ غير مشفرة، لذا احفظها في مكان خاص.",
    "GETTING STARTED" to "لنبدأ",
    "Skip" to "تخطي",
    "Get started" to "ابدأ",
    "Continue" to "متابعة",
    "Start using Money Manager" to "ابدأ استخدام مدير المال",
    "Use device language" to "استخدام لغة الجهاز",
    "English" to "الإنجليزية",
    "Arabic" to "العربية",
    "DEFAULT CURRENCY" to "العملة الافتراضية",
    "Algerian dinar" to "الدينار الجزائري",
    "Euro" to "اليورو",
    "US dollar" to "الدولار الأمريكي",
    "Default · always shown" to "الافتراضية · تظهر دائمًا",
    "You can still record a transaction in another currency at any time." to "يمكنك تسجيل معاملة بعملة أخرى في أي وقت.",
    "These are display preferences only. No currency conversion is applied." to "هذه تفضيلات للعرض فقط. لا يتم تحويل العملات.",
    "Recent income and spending" to "أحدث الإيرادات والمصروفات",
    "Keep spending on track" to "تابع إنفاقك",
    "See your savings progress" to "تابع تقدم مدخراتك",
    "Track what is owed" to "تابع الديون المستحقة",
    "People and entrusted money" to "الأشخاص والأموال المؤتمنة",
    "Spending insights and trends" to "رؤى واتجاهات الإنفاق",
    "LESS TYPING, FASTER ENTRIES" to "كتابة أقل وإدخال أسرع",
    "Your frequent descriptions, ready to go" to "أوصافك المتكررة جاهزة",
    "Add labels such as Coffee, Groceries, or Bus fare once. They appear as quick picks when you add an expense." to "أضف تسميات مثل القهوة أو البقالة أو أجرة الحافلة مرة واحدة. ستظهر كخيارات سريعة عند إضافة مصروف.",
    "Coffee" to "قهوة",
    "Groceries" to "بقالة",
    "Bus fare" to "أجرة الحافلة",
    "Find Quick labels in More whenever you want to add or edit them." to "ستجد التسميات السريعة في المزيد لإضافتها أو تعديلها.",
    "SPENDING WITH CONTEXT" to "مصروفات مع سياق أوضح",
    "See the patterns behind your spending" to "اكتشف أنماط إنفاقك",
    "Assign expenses to categories like Food, Transport, or Home. Category totals feed your reports and help you spot trends." to "صنّف المصروفات مثل الطعام أو النقل أو المنزل. تظهر إجماليات الفئات في التقارير وتساعدك على اكتشاف الاتجاهات.",
    "Food" to "طعام",
    "Transport" to "نقل",
    "Manage or archive categories from More → Categories." to "أدر الفئات أو أرشفها من المزيد ← الفئات.",
    "TAKE YOUR NUMBERS WITH YOU" to "اصطحب أرقامك معك",
    "A useful workbook, when you need one" to "مصنف مفيد عند الحاجة",
    "Create an Excel workbook with your transactions and financial summaries for your own records or further analysis." to "أنشئ مصنف Excel يتضمن معاملاتك وملخصاتك المالية للاحتفاظ بها أو لتحليلها.",
    "Summaries" to "ملخصات",
    "Open More → Export to Excel to create a file on your device." to "افتح المزيد ← تصدير إلى Excel لإنشاء ملف على جهازك.",
    "BACKUP & RESTORE" to "النسخ الاحتياطي والاستعادة",
    "A copy of your records, under your control" to "نسخة من سجلاتك تحت سيطرتك",
    "Export a backup file to keep safely, then restore it if you move devices or need to recover your data." to "صدّر ملف نسخة احتياطية واحفظه بأمان، ثم استعده عند تغيير الجهاز أو الحاجة لاستعادة بياناتك.",
    "Your records" to "سجلاتك",
    "Local file" to "ملف محلي",
    "Restore any time" to "استعادة في أي وقت",
    "Backup files are plain and unencrypted. Anyone with the file can read it, so store it privately." to "ملفات النسخ عادية وغير مشفرة. يمكن لأي شخص يملك الملف قراءته، لذا احفظها في مكان خاص.",
    "Overview" to "نظرة عامة",
    "Getting your finances ready…" to "جارٍ تجهيز أموالك…",
    "Every balance, clear" to "كل رصيد بوضوح",
    "Violet" to "بنفسجي",
    "This money is" to "هذا المال هو", "Select category" to "اختيار الفئة", "Select a category" to "اختر فئة",
    "Currencies on Home card" to "العملات في بطاقة الرئيسية",
    "Choose which currencies appear on the Home balance card. The default currency is always shown." to "اختر العملات التي تظهر في بطاقة الرصيد. العملة الافتراضية تظهر دائما.",
    "Someone gave me money to buy things for them" to "أعطاني شخص مالا لأشتري له أشياء", "Money that is mine, like a salary" to "مال يخصني، مثل الراتب",
    "Money I borrowed and will pay back" to "مال اقترضته وسأرده", "Someone is paying me back for something I bought" to "شخص يعوضني عن شيء اشتريته", "Anything else" to "أي شيء آخر",
    "Quick labels" to "التسميات السريعة", "Add label" to "إضافة تسمية", "Edit label" to "تعديل التسمية", "Label" to "التسمية", "Delete label?" to "حذف التسمية؟",
    "Short labels you can pick from a drop-down when adding an expense." to "تسميات قصيرة يمكنك اختيارها من قائمة منسدلة عند إضافة مصروف.",
    "No quick labels yet" to "لا توجد تسميات سريعة بعد", "Add labels like Water or Coffee to fill descriptions in one tap." to "أضف تسميات مثل ماء أو قهوة لملء الوصف بضغطة واحدة.",
    "Color theme" to "لون التطبيق", "Changes the colors of the app and its launcher icon." to "يغير ألوان التطبيق وأيقونته.",
    "Teal" to "أخضر مزرق", "Blue" to "أزرق", "Purple" to "بنفسجي", "Rose" to "وردي", "Orange" to "برتقالي", "Green" to "أخضر",
    "Completed allocations" to "المبالغ المكتملة", "Archived allocations" to "المبالغ المؤرشفة", "Archived" to "مؤرشفة", "Completed" to "مكتمل",
    "No completed allocations yet" to "لا توجد مبالغ مكتملة بعد", "Allocations you mark as completed appear here." to "تظهر هنا المبالغ التي تضعها كمكتملة.",
    "No archived allocations" to "لا توجد مبالغ مؤرشفة", "Archived allocations appear here." to "تظهر هنا المبالغ المؤرشفة.",
    "No active allocations" to "لا توجد مبالغ نشطة", "Everything is completed or archived. Find them in More." to "كل شيء مكتمل أو مؤرشف. ستجدها في المزيد.",
    "Delete allocation" to "حذف المبلغ",
    "Bottom bar" to "الشريط السفلي",
    "Choose up to 3 shortcuts for the bottom bar and set their order. Home and More are always shown." to "اختر حتى 3 اختصارات للشريط السفلي وحدد ترتيبها. الرئيسية والمزيد تظهران دائما.",
    "Move up" to "تحريك للأعلى", "Move down" to "تحريك للأسفل",
    "My balance" to "رصيدي", "Show" to "إظهار", "Hide" to "إخفاء",
    "Your own money. Money held for other people is not included." to "أموالك الخاصة. الأموال المحفوظة للآخرين غير مشمولة.",
    "Income this month" to "دخل هذا الشهر", "Spent this month" to "المصروف هذا الشهر",
    "Saved descriptions" to "الأوصاف المحفوظة",
    "Quick descriptions you can pick from a drop-down when adding an expense." to "أوصاف سريعة يمكنك اختيارها من قائمة منسدلة عند إضافة مصروف.",
    "New description" to "وصف جديد", "No saved descriptions yet" to "لا توجد أوصاف محفوظة بعد",
    "Active" to "نشط", "Activity" to "النشاط", "Add expense" to "إضافة مصروف", "Add income" to "إضافة دخل",
    "Add money" to "إضافة مبلغ", "Add person" to "إضافة شخص", "Add" to "إضافة", "All (separate)" to "الكل (منفصل)",
    "All spending" to "كل المصروفات", "All" to "الكل", "Allocation is archived" to "هذا المبلغ مؤرشف",
    "Allocation no longer exists" to "هذا المبلغ لم يعد موجودًا", "Allocations and their expenses" to "المبالغ المستلمة ومصروفاتها",
    "Allocations" to "المبالغ المستلمة", "Amount" to "المبلغ", "Archive" to "أرشفة", "Archived" to "مؤرشف",
    "Available balance (all time)" to "الرصيد المتاح (كل الفترات)", "Back" to "رجوع", "Backup and restore" to "النسخ الاحتياطي والاستعادة",
    "Backup restored." to "تمت استعادة النسخة الاحتياطية.", "Backup saved." to "تم حفظ النسخة الاحتياطية.",
    "A backup contains all of your financial records in a plain, unencrypted file. Anyone who has the file can read it, so store it somewhere you trust. App lock does not encrypt it." to
        "تحتوي النسخة الاحتياطية على كل سجلاتك المالية في ملف غير مشفّر. يمكن لأي شخص يملك الملف قراءته، لذا احفظه في مكان تثق به. قفل التطبيق لا يشفّره.",
    "Borrowed" to "مقترض", "Budget reached" to "تم بلوغ الميزانية", "Budgets" to "الميزانيات", "Cancel" to "إلغاء",
    "Categories" to "الفئات", "Category summary" to "ملخص الفئات", "Category" to "الفئة",
    "Changing the default currency only affects new entries. Existing records keep their own currency." to "تغيير العملة الافتراضية يؤثر فقط على الإدخالات الجديدة. السجلات الحالية تحتفظ بعملتها.",
    "Complete allocation" to "إكمال المبلغ", "Complete" to "إكمال",
    "Contributions are earmarked from your balance, not counted as expenses." to "المساهمات تُخصَّص من رصيدك ولا تُحتسب كمصروفات.",
    "Could not open the chosen file" to "تعذر فتح الملف المختار", "Currency must match the allocation" to "يجب أن تطابق العملة عملة المبلغ",
    "Currency must match the debt" to "يجب أن تطابق العملة عملة الدين", "Currency" to "العملة", "Data and app" to "البيانات والتطبيق",
    "Day" to "يوم", "Week" to "أسبوع", "Month" to "شهر", "Year" to "سنة", "Debt no longer exists" to "الدين لم يعد موجودًا",
    "Debts and repayments" to "الديون والتسديدات", "Debts" to "الديون", "Default currency" to "العملة الافتراضية",
    "Delete allocation?" to "حذف المبلغ؟", "Delete debt?" to "حذف الدين؟", "Delete person?" to "حذف الشخص؟",
    "Delete transaction?" to "حذف المعاملة؟", "Delete" to "حذف", "Description" to "الوصف", "Details" to "التفاصيل",
    "Down" to "لأسفل", "Up" to "لأعلى", "Due date (optional)" to "تاريخ الاستحقاق (اختياري)",
    "Edit money received" to "تعديل المبلغ المستلم", "Edit person" to "تعديل الشخص", "Edit transaction" to "تعديل المعاملة",
    "Edit" to "تعديل", "End" to "النهاية", "Start" to "البداية", "Entrusted funds remaining" to "الأمانات المتبقية",
    "Entrusted to me (total)" to "الأمانات لديّ (الإجمالي)", "Entrusted to me" to "أمانة لديّ", "Expense" to "مصروف",
    "Expenses" to "المصروفات", "Export backup" to "تصدير نسخة احتياطية", "Export failed" to "فشل التصدير",
    "Export to Excel" to "تصدير إلى Excel", "Exporting…" to "جارٍ التصدير…", "Go back" to "رجوع", "Goals" to "الأهداف",
    "History" to "السجل", "Home" to "الرئيسية", "I owe them" to "أنا مدين لهم", "I owe" to "أنا مدين",
    "Include money held for others" to "تضمين الأموال المحفوظة للآخرين", "Include" to "تضمين",
    "Income and expenses you add will show up here." to "ستظهر هنا الإيرادات والمصروفات التي تضيفها.", "Income" to "دخل",
    "Just mark completed" to "تحديد كمكتمل فقط", "Last 6 months" to "آخر 6 أشهر", "Left" to "المتبقي", "Limit" to "الحد",
    "Manage" to "إدارة", "Money Manager" to "مدير المال", "Money held and debts" to "الأموال المحفوظة والديون",
    "Money held for other people. Not part of your personal income or balance." to "أموال محفوظة لأشخاص آخرين، وليست جزءًا من دخلك أو رصيدك الشخصي.",
    "Money received for purchases" to "أموال مستلمة للمشتريات", "Money received" to "أموال مستلمة", "More" to "المزيد",
    "Name" to "الاسم", "Needed" to "المطلوب", "Net cash flow · this month (personal)" to "صافي التدفق النقدي · هذا الشهر (شخصي)",
    "New budget" to "ميزانية جديدة", "New category" to "فئة جديدة", "New debt" to "دين جديد", "New goal" to "هدف جديد",
    "New person" to "شخص جديد", "Next" to "التالي", "Previous" to "السابق", "No budgets yet" to "لا توجد ميزانيات بعد",
    "No debts yet" to "لا توجد ديون بعد", "No matches" to "لا توجد نتائج", "No money recorded yet" to "لم يتم تسجيل أي مبلغ بعد",
    "No people yet" to "لا يوجد أشخاص بعد", "No savings goals yet" to "لا توجد أهداف ادخار بعد",
    "No transactions yet" to "لا توجد معاملات بعد", "Not enough data yet" to "لا توجد بيانات كافية بعد",
    "Note" to "ملاحظة", "Notes" to "ملاحظات", "Nothing in this filter" to "لا توجد نتائج لهذا الفلتر",
    "Original" to "الأصلي", "Other" to "أخرى", "Over by" to "تجاوز بـ", "Overdue" to "متأخر", "Owed to me" to "مستحق لي",
    "Paid" to "مسدد", "Partially paid" to "مسدد جزئيًا", "Pause" to "إيقاف مؤقت", "Paused" to "متوقف مؤقتًا",
    "People are added automatically when you name who gave you money or who you owe." to "تتم إضافة الأشخاص تلقائيًا عند ذكر من أعطاك المال أو من تدين له.",
    "People" to "الأشخاص", "Period" to "الفترة", "Person" to "الشخص", "None" to "بدون", "Personal income" to "دخل شخصي",
    "Phone (optional)" to "الهاتف (اختياري)", "Reason" to "السبب", "Received" to "مستلم", "Record anyway" to "سجّل على أي حال",
    "Record money you owe or money others owe you, then log each repayment." to "سجّل الأموال التي عليك أو التي للآخرين عندك، ثم سجّل كل تسديد.",
    "Record repayment" to "تسجيل تسديد", "Record some income and expenses to see reports." to "سجّل بعض الإيرادات والمصروفات لعرض التقارير.",
    "Reimbursement" to "تعويض", "Relationship (optional)" to "الصلة (اختياري)",
    "Remaining across active allocations" to "المتبقي في المبالغ النشطة", "Remaining" to "المتبقي", "Reopen" to "إعادة فتح",
    "Repaid" to "المسدد", "Repay" to "تسديد", "Replace all current data?" to "استبدال كل البيانات الحالية؟", "Replace" to "استبدال",
    "Report" to "تقرير", "Reports" to "التقارير", "Restore from backup" to "الاستعادة من نسخة احتياطية", "Restore" to "استعادة",
    "Resume" to "استئناف", "Return it to the owner" to "أعده لصاحبه", "Save" to "حفظ", "Saved" to "تم الحفظ",
    "Savings goals" to "أهداف الادخار", "Search transactions" to "ابحث في المعاملات",
    "Set a limit for a category or for all personal spending. Money held for other people is excluded by default." to "حدد سقفًا لفئة أو لكل المصروفات الشخصية. الأموال المحفوظة للآخرين مستبعدة افتراضيًا.",
    "Settings" to "الإعدادات", "Spending by category" to "المصروفات حسب الفئة",
    "Spent from other people's money this month" to "المصروف من أموال الآخرين هذا الشهر",
    "Spent from their money" to "المصروف من أموالهم", "Spent" to "المصروف", "Still held for them" to "لا يزال محفوظًا لهم",
    "Summary" to "ملخص", "Tap + when someone gives you money for a purchase. Then add each expense and always see what is left." to
        "اضغط + عندما يعطيك أحدهم مالًا لشراء شيء. ثم أضف كل مصروف وشاهد دائمًا ما تبقى.",
    "Target date (optional)" to "تاريخ الهدف (اختياري)", "Target" to "الهدف", "Teal = income, red = expenses" to "الأخضر = دخل، الأحمر = مصروفات",
    "The file was created but is empty" to "تم إنشاء الملف لكنه فارغ",
    "Their records stay in the app but are no longer linked to this person." to "تبقى سجلاتهم في التطبيق لكنها لن ترتبط بهذا الشخص بعد الآن.",
    "Theme" to "المظهر", "System" to "النظام", "Light" to "فاتح", "Dark" to "داكن", "Language" to "اللغة",
    "They owe me" to "هم مدينون لي", "This exceeds the remaining balance" to "هذا يتجاوز الرصيد المتبقي",
    "This permanently deletes the debt and all its repayments." to "سيتم حذف الدين وكل تسديداته نهائيًا.",
    "This transaction will be permanently deleted." to "سيتم حذف هذه المعاملة نهائيًا.",
    "Title" to "العنوان", "Today" to "اليوم", "Yesterday" to "أمس", "Transactions" to "المعاملات",
    "Try a different search." to "جرّب بحثًا مختلفًا.", "Try again" to "حاول مجددًا", "Unknown person" to "شخص غير معروف",
    "Versus last month" to "مقارنة بالشهر الماضي", "What is this money?" to "ما هذا المال؟", "Withdraw" to "سحب",
    "Completed" to "مكتمل", "Weekly" to "أسبوعي", "Monthly" to "شهري", "Custom" to "مخصص", "Transfer" to "تحويل",
    "Allocation funding" to "تمويل مبلغ", "Allocation return" to "إرجاع مبلغ", "Allocation transfer out" to "تحويل مبلغ صادر",
    "Allocation transfer in" to "تحويل مبلغ وارد", "Debt borrowed" to "دين مقترض", "Debt repayment" to "تسديد دين",
    "Money lent" to "مال مُقرَض", "Loan repayment received" to "استلام تسديد قرض", "Refund" to "استرداد",
    "Goal contribution" to "مساهمة في هدف", "Goal withdrawal" to "سحب من هدف", "Search" to "بحث", "Clear" to "مسح", "Previous " to "السابق",
    // default categories
    "Groceries" to "البقالة", "Food & Restaurants" to "الطعام والمطاعم", "Drinks & Beverages" to "المشروبات", "Transportation" to "المواصلات",
    "Fuel" to "الوقود", "Shopping" to "التسوق", "Clothing" to "الملابس", "Household" to "المنزل", "Rent" to "الإيجار",
    "Utilities" to "الخدمات", "Electricity" to "الكهرباء", "Water" to "الماء", "Internet & Phone" to "الإنترنت والهاتف",
    "Health" to "الصحة", "Education" to "التعليم", "Entertainment" to "الترفيه", "Gaming" to "الألعاب", "Subscriptions" to "الاشتراكات",
    "Travel" to "السفر", "Gifts" to "الهدايا", "Family" to "العائلة", "Personal Care" to "العناية الشخصية", "Other Expenses" to "مصروفات أخرى",
    "Salary" to "الراتب", "Freelance" to "عمل حر", "Business" to "تجارة", "Gift" to "هدية", "Allowance" to "مصروف جيب",
    "Investment Income" to "دخل الاستثمار", "Other Income" to "دخل آخر", "Cash" to "نقد", "Bank Account" to "حساب بنكي"
)
