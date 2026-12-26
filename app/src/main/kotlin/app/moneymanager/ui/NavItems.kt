package app.moneymanager.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet as AccountBalanceWalletFilled
import androidx.compose.material.icons.filled.BarChart as BarChartFilled
import androidx.compose.material.icons.filled.Home as HomeFilled
import androidx.compose.material.icons.filled.MoreHoriz as MoreHorizFilled
import androidx.compose.material.icons.filled.People as PeopleFilled
import androidx.compose.material.icons.filled.Receipt as ReceiptFilled
import androidx.compose.material.icons.filled.Savings as SavingsFilled
import androidx.compose.material.icons.filled.SwapHoriz as SwapHorizFilled
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.ui.graphics.vector.ImageVector

data class NavItem(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

object NavItems {
    val home = NavItem("home", "Home", Icons.Outlined.Home, Icons.Filled.HomeFilled)
    val more = NavItem("more", "More", Icons.Outlined.MoreHoriz, Icons.Filled.MoreHorizFilled)

    val optional = listOf(
        NavItem("transactions", "Activity", Icons.Outlined.Receipt, Icons.Filled.ReceiptFilled),
        NavItem("budgets", "Budgets", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWalletFilled),
        NavItem("goals", "Goals", Icons.Outlined.Savings, Icons.Filled.SavingsFilled),
        NavItem("debts", "Debts", Icons.Outlined.SwapHoriz, Icons.Filled.SwapHorizFilled),
        NavItem("people", "People", Icons.Outlined.People, Icons.Filled.PeopleFilled),
        NavItem("reports", "Reports", Icons.Outlined.BarChart, Icons.Filled.BarChartFilled)
    )

    fun byRoute(route: String): NavItem? = optional.firstOrNull { it.route == route }
}
