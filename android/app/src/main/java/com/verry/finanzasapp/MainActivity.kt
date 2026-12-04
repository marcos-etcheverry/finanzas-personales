package com.verry.finanzasapp

import android.os.Bundle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.Alignment
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import kotlinx.coroutines.launch

import com.verry.finanzasapp.data.SyncRepository
import com.verry.finanzasapp.data.LocalSnapshot
import com.verry.finanzasapp.data.toDto
import com.verry.finanzasapp.data.toEntity
import com.verry.finanzasapp.db.AppDatabase
import com.verry.finanzasapp.db.LocalTransactionEntity
import com.verry.finanzasapp.db.LocalCreditCardDetailEntity
import com.verry.finanzasapp.db.LocalCreditCardProjectionEntity
import com.verry.finanzasapp.db.PendingTransactionEntity
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.CategoryDto
import com.verry.finanzasapp.network.ServerConfig
import com.verry.finanzasapp.network.TransactionDto
import com.verry.finanzasapp.ui.components.AccountDetailScreen
import com.verry.finanzasapp.ui.components.AccountsScreen
import com.verry.finanzasapp.ui.components.AppHeader
import com.verry.finanzasapp.ui.components.CardDetailScreen
import com.verry.finanzasapp.ui.components.CardsScreen
import com.verry.finanzasapp.ui.components.CategoryDetailScreen
import com.verry.finanzasapp.ui.components.DashboardScreen
import com.verry.finanzasapp.ui.components.ExpenseIncomeForm
import com.verry.finanzasapp.ui.components.OperationTypeSelector
import com.verry.finanzasapp.ui.components.SettingsScreen
import com.verry.finanzasapp.ui.components.TransactionDetailScreen
import com.verry.finanzasapp.ui.components.TransferForm
import com.verry.finanzasapp.ui.components.MovementsOverviewScreen
import com.verry.finanzasapp.ui.components.FastImages

private fun normalizeCurrency(raw: String?): String {
    val code = (raw ?: "ARS").trim().uppercase()
    return when {
        code.contains("USD") || code.contains("US$") || code.contains("DOL") -> "USD"
        code.contains("EUR") || code.contains("€") -> "EUR"
        else -> "ARS"
    }
}

private fun parseFlexibleDate(raw: String): LocalDate {
    val clean = raw.trim().take(10)
    return runCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yyyy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE) }
        .getOrElse { LocalDate.now() }
}

private fun resolveClosingCycleDate(purchaseDate: LocalDate, closingDay: Int): LocalDate {
    val safeClosingDay = closingDay.coerceIn(1, 28)
    val baseCycle = if (purchaseDate.dayOfMonth <= safeClosingDay) {
        purchaseDate
    } else {
        purchaseDate.plusMonths(1)
    }
    return baseCycle.withDayOfMonth(safeClosingDay)
}

private fun isCardAccount(acc: AccountDto?): Boolean {
    val t = acc?.type?.lowercase() ?: ""
    return t == "credit_card" || t == "tarjeta"
}

// ---- Rutas ----
sealed class Screen(val route: String) {
    object Dashboard     : Screen("dashboard")
    object Transactions  : Screen("transactions")
    object Cards         : Screen("cards")
    object Accounts      : Screen("accounts")
    object Settings      : Screen("settings")
}

// ---- Activity ----
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.getDatabase(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary          = Color(0xFF3B82F6),
                    onPrimary        = Color.White,
                    background       = Color(0xFF090D16),
                    onBackground     = Color(0xFFF1F5F9),
                    surface          = Color(0xFF131B2E),
                    onSurface        = Color(0xFFF1F5F9),
                    surfaceVariant   = Color(0xFF131B2E),
                    onSurfaceVariant = Color(0xFF94A3B8)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color    = MaterialTheme.colorScheme.background
                ) {
                    FinanzasApp(db)
                }
            }
        }
    }
}

