package app.moneymanager.ui.kit

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import app.moneymanager.R
import app.moneymanager.data.CategoryEntity
import app.moneymanager.domain.Money
import java.math.BigDecimal

class MoneyDisplay(val base: String, val hidden: Boolean)

val LocalMoney = compositionLocalOf { MoneyDisplay("DZD", false) }

private const val LTR = "\u200E"
const val HIDDEN = "••••"

fun TextStyle.fit(text: String, chars: Int): TextStyle {
    val length = text.count { it != '\u200E' }
    return if (length <= chars) this else copy(fontSize = fontSize * (chars.toFloat() / length))
}

@Composable
@ReadOnlyComposable
fun shortMoney(amount: BigDecimal, currency: String): String {
    val display = LocalMoney.current
    return when {
        display.hidden -> HIDDEN
        currency == display.base -> LTR + (if (amount.signum() < 0) "−" else "") + Money.number(amount.abs())
        else -> fullMoney(amount, currency)
    }
}

@Composable
@ReadOnlyComposable
fun fullMoney(amount: BigDecimal, currency: String): String =
    if (LocalMoney.current.hidden) HIDDEN else LTR + (if (amount.signum() < 0) "−" else "") + Money.format(amount.abs(), currency)

@Composable
@ReadOnlyComposable
fun signedMoney(amount: BigDecimal, negative: Boolean, currency: String, full: Boolean = false): String {
    val display = LocalMoney.current
    if (display.hidden) return HIDDEN
    val body = if (!full && currency == display.base) Money.number(amount.abs()) else Money.format(amount.abs(), currency)
    return LTR + (if (negative) "−" else "+") + body
}

@DrawableRes
fun categoryIcon(name: String?): Int = when (name) {
    "shopping_cart" -> R.drawable.ic_cart
    "restaurant" -> R.drawable.ic_restaurant
    "local_drink", "local_cafe" -> R.drawable.ic_cafe
    "directions_bus" -> R.drawable.ic_bus
    "directions_car" -> R.drawable.ic_car
    "train" -> R.drawable.ic_train
    "build" -> R.drawable.ic_build
    "phone_android" -> R.drawable.ic_phone_portrait
    "health_and_safety" -> R.drawable.ic_medkit
    "medical_services" -> R.drawable.ic_bandage
    "fitness_center" -> R.drawable.ic_barbell
    "music_note" -> R.drawable.ic_musical_notes
    "child_care" -> R.drawable.ic_happy
    "pets" -> R.drawable.ic_paw
    "local_gas_station" -> R.drawable.ic_speedometer
    "shopping_bag" -> R.drawable.ic_bag_handle
    "checkroom" -> R.drawable.ic_shirt
    "home" -> R.drawable.ic_home
    "key" -> R.drawable.ic_key
    "bolt", "electric_bolt" -> R.drawable.ic_flash
    "water_drop" -> R.drawable.ic_water
    "wifi" -> R.drawable.ic_wifi
    "favorite" -> R.drawable.ic_heart
    "school" -> R.drawable.ic_school
    "movie" -> R.drawable.ic_film
    "sports_esports" -> R.drawable.ic_game_controller
    "autorenew" -> R.drawable.ic_refresh
    "flight" -> R.drawable.ic_airplane
    "card_giftcard", "redeem" -> R.drawable.ic_gift
    "family_restroom" -> R.drawable.ic_people
    "spa" -> R.drawable.ic_flower
    "payments" -> R.drawable.ic_cash
    "laptop_mac" -> R.drawable.ic_laptop
    "storefront" -> R.drawable.ic_storefront
    "savings" -> R.drawable.ic_wallet
    "undo" -> R.drawable.ic_arrow_undo
    "trending_up" -> R.drawable.ic_trending_up
    else -> R.drawable.ic_pricetag
}

fun parseColor(hex: String?): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF7C7C84))

val CategoryEntity.tint: Color get() = parseColor(colorHex)

private val personHues = listOf(Color(0xFFFF9F0A), Color(0xFF4C9BFF), Color(0xFFFF6482), Color(0xFFBF8CFF), Color(0xFF40C8E0), Color(0xFFFFD60A), Color(0xFF30D158))

fun hueFor(key: String): Color = personHues[Math.floorMod(key.hashCode(), personHues.size)]

fun initial(name: String?): String = name?.trim()?.firstOrNull()?.uppercase() ?: "?"
