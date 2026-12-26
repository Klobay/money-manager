package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import app.moneymanager.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.data.CategoryEntity
import app.moneymanager.ui.ManageViewModel
import java.util.UUID

private val palette = listOf("#16A34A", "#EA580C", "#0891B2", "#2563EB", "#DB2777", "#9333EA", "#CA8A04", "#DC2626", "#0D9488", "#64748B")
private val iconChoices = listOf(
    "shopping_cart", "shopping_bag", "storefront", "restaurant", "local_cafe", "local_drink",
    "directions_car", "local_gas_station", "build", "directions_bus", "train", "flight",
    "home", "key", "bolt", "water_drop", "wifi", "phone_android", "laptop_mac",
    "checkroom", "health_and_safety", "medical_services", "fitness_center", "sports_esports",
    "movie", "music_note", "school", "child_care", "pets", "favorite", "spa",
    "card_giftcard", "payments", "savings", "trending_up", "category"
)

@Composable
fun CategoriesScreen(vm: ManageViewModel) {
    val all by vm.categories.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { ActionButton("New category", Icons.Outlined.Add, onClick = { adding = true }) }
        items(all, key = { it.id }) { c ->
            SurfaceCard(contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(categoryIcon(c.icon), parseColor(c.colorHex), description = c.name)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (c.archived) Text("Archived", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { vm.saveCategory(c.copy(sortOrder = (c.sortOrder - 1).coerceAtLeast(0))) }) { Icon(Icons.Outlined.ArrowUpward, contentDescription = "Up") }
                    IconButton(onClick = { vm.saveCategory(c.copy(sortOrder = c.sortOrder + 1)) }) { Icon(Icons.Outlined.ArrowDownward, contentDescription = "Down") }
                    TextButton(onClick = { vm.saveCategory(c.copy(archived = !c.archived)) }) { Text(if (c.archived) "Restore" else "Archive") }
                }
            }
        }
    }
    if (adding) {
        val id = remember { UUID.randomUUID().toString() }
        var name by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf("EXPENSE") }
        var icon by remember { mutableStateOf("category") }
        var color by remember { mutableStateOf(palette.first()) }
        FormDialog("New category", canSave = name.isNotBlank(), onDismiss = { adding = false }, onSave = {
            vm.saveCategory(CategoryEntity(id, name.trim(), kind, icon, color, sortOrder = all.size))
            adding = false
        }) {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(kind == "EXPENSE", { kind = "EXPENSE" }, { Text("Expense") })
                FilterChip(kind == "INCOME", { kind = "INCOME" }, { Text("Income") })
            }
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(iconChoices) { i -> FilterChip(icon == i, { icon = i }, { CategoryIconView(i, color, i) }) }
            }
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(palette) { c -> FilterChip(color == c, { color = c }, { Text("●", color = parseColor(c)) }) }
            }
        }
    }
}
