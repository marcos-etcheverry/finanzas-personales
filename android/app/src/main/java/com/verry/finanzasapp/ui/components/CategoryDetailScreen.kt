package com.verry.finanzasapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.verry.finanzasapp.db.AppDatabase
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.CategoryDto
import com.verry.finanzasapp.network.TransactionDto
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private fun parseCategoryTxDate(raw: String?): LocalDate? {
    val clean = (raw ?: "").trim().take(10)
    if (clean.isBlank()) return null
    return runCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yyyy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE) }
        .getOrNull()
}

private fun formatEditedCategoryTxDate(rawInput: String, originalRaw: String?): String? {
    val parsed = parseCategoryTxDate(rawInput) ?: return null
    val origClean = (originalRaw ?: "").trim()
    return when {
        origClean.matches(Regex("""\d{2}/\d{2}/\d{2}""")) -> parsed.format(DateTimeFormatter.ofPattern("dd/MM/yy"))
        origClean.matches(Regex("""\d{2}/\d{2}/\d{4}""")) -> parsed.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        origClean.matches(Regex("""\d{4}-\d{2}-\d{2}""")) -> parsed.format(DateTimeFormatter.ISO_LOCAL_DATE)
        else -> parsed.format(DateTimeFormatter.ofPattern("dd/MM/yy"))
    }
}

private fun formatCategoryDateHeader(date: LocalDate, today: LocalDate): String {
    if (date == LocalDate.MIN) return "Sin fecha"
    val formatted = date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    return when (date) {
        today -> "Hoy · $formatted"
        today.minusDays(1) -> "Ayer · $formatted"
        else -> formatted
    }
}

private fun normalizeCatCurrency(raw: String?, title: String? = null): String {
    val code = (raw ?: "").trim().uppercase()
    val t = (title ?: "").trim().uppercase()
    return when {
        code.contains("USD") || code.contains("US$") || code.contains("DOL") -> "USD"
        code.contains("EUR") || code.contains("€") -> "EUR"
        code.contains("ARS") || code.contains("$") -> "ARS"
        t.contains("USD") || t.contains("DÓLAR") || t.contains("DOLAR") -> "USD"
        t.contains("EUR") || t.contains("EURO") -> "EUR"
        else -> "ARS"
    }
}

private fun catCurrencySymbol(code: String): String = when (code) {
    "USD" -> "US$"
    "EUR" -> "€"
    else -> "$"
}

private fun isCatCreditCard(acc: AccountDto?): Boolean {
    val t = (acc?.type ?: "").lowercase()
    return t == "credit_card" || t == "tarjeta"
}

private fun deduplicateCategoryDetailTransactions(list: List<TransactionDto>): List<TransactionDto> {
    val byUid = linkedMapOf<String, TransactionDto>()
    for (tx in list) {
        if (tx.uid.isNotBlank()) {
            byUid.putIfAbsent(tx.uid, tx)
        }
    }
    val uniqueByUid = if (byUid.isNotEmpty()) byUid.values.toList() else list

    val seenSemantic = HashSet<String>()
    val result = ArrayList<TransactionDto>(uniqueByUid.size)
    for (tx in uniqueByUid) {
        val normDate = (parseCategoryTxDate(tx.date)?.toString() ?: (tx.date ?: "").trim().take(10))
        val normAmt = kotlin.math.round(abs(tx.amount ?: 0.0) * 100.0).toLong()
        val normType = (tx.type ?: "").trim().uppercase()
        val normAcc = (tx.accountUid ?: tx.accountTitle ?: "").trim().lowercase()
        val normCat = (tx.categoryUid ?: tx.categoryTitle ?: "").trim().lowercase()
        val normLabel = (tx.comment?.trim()?.takeIf { it.isNotBlank() }
            ?: tx.categoryTitle?.trim().orEmpty()).lowercase()
        val semanticKey = "$normType|$normAcc|$normCat|$normDate|$normAmt|$normLabel"
        if (seenSemantic.add(semanticKey)) {
            result.add(tx)
        }
    }
    return result
}

