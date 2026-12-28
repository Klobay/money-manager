package app.moneymanager.domain

object Faces {
    val men = listOf("man_crop", "man_beard", "man_curls", "man_glasses", "man_goatee", "beanie", "man_dark", "cap", "man_bald")
    val women = listOf("hijab_rose", "woman_long", "hijab_blue", "woman_bob", "hijab_green", "woman_bun", "hijab_sand", "woman_wavy", "woman_curls", "woman_dark")
    val all = men + women + listOf("grandpa", "grandma", "elder_chech", "boy", "girl")

    private val family = mapOf(
        "grandpa" to setOf("papa", "baba", "dad", "daddy", "father", "pere", "père", "abi", "bouya", "vava", "أبي", "بابا", "الأب", "أب"),
        "elder_chech" to setOf("grandpa", "grandfather", "jeddi", "jedi", "djeddi", "papi", "جدي", "جد"),
        "grandma" to setOf("grandma", "grandmother", "jedda", "djedda", "mamie", "nanna", "mani", "henna", "جدتي", "جدة"),
        "boy" to setOf("son", "weldi", "wlidi", "fils", "ابني", "ابن"),
        "girl" to setOf("daughter", "benti", "bnti", "fille", "ابنتي", "ابنة")
    )
    private val herWords = setOf(
        "mama", "mom", "mum", "mother", "mere", "mère", "maman", "yemma", "mima", "sister", "soeur", "khti", "wife", "aunt", "khalti", "tata", "أمي", "ماما", "أم", "أختي", "أخت", "زوجتي", "خالتي", "عمتي"
    )
    private val hisWords = setOf("brother", "khoya", "husband", "uncle", "khali", "ammi", "3ammi", "أخي", "أخ", "زوجي", "عمي", "خالي")
    private val herNames = setOf(
        "meriem", "maryam", "myriam", "mariem", "amel", "amal", "ines", "nour", "sirine", "cyrine", "manel", "manal", "ikram", "hanane", "hanan", "chahinez", "ibtissem", "ibtissam", "rym", "rim", "imane", "iman",
        "hajar", "hadjer", "sarah", "farah", "souad", "wafa", "nawel", "nawal", "wided", "widad", "feriel", "ferial", "loubna", "zineb", "zeineb", "kaouther", "hayet", "hayat", "sabrine", "nesrine", "nisrine", "yasmine",
        "jasmine", "celine", "marie", "sophie", "alice", "emilie", "chloe", "karima", "djamila", "rania", "lilia", "hind", "ahlem", "ahlam", "siham", "sihem", "ilhem", "ilham", "maroua", "marwa", "dounia", "asmaa", "zahra", "zohra",
        "مريم", "زينب", "نور", "أمل", "هاجر", "إيمان", "ايمان", "حنان", "إكرام", "منال", "سهام", "أحلام", "ياسمين", "نوال", "وداد", "ابتسام", "إلهام", "كوثر", "سعاد", "هند", "ريم", "شهيناز", "نسرين", "سيرين", "فريال"
    )
    private val hisNames = setOf(
        "moussa", "mustapha", "mustafa", "mostafa", "yahia", "yahya", "zakaria", "zakariya", "redha", "ridha", "rida", "reda", "taha", "hamza", "oussama", "osama", "aissa", "issa", "khalifa", "baha", "bahaa", "diaa", "dhia", "alaa",
        "ziyada", "seifeddine", "luca", "joshua", "ilya", "nikita", "mika", "حمزة", "أسامة", "طه", "موسى", "عيسى", "يحيى", "مصطفى", "رضا", "زكرياء", "علاء", "ضياء", "بهاء", "خليفة", "معاوية", "عبيدة", "طلحة", "عكرمة"
    )

    private fun words(text: String?) = text.orEmpty().lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    private fun isWoman(word: String) = word !in hisNames && (word in herNames || word.last() in "aàáةىاء")

    fun guess(name: String, label: String?, used: Collection<String>): String {
        val names = words(name)
        val relation = words(label)
        for (w in relation + names) family.entries.firstOrNull { w in it.value }?.let { return it.key }
        val her = when {
            (relation + names).any { it in herWords } -> true
            (relation + names).any { it in hisWords } -> false
            else -> names.firstOrNull()?.let(::isWoman) ?: false
        }
        val pool = if (her) women else men
        val from = Math.floorMod(name.trim().lowercase().hashCode(), pool.size)
        val counts = used.groupingBy { it }.eachCount()
        return (pool.indices).map { pool[(from + it) % pool.size] }.minBy { counts[it] ?: 0 }
    }
}
