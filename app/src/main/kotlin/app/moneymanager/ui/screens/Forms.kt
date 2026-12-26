package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import app.moneymanager.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.moneymanager.domain.Money
import java.time.LocalDate

@Composable
fun FormDialog(title: String, canSave: Boolean, saveLabel: String = "Save", onDismiss: () -> Unit, onSave: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } },
        confirmButton = { TextButton(enabled = canSave, onClick = onSave) { Text(saveLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AmountField(value: String, onChange: (String) -> Unit, currency: String, label: String = "Amount") {
    OutlinedTextField(
        value, onChange, label = { Text(label) }, suffix = { Text(currency) }, singleLine = true,
        isError = value.isNotBlank() && Money.parse(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun CurrencyChips(selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Money.SUPPORTED.forEach { c -> FilterChip(selected = selected == c, onClick = { onSelect(c) }, label = { Text(c) }) }
    }
}

@Composable
fun DateField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value, onChange, label = { Text("$label (YYYY-MM-DD)") }, singleLine = true,
        isError = value.isNotBlank() && runCatching { LocalDate.parse(value) }.isFailure, modifier = Modifier.fillMaxWidth()
    )
}

fun parseDate(text: String): LocalDate? = text.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

fun categoryIcon(name: String): ImageVector = when (name) {
    "shopping_cart" -> Icons.Outlined.ShoppingCart
    "restaurant" -> Icons.Outlined.Restaurant
    "local_drink" -> Icons.Outlined.LocalDrink
    "directions_bus" -> Icons.Outlined.DirectionsBus
    "directions_car" -> Icons.Outlined.DirectionsCar
    "local_cafe" -> Icons.Outlined.LocalCafe
    "train" -> Icons.Outlined.Train
    "build" -> Icons.Outlined.Build
    "phone_android" -> Icons.Outlined.PhoneAndroid
    "health_and_safety" -> Icons.Outlined.HealthAndSafety
    "medical_services" -> Icons.Outlined.MedicalServices
    "fitness_center" -> Icons.Outlined.FitnessCenter
    "music_note" -> Icons.Outlined.MusicNote
    "child_care" -> Icons.Outlined.ChildCare
    "pets" -> Icons.Outlined.Pets
    "local_gas_station" -> Icons.Outlined.LocalGasStation
    "shopping_bag" -> Icons.Outlined.ShoppingBag
    "checkroom" -> Icons.Outlined.Checkroom
    "home" -> Icons.Outlined.Home
    "key" -> Icons.Outlined.Key
    "bolt" -> Icons.Outlined.Bolt
    "electric_bolt" -> Icons.Outlined.ElectricBolt
    "water_drop" -> Icons.Outlined.WaterDrop
    "wifi" -> Icons.Outlined.Wifi
    "favorite" -> Icons.Outlined.Favorite
    "school" -> Icons.Outlined.School
    "movie" -> Icons.Outlined.Movie
    "sports_esports" -> Icons.Outlined.SportsEsports
    "autorenew" -> Icons.Outlined.Autorenew
    "flight" -> Icons.Outlined.Flight
    "card_giftcard" -> Icons.Outlined.CardGiftcard
    "family_restroom" -> Icons.Outlined.FamilyRestroom
    "spa" -> Icons.Outlined.Spa
    "payments" -> Icons.Outlined.Payments
    "laptop_mac" -> Icons.Outlined.LaptopMac
    "storefront" -> Icons.Outlined.Storefront
    "redeem" -> Icons.Outlined.Redeem
    "savings" -> Icons.Outlined.Savings
    "undo" -> Icons.Outlined.Undo
    "trending_up" -> Icons.Outlined.TrendingUp
    else -> Icons.Outlined.Category
}

fun parseColor(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)

@Composable
fun StatusLabel(text: String, bad: Boolean = false) {
    Pill(text, if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
}

@Composable
fun CategoryIconView(icon: String, colorHex: String, description: String) {
    Icon(categoryIcon(icon), contentDescription = description, tint = parseColor(colorHex))
}