private fun resolveTxCategory(
    tx: TransactionDto,
    allCategories: List<CategoryDto>,
    fallbackCategory: CategoryDto
): CategoryDto {
    if (!tx.categoryUid.isNullOrBlank()) {
        allCategories.find { it.uid == tx.categoryUid }?.let { return it }
    }
    if (!tx.categoryTitle.isNullOrBlank()) {
        allCategories.find { it.title.equals(tx.categoryTitle, ignoreCase = true) }?.let { return it }
    }
    return fallbackCategory
}

@Composable
private fun DetailCategoryBadge(
    iconValue: String,
    fallbackText: String,
    sizeDp: Int = 52,
    cornerDp: Int = 12,
    fontSizeSp: Int = 22
) {
    val isImage = FastImages.looksLikeFile(iconValue) ||
            iconValue.contains("uploads/") ||
            iconValue.endsWith(".png", true) ||
            iconValue.endsWith(".jpg", true) ||
            iconValue.endsWith(".jpeg", true) ||
            iconValue.endsWith(".webp", true)

    Surface(
        modifier = Modifier.size(sizeDp.dp),
        shape = RoundedCornerShape(cornerDp.dp),
        color = Color(0xFF232F48)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (isImage) {
                FastImages.Image(
                    iconValue = iconValue,
                    contentDescription = fallbackText,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else if (iconValue.isNotBlank()) {
                Text(text = iconValue, fontSize = fontSizeSp.sp)
            } else {
                Text(
                    text = fallbackText.take(1).uppercase(),
                    color = Color(0xFF3B82F6),
                    fontWeight = FontWeight.Bold,
                    fontSize = (fontSizeSp - 2).coerceAtLeast(12).sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailScreen(
    category: CategoryDto,
    allCategories: List<CategoryDto>,
    transactionsList: List<TransactionDto>,
    onBackClick: () -> Unit,
    isPrivacyActive: Boolean,
    modifier: Modifier = Modifier,
    accountsList: List<AccountDto> = emptyList(),
    onDeleteTransaction: suspend (TransactionDto) -> String? = { null },
    onSaveEditedTransaction: suspend (original: TransactionDto, updated: TransactionDto, installments: Int) -> String? = { _, _, _ -> null }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val maskValue = if (isPrivacyActive) "••••••••" else null

    var selectedPeriod by remember { mutableStateOf("all") }
    var inspectedTx by remember { mutableStateOf<TransactionDto?>(null) }
    var txPendingDelete by remember { mutableStateOf<TransactionDto?>(null) }
    var editingOriginalTx by remember { mutableStateOf<TransactionDto?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val isIncomeCategory = (category.type ?: "").lowercase().let {
        it.contains("inc") || it.contains("ing") || it.contains("in")
    }
    val accentColor = if (isIncomeCategory) Color(0xFF10B981) else Color(0xFFEF4444)

    val validCategoryUids = remember(category.uid, allCategories) {
        val childUids = allCategories.filter { it.parent_uid == category.uid }.map { it.uid }.toSet()
        childUids + category.uid
    }

    val categoryTransactions = remember(validCategoryUids, transactionsList) {
        deduplicateCategoryDetailTransactions(
            transactionsList.filter { tx ->
                tx.categoryUid != null && tx.categoryUid in validCategoryUids
            }
        )
    }

    val currentDate = remember { LocalDate.now() }

    val filteredTransactions = remember(categoryTransactions, selectedPeriod, currentDate) {
        categoryTransactions.filter { tx ->
            val txDate = parseCategoryTxDate(tx.date) ?: return@filter true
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
        }.sortedByDescending { parseCategoryTxDate(it.date) ?: LocalDate.MIN }
    }

    val groupedByDate = remember(filteredTransactions) {
        filteredTransactions
            .groupBy { parseCategoryTxDate(it.date) ?: LocalDate.MIN }
            .toSortedMap(compareByDescending { it })
    }

    val periodTotal = remember(filteredTransactions) {
        filteredTransactions.sumOf { abs(it.amount ?: 0.0) }
    }

    val globalCurrencySymbol = remember(filteredTransactions, accountsList) {
        val firstTx = filteredTransactions.firstOrNull()
        val matchedAcc = accountsList.find { it.uid == firstTx?.accountUid }
        val code = normalizeCatCurrency(
            matchedAcc?.currencyCode ?: matchedAcc?.currency,
            matchedAcc?.title ?: matchedAcc?.name ?: firstTx?.accountTitle
        )
        catCurrencySymbol(code)
    }

    feedbackMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { feedbackMessage = null },
            containerColor = Color(0xFF131B2E),
            title = {
                Text(
                    text = "Atención",
                    color = Color(0xFFF59E0B),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = msg,
                    color = Color(0xFFE2E8F0),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { feedbackMessage = null }) {
                    Text("Entendido", color = Color(0xFF3B82F6), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    inspectedTx?.let { tx ->
        val txTypeUpper = (tx.type ?: "EXPENSE").uppercase()
        val typeLabel = when (txTypeUpper) {
            "INCOME" -> "Ingreso"
            "TRANSFER" -> "Transferencia"
            else -> "Gasto"
        }
        val matchedAcc = accountsList.find { it.uid == tx.accountUid }
        val txCurrCode = normalizeCatCurrency(
            matchedAcc?.currencyCode ?: matchedAcc?.currency,
            matchedAcc?.title ?: matchedAcc?.name ?: tx.accountTitle
        )
        val txSym = catCurrencySymbol(txCurrCode)

        AlertDialog(
            onDismissRequest = { inspectedTx = null },
            containerColor = Color(0xFF131B2E),
            title = {
                Text(
                    text = "Detalle de $typeLabel",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = maskValue ?: "$txSym ${String.format("%,.2f", tx.amount ?: 0.0)} ($txCurrCode)",
                        color = Color(0xFF38BDF8),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    )
                    Text("Fecha: ${tx.date ?: "Sin fecha"}", color = Color(0xFFF1F5F9), fontSize = 12.sp)
                    Text("Cuenta: ${tx.accountTitle ?: matchedAcc?.title ?: "Cuenta"}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    Text("Categoría: ${tx.categoryTitle ?: category.title ?: "Sin categoría"}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    if (!tx.tag.isNullOrBlank()) {
                        Text("Etiqueta: ${tx.tag}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                    if (!tx.comment.isNullOrBlank()) {
                        Text("Detalle: ${tx.comment}", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    }
                    Text("ID: ${tx.uid}", color = Color(0xFF64748B), fontSize = 10.sp)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = tx
                        inspectedTx = null
                        editingOriginalTx = target
                    }
                ) {
                    Text("Editar", color = Color(0xFF3B82F6), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            txPendingDelete = tx
                            inspectedTx = null
                        }
                    ) {
                        Text("Eliminar", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { inspectedTx = null }) {
                        Text("Cerrar", color = Color(0xFF94A3B8))
                    }
                }
            }
        )
    }

    txPendingDelete?.let { txToDelete ->
        val isCardTx = isCatCreditCard(accountsList.find { it.uid == txToDelete.accountUid })
        AlertDialog(
            onDismissRequest = { txPendingDelete = null },
            containerColor = Color(0xFF131B2E),
            title = {
                Text(
                    text = "Confirmar eliminación",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = if (isCardTx) {
                        "¿Eliminar este gasto de tarjeta y todas sus cuotas pendientes?"
                    } else {
                        "¿Eliminar este movimiento? Se actualizará el saldo de la cuenta"
                    },
                    color = Color(0xFFE2E8F0),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = txToDelete
                        txPendingDelete = null
                        scope.launch {
                            val err = onDeleteTransaction(target)
                            if (!err.isNullOrBlank()) {
                                feedbackMessage = err
                            }
                        }
                    }
                ) {
                    Text("Eliminar", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { txPendingDelete = null }) {
                    Text("Cancelar", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    editingOriginalTx?.let { originalTx ->
        val fallbackAccount = accountsList.find { it.uid == originalTx.accountUid }
            ?: accountsList.firstOrNull()
            ?: AccountDto(
                id = originalTx.accountUid ?: "acc",
                uid = originalTx.accountUid ?: "acc",
                name = originalTx.accountTitle ?: "Cuenta",
                title = originalTx.accountTitle ?: "Cuenta",
                type = "cash",
                currency = "ARS",
                currencyCode = "ARS",
                balance = 0.0
            )
        val selectableAccounts = if (accountsList.isNotEmpty()) accountsList else listOf(fallbackAccount)

        var editType by remember(originalTx.uid) { mutableStateOf((originalTx.type ?: "EXPENSE").uppercase()) }
        var editAmountText by remember(originalTx.uid) {
            mutableStateOf(
                if ((originalTx.amount ?: 0.0) > 0.0) originalTx.amount.toString() else ""
            )
        }
        var editDateText by remember(originalTx.uid) {
            mutableStateOf(originalTx.date ?: LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yy")))
        }
        var editAccount by remember(originalTx.uid) {
            mutableStateOf(selectableAccounts.find { it.uid == originalTx.accountUid } ?: fallbackAccount)
        }
        var editInstallments by remember(originalTx.uid) { mutableStateOf(1) }
        var installmentsMenuExpanded by remember { mutableStateOf(false) }

        LaunchedEffect(originalTx.uid) {
            val existingDetails = AppDatabase.getDatabase(context)
                .creditCardDao()
                .getDetailsByIdPrefix("${originalTx.uid}_inst_")
            if (existingDetails.isNotEmpty()) {
                editInstallments = existingDetails.maxOf { it.totalInstallments }.coerceAtLeast(1)
            }
        }

        val isEditingCardExpense = isCatCreditCard(editAccount) && editType == "EXPENSE"

        var editCategory by remember(originalTx.uid) {
            mutableStateOf(
                allCategories.find {
                    it.uid == originalTx.categoryUid ||
                            (!originalTx.categoryTitle.isNullOrBlank() && it.title.equals(originalTx.categoryTitle, ignoreCase = true))
                } ?: category
            )
        }
        var editCategoryTitleText by remember(originalTx.uid) {
            mutableStateOf(originalTx.categoryTitle ?: category.title ?: "")
        }
        var editTagText by remember(originalTx.uid) { mutableStateOf(originalTx.tag ?: "") }
        var editCommentText by remember(originalTx.uid) { mutableStateOf(originalTx.comment ?: "") }
        var accountMenuExpanded by remember { mutableStateOf(false) }
        var categoryMenuExpanded by remember { mutableStateOf(false) }
        var validationError by remember { mutableStateOf<String?>(null) }

        val filteredCategoriesForType = remember(allCategories, editType) {
            val desiredType = if (editType == "INCOME") "income" else "expense"
            allCategories.filter { (it.type ?: "expense").equals(desiredType, ignoreCase = true) }
        }

        AlertDialog(
            onDismissRequest = { editingOriginalTx = null },
            containerColor = Color(0xFF131B2E),
            title = {
                Text(
                    text = if (isEditingCardExpense) "Editar compra con tarjeta" else "Editar movimiento",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isCatCreditCard(editAccount)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("EXPENSE" to "Gasto", "INCOME" to "Ingreso").forEach { (modeKey, modeLabel) ->
                                val selected = editType == modeKey
                                Button(
                                    onClick = { editType = modeKey },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (selected) Color(0xFF3B82F6) else Color(0xFF090D16)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(modeLabel, fontSize = 11.sp, color = Color.White)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editAmountText,
                        onValueChange = {
                            editAmountText = it.replace(',', '.')
                            validationError = null
                        },
                        label = { Text("Monto", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editDateText,
                        onValueChange = {
                            editDateText = it
                            validationError = null
                        },
                        label = { Text("Fecha (dd/MM/aa o aaaa-mm-dd)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ExposedDropdownMenuBox(
                        expanded = accountMenuExpanded,
                        onExpandedChange = { accountMenuExpanded = !accountMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = editAccount.title ?: editAccount.name ?: editAccount.uid,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Cuenta / Tarjeta", fontSize = 11.sp) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountMenuExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = accountMenuExpanded,
                            onDismissRequest = { accountMenuExpanded = false }
                        ) {
                            selectableAccounts.forEach { accOption ->
                                DropdownMenuItem(
                                    text = { Text(accOption.title ?: accOption.name ?: accOption.uid) },
                                    onClick = {
                                        editAccount = accOption
                                        if (isCatCreditCard(accOption)) {
                                            editType = "EXPENSE"
                                        }
                                        accountMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (isEditingCardExpense) {
                        val installmentOptions = listOf(1, 2, 3, 6, 9, 12, 18, 24)
                        ExposedDropdownMenuBox(
                            expanded = installmentsMenuExpanded,
                            onExpandedChange = { installmentsMenuExpanded = !installmentsMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = if (editInstallments == 1) "1 pago (sin cuotas)" else "$editInstallments cuotas",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Cuotas", fontSize = 11.sp) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = installmentsMenuExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = installmentsMenuExpanded,
                                onDismissRequest = { installmentsMenuExpanded = false }
                            ) {
                                installmentOptions.forEach { count ->
                                    DropdownMenuItem(
                                        text = { Text(if (count == 1) "1 pago (sin cuotas)" else "$count cuotas") },
                                        onClick = {
                                            editInstallments = count
                                            installmentsMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (filteredCategoriesForType.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = categoryMenuExpanded,
                            onExpandedChange = { categoryMenuExpanded = !categoryMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = editCategory?.title ?: editCategoryTitleText.ifBlank { "Sin categoría" },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Categoría", fontSize = 11.sp) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = categoryMenuExpanded,
                                onDismissRequest = { categoryMenuExpanded = false }
                            ) {
                                filteredCategoriesForType.forEach { catOption ->
                                    DropdownMenuItem(
                                        text = { Text(catOption.title ?: catOption.uid) },
                                        onClick = {
                                            editCategory = catOption
                                            editCategoryTitleText = catOption.title ?: ""
                                            categoryMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editTagText,
                        onValueChange = { editTagText = it },
                        label = { Text("Etiqueta", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editCommentText,
                        onValueChange = { editCommentText = it },
                        label = { Text("Comentario", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    validationError?.let { err ->
                        Text(err, color = Color(0xFFEF4444), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsedAmount = editAmountText.toDoubleOrNull()
                        if (parsedAmount == null || parsedAmount <= 0.0) {
                            validationError = "Ingresá un monto válido mayor a 0"
                            return@TextButton
                        }
                        val validDate = formatEditedCategoryTxDate(editDateText, originalTx.date)
                        if (validDate == null) {
                            validationError = "Fecha inválida (usá dd/MM/aa o aaaa-mm-dd)"
                            return@TextButton
                        }

                        val resolvedCatUid = editCategory?.uid ?: originalTx.categoryUid
                        val resolvedCatTitle = editCategory?.title ?: editCategoryTitleText.trim().ifBlank { null }
                        val finalInstallments = if (isCatCreditCard(editAccount) && editType == "EXPENSE") {
                            editInstallments.coerceAtLeast(1)
                        } else {
                            1
                        }

                        val updatedTx = originalTx.copy(
                            type = editType,
                            accountUid = editAccount.uid,
                            accountTitle = editAccount.title ?: editAccount.name,
                            categoryUid = resolvedCatUid,
                            categoryTitle = resolvedCatTitle,
                            tag = editTagText.trim().ifBlank { null },
                            amount = parsedAmount,
                            date = validDate,
                            comment = editCommentText.trim().ifBlank { null }
                        )
                        editingOriginalTx = null
                        scope.launch {
                            val err = onSaveEditedTransaction(originalTx, updatedTx, finalInstallments)
                            if (!err.isNullOrBlank()) {
                                feedbackMessage = err
                            }
                        }
                    }
                ) {
                    Text("Guardar", color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingOriginalTx = null }) {
                    Text("Cancelar", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBackClick, contentPadding = PaddingValues(0.dp)) {
                Text(text = "← Volver a Categorías", color = Color(0xFF3B82F6), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                border = BorderStroke(1.dp, Color(0xFF232F48)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val iconVal = category.icon ?: category.iconUrl ?: ""
                        DetailCategoryBadge(iconValue = iconVal, fallbackText = category.title ?: "K")
                        Column {
                            Text(
                                text = "AUDITORÍA DE CATEGORÍA • ${if (isIncomeCategory) "INGRESO" else "GASTO"}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8)
                            )
                            Text(
                                text = category.title ?: "Categoría",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = "Total en el Período:", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    Text(
                        text = maskValue ?: "$globalCurrencySymbol ${String.format("%,.2f", periodTotal)}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor
                    )
                    Text(
                        text = "${filteredTransactions.size} movimiento(s) vinculado(s)",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val periods = listOf("week" to "Semana", "month" to "Mes", "year" to "Año", "all" to "Todo")
                periods.forEach { (key, label) ->
                    val isSelected = selectedPeriod == key
                    Button(
                        onClick = { selectedPeriod = key },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) Color(0xFF3B82F6) else Color(0xFF131B2E)
                        ),
                        border = BorderStroke(1.dp, if (isSelected) Color(0xFF60A5FA) else Color(0xFF232F48)),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color.White else Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Movimientos por fecha (${filteredTransactions.size})",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF1F5F9)
            )
        }

        if (groupedByDate.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(text = "No hay movimientos para este período.", fontSize = 12.sp, color = Color(0xFF94A3B8))
                }
            }
        } else {
            groupedByDate.forEach { (groupDate, dayTxList) ->
                val daySum = dayTxList.sumOf { abs(it.amount ?: 0.0) }
                val daySign = if (isIncomeCategory) "+" else "-"

                item(key = "cat_header_$groupDate") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatCategoryDateHeader(groupDate, currentDate),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF93C5FD)
                        )
                        Text(
                            text = maskValue ?: "$daySign$globalCurrencySymbol ${String.format("%,.2f", daySum)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                }

                items(dayTxList, key = { "${it.uid}_${it.hashCode()}" }) { tx ->
                    val matchedAcc = accountsList.find { it.uid == tx.accountUid }
                    val txCurrCode = normalizeCatCurrency(
                        matchedAcc?.currencyCode ?: matchedAcc?.currency,
                        matchedAcc?.title ?: matchedAcc?.name ?: tx.accountTitle
                    )
                    val txSym = catCurrencySymbol(txCurrCode)
                    val sign = if (isIncomeCategory) "+" else "-"
                    val rowCategory = remember(tx.uid, tx.categoryUid, tx.categoryTitle, allCategories, category) {
                        resolveTxCategory(tx, allCategories, category)
                    }
                    val rowIconVal = rowCategory.icon ?: rowCategory.iconUrl ?: ""

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                        border = BorderStroke(1.dp, Color(0xFF232F48)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectedTx = tx }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DetailCategoryBadge(
                                iconValue = rowIconVal,
                                fallbackText = rowCategory.title ?: tx.categoryTitle ?: "K",
                                sizeDp = 40,
                                cornerDp = 10,
                                fontSizeSp = 18
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.comment?.takeIf { it.isNotBlank() }
                                        ?: tx.categoryTitle?.takeIf { it.isNotBlank() }
                                        ?: "Movimiento",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${tx.accountTitle ?: matchedAcc?.title ?: "Cuenta"} • ${rowCategory.title ?: tx.categoryTitle ?: "Sin categoría"}",
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = maskValue ?: "$sign $txSym ${String.format("%,.2f", abs(tx.amount ?: 0.0))}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                color = accentColor
                            )
                        }
                    }
                }
            }
        }
    }
}