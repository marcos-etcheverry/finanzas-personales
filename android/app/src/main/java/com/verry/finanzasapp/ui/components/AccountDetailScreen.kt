package com.verry.finanzasapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import com.verry.finanzasapp.network.ServerConfig
import com.verry.finanzasapp.network.TransactionDto
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private fun parseAccountTxDate(raw: String?): LocalDate? {
    val clean = (raw ?: "").trim().take(10)
    if (clean.isBlank()) return null
    return runCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yyyy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE) }
        .getOrNull()
}

private fun formatEditedTxDate(rawInput: String, originalRaw: String?): String? {
    val parsed = parseAccountTxDate(rawInput) ?: return null
    val origClean = (originalRaw ?: "").trim()
    return when {
        origClean.matches(Regex("""\d{2}/\d{2}/\d{2}""")) -> parsed.format(DateTimeFormatter.ofPattern("dd/MM/yy"))
        origClean.matches(Regex("""\d{2}/\d{2}/\d{4}""")) -> parsed.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        origClean.matches(Regex("""\d{4}-\d{2}-\d{2}""")) -> parsed.format(DateTimeFormatter.ISO_LOCAL_DATE)
        else -> parsed.format(DateTimeFormatter.ofPattern("dd/MM/yy"))
    }
}

private fun formatDateGroupHeader(date: LocalDate, today: LocalDate): String {
    if (date == LocalDate.MIN) return "Sin fecha"
    val formatted = date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    return when (date) {
        today -> "Hoy · $formatted"
        today.minusDays(1) -> "Ayer · $formatted"
        else -> formatted
    }
}

private fun normalizeTxCurrency(raw: String?, title: String? = null): String {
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

private fun txCurrencySymbol(code: String): String = when (code) {
    "USD" -> "US$"
    "EUR" -> "€"
    else -> "$"
}

private fun isCreditCardAccount(acc: AccountDto?): Boolean {
    val t = (acc?.type ?: "").lowercase()
    return t == "credit_card" || t == "tarjeta"
}

private fun deduplicateAccountDetailTransactions(list: List<TransactionDto>): List<TransactionDto> {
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
        val normDate = (parseAccountTxDate(tx.date)?.toString() ?: (tx.date ?: "").trim().take(10))
        val normAmt = kotlin.math.round(abs(tx.amount ?: 0.0) * 100.0).toLong()
        val normType = (tx.type ?: "").trim().uppercase()
        val normAcc = (tx.accountUid ?: tx.accountTitle ?: "").trim().lowercase()
        val normLabel = (tx.comment?.trim()?.takeIf { it.isNotBlank() }
            ?: tx.categoryTitle?.trim().orEmpty()).lowercase()
        val semanticKey = "$normType|$normAcc|$normDate|$normAmt|$normLabel"
        if (seenSemantic.add(semanticKey)) {
            result.add(tx)
        }
    }
    return result
}

private fun resolveCategoryForTx(
    tx: TransactionDto,
    categoriesList: List<CategoryDto>
): CategoryDto? {
    if (!tx.categoryUid.isNullOrBlank()) {
        categoriesList.find { it.uid == tx.categoryUid }?.let { return it }
    }
    if (!tx.categoryTitle.isNullOrBlank()) {
        categoriesList.find { it.title.equals(tx.categoryTitle, ignoreCase = true) }?.let { return it }
    }
    return null
}

private fun looksLikeMediaIcon(iconValue: String): Boolean {
    return FastImages.looksLikeFile(iconValue) ||
            iconValue.contains("uploads/") ||
            iconValue.endsWith(".png", true) ||
            iconValue.endsWith(".jpg", true) ||
            iconValue.endsWith(".jpeg", true) ||
            iconValue.endsWith(".webp", true)
}