// ---- Raíz composable con carga real de datos ----
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanzasApp(db: AppDatabase) {
    val context        = LocalContext.current
    val scope          = rememberCoroutineScope()
    val syncRepository = remember { SyncRepository(db, context.applicationContext) }
    val navController  = rememberNavController()
    var isAddingMovement by remember { mutableStateOf(false) }
    val sdf      = SimpleDateFormat("dd/MM/yy", Locale.getDefault())
    val todayStr = sdf.format(Date())

    // ---- Estado global compartido por todas las pantallas ----
    var accountsList     by remember { mutableStateOf<List<AccountDto>>(emptyList()) }
    var categoriesList   by remember { mutableStateOf<List<CategoryDto>>(emptyList()) }
    var transactionsList by remember { mutableStateOf<List<TransactionDto>>(emptyList()) }
    var pendingCount     by remember { mutableStateOf(0) }
    var isPrivacyActive  by remember { mutableStateOf(false) }
    var isSyncing        by remember { mutableStateOf(false) }
    var syncLabel        by remember { mutableStateOf("Local") }
    var selectedPeriod   by remember { mutableStateOf("month") }
    var selectedCurrency by remember { mutableStateOf("ARS") }

    // Estado del formulario de movimientos
    var operationMode        by remember { mutableStateOf("EXPENSE") }
    var selectedAccount      by remember { mutableStateOf<AccountDto?>(null) }
    var selectedMainCategory by remember { mutableStateOf<CategoryDto?>(null) }
    var selectedSubCategory  by remember { mutableStateOf<CategoryDto?>(null) }
    var amountText           by remember { mutableStateOf("") }
    var tagText              by remember { mutableStateOf("") }
    var commentText          by remember { mutableStateOf("") }
    var selectedInstallments by remember { mutableStateOf(1) }
    var sourceAccount        by remember { mutableStateOf<AccountDto?>(null) }
    var targetAccount        by remember { mutableStateOf<AccountDto?>(null) }
    var transferAmountText   by remember { mutableStateOf("") }
    var exchangeRateText     by remember { mutableStateOf("") }
    var isLoading            by remember { mutableStateOf(false) }

    // Detalles seleccionados (sub-pantallas dentro del NavHost)
    var selectedAccountForDetail      by remember { mutableStateOf<AccountDto?>(null) }
    var selectedCategoryForDetail     by remember { mutableStateOf<CategoryDto?>(null) }
    var selectedCardDetail            by remember { mutableStateOf<AccountDto?>(null) }
    var selectedTransactionDetailType by remember { mutableStateOf<String?>(null) }

    val pendingDao     = db.pendingTransactionDao()
    val accountDao     = db.accountDao()
    val transactionDao = db.transactionDao()
    val creditCardDao  = db.creditCardDao()

    // ---- Derivados ----
    val availableCurrencies by remember { derivedStateOf {
        accountsList.map { normalizeCurrency(it.currencyCode ?: it.currency) }.distinct()
    }}
    val cashAccounts by remember { derivedStateOf {
        accountsList.filter { val t = it.type?.lowercase() ?: ""; t != "credit_card" && t != "tarjeta" }
    }}
    val creditCardsList by remember { derivedStateOf {
        accountsList.filter { val t = it.type?.lowercase() ?: ""; t == "credit_card" || t == "tarjeta" }
    }}
    val isCreditCardSelected by remember { derivedStateOf {
        selectedAccount?.type?.lowercase() == "credit_card" || selectedAccount?.type?.lowercase() == "tarjeta"
    }}
    val targetType by remember { derivedStateOf {
        if (operationMode == "EXPENSE") "expense" else "income"
    }}
    val categoriesByMode by remember { derivedStateOf {
        categoriesList.filter { (it.type ?: "expense") == targetType }
    }}
    val mainCategories by remember { derivedStateOf {
        categoriesByMode.filter { it.parent_uid.isNullOrBlank() }
    }}
    val subCategories by remember { derivedStateOf {
        categoriesByMode.filter { it.parent_uid == selectedMainCategory?.uid }
    }}

    var dateText by remember { mutableStateOf(todayStr) }

    // ---- Helpers ----
    fun applySnapshot(snapshot: LocalSnapshot) {
        accountsList     = snapshot.accounts
        categoriesList   = snapshot.categories
        transactionsList = snapshot.transactions
        pendingCount     = snapshot.pendingCount
        if (selectedAccount == null && snapshot.accounts.isNotEmpty()) {
            selectedAccount = snapshot.accounts.first()
        }

        FastImages.preloadIcons(
            context = context,
            iconValues = snapshot.accounts.flatMap { listOf(it.icon, it.iconUrl) } +
                    snapshot.categories.flatMap { listOf(it.icon, it.iconUrl) },
            scope = scope
        )
    }

    fun resetForm() {
        amountText = ""; commentText = ""; tagText = ""
        dateText = todayStr
        selectedMainCategory = null; selectedSubCategory = null
        selectedInstallments = 1
        sourceAccount = null; targetAccount = null; transferAmountText = ""; exchangeRateText = ""
    }

    fun syncWithPc() {
        if (isSyncing) return
        scope.launch {
            isSyncing = true; syncLabel = "Sincronizando..."
            try {
                val result = syncRepository.syncNow()
                applySnapshot(result.snapshot)
                syncLabel = when {
                    result.snapshot.pendingCount > 0 -> "Pendientes ${result.snapshot.pendingCount}"
                    result.success -> "Sincronizado"
                    else -> "Sin PC"
                }
            } catch (e: Exception) {
                syncLabel = "Sin PC"
            } finally {
                isSyncing = false
            }
        }
    }

    fun balanceDeltaForTx(tx: TransactionDto): Double {
        val amt = tx.amount ?: 0.0
        return when (tx.type.uppercase()) {
            "INCOME" -> amt
            "EXPENSE" -> -amt
            "TRANSFER" -> {
                val isInbound = tx.uid.contains("_in_") || (tx.comment?.contains("desde", ignoreCase = true) == true)
                if (isInbound) amt else -amt
            }
            else -> 0.0
        }
    }

    fun persistAccountsBalances(updatedAccounts: List<AccountDto>) {
        accountsList = updatedAccounts
        selectedAccountForDetail?.let { currentDetail ->
            updatedAccounts.find { it.uid == currentDetail.uid }?.let { updatedDetail ->
                selectedAccountForDetail = updatedDetail
            }
        }
        selectedCardDetail?.let { currentCard ->
            updatedAccounts.find { it.uid == currentCard.uid }?.let { updatedCard ->
                selectedCardDetail = updatedCard
            }
        }
        scope.launch {
            accountDao.saveAccounts(updatedAccounts.map { it.toEntity() })
        }
    }

    suspend fun recalculateProjectionsForCard(cardUid: String, cardTitle: String) {
        val allCardDetails = creditCardDao.getAllDetailsByCard(cardUid)
        val existingProjections = creditCardDao.getLocalProjections().filter { it.cardUid == cardUid }

        val pendingByMonth = allCardDetails
            .filter { it.status.equals("pending", ignoreCase = true) }
            .groupBy { it.month }

        val allMonths = (pendingByMonth.keys + existingProjections.mapNotNull { it.month }).distinct()
        val rebuiltProjections = allMonths.map { monthKey ->
            val items = pendingByMonth[monthKey].orEmpty()
            val exp = items.filter { it.itemType != "income" }.sumOf { it.amount }
            val inc = items.filter { it.itemType == "income" }.sumOf { it.amount }
            LocalCreditCardProjectionEntity(
                id = "${cardUid}_$monthKey",
                cardUid = cardUid,
                cardTitle = cardTitle,
                month = monthKey,
                totalExpense = exp,
                totalIncome = inc,
                netTotal = exp - inc
            )
        }

        creditCardDao.deleteProjectionsByCard(cardUid)
        if (rebuiltProjections.isNotEmpty()) {
            creditCardDao.saveProjections(rebuiltProjections)
        }
    }

    suspend fun generateInstallmentsForCardPurchase(
        txUid: String,
        cardAcc: AccountDto,
        totalAmount: Double,
        cuotas: Int,
        purchaseDateStr: String,
        descriptionText: String?,
        tagValue: String?,
        subCategoryTitle: String?,
        mainCategoryTitle: String?
    ) {
        val safeCuotas = cuotas.coerceAtLeast(1)
        val base = totalAmount / safeCuotas
        val startDate = parseFlexibleDate(purchaseDateStr)
        val closingDay = cardAcc.closing_day ?: cardAcc.closingDay ?: 28
        val firstClosingDate = resolveClosingCycleDate(startDate, closingDay)

        val detailsToSave = mutableListOf<LocalCreditCardDetailEntity>()
        for (i in 1..safeCuotas) {
            val cycleClosingDate = firstClosingDate.plusMonths((i - 1).toLong())
            val monthStr = cycleClosingDate.toString().take(7)
            val cleanDesc = descriptionText?.trim()?.ifBlank { null } ?: "Compra con Tarjeta"
            detailsToSave.add(
                LocalCreditCardDetailEntity(
                    id = "${txUid}_inst_$i",
                    cardUid = cardAcc.uid,
                    month = monthStr,
                    installmentNumber = i,
                    totalInstallments = safeCuotas,
                    amount = base,
                    dueDate = cycleClosingDate.toString(),
                    status = "pending",
                    purchaseDate = purchaseDateStr,
                    description = if (safeCuotas > 1) "$cleanDesc (Cuota $i/$safeCuotas)" else cleanDesc,
                    tagTitle = tagValue?.ifBlank { null },
                    subcategoryTitle = subCategoryTitle,
                    parentCategoryTitle = mainCategoryTitle ?: "Tarjeta",
                    itemType = "expense"
                )
            )
        }
        creditCardDao.saveDetails(detailsToSave)
        recalculateProjectionsForCard(
            cardUid = cardAcc.uid,
            cardTitle = cardAcc.title ?: cardAcc.name ?: "Tarjeta"
        )
    }

    suspend fun handleDeleteTransaction(tx: TransactionDto): String? {
        return try {
            val linkedInstallments = creditCardDao.getDetailsByIdPrefix("${tx.uid}_inst_")
            val hasPaidInstallments = linkedInstallments.any { it.status.equals("paid", ignoreCase = true) }
            if (hasPaidInstallments) {
                return "No podés eliminar este gasto porque tiene cuotas ya incluidas en un resumen pagado."
            }

            val allCurrentTx = transactionDao.getLocalTransactions().map { it.toDto() }
            val isTransfer = tx.type.equals("TRANSFER", ignoreCase = true)

            val counterpartTx: TransactionDto? = if (isTransfer) {
                val baseId = tx.uid
                    .removePrefix("local_tr_out_")
                    .removePrefix("local_tr_in_")
                val targetCounterUid = when {
                    tx.uid.startsWith("local_tr_out_") -> "local_tr_in_$baseId"
                    tx.uid.startsWith("local_tr_in_") -> "local_tr_out_$baseId"
                    else -> null
                }
                if (targetCounterUid != null) allCurrentTx.find { it.uid == targetCounterUid } else null
            } else {
                null
            }

            if (linkedInstallments.isNotEmpty()) {
                val affectedCardUids = linkedInstallments.map { it.cardUid }.distinct()
                creditCardDao.deleteDetailsByIdPrefix("${tx.uid}_inst_")
                affectedCardUids.forEach { cUid ->
                    val cardTitle = accountsList.find { it.uid == cUid }?.let { it.title ?: it.name } ?: "Tarjeta"
                    recalculateProjectionsForCard(cUid, cardTitle)
                }
            }

            val deltasByAccount = mutableMapOf<String, Double>()
            fun addRevertDelta(item: TransactionDto) {
                val uid = item.accountUid
                if (!uid.isNullOrBlank()) {
                    deltasByAccount[uid] = (deltasByAccount[uid] ?: 0.0) - balanceDeltaForTx(item)
                }
            }

            addRevertDelta(tx)
            counterpartTx?.let { addRevertDelta(it) }

            val nextAccounts = accountsList.map { acc ->
                val delta = deltasByAccount[acc.uid] ?: 0.0
                if (delta != 0.0) acc.copy(balance = acc.balance + delta) else acc
            }
            persistAccountsBalances(nextAccounts)

            transactionDao.deleteTransactionByUid(tx.uid)
            counterpartTx?.let { transactionDao.deleteTransactionByUid(it.uid) }

            transactionsList = transactionDao.getLocalTransactions().map { it.toDto() }
            null
        } catch (e: Exception) {
            android.util.Log.e("FINANZAS", "Error eliminando movimiento: ${e.message}", e)
            "Error al eliminar el movimiento: ${e.message}"
        }
    }

    suspend fun handleSaveEditedTransaction(
        original: TransactionDto,
        updated: TransactionDto,
        installments: Int
    ): String? {
        return try {
            val existingInstallments = creditCardDao.getDetailsByIdPrefix("${original.uid}_inst_")
            if (existingInstallments.any { it.status.equals("paid", ignoreCase = true) }) {
                return "No podés modificar este gasto porque tiene cuotas ya incluidas en un resumen pagado."
            }

            val allCurrentTx = transactionDao.getLocalTransactions().map { it.toDto() }
            val isTransfer = original.type.equals("TRANSFER", ignoreCase = true) ||
                    updated.type.equals("TRANSFER", ignoreCase = true)

            val counterpartTx: TransactionDto? = if (isTransfer) {
                val baseId = original.uid
                    .removePrefix("local_tr_out_")
                    .removePrefix("local_tr_in_")
                val targetCounterUid = when {
                    original.uid.startsWith("local_tr_out_") -> "local_tr_in_$baseId"
                    original.uid.startsWith("local_tr_in_") -> "local_tr_out_$baseId"
                    else -> null
                }
                if (targetCounterUid != null) allCurrentTx.find { it.uid == targetCounterUid } else null
            } else {
                null
            }

            val updatedCounterpart: TransactionDto? = if (counterpartTx != null) {
                val isCounterInbound = counterpartTx.uid.contains("_in_") ||
                        (counterpartTx.comment?.contains("desde", ignoreCase = true) == true)
                val commentStr = updated.comment.orEmpty()
                val openIdx = commentStr.lastIndexOf(" (")
                val closeIdx = if (openIdx >= 0) commentStr.indexOf(')', startIndex = openIdx) else -1
                val convNote = if (openIdx > 0 && closeIdx == commentStr.length - 1) {
                    " (${commentStr.substring(openIdx + 2, closeIdx).trim()})"
                } else {
                    ""
                }

                val detailInner = if (convNote.isNotBlank()) convNote.removePrefix(" (").removeSuffix(")") else ""
                val arrowIdx = detailInner.indexOf("→")
                val atIdx = detailInner.lastIndexOf('@')
                val parsedPairAmt = if (arrowIdx >= 0) {
                    val leftPart = detailInner.substring(0, arrowIdx).trim().split(" ").lastOrNull()?.toDoubleOrNull()
                    val rightPart = detailInner.substring(arrowIdx + 1, if (atIdx > arrowIdx) atIdx else detailInner.length)
                        .trim().split(" ").lastOrNull()?.toDoubleOrNull()
                    if (isCounterInbound) rightPart else leftPart
                } else {
                    null
                }

                val otherAccount = accountsList.find {
                    it.uid != updated.accountUid && !isCardAccount(it)
                }

                counterpartTx.copy(
                    accountUid = otherAccount?.uid ?: counterpartTx.accountUid,
                    accountTitle = otherAccount?.title ?: otherAccount?.name ?: counterpartTx.accountTitle,
                    amount = parsedPairAmt ?: updated.amount,
                    date = updated.date,
                    comment = if (isCounterInbound) {
                        "Desde ${updated.accountTitle ?: "Cuenta"}$convNote"
                    } else {
                        "A ${updated.accountTitle ?: "Cuenta"}$convNote"
                    }
                )
            } else {
                null
            }

            if (existingInstallments.isNotEmpty()) {
                val oldCardUids = existingInstallments.map { it.cardUid }.distinct()
                creditCardDao.deleteDetailsByIdPrefix("${original.uid}_inst_")
                oldCardUids.forEach { oldCardUid ->
                    val oldCardTitle = accountsList.find { it.uid == oldCardUid }?.let { it.title ?: it.name } ?: "Tarjeta"
                    recalculateProjectionsForCard(oldCardUid, oldCardTitle)
                }
            }

            val updatedCardAcc = accountsList.find { it.uid == updated.accountUid }
            if (updatedCardAcc != null && isCardAccount(updatedCardAcc) && updated.type.equals("EXPENSE", ignoreCase = true)) {
                generateInstallmentsForCardPurchase(
                    txUid = updated.uid,
                    cardAcc = updatedCardAcc,
                    totalAmount = updated.amount ?: 0.0,
                    cuotas = installments.coerceAtLeast(1),
                    purchaseDateStr = updated.date ?: todayStr,
                    descriptionText = updated.comment,
                    tagValue = updated.tag,
                    subCategoryTitle = null,
                    mainCategoryTitle = updated.categoryTitle
                )
            }

            val deltasByAccount = mutableMapOf<String, Double>()
            fun addDelta(uid: String?, delta: Double) {
                if (!uid.isNullOrBlank()) {
                    deltasByAccount[uid] = (deltasByAccount[uid] ?: 0.0) + delta
                }
            }

            addDelta(original.accountUid, -balanceDeltaForTx(original))
            counterpartTx?.let { addDelta(it.accountUid, -balanceDeltaForTx(it)) }

            addDelta(updated.accountUid, balanceDeltaForTx(updated))
            updatedCounterpart?.let { addDelta(it.accountUid, balanceDeltaForTx(it)) }

            val nextAccounts = accountsList.map { acc ->
                val delta = deltasByAccount[acc.uid] ?: 0.0
                if (delta != 0.0) acc.copy(balance = acc.balance + delta) else acc
            }
            persistAccountsBalances(nextAccounts)

            val entitiesToSave = mutableListOf(
                LocalTransactionEntity(
                    uid = updated.uid,
                    type = updated.type,
                    accountUid = updated.accountUid,
                    categoryUid = updated.categoryUid,
                    tag = updated.tag,
                    amount = updated.amount ?: 0.0,
                    date = updated.date,
                    comment = updated.comment,
                    accountTitle = updated.accountTitle,
                    categoryTitle = updated.categoryTitle
                )
            )
            updatedCounterpart?.let { cp ->
                entitiesToSave.add(
                    LocalTransactionEntity(
                        uid = cp.uid,
                        type = cp.type,
                        accountUid = cp.accountUid,
                        categoryUid = cp.categoryUid,
                        tag = cp.tag,
                        amount = cp.amount ?: 0.0,
                        date = cp.date,
                        comment = cp.comment,
                        accountTitle = cp.accountTitle,
                        categoryTitle = cp.categoryTitle
                    )
                )
            }

            transactionDao.saveTransactions(entitiesToSave)
            transactionsList = transactionDao.getLocalTransactions().map { it.toDto() }
            null
        } catch (e: Exception) {
            android.util.Log.e("FINANZAS", "Error editando movimiento: ${e.message}", e)
            "Error al guardar los cambios: ${e.message}"
        }
    }

    // ---- Carga inicial de datos locales ----
    LaunchedEffect(Unit) {
        try {
            val snapshot = syncRepository.loadLocal()
            applySnapshot(snapshot)
            syncLabel = if (snapshot.pendingCount > 0) "Pendientes ${snapshot.pendingCount}" else "Local"
        } catch (e: Exception) {
            android.util.Log.e("FINANZAS", "Error cargando datos locales: ${e.message}")
        }
    }

    LaunchedEffect(operationMode) {
        selectedMainCategory = null; selectedSubCategory = null
    }

    // ---- Cálculos para Dashboard ----
    val currentDate = LocalDate.now()
    val currencyAccounts by remember { derivedStateOf {
        accountsList.filter {
            normalizeCurrency(it.currencyCode ?: it.currency) == normalizeCurrency(selectedCurrency)
        }
    }}
    val currencyAccountUids by remember { derivedStateOf {
        currencyAccounts.map { it.uid }.toHashSet()
    }}
    val filteredTransactions by remember { derivedStateOf {
        transactionsList.filter { tx ->
            try {
                if (!currencyAccountUids.contains(tx.accountUid)) return@filter false
                val txDate = parseFlexibleDate(tx.date ?: todayStr)
                when (selectedPeriod) {
                    "week"  -> {
                        val s = currentDate.with(java.time.DayOfWeek.MONDAY)
                        val e = currentDate.with(java.time.DayOfWeek.SUNDAY)
                        !txDate.isBefore(s) && !txDate.isAfter(e)
                    }
                    "month" -> txDate.year == currentDate.year && txDate.month == currentDate.month
                    "year"  -> txDate.year == currentDate.year
                    else    -> true
                }
            } catch (e: Exception) { false }
        }
    }}
    val calculatedIncome   by remember { derivedStateOf { filteredTransactions.filter { it.type.uppercase() == "INCOME"  }.sumOf { it.amount ?: 0.0 } }}
    val calculatedExpense  by remember { derivedStateOf { filteredTransactions.filter { it.type.uppercase() == "EXPENSE" }.sumOf { it.amount ?: 0.0 } }}
    val calculatedNetWorth by remember { derivedStateOf { currencyAccounts.sumOf { it.balance } }}
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route

    // ---- UI ----
    Scaffold(
        modifier = Modifier.fillMaxSize().systemBarsPadding(),
        topBar = {
            if (currentRoute == Screen.Dashboard.route) {
                AppHeader(
                    isPrivacyActive = isPrivacyActive,
                    onTogglePrivacy = { isPrivacyActive = !isPrivacyActive },
                    syncStatusText  = if (isSyncing) "Sincronizando..." else syncLabel,
                    pendingCount    = pendingCount,
                    onSyncClick     = { syncWithPc() }
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF131B2E),
                tonalElevation = 8.dp
            ) {
                val items = listOf(
                    Triple(Screen.Dashboard,    "Inicio",    Icons.Rounded.Home),
                    Triple(Screen.Transactions, "Movs",      Icons.Rounded.ReceiptLong),
                    Triple(Screen.Cards,        "Tarjetas",  Icons.Rounded.CreditCard),
                    Triple(Screen.Accounts,     "Cuentas",   Icons.Rounded.AccountBalance),
                    Triple(Screen.Settings,     "Ajustes",   Icons.Rounded.Settings)
                )
                items.forEach { (screen, label, icon) ->
                    NavigationBarItem(
                        selected = currentRoute == screen.route,
                        onClick  = {
                            selectedCardDetail = null
                            selectedAccountForDetail = null
                            selectedCategoryForDetail = null
                            selectedTransactionDetailType = null
                            isAddingMovement = false
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState    = true
                            }
                        },
                        icon  = { Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp)) },
                        label = {
                            Text(
                                label, fontSize = 10.sp,
                                fontWeight = if (currentRoute == screen.route) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor   = Color(0xFF3B82F6),
                            unselectedIconColor = Color(0xFF94A3B8),
                            selectedTextColor   = Color(0xFF3B82F6),
                            unselectedTextColor = Color(0xFF94A3B8),
                            indicatorColor      = Color(0xFF1E293B)
                        )
                    )
                }
            }
        },
        containerColor = Color(0xFF090D16)
    ) { innerPadding ->
        NavHost(
            navController    = navController,
            startDestination = Screen.Transactions.route,
            modifier         = Modifier.padding(innerPadding),
            enterTransition  = { fadeIn(animationSpec = tween(150)) },
            exitTransition   = { fadeOut(animationSpec = tween(150)) }
        ) {
            // ---- DASHBOARD ----
            composable(Screen.Dashboard.route) {
                if (selectedAccountForDetail != null) {
                    AccountDetailScreen(
                        account                 = selectedAccountForDetail!!,
                        transactionsList        = transactionsList,
                        onBackClick             = { selectedAccountForDetail = null },
                        isPrivacyActive         = isPrivacyActive,
                        modifier                = Modifier.fillMaxSize(),
                        accountsList            = accountsList,
                        categoriesList          = categoriesList,
                        onDeleteTransaction     = { handleDeleteTransaction(it) },
                        onSaveEditedTransaction = { orig, upd, inst -> handleSaveEditedTransaction(orig, upd, inst) }
                    )
                } else if (selectedTransactionDetailType != null) {
                    val isInc  = selectedTransactionDetailType == "INCOME"
                    val period = filteredTransactions.filter {
                        it.type.uppercase() == selectedTransactionDetailType
                    }
                    TransactionDetailScreen(
                        title           = if (isInc) "Detalle de Ingresos" else "Detalle de Gastos",
                        transactions    = period,
                        totalAmount     = period.sumOf { it.amount ?: 0.0 },
                        onBackClick     = { selectedTransactionDetailType = null },
                        isPrivacyActive = isPrivacyActive,
                        modifier        = Modifier.fillMaxSize()
                    )
                } else {
                    DashboardScreen(
                        accountsList        = accountsList,
                        netWorth            = calculatedNetWorth,
                        totalIncome         = calculatedIncome,
                        totalExpense        = calculatedExpense,
                        selectedPeriod      = selectedPeriod,
                        onPeriodSelected    = { selectedPeriod = it },
                        selectedCurrency    = selectedCurrency,
                        availableCurrencies = availableCurrencies,
                        onCurrencySelected  = { selectedCurrency = it },
                        onAccountSelected   = { selectedAccountForDetail = it },
                        onIncomeClick       = { selectedTransactionDetailType = "INCOME" },
                        onExpenseClick      = { selectedTransactionDetailType = "EXPENSE" },
                        isPrivacyActive     = isPrivacyActive,
                        modifier            = Modifier.fillMaxSize()
                    )
                }
            }

            // ---- MOVIMIENTOS ----
            composable(Screen.Transactions.route) {
                if (!isAddingMovement) {
                    MovementsOverviewScreen(
                        transactionsList = transactionsList,
                        categoriesList   = categoriesList,
                        accountsList     = accountsList,
                        isPrivacyActive  = isPrivacyActive,
                        onAddClick       = { isAddingMovement = true },
                        modifier         = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { isAddingMovement = false },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(
                                    text = "← Volver al resumen",
                                    color = Color(0xFF3B82F6),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        OperationTypeSelector(
                            selectedMode   = operationMode,
                            onModeSelected = { operationMode = it }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors   = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                            border   = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF232F48))
                        ) {
                            if (operationMode == "EXPENSE" || operationMode == "INCOME") {
                                ExpenseIncomeForm(
                                    operationMode          = operationMode,
                                    accountsList           = accountsList,
                                    selectedAccount        = selectedAccount,
                                    onAccountSelected      = { selectedAccount = it },
                                    isCreditCardSelected   = isCreditCardSelected,
                                    selectedInstallments   = selectedInstallments,
                                    onInstallmentsSelected = { selectedInstallments = it },
                                    mainCategories         = mainCategories,
                                    selectedMainCategory   = selectedMainCategory,
                                    onMainCategorySelected = {
                                        selectedMainCategory = it
                                        selectedSubCategory = null
                                    },
                                    subCategories          = subCategories,
                                    selectedSubCategory    = selectedSubCategory,
                                    onSubCategorySelected  = { selectedSubCategory = it },
                                    amountText             = amountText,
                                    onAmountChange         = { amountText = it },
                                    dateText               = dateText,
                                    onDateChange           = { dateText = it },
                                    tagText                = tagText,
                                    onTagChange            = { tagText = it },
                                    commentText            = commentText,
                                    onCommentChange        = { commentText = it },
                                    isLoading              = isLoading,
                                    onSubmit = {
                                        val acc    = selectedAccount
                                        val amount = amountText.toDoubleOrNull()
                                        val catUid = selectedSubCategory?.uid ?: selectedMainCategory?.uid
                                        val tDate  = dateText.ifBlank { todayStr }
                                        if (acc == null || amount == null || amount <= 0) return@ExpenseIncomeForm
                                        scope.launch {
                                            isLoading = true
                                            try {
                                                val isCard = isCardAccount(acc)
                                                val cuotas = if (isCard) selectedInstallments else 1
                                                val newTxUid = "local_${System.currentTimeMillis()}"

                                                pendingDao.insertTransaction(
                                                    PendingTransactionEntity(
                                                        clientUid    = newTxUid,
                                                        type         = operationMode,
                                                        accountUid   = acc.uid,
                                                        categoryUid  = catUid,
                                                        tag          = tagText.ifBlank { null },
                                                        amount       = amount,
                                                        comment      = commentText.ifBlank { null },
                                                        date         = tDate,
                                                        installments = cuotas
                                                    )
                                                )

                                                transactionDao.saveTransactions(listOf(
                                                    LocalTransactionEntity(
                                                        uid           = newTxUid,
                                                        type          = operationMode,
                                                        accountUid    = acc.uid,
                                                        categoryUid   = catUid,
                                                        tag           = tagText.ifBlank { null },
                                                        amount        = amount,
                                                        date          = tDate,
                                                        comment       = commentText.ifBlank { null },
                                                        accountTitle  = acc.title ?: acc.name,
                                                        categoryTitle = selectedSubCategory?.title ?: selectedMainCategory?.title ?: "General"
                                                    )
                                                ))

                                                val updatedBalance = if (operationMode == "INCOME") acc.balance + amount else acc.balance - amount
                                                val updatedAccounts = accountsList.map { a ->
                                                    if (a.uid == acc.uid) a.copy(balance = updatedBalance) else a
                                                }
                                                accountsList = updatedAccounts
                                                accountDao.saveAccounts(updatedAccounts.map { it.toEntity() })

                                                if (isCard && operationMode == "EXPENSE") {
                                                    generateInstallmentsForCardPurchase(
                                                        txUid = newTxUid,
                                                        cardAcc = acc,
                                                        totalAmount = amount,
                                                        cuotas = cuotas,
                                                        purchaseDateStr = tDate,
                                                        descriptionText = commentText,
                                                        tagValue = tagText,
                                                        subCategoryTitle = selectedSubCategory?.title,
                                                        mainCategoryTitle = selectedMainCategory?.title
                                                    )
                                                }

                                                transactionsList = transactionDao.getLocalTransactions().map { it.toDto() }
                                                resetForm()
                                                pendingCount = pendingDao.getPendingCount()
                                                syncLabel = "Pendientes $pendingCount"
                                            } catch (e: Exception) {
                                                android.util.Log.e("FINANZAS", "Error guardando: ${e.message}", e)
                                            } finally { isLoading = false }
                                        }
                                    }
                                )
                            } else {
                                TransferForm(
                                    cashAccounts       = cashAccounts,
                                    sourceAccount      = sourceAccount,
                                    onSourceSelected   = { sourceAccount = it },
                                    targetAccount      = targetAccount,
                                    onTargetSelected   = { targetAccount = it },
                                    transferAmountText = transferAmountText,
                                    onAmountChange     = { transferAmountText = it },
                                    exchangeRateText   = exchangeRateText,
                                    onExchangeRateChange = { exchangeRateText = it },
                                    dateText           = dateText,
                                    onDateChange       = { dateText = it },
                                    commentText        = commentText,
                                    onCommentChange    = { commentText = it },
                                    isLoading          = isLoading,
                                    onSubmit = {
                                        val src    = sourceAccount
                                        val tgt    = targetAccount
                                        val amount = transferAmountText.toDoubleOrNull()
                                        val tDate  = dateText.ifBlank { todayStr }
                                        if (src == null || tgt == null || src.uid == tgt.uid || amount == null || amount <= 0.0) return@TransferForm

                                        val srcCurrency = normalizeCurrency(src.currencyCode ?: src.currency)
                                        val tgtCurrency = normalizeCurrency(tgt.currencyCode ?: tgt.currency)
                                        val isCross = srcCurrency != tgtCurrency
                                        val rate = if (isCross) {
                                            val parsedRate = exchangeRateText.toDoubleOrNull() ?: ServerConfig.getExchangeRate(context)
                                            if (parsedRate <= 0.0) return@TransferForm
                                            ServerConfig.setExchangeRate(context, parsedRate)
                                            parsedRate
                                        } else {
                                            1.0
                                        }

                                        val toAmount = if (!isCross) {
                                            amount
                                        } else if (srcCurrency == "ARS" && tgtCurrency == "USD") {
                                            amount / rate
                                        } else if (srcCurrency == "USD" && tgtCurrency == "ARS") {
                                            amount * rate
                                        } else {
                                            amount / rate
                                        }

                                        scope.launch {
                                            isLoading = true
                                            try {
                                                val conversionNote = if (isCross) {
                                                    " (${srcCurrency} ${String.format("%.2f", amount)} → ${tgtCurrency} ${String.format("%.2f", toAmount)} @ ${rate})"
                                                } else {
                                                    ""
                                                }
                                                val finalComment = (commentText.trim().ifBlank { "Transferencia" }) + conversionNote

                                                pendingDao.insertTransaction(
                                                    PendingTransactionEntity(
                                                        type             = "TRANSFER",
                                                        accountUid       = src.uid,
                                                        targetAccountUid = tgt.uid,
                                                        amount           = amount,
                                                        targetAmount     = toAmount,
                                                        comment          = finalComment,
                                                        date             = tDate
                                                    )
                                                )

                                                val nowMillis = System.currentTimeMillis()
                                                transactionDao.saveTransactions(
                                                    listOf(
                                                        LocalTransactionEntity(
                                                            uid           = "local_tr_out_${nowMillis}",
                                                            type          = "TRANSFER",
                                                            accountUid    = src.uid,
                                                            categoryUid   = null,
                                                            tag           = null,
                                                            amount        = amount,
                                                            date          = tDate,
                                                            comment       = "A ${tgt.title ?: tgt.name ?: tgt.uid}$conversionNote",
                                                            accountTitle  = src.title ?: src.name,
                                                            categoryTitle = "Transferencia"
                                                        ),
                                                        LocalTransactionEntity(
                                                            uid           = "local_tr_in_${nowMillis}",
                                                            type          = "TRANSFER",
                                                            accountUid    = tgt.uid,
                                                            categoryUid   = null,
                                                            tag           = null,
                                                            amount        = toAmount,
                                                            date          = tDate,
                                                            comment       = "Desde ${src.title ?: src.name ?: src.uid}$conversionNote",
                                                            accountTitle  = tgt.title ?: tgt.name,
                                                            categoryTitle = "Transferencia"
                                                        )
                                                    )
                                                )

                                                val newSrc = src.balance - amount
                                                val newTgt = tgt.balance + toAmount
                                                val updatedAccounts = accountsList.map { a ->
                                                    when (a.uid) {
                                                        src.uid -> a.copy(balance = newSrc)
                                                        tgt.uid -> a.copy(balance = newTgt)
                                                        else -> a
                                                    }
                                                }
                                                accountsList = updatedAccounts
                                                accountDao.saveAccounts(updatedAccounts.map { it.toEntity() })
                                                transactionsList = transactionDao.getLocalTransactions().map { it.toDto() }
                                                resetForm()
                                                pendingCount = pendingDao.getPendingCount()
                                                syncLabel = "Pendientes $pendingCount"
                                            } catch (e: Exception) {
                                                android.util.Log.e("FINANZAS", "Error transferencia: ${e.message}", e)
                                            } finally { isLoading = false }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ---- TARJETAS ----
            composable(Screen.Cards.route) {
                if (selectedCardDetail != null) {
                    CardDetailScreen(
                        card            = selectedCardDetail!!,
                        onBackClick     = { selectedCardDetail = null },
                        isPrivacyActive = isPrivacyActive,
                        onDataChanged   = {
                            scope.launch {
                                val snapshot = syncRepository.loadLocal()
                                applySnapshot(snapshot)
                            }
                        }
                    )
                } else {
                    CardsScreen(
                        cardsList       = creditCardsList,
                        onCardClick     = { selectedCardDetail = it },
                        isPrivacyActive = isPrivacyActive
                    )
                }
            }

            // ---- CUENTAS ----
            composable(Screen.Accounts.route) {
                if (selectedAccountForDetail != null) {
                    AccountDetailScreen(
                        account                 = selectedAccountForDetail!!,
                        transactionsList        = transactionsList,
                        onBackClick             = { selectedAccountForDetail = null },
                        isPrivacyActive         = isPrivacyActive,
                        modifier                = Modifier.fillMaxSize(),
                        accountsList            = accountsList,
                        categoriesList          = categoriesList,
                        onDeleteTransaction     = { handleDeleteTransaction(it) },
                        onSaveEditedTransaction = { orig, upd, inst -> handleSaveEditedTransaction(orig, upd, inst) }
                    )
                } else if (selectedCategoryForDetail != null) {
                    CategoryDetailScreen(
                        category                = selectedCategoryForDetail!!,
                        allCategories           = categoriesList,
                        transactionsList        = transactionsList,
                        onBackClick             = { selectedCategoryForDetail = null },
                        isPrivacyActive         = isPrivacyActive,
                        modifier                = Modifier.fillMaxSize(),
                        accountsList            = accountsList,
                        onDeleteTransaction     = { handleDeleteTransaction(it) },
                        onSaveEditedTransaction = { orig, upd, inst -> handleSaveEditedTransaction(orig, upd, inst) }
                    )
                } else {
                    AccountsScreen(
                        accountsList     = accountsList,
                        categoriesList   = categoriesList,
                        onAccountClick   = { selectedAccountForDetail = it },
                        onCategoryClick  = { selectedCategoryForDetail = it },
                        isPrivacyActive  = isPrivacyActive,
                        modifier         = Modifier.fillMaxSize(),
                        transactionsList = transactionsList
                    )
                }
            }

            // ---- AJUSTES ----
            composable(Screen.Settings.route) {
                SettingsScreen()
            }
        }
    }
}