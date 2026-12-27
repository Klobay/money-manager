package app.moneymanager.domain

data class Person(val id: String, val name: String, val phone: String? = null, val label: String? = null, val notes: String? = null, val archived: Boolean = false)
data class Account(val id: String, val name: String, val type: String)
data class Category(val id: String, val name: String, val kind: String, val icon: String, val colorHex: String, val archived: Boolean = false)

object DefaultCatalog {
    private fun c(id: String, name: String, kind: String, icon: String, color: String) = Category(id, name, kind, icon, color)

    val categories = listOf(
        c("cat-groceries", "Groceries", "EXPENSE", "shopping_cart", "#16A34A"),
        c("cat-food", "Food & Restaurants", "EXPENSE", "restaurant", "#EA580C"),
        c("cat-drinks", "Drinks & Beverages", "EXPENSE", "local_drink", "#0891B2"),
        c("cat-transport", "Transportation", "EXPENSE", "directions_bus", "#2563EB"),
        c("cat-fuel", "Fuel", "EXPENSE", "local_gas_station", "#475569"),
        c("cat-shopping", "Shopping", "EXPENSE", "shopping_bag", "#DB2777"),
        c("cat-clothing", "Clothing", "EXPENSE", "checkroom", "#9333EA"),
        c("cat-household", "Household", "EXPENSE", "home", "#CA8A04"),
        c("cat-rent", "Rent", "EXPENSE", "key", "#B45309"),
        c("cat-utilities", "Utilities", "EXPENSE", "bolt", "#EAB308"),
        c("cat-electricity", "Electricity", "EXPENSE", "electric_bolt", "#F59E0B"),
        c("cat-water", "Water", "EXPENSE", "water_drop", "#0EA5E9"),
        c("cat-internet", "Internet & Phone", "EXPENSE", "wifi", "#6366F1"),
        c("cat-health", "Health", "EXPENSE", "favorite", "#DC2626"),
        c("cat-education", "Education", "EXPENSE", "school", "#7C3AED"),
        c("cat-entertainment", "Entertainment", "EXPENSE", "movie", "#E11D48"),
        c("cat-gaming", "Gaming", "EXPENSE", "sports_esports", "#4F46E5"),
        c("cat-subscriptions", "Subscriptions", "EXPENSE", "autorenew", "#0D9488"),
        c("cat-travel", "Travel", "EXPENSE", "flight", "#0284C7"),
        c("cat-gifts", "Gifts", "EXPENSE", "card_giftcard", "#D946EF"),
        c("cat-family", "Family", "EXPENSE", "family_restroom", "#F97316"),
        c("cat-personal", "Personal Care", "EXPENSE", "spa", "#14B8A6"),
        c("cat-other-expense", "Other Expenses", "EXPENSE", "category", "#64748B"),
        c("cat-salary", "Salary", "INCOME", "payments", "#15803D"),
        c("cat-freelance", "Freelance", "INCOME", "laptop_mac", "#0F766E"),
        c("cat-business", "Business", "INCOME", "storefront", "#1D4ED8"),
        c("cat-gift-income", "Gift", "INCOME", "redeem", "#C026D3"),
        c("cat-allowance", "Allowance", "INCOME", "savings", "#65A30D"),
        c("cat-refund", "Refund", "INCOME", "undo", "#0891B2"),
        c("cat-investment", "Investment Income", "INCOME", "trending_up", "#059669"),
        c("cat-other-income", "Other Income", "INCOME", "category", "#64748B")
    )

    val accounts = listOf(
        Account("acc-cash", "Cash", "CASH"),
        Account("acc-bank", "Bank Account", "BANK"),
        Account("acc-transfer", "Bank Transfer", "BANK_TRANSFER"),
        Account("acc-card", "Debit / Credit Card", "CARD"),
        Account("acc-baridimob", "BaridiMob", "LOCAL"),
        Account("acc-other", "Other", "OTHER")
    )

    const val DEFAULT_EXPENSE_CATEGORY = "cat-other-expense"
    const val DEFAULT_INCOME_CATEGORY = "cat-other-income"
}