@Composable
private fun AccountHeaderIcon(account: AccountDto) {
    val iconValue = listOfNotNull(
        account.icon,
        account.iconUrl,
        account.imagePath
    ).firstOrNull { it.isNotBlank() } ?: ""
    val fallback = (account.title ?: account.name ?: "C").take(1).uppercase()

    Surface(
        modifier = Modifier.size(52.dp),
        shape = CircleShape,
        color = Color(0xFF232F48)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (looksLikeMediaIcon(iconValue)) {
                FastImages.Image(
                    iconValue = iconValue,
                    contentDescription = account.title ?: account.name ?: "Cuenta",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else if (iconValue.isNotBlank()) {
                Text(text = iconValue, fontSize = 22.sp)
            } else {
                Text(
                    text = fallback,
                    color = Color(0xFF3B82F6),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        }
    }
}

@Composable
private fun AccountTxCategoryIcon(
    category: CategoryDto?,
    isTransfer: Boolean,
    fallbackTitle: String
) {
    val iconValue = category?.icon ?: category?.iconUrl ?: ""
    val fallbackText = when {
        !category?.title.isNullOrBlank() -> category!!.title!!.take(1).uppercase()
        isTransfer -> "⇄"
        fallbackTitle.isNotBlank() -> fallbackTitle.take(1).uppercase()
        else -> "•"
    }

    Surface(
        modifier = Modifier.size(40.dp),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF232F48)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (looksLikeMediaIcon(iconValue)) {
                FastImages.Image(
                    iconValue = iconValue,
                    contentDescription = category?.title ?: fallbackTitle,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else if (iconValue.isNotBlank()) {
                Text(text = iconValue, fontSize = 18.sp)
            } else {
                Text(
                    text = fallbackText,
                    color = if (isTransfer) Color(0xFF38BDF8) else Color(0xFF93C5FD),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

private data class SplitComment(
    val mainText: String,
    val conversionDetail: String?
)

private fun splitTransferComment(comment: String?): SplitComment {
    val raw = comment?.trim().orEmpty()
    if (raw.isEmpty()) return SplitComment("Movimiento", null)
    val openIdx = raw.lastIndexOf(" (")
    val closeIdx = if (openIdx >= 0) raw.indexOf(')', startIndex = openIdx) else -1
    return if (openIdx > 0 && closeIdx == raw.length - 1) {
        SplitComment(
            mainText = raw.substring(0, openIdx).trim(),
            conversionDetail = raw.substring(openIdx + 2, closeIdx).trim()
        )
    } else {
        SplitComment(raw, null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(
    account: AccountDto,
    transactionsList: List<TransactionDto>,
    onBackClick: () -> Unit,
    isPrivacyActive: Boolean,
    modifier: Modifier = Modifier,
    accountsList: List<AccountDto> = emptyList(),
    categoriesList: List<CategoryDto> = emptyList(),
    onDeleteTransaction: suspend (TransactionDto) -> String? = { null },
    onSaveEditedTransaction: suspend (original: TransactionDto, updated: TransactionDto, installments: Int) -> String? = { _, _, _ -> null }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val maskValue = if (isPrivacyActive) "••••••••" else null
    var selectedPeriod by remember { mutableStateOf("month") }
    var inspectedTx by remember { mutableStateOf<TransactionDto?>(null) }
    var txPendingDelete by remember { mutableStateOf<TransactionDto?>(null) }
    var editingOriginalTx by remember { mutableStateOf<TransactionDto?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val accountTransactions = remember(account.uid, transactionsList) {
        deduplicateAccountDetailTransactions(
            transactionsList.filter { tx -> tx.accountUid == account.uid }
        )
    }

    val currentDate = LocalDate.now()

    val filteredTransactions = remember(accountTransactions, selectedPeriod, currentDate) {
        accountTransactions.filter { tx ->
            val txDate = parseAccountTxDate(tx.date) ?: return@filter true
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
        }.sortedByDescending { parseAccountTxDate(it.date) ?: LocalDate.MIN }
    }

    val groupedByDate = remember(filteredTransactions) {
        filteredTransactions
            .groupBy { parseAccountTxDate(it.date) ?: LocalDate.MIN }
            .toSortedMap(compareByDescending { it })
    }

    val periodIncome = filteredTransactions.filter { it.type?.uppercase() == "INCOME" }.sumOf { it.amount ?: 0.0 }
    val periodExpense = filteredTransactions.filter { it.type?.uppercase() == "EXPENSE" }.sumOf { it.amount ?: 0.0 }
    val periodNet = periodIncome - periodExpense

    val accountCurrencyCode = normalizeTxCurrency(account.currencyCode ?: account.currency, account.title ?: account.name)
    val currencySymbol = txCurrencySymbol(accountCurrencyCode)

    // ---- Modal de aviso / bloqueo ----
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

    // ---- Modal de inspección del movimiento ----
    inspectedTx?.let { tx ->
        val txTypeUpper = (tx.type ?: "EXPENSE").uppercase()
        val typeLabel = when (txTypeUpper) {
            "INCOME" -> "Ingreso"
            "TRANSFER" -> "Transferencia"
            else -> "Gasto"
        }
        val parsedComment = splitTransferComment(tx.comment)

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
                        text = maskValue ?: "$currencySymbol ${String.format("%,.2f", tx.amount ?: 0.0)} ($accountCurrencyCode)",
                        color = Color(0xFF38BDF8),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    )
                    if (parsedComment.conversionDetail != null) {
                        Text(
                            text = "Conversión: ${parsedComment.conversionDetail}",
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                    Text("Fecha: ${tx.date ?: "Sin fecha"}", color = Color(0xFFF1F5F9), fontSize = 12.sp)
                    Text("Cuenta: ${tx.accountTitle ?: account.title ?: account.name ?: "Cuenta"}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    if (txTypeUpper != "TRANSFER") {
                        Text("Categoría: ${tx.categoryTitle ?: "Sin categoría"}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                    if (!tx.tag.isNullOrBlank()) {
                        Text("Etiqueta: ${tx.tag}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                    if (parsedComment.mainText.isNotBlank()) {
                        Text("Detalle: ${parsedComment.mainText}", color = Color(0xFFCBD5E1), fontSize = 12.sp)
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

    // ---- Confirmación de eliminación ----
    txPendingDelete?.let { txToDelete ->
        val isCardTx = isCreditCardAccount(account) ||
                isCreditCardAccount(accountsList.find { it.uid == txToDelete.accountUid })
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

    // ---- Edición: Modal específico para TRANSFERENCIA vs Tarjeta vs Gasto/Ingreso ----
    editingOriginalTx?.let { originalTx ->
        val isTransferTx = (originalTx.type ?: "").equals("TRANSFER", ignoreCase = true)

        if (isTransferTx) {
            val transferAccounts = remember(accountsList, account) {
                val base = if (accountsList.isNotEmpty()) accountsList else listOf(account)
                base.filter { !isCreditCardAccount(it) }.ifEmpty { base }
            }

            val isInboundLeg = originalTx.uid.contains("_in_") ||
                    (originalTx.comment?.contains("desde", ignoreCase = true) == true)

            val parsedComment = remember(originalTx.uid, originalTx.comment) {
                splitTransferComment(originalTx.comment)
            }

            val extractedRate = remember(parsedComment.conversionDetail) {
                val detail = parsedComment.conversionDetail.orEmpty()
                val atIdx = detail.lastIndexOf('@')
                if (atIdx >= 0) {
                    detail.substring(atIdx + 1).trim().toDoubleOrNull()
                } else {
                    null
                }
            }

            val initialRate = extractedRate ?: ServerConfig.getExchangeRate(context)

            val initialSourceAccount = remember(originalTx.uid, isInboundLeg, parsedComment.mainText, transferAccounts, account) {
                if (!isInboundLeg) {
                    transferAccounts.find { it.uid == originalTx.accountUid } ?: account
                } else {
                    val fromName = parsedComment.mainText.removePrefix("Desde ").trim()
                    transferAccounts.find {
                        (it.title ?: it.name).equals(fromName, ignoreCase = true)
                    } ?: transferAccounts.firstOrNull { it.uid != account.uid } ?: account
                }
            }

            val initialTargetAccount = remember(originalTx.uid, isInboundLeg, parsedComment.mainText, transferAccounts, account, initialSourceAccount) {
                if (isInboundLeg) {
                    transferAccounts.find { it.uid == originalTx.accountUid } ?: account
                } else {
                    val toName = parsedComment.mainText.removePrefix("A ").trim()
                    transferAccounts.find {
                        (it.title ?: it.name).equals(toName, ignoreCase = true)
                    } ?: transferAccounts.firstOrNull { it.uid != initialSourceAccount.uid } ?: account
                }
            }

            var editSourceAcc by remember(originalTx.uid) { mutableStateOf(initialSourceAccount) }
            var editTargetAcc by remember(originalTx.uid) { mutableStateOf(initialTargetAccount) }
            var editAmountText by remember(originalTx.uid) {
                val origAmt = originalTx.amount ?: 0.0
                val srcC = normalizeTxCurrency(initialSourceAccount.currencyCode ?: initialSourceAccount.currency, initialSourceAccount.title)
                val tgtC = normalizeTxCurrency(initialTargetAccount.currencyCode ?: initialTargetAccount.currency, initialTargetAccount.title)
                val startAmt = if (isInboundLeg && srcC != tgtC && initialRate > 0.0) {
                    if (srcC == "ARS" && tgtC == "USD") origAmt * initialRate else origAmt / initialRate
                } else {
                    origAmt
                }
                mutableStateOf(if (startAmt > 0.0) String.format("%.2f", startAmt) else "")
            }
            var editRateText by remember(originalTx.uid) {
                mutableStateOf(
                    if (initialRate % 1.0 == 0.0) initialRate.toInt().toString() else String.format("%.2f", initialRate)
                )
            }
            var editDateText by remember(originalTx.uid) {
                mutableStateOf(originalTx.date ?: LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yy")))
            }
            var editCommentText by remember(originalTx.uid) {
                mutableStateOf(parsedComment.mainText)
            }
            var sourceMenuExpanded by remember { mutableStateOf(false) }
            var targetMenuExpanded by remember { mutableStateOf(false) }
            var validationError by remember { mutableStateOf<String?>(null) }

            val srcCurr = normalizeTxCurrency(editSourceAcc.currencyCode ?: editSourceAcc.currency, editSourceAcc.title)
            val tgtCurr = normalizeTxCurrency(editTargetAcc.currencyCode ?: editTargetAcc.currency, editTargetAcc.title)
            val isCrossCurr = srcCurr != tgtCurr
            val srcSym = txCurrencySymbol(srcCurr)
            val tgtSym = txCurrencySymbol(tgtCurr)

            val parsedFromAmt = editAmountText.toDoubleOrNull() ?: 0.0
            val parsedRate = editRateText.toDoubleOrNull() ?: 0.0
            val computedToAmt = remember(isCrossCurr, parsedFromAmt, parsedRate, srcCurr, tgtCurr) {
                if (!isCrossCurr) parsedFromAmt
                else if (parsedFromAmt <= 0.0 || parsedRate <= 0.0) 0.0
                else if (srcCurr == "ARS" && tgtCurr == "USD") parsedFromAmt / parsedRate
                else if (srcCurr == "USD" && tgtCurr == "ARS") parsedFromAmt * parsedRate
                else parsedFromAmt / parsedRate
            }

            AlertDialog(
                onDismissRequest = { editingOriginalTx = null },
                containerColor = Color(0xFF131B2E),
                title = {
                    Text(
                        text = "Editar transferencia",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExposedDropdownMenuBox(
                            expanded = sourceMenuExpanded,
                            onExpandedChange = { sourceMenuExpanded = !sourceMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = "${editSourceAcc.title ?: editSourceAcc.name ?: editSourceAcc.uid} ($srcCurr)",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Cuenta Origen", fontSize = 11.sp) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceMenuExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = sourceMenuExpanded,
                                onDismissRequest = { sourceMenuExpanded = false }
                            ) {
                                transferAccounts.forEach { accOpt ->
                                    val c = normalizeTxCurrency(accOpt.currencyCode ?: accOpt.currency, accOpt.title)
                                    DropdownMenuItem(
                                        text = { Text("${accOpt.title ?: accOpt.name ?: accOpt.uid} ($c)") },
                                        onClick = {
                                            editSourceAcc = accOpt
                                            sourceMenuExpanded = false
                                            validationError = null
                                        }
                                    )
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = targetMenuExpanded,
                            onExpandedChange = { targetMenuExpanded = !targetMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = "${editTargetAcc.title ?: editTargetAcc.name ?: editTargetAcc.uid} ($tgtCurr)",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Cuenta Destino", fontSize = 11.sp) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = targetMenuExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = targetMenuExpanded,
                                onDismissRequest = { targetMenuExpanded = false }
                            ) {
                                transferAccounts.forEach { accOpt ->
                                    val c = normalizeTxCurrency(accOpt.currencyCode ?: accOpt.currency, accOpt.title)
                                    DropdownMenuItem(
                                        text = { Text("${accOpt.title ?: accOpt.name ?: accOpt.uid} ($c)") },
                                        onClick = {
                                            editTargetAcc = accOpt
                                            targetMenuExpanded = false
                                            validationError = null
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = editAmountText,
                            onValueChange = {
                                editAmountText = it.replace(',', '.')
                                validationError = null
                            },
                            label = { Text("Monto Origen ($srcSym)", fontSize = 11.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isCrossCurr) {
                            OutlinedTextField(
                                value = editRateText,
                                onValueChange = {
                                    editRateText = it.replace(',', '.')
                                    validationError = null
                                },
                                label = { Text("Cotización ($srcCurr por 1 $tgtCurr)", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(
                                text = "Acredita en destino: $tgtSym ${String.format("%,.2f", computedToAmt)}",
                                color = Color(0xFF34D399),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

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

                        OutlinedTextField(
                            value = editCommentText,
                            onValueChange = { editCommentText = it },
                            label = { Text("Detalle / Comentario", fontSize = 11.sp) },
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
                            if (editSourceAcc.uid == editTargetAcc.uid) {
                                validationError = "Elegí cuentas origen y destino distintas"
                                return@TextButton
                            }
                            if (parsedFromAmt <= 0.0) {
                                validationError = "Ingresá un monto mayor a 0"
                                return@TextButton
                            }
                            if (isCrossCurr && parsedRate <= 0.0) {
                                validationError = "Ingresá una cotización válida mayor a 0"
                                return@TextButton
                            }
                            val formattedDate = formatEditedTxDate(editDateText, originalTx.date)
                            if (formattedDate == null) {
                                validationError = "Fecha inválida (usá dd/MM/aa o aaaa-mm-dd)"
                                return@TextButton
                            }

                            if (isCrossCurr && parsedRate > 0.0) {
                                ServerConfig.setExchangeRate(context, parsedRate)
                            }

                            val conversionNote = if (isCrossCurr) {
                                " ($srcCurr ${String.format("%.2f", parsedFromAmt)} → $tgtCurr ${String.format("%.2f", computedToAmt)} @ $parsedRate)"
                            } else {
                                ""
                            }

                            val baseDesc = editCommentText.trim().ifBlank {
                                if (isInboundLeg) {
                                    "Desde ${editSourceAcc.title ?: editSourceAcc.name ?: editSourceAcc.uid}"
                                } else {
                                    "A ${editTargetAcc.title ?: editTargetAcc.name ?: editTargetAcc.uid}"
                                }
                            }

                            val finalAmountForThisLeg = if (isInboundLeg) computedToAmt else parsedFromAmt
                            val activeLegAccount = if (isInboundLeg) editTargetAcc else editSourceAcc

                            val updatedTx = originalTx.copy(
                                type = "TRANSFER",
                                accountUid = activeLegAccount.uid,
                                accountTitle = activeLegAccount.title ?: activeLegAccount.name,
                                categoryUid = null,
                                categoryTitle = "Transferencia",
                                amount = finalAmountForThisLeg,
                                date = formattedDate,
                                comment = "$baseDesc$conversionNote"
                            )

                            editingOriginalTx = null
                            scope.launch {
                                val err = onSaveEditedTransaction(originalTx, updatedTx, 1)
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
        } else {
            // ---- Modal de edición para Gasto / Ingreso / Compra en Tarjeta ----
            val selectableAccounts = if (accountsList.isNotEmpty()) accountsList else listOf(account)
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
                mutableStateOf(
                    selectableAccounts.find { it.uid == originalTx.accountUid } ?: account
                )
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

            val isEditingCardExpense = isCreditCardAccount(editAccount) && editType == "EXPENSE"

            var editCategory by remember(originalTx.uid) {
                mutableStateOf(
                    categoriesList.find {
                        it.uid == originalTx.categoryUid ||
                                (!originalTx.categoryTitle.isNullOrBlank() && it.title.equals(originalTx.categoryTitle, ignoreCase = true))
                    }
                )
            }
            var editCategoryTitleText by remember(originalTx.uid) {
                mutableStateOf(originalTx.categoryTitle ?: "")
            }
            var editTagText by remember(originalTx.uid) { mutableStateOf(originalTx.tag ?: "") }
            var editCommentText by remember(originalTx.uid) { mutableStateOf(originalTx.comment ?: "") }
            var accountMenuExpanded by remember { mutableStateOf(false) }
            var categoryMenuExpanded by remember { mutableStateOf(false) }
            var validationError by remember { mutableStateOf<String?>(null) }

            val filteredCategoriesForType = remember(categoriesList, editType) {
                val desiredType = if (editType == "INCOME") "income" else "expense"
                categoriesList.filter { (it.type ?: "expense").equals(desiredType, ignoreCase = true) }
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
                        if (!isCreditCardAccount(editAccount)) {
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
                            label = { Text(if (isEditingCardExpense) "Monto Total Compra" else "Monto", fontSize = 11.sp) },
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
                                            if (isCreditCardAccount(accOption)) {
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

                            val previewAmt = editAmountText.toDoubleOrNull() ?: 0.0
                            if (previewAmt > 0.0 && editInstallments > 1) {
                                Text(
                                    text = "$editInstallments cuotas de $currencySymbol ${String.format("%,.2f", previewAmt / editInstallments)}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF93C5FD),
                                    fontWeight = FontWeight.SemiBold
                                )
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
                                    DropdownMenuItem(
                                        text = { Text("Sin categoría") },
                                        onClick = {
                                            editCategory = null
                                            editCategoryTitleText = ""
                                            categoryMenuExpanded = false
                                        }
                                    )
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
                        } else {
                            OutlinedTextField(
                                value = editCategoryTitleText,
                                onValueChange = { editCategoryTitleText = it },
                                label = { Text("Categoría", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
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
                            val validDate = formatEditedTxDate(editDateText, originalTx.date)
                            if (validDate == null) {
                                validationError = "Fecha inválida (usá dd/MM/aa o aaaa-mm-dd)"
                                return@TextButton
                            }

                            val resolvedCatUid = editCategory?.uid ?: originalTx.categoryUid
                            val resolvedCatTitle = editCategory?.title ?: editCategoryTitleText.trim().ifBlank { null }
                            val finalInstallments = if (isCreditCardAccount(editAccount) && editType == "EXPENSE") {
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
                Text(text = "← Volver al Listado", color = Color(0xFF3B82F6), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                border = BorderStroke(1.dp, Color(0xFF232F48)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AccountHeaderIcon(account = account)
                        Column {
                            Text(
                                text = "AUDITORÍA DE CUENTA • $accountCurrencyCode",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8)
                            )
                            Text(
                                text = account.title ?: account.name ?: "Cuenta",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "Saldo Total Actual:", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    Text(
                        text = maskValue ?: "$currencySymbol ${String.format("%,.2f", account.balance)}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF34D399)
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
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                border = BorderStroke(1.dp, Color(0xFF232F48)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Ingresos", fontSize = 10.sp, color = Color(0xFF94A3B8))
                        Text(text = maskValue ?: "+$currencySymbol ${String.format("%,.2f", periodIncome)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Gastos", fontSize = 10.sp, color = Color(0xFF94A3B8))
                        Text(text = maskValue ?: "-$currencySymbol ${String.format("%,.2f", periodExpense)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Neto Período", fontSize = 10.sp, color = Color(0xFF94A3B8))
                        Text(text = maskValue ?: "$currencySymbol ${String.format("%,.2f", periodNet)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (periodNet >= 0) Color(0xFF34D399) else Color(0xFFEF4444))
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
            groupedByDate.forEach { (groupDate, dayTransactions) ->
                val dayNet = dayTransactions.sumOf { tx ->
                    val amt = tx.amount ?: 0.0
                    when (tx.type?.uppercase()) {
                        "INCOME" -> amt
                        "EXPENSE" -> -amt
                        "TRANSFER" -> {
                            val isInbound = tx.uid.contains("_in_") || (tx.comment?.contains("desde", ignoreCase = true) == true)
                            if (isInbound) amt else -amt
                        }
                        else -> 0.0
                    }
                }
                val dayNetSign = if (dayNet > 0.0) "+" else if (dayNet < 0.0) "-" else ""
                val dayNetColor = when {
                    dayNet > 0.0 -> Color(0xFF10B981)
                    dayNet < 0.0 -> Color(0xFFEF4444)
                    else -> Color(0xFF94A3B8)
                }

                item(key = "header_$groupDate") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDateGroupHeader(groupDate, currentDate),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF93C5FD)
                        )
                        Text(
                            text = maskValue ?: "$dayNetSign$currencySymbol ${String.format("%,.2f", kotlin.math.abs(dayNet))}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = dayNetColor
                        )
                    }
                }

                items(dayTransactions, key = { "${it.uid}_${it.hashCode()}" }) { tx ->
                    val typeUpper = tx.type?.uppercase() ?: ""
                    val splitInfo = splitTransferComment(tx.comment ?: tx.categoryTitle)
                    val matchedCategory = remember(tx.uid, tx.categoryUid, tx.categoryTitle, categoriesList) {
                        resolveCategoryForTx(tx, categoriesList)
                    }

                    val (amountColor, sign) = when (typeUpper) {
                        "INCOME" -> Pair(Color(0xFF10B981), "+")
                        "EXPENSE" -> Pair(Color(0xFFEF4444), "-")
                        "TRANSFER" -> {
                            val isInbound = tx.uid.contains("_in_") || (tx.comment?.contains("desde", ignoreCase = true) == true)
                            if (isInbound) Pair(Color(0xFF38BDF8), "+") else Pair(Color(0xFF3B82F6), "-")
                        }
                        else -> Pair(Color.White, "")
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                        border = BorderStroke(
                            1.dp,
                            if (typeUpper == "TRANSFER" && splitInfo.conversionDetail != null) Color(0xFF1D4ED8) else Color(0xFF232F48)
                        ),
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
                            AccountTxCategoryIcon(
                                category = matchedCategory,
                                isTransfer = typeUpper == "TRANSFER",
                                fallbackTitle = matchedCategory?.title ?: tx.categoryTitle ?: splitInfo.mainText
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = splitInfo.mainText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                if (splitInfo.conversionDetail != null) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = splitInfo.conversionDetail,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF34D399)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                val subtitleCat = if (typeUpper == "TRANSFER" && splitInfo.conversionDetail != null) {
                                    "Transferencia bimonetaria"
                                } else {
                                    matchedCategory?.title ?: tx.categoryTitle ?: "Sin categoría"
                                }
                                Text(
                                    text = subtitleCat,
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = maskValue ?: "$sign $currencySymbol ${String.format("%,.2f", tx.amount ?: 0.0)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                color = amountColor
                            )
                        }
                    }
                }
            }
        }
    }
}