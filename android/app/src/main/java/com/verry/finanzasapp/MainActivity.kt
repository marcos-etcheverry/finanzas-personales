package com.verry.finanzasapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.verry.finanzasapp.db.AccountEntity
import com.verry.finanzasapp.db.AppDatabase
import com.verry.finanzasapp.db.CategoryEntity
import com.verry.finanzasapp.db.PendingTransactionEntity
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.CategoryDto
import com.verry.finanzasapp.network.TransactionDto
import com.verry.finanzasapp.network.NetworkModule
import com.verry.finanzasapp.network.TransactionRequest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.time.LocalDate
import com.verry.finanzasapp.ui.components.OperationTypeSelector
import com.verry.finanzasapp.ui.components.ExpenseIncomeForm
import com.verry.finanzasapp.ui.components.TransferForm
import com.verry.finanzasapp.ui.components.AppHeader
import com.verry.finanzasapp.ui.components.DashboardScreen
import com.verry.finanzasapp.ui.components.CardsScreen
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.verry.finanzasapp.db.LocalCreditCardDetailEntity
import com.verry.finanzasapp.ui.components.AccountsScreen
import com.verry.finanzasapp.ui.components.CardDetailScreen
import com.verry.finanzasapp.ui.components.SettingsScreen
import com.verry.finanzasapp.ui.components.AccountDetailScreen
import com.verry.finanzasapp.ui.components.TransactionDetailScreen
import com.verry.finanzasapp.db.LocalTransactionEntity
import com.verry.finanzasapp.db.LocalCreditCardProjectionEntity
import com.verry.finanzasapp.network.SettleRequest
import com.verry.finanzasapp.network.SettleResponse

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.getDatabase(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF3B82F6),
                    onPrimary = Color.White,
                    background = Color(0xFF090D16),
                    onBackground = Color(0xFFF1F5F9),
                    surface = Color(0xFF131B2E),
                    onSurface = Color(0xFFF1F5F9),
                    surfaceVariant = Color(0xFF131B2E),
                    onSurfaceVariant = Color(0xFF94A3B8)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(db)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(db: AppDatabase) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isPrivacyActive by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf("dashboard") }

    var selectedAccountDetailFromDashboard by remember { mutableStateOf<AccountDto?>(null) }
    var selectedTransactionDetailType by remember { mutableStateOf<String?>(null) }

    val database = AppDatabase.getDatabase(context)
    val pendingDao = db.pendingTransactionDao()
    val accountDao = db.accountDao()
    val categoryDao = db.categoryDao()
    val transactionDao = database.transactionDao()
    val creditCardDao = database.creditCardDao()

    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val todayStr = sdf.format(Date())

    var accountsList by remember { mutableStateOf<List<AccountDto>>(emptyList()) }
    var categoriesList by remember { mutableStateOf<List<CategoryDto>>(emptyList()) }
    var transactionsList by remember { mutableStateOf<List<TransactionDto>>(emptyList()) }
    var selectedPeriod by remember { mutableStateOf("month") }
    var selectedCurrency by remember { mutableStateOf("ARS") }

    var operationMode by remember { mutableStateOf("EXPENSE") }

    var selectedAccount by remember { mutableStateOf<AccountDto?>(null) }
    var selectedMainCategory by remember { mutableStateOf<CategoryDto?>(null) }
    var selectedSubCategory by remember { mutableStateOf<CategoryDto?>(null) }
    var tagText by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedInstallments by remember { mutableStateOf(1) }

    var sourceAccount by remember { mutableStateOf<AccountDto?>(null) }
    var targetAccount by remember { mutableStateOf<AccountDto?>(null) }
    var transferAmountText by remember { mutableStateOf("") }

    var commentText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf(todayStr) }
    var pendingCount by remember { mutableStateOf(0) }
    var statusText by remember { mutableStateOf("Listo para registrar movimientos") }
    var isLoading by remember { mutableStateOf(false) }

    val isCreditCardSelected = selectedAccount?.type?.lowercase() == "credit_card" || selectedAccount?.type?.lowercase() == "tarjeta"

    val cashAccounts = accountsList.filter {
        val t = it.type?.lowercase() ?: ""
        t != "credit_card" && t != "tarjeta"
    }

    val creditCardsList = accountsList.filter {
        val t = it.type?.lowercase() ?: ""
        t == "credit_card" || t == "tarjeta"
    }

    val targetType = if (operationMode == "EXPENSE") "expense" else "income"
    val categoriesByMode = categoriesList.filter { (it.type ?: "expense") == targetType }

    val mainCategories = categoriesByMode.filter { it.parent_uid.isNullOrBlank() }
    val subCategories = categoriesByMode.filter { it.parent_uid == selectedMainCategory?.uid }
    var selectedCardDetail by remember { mutableStateOf<AccountDto?>(null) }

    val availableCurrencies = accountsList.map { it.currencyCode ?: it.currency ?: "ARS" }.distinct()
    var selectedAccountForDetail by remember { mutableStateOf<AccountDto?>(null) }
    LaunchedEffect(operationMode) {
        selectedMainCategory = null
        selectedSubCategory = null
    }

    fun refreshPendingCount() {
        scope.launch {
            pendingCount = pendingDao.getPendingCount()
        }
    }


    fun resetForm() {
        amountText = ""
        commentText = ""
        tagText = ""
        dateText = todayStr
        selectedMainCategory = null
        selectedSubCategory = null
        sourceAccount = null
        targetAccount = null
        transferAmountText = ""
    }

    fun loadData() {
        scope.launch {
            isLoading = true

            try {
                accountsList = accountDao.getLocalAccounts().map { localAcc ->
                    AccountDto(
                        id = localAcc.uid,
                        uid = localAcc.uid,
                        name = localAcc.name,
                        title = localAcc.title,
                        type = localAcc.type ?: "cash",
                        currency = localAcc.currency,
                        currencyCode = localAcc.currencyCode,
                        balance = localAcc.balance,
                        closing_day = localAcc.closing_day,
                        due_day = localAcc.due_day
                    )
                }

                categoriesList = categoryDao.getLocalCategories().map { localCat ->
                    CategoryDto(
                        uid = localCat.uid,
                        title = localCat.title ?: "Sin categoría",
                        parent_uid = localCat.parentUid,
                        type = localCat.type ?: "expense",
                        icon = localCat.icon
                    )
                }

                transactionsList = transactionDao.getLocalTransactions().map { localTx ->
                    TransactionDto(
                        uid = localTx.uid,
                        type = localTx.type,
                        accountUid = localTx.accountUid,
                        categoryUid = localTx.categoryUid,
                        tag = localTx.tag,
                        amount = localTx.amount,
                        date = localTx.date,
                        comment = localTx.comment,
                        accountTitle = localTx.accountTitle,
                        categoryTitle = localTx.categoryTitle
                    )
                }
                statusText = "Modo Local (Datos en caché)"
            } catch (e: Exception) {
                android.util.Log.e("FINANZAS_DEBUG", "Error cargando caché local: ${e.message}")
            }

            try {
                val apiService = NetworkModule.provideApiService(context)

                val pendingList = pendingDao.getPendingTransactions()
                for (pending in pendingList) {
                    try {
                        if (pending.type.uppercase() == "PAY_CREDIT_CARD") {
                            // Sincronizar pago de resumen con el backend (usa targetAccountUid como card_uid y comment como month)
                            val cardUid = pending.targetAccountUid ?: pending.accountUid
                            val monthStr = pending.comment ?: ""

                            if (cardUid.isNotBlank() && monthStr.isNotBlank()) {
                                apiService.settleCreditCard(SettleRequest(month = monthStr, card_uid = cardUid))
                            }
                        } else if (pending.type.uppercase() != "TRANSFER") {
                            val req = TransactionRequest(
                                type = pending.type,
                                account_uid = pending.accountUid,
                                category_uid = pending.categoryUid,
                                tag = pending.tag,
                                amount = pending.amount,
                                comment = pending.comment,
                                date = pending.date ?: todayStr,
                                installments = pending.installments
                            )
                            apiService.createTransaction(req)
                        }
                        pendingDao.deleteTransaction(pending.id)
                    } catch (e: Exception) {
                        android.util.Log.e("FINANZAS_DEBUG", "Fallo al sincronizar pendiente: ${e.message}")
                    }
                }
                refreshPendingCount()

                val remoteAccounts = apiService.getAccounts()
                accountDao.saveAccounts(remoteAccounts.map { it ->
                    AccountEntity(
                        uid = it.uid,
                        title = it.title,
                        name = it.name,
                        type = it.type,
                        currency = it.currency,
                        currencyCode = it.currencyCode,
                        balance = it.balance,
                        closing_day = it.closing_day,
                        due_day = it.due_day
                    )
                })
                accountsList = remoteAccounts

                val remoteCategories = apiService.getCategories()
                categoryDao.clearCategories()
                categoryDao.saveCategories(remoteCategories.map {
                    CategoryEntity(uid = it.uid, title = it.title ?: "Sin título", parentUid = it.parent_uid, type = it.type ?: "expense", icon = it.icon)
                })
                categoriesList = remoteCategories

                val remoteTransactions = apiService.getTransactions()
                transactionDao.clearTransactions()
                transactionDao.saveTransactions(remoteTransactions.map { tx ->
                    LocalTransactionEntity(uid = tx.uid, type = tx.type, accountUid = tx.accountUid, categoryUid = tx.categoryUid, tag = tx.tag, amount = tx.amount ?: 0.0, date = tx.date, comment = tx.comment, accountTitle = tx.accountTitle, categoryTitle = tx.categoryTitle)
                })
                transactionsList = remoteTransactions

                statusText = "Sincronizado con PC"
            } catch (e: Exception) {
                android.util.Log.e("FINANZAS_DEBUG", "Backend desconectado, operando offline: ${e.message}")
                statusText = "Modo Offline"
            } finally {
                if (selectedAccount == null && accountsList.isNotEmpty()) {
                    selectedAccount = accountsList.first()
                }
                isLoading = false
                refreshPendingCount()
            }
        }
    }

    LaunchedEffect(currentTab) {
        if (currentTab == "cards") {
            loadData()
        }
    }
    LaunchedEffect(Unit) {
        loadData()
    }
    fun payCardStatement(
        sourceAcc: AccountDto,
        cardAcc: AccountDto,
        monthStr: String,
        totalAmountToPay: Double
    ) {
        scope.launch {
            isLoading = true
            try {
                // 1. Guardar encolado en pendientes para sincronización posterior
                pendingDao.insertTransaction(
                    PendingTransactionEntity(
                        type = "PAY_CREDIT_CARD",
                        accountUid = sourceAcc.uid,        // Cuenta pagadora (origen)
                        targetAccountUid = cardAcc.uid,    // Tarjeta de crédito (destino)
                        amount = totalAmountToPay,
                        comment = monthStr,                 // Guardamos el mes "YYYY-MM" en el campo comment
                        date = todayStr
                    )
                )

                // 2. Descontar el dinero localmente de la cuenta pagadora
                val newSourceBalance = sourceAcc.balance - totalAmountToPay
                accountsList = accountsList.map { a ->
                    if (a.uid == sourceAcc.uid) a.copy(balance = newSourceBalance) else a
                }
                accountDao.saveAccounts(
                    accountsList.map { a ->
                        AccountEntity(
                            uid = a.uid,
                            title = a.title ?: a.name ?: "Cuenta",
                            currencyCode = a.currencyCode ?: a.currency ?: "ARS",
                            balance = a.balance,
                            type = a.type ?: "cash",
                            closing_day = a.closing_day,
                            due_day = a.due_day
                        )
                    }
                )

                // 3. Marcar las cuotas locales en Room como 'paid'
                creditCardDao.markInstallmentsAsPaid(cardUid = cardAcc.uid, month = monthStr)

                // 4. Registrar la transacción visible de salida en la cuenta pagadora
                val txUid = "local_pay_cc_${System.currentTimeMillis()}"
                transactionDao.saveTransactions(
                    listOf(
                        LocalTransactionEntity(
                            uid = txUid,
                            type = "EXPENSE",
                            accountUid = sourceAcc.uid,
                            categoryUid = null,
                            tag = "Pago Tarjeta",
                            amount = totalAmountToPay,
                            date = todayStr,
                            comment = "Pago Resumen ${cardAcc.title ?: cardAcc.name} ($monthStr)",
                            accountTitle = sourceAcc.title ?: sourceAcc.name,
                            categoryTitle = "Tarjeta de Crédito"
                        )
                    )
                )

                statusText = "¡Resumen $monthStr pagado localmente!"
                refreshPendingCount()

            } catch (e: Exception) {
                android.util.Log.e("FINANZAS_DEBUG", "Error al pagar resumen offline: ${e.message}", e)
                statusText = "Error local: ${e.message}"
            } finally {
                isLoading = false
            }

            // 5. Intentar sincronización con la API si estamos online
            scope.launch {
                try {
                    val apiService = NetworkModule.provideApiService(context)
                    apiService.settleCreditCard(
                        SettleRequest(month = monthStr, card_uid = cardAcc.uid)
                    )
                    // Si la sincronización tuvo éxito, quitamos la transacción de pendientes
                    loadData()
                } catch (e: Exception) {
                    android.util.Log.d("FINANZAS_DEBUG", "Pago de resumen guardado offline. Pendiente de sync: ${e.message}")
                }
            }
        }
    }
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        topBar = {
            AppHeader(
                isPrivacyActive = isPrivacyActive,
                onTogglePrivacy = { isPrivacyActive = !isPrivacyActive },
                syncStatusText = if (isLoading) "Syncing..." else "Sync OK",
                onSyncClick = { loadData() }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF131B2E),
                tonalElevation = 8.dp
            ) {
                val items = listOf(
                    Triple("dashboard", "Inicio", Icons.Rounded.Home),
                    Triple("transactions", "Movs", Icons.Rounded.ReceiptLong),
                    Triple("cards", "Tarjetas", Icons.Rounded.CreditCard),
                    Triple("accounts", "Cuentas", Icons.Rounded.AccountBalance),
                    Triple("analytics", "Análisis", Icons.Rounded.BarChart),
                    Triple("settings", "Ajustes", Icons.Rounded.Settings)
                )
                items.forEach { (tabKey, title, icon) ->
                    val isSelected = currentTab == tabKey
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { currentTab = tabKey },
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = title,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        label = {
                            Text(
                                text = title,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF3B82F6),
                            unselectedIconColor = Color(0xFF94A3B8),
                            selectedTextColor = Color(0xFF3B82F6),
                            unselectedTextColor = Color(0xFF94A3B8),
                            indicatorColor = Color(0xFF1E293B)
                        )
                    )
                }
            }
        },
        containerColor = Color(0xFF090D16)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                "dashboard" -> {
                    if (selectedAccountDetailFromDashboard != null) {
                        AccountDetailScreen(
                            account = selectedAccountDetailFromDashboard!!,
                            transactionsList = transactionsList,
                            onBackClick = { selectedAccountDetailFromDashboard = null },
                            isPrivacyActive = isPrivacyActive,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (selectedTransactionDetailType != null) {
                        val isInc = selectedTransactionDetailType == "INCOME"
                        val titleText = if (isInc) "Detalle de Ingresos" else "Detalle de Gastos"

                        val currencyAccounts = accountsList.filter {
                            (it.currencyCode ?: it.currency ?: "ARS").uppercase() == selectedCurrency.uppercase()
                        }
                        val currencyAccountUids = currencyAccounts.map { it.uid }

                        val currentDate = LocalDate.now()
                        val periodFilteredTransactions = transactionsList.filter { tx ->
                            try {
                                val matchesCurrency = currencyAccountUids.contains(tx.accountUid)
                                if (!matchesCurrency) return@filter false

                                val rawDate = tx.date ?: todayStr
                                val parts = rawDate.split("-")
                                val txDate = if (parts.size == 3) {
                                    LocalDate.of(parts[0].toInt(), parts[1].padStart(2, '0').toInt(), parts[2].padStart(2, '0').toInt())
                                } else {
                                    LocalDate.now()
                                }

                                val matchesPeriod = when (selectedPeriod) {
                                    "week" -> {
                                        val startOfWeek = currentDate.with(java.time.DayOfWeek.MONDAY)
                                        val endOfWeek = currentDate.with(java.time.DayOfWeek.SUNDAY)
                                        !txDate.isBefore(startOfWeek) && !txDate.isAfter(endOfWeek)
                                    }
                                    "month" -> txDate.year == currentDate.year && txDate.month == currentDate.month
                                    "year" -> txDate.year == currentDate.year
                                    else -> true
                                }
                                matchesPeriod && tx.type.uppercase() == selectedTransactionDetailType
                            } catch (e: Exception) {
                                false
                            }
                        }

                        val totalSum = periodFilteredTransactions.sumOf { it.amount ?: 0.0 }

                        TransactionDetailScreen(
                            title = titleText,
                            transactions = periodFilteredTransactions,
                            totalAmount = totalSum,
                            onBackClick = { selectedTransactionDetailType = null },
                            isPrivacyActive = isPrivacyActive,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val currencyAccounts = accountsList.filter {
                            (it.currencyCode ?: it.currency ?: "ARS").uppercase() == selectedCurrency.uppercase()
                        }
                        val currencyAccountUids = currencyAccounts.map { it.uid }

                        val currentDate = LocalDate.now()
                        val filteredTransactions = transactionsList.filter { tx ->
                            try {
                                val matchesCurrency = currencyAccountUids.contains(tx.accountUid)
                                if (!matchesCurrency) return@filter false

                                val rawDate = tx.date ?: todayStr
                                val parts = rawDate.split("-")
                                val txDate = if (parts.size == 3) {
                                    LocalDate.of(parts[0].toInt(), parts[1].padStart(2, '0').toInt(), parts[2].padStart(2, '0').toInt())
                                } else {
                                    LocalDate.now()
                                }

                                when (selectedPeriod) {
                                    "week" -> {
                                        val startOfWeek = currentDate.with(java.time.DayOfWeek.MONDAY)
                                        val endOfWeek = currentDate.with(java.time.DayOfWeek.SUNDAY)
                                        !txDate.isBefore(startOfWeek) && !txDate.isAfter(endOfWeek)
                                    }
                                    "month" -> txDate.year == currentDate.year && txDate.month == currentDate.month
                                    "year" -> txDate.year == currentDate.year
                                    else -> true
                                }
                            } catch (e: Exception) {
                                false
                            }
                        }

                        val calculatedIncome = filteredTransactions.filter { it.type.uppercase() == "INCOME" }.sumOf { it.amount ?: 0.0 }
                        val calculatedExpense = filteredTransactions.filter { it.type.uppercase() == "EXPENSE" }.sumOf { it.amount ?: 0.0 }
                        val calculatedNetWorth = currencyAccounts.sumOf { it.balance }

                        DashboardScreen(
                            accountsList = accountsList,
                            netWorth = calculatedNetWorth,
                            totalIncome = calculatedIncome,
                            totalExpense = calculatedExpense,
                            selectedPeriod = selectedPeriod,
                            onPeriodSelected = { selectedPeriod = it },
                            selectedCurrency = selectedCurrency,
                            availableCurrencies = availableCurrencies,
                            onCurrencySelected = { selectedCurrency = it },
                            onAccountSelected = { selectedAccountDetailFromDashboard = it },
                            onIncomeClick = { selectedTransactionDetailType = "INCOME" },
                            onExpenseClick = { selectedTransactionDetailType = "EXPENSE" },
                            isPrivacyActive = isPrivacyActive,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                "transactions" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OperationTypeSelector(
                            selectedMode = operationMode,
                            onModeSelected = { operationMode = it }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF232F48))
                        ) {
                            if (operationMode == "EXPENSE" || operationMode == "INCOME") {
                                ExpenseIncomeForm(
                                    operationMode = operationMode,
                                    accountsList = accountsList,
                                    selectedAccount = selectedAccount,
                                    onAccountSelected = { selectedAccount = it },
                                    isCreditCardSelected = isCreditCardSelected,
                                    selectedInstallments = selectedInstallments,
                                    onInstallmentsSelected = { selectedInstallments = it },
                                    mainCategories = mainCategories,
                                    selectedMainCategory = selectedMainCategory,
                                    onMainCategorySelected = { selectedMainCategory = it },
                                    subCategories = subCategories,
                                    selectedSubCategory = selectedSubCategory,
                                    onSubCategorySelected = { selectedSubCategory = it },
                                    amountText = amountText,
                                    onAmountChange = { amountText = it },
                                    dateText = dateText,
                                    onDateChange = { dateText = it },
                                    tagText = tagText,
                                    onTagChange = { tagText = it },
                                    commentText = commentText,
                                    onCommentChange = { commentText = it },
                                    isLoading = isLoading,
                                    onSubmit = {
                                        val acc = selectedAccount
                                        val amount = amountText.toDoubleOrNull()
                                        val categoryUidToSend = selectedSubCategory?.uid ?: selectedMainCategory?.uid
                                        val targetDate = dateText.ifBlank { todayStr }

                                        if (acc == null || amount == null || amount <= 0) {
                                            statusText = "Verificá la cuenta y el monto."
                                        } else {
                                            scope.launch {
                                                isLoading = true
                                                val isCard = acc.type?.lowercase() == "credit_card" || acc.type?.lowercase() == "tarjeta"
                                                val currentInstallmentsCount = if (isCard) selectedInstallments else 1

                                                try {
                                                    pendingDao.insertTransaction(
                                                        PendingTransactionEntity(
                                                            type = operationMode,
                                                            accountUid = acc.uid,
                                                            categoryUid = categoryUidToSend,
                                                            tag = tagText.ifBlank { null },
                                                            amount = amount,
                                                            comment = commentText.ifBlank { null },
                                                            date = targetDate,
                                                            installments = currentInstallmentsCount
                                                        )
                                                    )

                                                    val newTxUid = "local_${System.currentTimeMillis()}"
                                                    transactionDao.saveTransactions(
                                                        listOf(
                                                            LocalTransactionEntity(
                                                                uid = newTxUid,
                                                                type = operationMode,
                                                                accountUid = acc.uid,
                                                                categoryUid = categoryUidToSend,
                                                                tag = tagText.ifBlank { null },
                                                                amount = amount,
                                                                date = targetDate,
                                                                comment = commentText.ifBlank { null },
                                                                accountTitle = acc.title ?: acc.name,
                                                                categoryTitle = selectedSubCategory?.title ?: selectedMainCategory?.title ?: "General"
                                                            )
                                                        )
                                                    )

                                                    transactionsList = transactionDao.getLocalTransactions().map { localTx ->
                                                        TransactionDto(
                                                            uid = localTx.uid,
                                                            type = localTx.type,
                                                            accountUid = localTx.accountUid,
                                                            categoryUid = localTx.categoryUid,
                                                            tag = localTx.tag,
                                                            amount = localTx.amount,
                                                            date = localTx.date,
                                                            comment = localTx.comment,
                                                            accountTitle = localTx.accountTitle,
                                                            categoryTitle = localTx.categoryTitle
                                                        )
                                                    }

                                                    val currentBalance = acc.balance
                                                    val updatedBalance = if (operationMode == "INCOME") currentBalance + amount else currentBalance - amount

                                                    accountDao.saveAccounts(
                                                        accountsList.map { a ->
                                                            val b = if (a.uid == acc.uid) updatedBalance else a.balance
                                                            AccountEntity(
                                                                uid = a.uid,
                                                                title = a.title ?: a.name ?: "Cuenta",
                                                                currencyCode = a.currencyCode ?: a.currency ?: "ARS",
                                                                balance = b,
                                                                type = a.type ?: "cash",
                                                                closing_day = a.closing_day,
                                                                due_day = a.due_day
                                                            )
                                                        }
                                                    )

                                                    accountsList = accountsList.map { a ->
                                                        if (a.uid == acc.uid) a.copy(balance = updatedBalance) else a
                                                    }

                                                    statusText = "¡Guardado localmente y reflejado en saldo!"
                                                    resetForm()
                                                    refreshPendingCount()

                                                } catch (e: Exception) {
                                                    android.util.Log.e("FINANZAS_DEBUG", "Error crítico guardando localmente: ${e.message}", e)
                                                    statusText = "Error local: ${e.message}"
                                                } finally {
                                                    isLoading = false
                                                }

                                                scope.launch {
                                                    try {
                                                        val apiService = NetworkModule.provideApiService(context)

                                                        if (isCard) {
                                                            val baseAmount = amount / currentInstallmentsCount
                                                            val purchaseTxId = "tx_${System.currentTimeMillis()}"

                                                            for (i in 1..currentInstallmentsCount) {
                                                                val targetMonthDate = LocalDate.now().plusMonths((i - 1).toLong())
                                                                val monthStr = targetMonthDate.toString().take(7)

                                                                val existingProjections = creditCardDao.getLocalProjections()
                                                                val currentProj = existingProjections.find { it.cardUid == acc.uid && it.month == monthStr }

                                                                val newExpense = (currentProj?.totalExpense ?: 0.0) + baseAmount
                                                                val newNet = newExpense - (currentProj?.totalIncome ?: 0.0)

                                                                creditCardDao.saveProjections(
                                                                    listOf(
                                                                        LocalCreditCardProjectionEntity(
                                                                            id = "${acc.uid}_${monthStr}_$i",
                                                                            cardUid = acc.uid,
                                                                            cardTitle = acc.title ?: acc.name ?: "Tarjeta",
                                                                            month = monthStr,
                                                                            totalExpense = newExpense,
                                                                            totalIncome = currentProj?.totalIncome ?: 0.0,
                                                                            netTotal = newNet
                                                                        )
                                                                    )
                                                                )

                                                                creditCardDao.saveDetails(
                                                                    listOf(
                                                                        LocalCreditCardDetailEntity(
                                                                            //id = "local_card_${System.currentTimeMillis()}_$i",
                                                                            id = "${purchaseTxId}_installment_$i",
                                                                            cardUid = acc.uid,
                                                                            month = monthStr,
                                                                            installmentNumber = i,
                                                                            totalInstallments = currentInstallmentsCount,
                                                                            amount = baseAmount,
                                                                            dueDate = targetDate,
                                                                            status = "pending",
                                                                            purchaseDate = targetDate,
                                                                            description = "${commentText.ifBlank { "Compra con Tarjeta" }} (Cuota $i/$selectedInstallments)",
                                                                            tagTitle = tagText.ifBlank { null },
                                                                            subcategoryTitle = selectedSubCategory?.title,
                                                                            parentCategoryTitle = selectedMainCategory?.title ?: "Tarjeta",
                                                                            itemType = "expense"
                                                                        )
                                                                    )
                                                                )
                                                            }
                                                        }

                                                        val req = TransactionRequest(
                                                            type = operationMode,
                                                            account_uid = acc.uid,
                                                            category_uid = categoryUidToSend,
                                                            tag = tagText.ifBlank { null },
                                                            amount = amount,
                                                            comment = commentText.ifBlank { null },
                                                            date = targetDate,
                                                            installments = currentInstallmentsCount
                                                        )

                                                        apiService.createTransaction(req)

                                                        val updatedLocalBalance = if (operationMode == "INCOME") acc.balance + amount else acc.balance - amount

                                                        loadData()

                                                        // CORRECCIÓN CLAVE DE SALDO DE TARJETA TRAS RECARGA ONLINE:
                                                        if (isCard) {
                                                            accountsList = accountsList.map { a ->
                                                                if (a.uid == acc.uid && (a.balance == 0.0 || a.balance != updatedLocalBalance)) {
                                                                    a.copy(balance = updatedLocalBalance)
                                                                } else {
                                                                    a
                                                                }
                                                            }
                                                            accountDao.saveAccounts(
                                                                accountsList.map { a ->
                                                                    AccountEntity(
                                                                        uid = a.uid,
                                                                        title = a.title ?: a.name ?: "Cuenta",
                                                                        currencyCode = a.currencyCode ?: a.currency ?: "ARS",
                                                                        balance = a.balance,
                                                                        type = a.type ?: "cash",
                                                                        closing_day = a.closing_day,
                                                                        due_day = a.due_day
                                                                    )
                                                                }
                                                            )
                                                        }

                                                    } catch (e: Exception) {
                                                        android.util.Log.d("FINANZAS_DEBUG", "Backend offline o inaccesible: ${e.message}")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            } else {
                                TransferForm(
                                    cashAccounts = cashAccounts,
                                    sourceAccount = sourceAccount,
                                    onSourceSelected = { sourceAccount = it },
                                    targetAccount = targetAccount,
                                    onTargetSelected = { targetAccount = it },
                                    transferAmountText = transferAmountText,
                                    onAmountChange = { transferAmountText = it },
                                    dateText = dateText,
                                    onDateChange = { dateText = it },
                                    commentText = commentText,
                                    onCommentChange = { commentText = it },
                                    isLoading = isLoading,
                                    onSubmit = {
                                        val src = sourceAccount
                                        val tgt = targetAccount
                                        val amount = transferAmountText.toDoubleOrNull()
                                        val targetDate = dateText.ifBlank { todayStr }

                                        if (src == null || tgt == null) {
                                            statusText = "Seleccioná cuenta origen y destino."
                                        } else if (src.uid == tgt.uid) {
                                            statusText = "Origen y destino no pueden ser iguales."
                                        } else if (amount == null || amount <= 0) {
                                            statusText = "Ingresá un monto válido."
                                        } else {
                                            scope.launch {
                                                isLoading = true
                                                try {
                                                    // 1. Guardar pendiente en la cola offline
                                                    pendingDao.insertTransaction(
                                                        PendingTransactionEntity(
                                                            type = "TRANSFER",
                                                            accountUid = src.uid,
                                                            targetAccountUid = tgt.uid,
                                                            amount = amount,
                                                            comment = commentText.ifBlank { null },
                                                            date = targetDate
                                                        )
                                                    )

                                                    val newSrcBalance = src.balance - amount
                                                    val newTgtBalance = tgt.balance + amount

                                                    // Actualizar saldos en memoria
                                                    accountsList = accountsList.map { a ->
                                                        when (a.uid) {
                                                            src.uid -> a.copy(balance = newSrcBalance)
                                                            tgt.uid -> a.copy(balance = newTgtBalance)
                                                            else -> a
                                                        }
                                                    }

                                                    // Guardar cuentas actualizadas en Room
                                                    accountDao.saveAccounts(
                                                        accountsList.map { a ->
                                                            AccountEntity(
                                                                uid = a.uid,
                                                                title = a.title ?: a.name ?: "Cuenta",
                                                                currencyCode = a.currencyCode ?: a.currency ?: "ARS",
                                                                balance = a.balance,
                                                                type = a.type ?: "cash",
                                                                closing_day = a.closing_day,
                                                                due_day = a.due_day
                                                            )
                                                        }
                                                    )

                                                    // 2. Registrar el movimiento en la cuenta SALIENTE (Origen)
                                                    val baseId = System.currentTimeMillis()
                                                    val outTxUid = "local_transfer_out_$baseId"
                                                    val inTxUid = "local_transfer_in_$baseId"

                                                    transactionDao.saveTransactions(
                                                        listOf(
                                                            LocalTransactionEntity(
                                                                uid = outTxUid,
                                                                type = "TRANSFER",
                                                                accountUid = src.uid,
                                                                categoryUid = null,
                                                                tag = null,
                                                                amount = amount,
                                                                date = targetDate,
                                                                comment = commentText.ifBlank { null } ?: "Transferencia a ${tgt.title ?: tgt.name}",
                                                                accountTitle = src.title ?: src.name,
                                                                categoryTitle = "Transferencia"
                                                            ),
                                                            // Registrar el movimiento en la cuenta ENTRANTE (Destino)
                                                            LocalTransactionEntity(
                                                                uid = inTxUid,
                                                                type = "TRANSFER",
                                                                accountUid = tgt.uid,
                                                                categoryUid = null,
                                                                tag = null,
                                                                amount = amount,
                                                                date = targetDate,
                                                                comment = commentText.ifBlank { null } ?: "Transferencia desde ${src.title ?: src.name}",
                                                                accountTitle = tgt.title ?: tgt.name,
                                                                categoryTitle = "Transferencia"
                                                            )
                                                        )
                                                    )

                                                    // Refrescar la lista de transacciones en memoria
                                                    transactionsList = transactionDao.getLocalTransactions().map { localTx ->
                                                        TransactionDto(
                                                            uid = localTx.uid,
                                                            type = localTx.type,
                                                            accountUid = localTx.accountUid,
                                                            categoryUid = localTx.categoryUid,
                                                            tag = localTx.tag,
                                                            amount = localTx.amount,
                                                            date = localTx.date,
                                                            comment = localTx.comment,
                                                            accountTitle = localTx.accountTitle,
                                                            categoryTitle = localTx.categoryTitle
                                                        )
                                                    }

                                                    statusText = "¡Transferencia local registrada con éxito en ambas cuentas!"
                                                    resetForm()
                                                    refreshPendingCount()

                                                } catch (e: Exception) {
                                                    android.util.Log.e("FINANZAS_DEBUG", "Error en transferencia local: ${e.message}", e)
                                                    statusText = "Error local: ${e.message}"
                                                } finally {
                                                    isLoading = false
                                                }

                                                // Sincronización diferida con el backend si está disponible
                                                scope.launch {
                                                    try {
                                                        val apiService = NetworkModule.provideApiService(context)
                                                        val transferReq = com.verry.finanzasapp.network.TransferRequest(
                                                            fromAccountUid = src.uid,
                                                            toAccountUid = tgt.uid,
                                                            fromAmount = amount,
                                                            toAmount = amount,
                                                            comment = commentText.ifBlank { null },
                                                            date = targetDate
                                                        )
                                                        apiService.createTransfer(transferReq)
                                                        loadData()
                                                    } catch (e: Exception) {
                                                        android.util.Log.d("FINANZAS_DEBUG", "Sincronización de transferencia diferida: ${e.message}")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                "cards" -> {
                    if (selectedCardDetail != null) {
                        CardDetailScreen(
                            card = selectedCardDetail!!,
                            onBackClick = { selectedCardDetail = null },
                            isPrivacyActive = isPrivacyActive,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CardsScreen(
                            cardsList = creditCardsList,
                            onCardClick = { selectedCardDetail = it },
                            isPrivacyActive = isPrivacyActive,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                "accounts" -> {
                if (selectedAccountForDetail != null) {
                    AccountDetailScreen(
                        account = selectedAccountForDetail!!,
                        transactionsList = transactionsList, // Única y correcta referencia
                        onBackClick = { selectedAccountForDetail = null },
                        isPrivacyActive = isPrivacyActive,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AccountsScreen(
                        accountsList = accountsList,
                        categoriesList = categoriesList,
                        isPrivacyActive = isPrivacyActive,
                        modifier = Modifier.fillMaxSize(),
                        onAccountClick = { clickedAccount ->
                            selectedAccountForDetail = clickedAccount
                        }
                    )
                }
            }

                "settings" -> {
                    SettingsScreen(modifier = Modifier.fillMaxSize())
                }
                else -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(text = "Sección $currentTab en desarrollo...", color = Color(0xFF94A3B8))
                    }
                }
            }
        }
    }
}