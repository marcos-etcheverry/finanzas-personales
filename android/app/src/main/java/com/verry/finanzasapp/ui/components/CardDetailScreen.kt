package com.verry.finanzasapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.verry.finanzasapp.db.AppDatabase
import com.verry.finanzasapp.db.LocalCreditCardDetailEntity
import com.verry.finanzasapp.db.LocalCreditCardProjectionEntity
import com.verry.finanzasapp.db.LocalTransactionEntity
import com.verry.finanzasapp.db.PendingTransactionEntity
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.CreditCardDetailDto
import com.verry.finanzasapp.network.CreditCardProjectionDto
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private fun normalizeCardCurrencyCode(rawCurrency: String?, titleOrName: String?): String {
    val raw = (rawCurrency ?: "").trim().uppercase()
    val titleUpper = (titleOrName ?: "").trim().uppercase()
    return when {
        raw.contains("USD") || raw.contains("US$") || raw.contains("DOL") -> "USD"
        raw.contains("EUR") || raw.contains("€") -> "EUR"
        raw.contains("ARS") || raw.contains("$") -> "ARS"
        titleUpper.contains("USD") || titleUpper.contains("DÓLAR") || titleUpper.contains("DOLAR") -> "USD"
        titleUpper.contains("EUR") || titleUpper.contains("EURO") -> "EUR"
        else -> "ARS"
    }
}

private fun cardCurrencySymbol(currencyCode: String): String = when (currencyCode) {
    "USD" -> "US$"
    "EUR" -> "€"
    else -> "$"
}

private fun resolveLatestClosedMonthKey(today: LocalDate, closingDay: Int): String {
    val safeDay = closingDay.coerceIn(1, 28)
    val closedCycleDate = if (today.dayOfMonth >= safeDay) {
        today.withDayOfMonth(safeDay)
    } else {
        today.minusMonths(1).withDayOfMonth(safeDay)
    }
    return closedCycleDate.toString().take(7)
}

private fun resolveCurrentOpenMonthKey(today: LocalDate, closingDay: Int): String {
    val safeDay = closingDay.coerceIn(1, 28)
    val openCycleDate = if (today.dayOfMonth < safeDay) {
        today.withDayOfMonth(safeDay)
    } else {
        today.plusMonths(1).withDayOfMonth(safeDay)
    }
    return openCycleDate.toString().take(7)
}

private fun formatCycleRangeLabel(monthKey: String?, closingDay: Int): String {
    if (monthKey.isNullOrBlank()) return "Período"
    return runCatching {
        val ym = YearMonth.parse(monthKey.take(7))
        val safeDay = closingDay.coerceIn(1, 28)
        val endDate = ym.atDay(safeDay)
        val startDate = endDate.minusMonths(1)
        val fmt = DateTimeFormatter.ofPattern("dd/MM")
        "${startDate.format(fmt)} al ${endDate.format(fmt)}"
    }.getOrElse { monthKey }
}

private fun formatClosingShortLabel(monthKey: String?, closingDay: Int): String {
    if (monthKey.isNullOrBlank()) return "Cierre"
    return runCatching {
        val ym = YearMonth.parse(monthKey.take(7))
        val safeDay = closingDay.coerceIn(1, 28)
        val endDate = ym.atDay(safeDay)
        "Cierre ${endDate.format(DateTimeFormatter.ofPattern("dd/MM"))}"
    }.getOrElse { monthKey }
}

@Composable
fun CardDetailScreen(
    card: AccountDto,
    onBackClick: () -> Unit,
    isPrivacyActive: Boolean,
    modifier: Modifier = Modifier,
    onDataChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val maskValue = if (isPrivacyActive) "••••••••" else null

    val cardDao = AppDatabase.getDatabase(context).creditCardDao()
    val cardId = card.uid ?: card.id ?: ""
    val closingDay = (card.closing_day ?: card.closingDay ?: 28).coerceIn(1, 28)
    val dueDay = (card.due_day ?: card.dueDay ?: 19).coerceIn(1, 28)

    val currencyCode = normalizeCardCurrencyCode(card.currencyCode ?: card.currency, card.title ?: card.name)
    val currencySymbol = cardCurrencySymbol(currencyCode)

    var projections by remember { mutableStateOf<List<CreditCardProjectionDto>>(emptyList()) }
    var selectedMonthDetails by remember { mutableStateOf<List<CreditCardDetailDto>>(emptyList()) }
    var activeInstallments by remember { mutableStateOf<List<CreditCardDetailDto>>(emptyList()) }
    var selectedMonthKey by remember { mutableStateOf<String?>(null) }
    var isLoadingDetails by remember { mutableStateOf(false) }
    var isLoadingProjections by remember { mutableStateOf(true) }

    var showPayDialog by remember { mutableStateOf(false) }
    var availableAccounts by remember { mutableStateOf<List<AccountDto>>(emptyList()) }
    var selectedSourceAccount by remember { mutableStateOf<AccountDto?>(null) }
    var paymentStatusMessage by remember { mutableStateOf("") }
    var isPaying by remember { mutableStateOf(false) }
    var paymentDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var expandedAccountDropdown by remember { mutableStateOf(false) }

    val today = LocalDate.now()
    val closedMonthKey = remember(today, closingDay) { resolveLatestClosedMonthKey(today, closingDay) }
    val currentOpenMonthKey = remember(today, closingDay) { resolveCurrentOpenMonthKey(today, closingDay) }

    suspend fun loadMatchingPaymentAccounts(): List<AccountDto> {
        val localAccounts = AppDatabase.getDatabase(context).accountDao().getLocalAccounts()
        return localAccounts
            .filter {
                val t = (it.type ?: "").lowercase()
                t != "credit_card" && t != "tarjeta" && it.uid != cardId
            }
            .map { localAcc ->
                AccountDto(
                    id = localAcc.uid,
                    uid = localAcc.uid,
                    name = localAcc.title,
                    title = localAcc.title,
                    type = localAcc.type ?: "cash",
                    currency = localAcc.currencyCode,
                    currencyCode = localAcc.currencyCode,
                    balance = localAcc.balance,
                    closing_day = localAcc.closing_day,
                    due_day = localAcc.due_day
                )
            }
            .filter { acc ->
                normalizeCardCurrencyCode(acc.currencyCode ?: acc.currency, acc.title ?: acc.name) == currencyCode
            }
    }

    fun mapProjectionsForCard(all: List<LocalCreditCardProjectionEntity>): List<CreditCardProjectionDto> {
        return all
            .filter { it.cardUid == cardId }
            .sortedBy { it.month ?: "9999-99" }
            .map { lp ->
                CreditCardProjectionDto(
                    cardUid = lp.cardUid,
                    cardId = lp.cardUid,
                    cardTitle = lp.cardTitle,
                    month = lp.month,
                    total_expense = lp.totalExpense,
                    total_income = lp.totalIncome,
                    net_total = lp.netTotal
                )
            }
    }

    fun mapDetailDto(ld: LocalCreditCardDetailEntity): CreditCardDetailDto {
        return CreditCardDetailDto(
            id = ld.id,
            installment_number = ld.installmentNumber,
            total_installments = ld.totalInstallments,
            amount = ld.amount,
            due_date = ld.dueDate,
            status = ld.status,
            purchase_date = ld.purchaseDate,
            description = ld.description,
            tag_title = ld.tagTitle,
            subcategory_title = ld.subcategoryTitle,
            parent_category_title = ld.parentCategoryTitle,
            item_type = ld.itemType
        )
    }

    LaunchedEffect(cardId) {
        isLoadingProjections = true
        try {
            availableAccounts = loadMatchingPaymentAccounts()
            val localProjections = cardDao.getLocalProjections()
            val cardProjections = mapProjectionsForCard(localProjections)
            projections = cardProjections

            val allCardDetails = cardDao.getAllDetailsByCard(cardId)
            val focusMonth = if (allCardDetails.any { it.month == currentOpenMonthKey && it.status == "pending" }) {
                currentOpenMonthKey
            } else {
                cardProjections.firstOrNull { (it.net_total ?: 0.0) > 0.0 }?.month ?: currentOpenMonthKey
            }
            activeInstallments = allCardDetails
                .filter { it.month == focusMonth && it.status == "pending" && it.totalInstallments > 1 }
                .map { mapDetailDto(it) }
        } finally {
            isLoadingProjections = false
        }
    }

    fun loadDetailsForMonth(month: String) {
        scope.launch {
            isLoadingDetails = true
            selectedMonthKey = month
            try {
                val localDetails = cardDao.getLocalDetails(cardId, month)
                selectedMonthDetails = localDetails
                    .filter { it.status == "pending" }
                    .map { mapDetailDto(it) }
            } finally {
                isLoadingDetails = false
            }
        }
    }

    fun openPaymentDialog() {
        scope.launch {
            val matchingAccounts = loadMatchingPaymentAccounts()
            availableAccounts = matchingAccounts
            selectedSourceAccount = matchingAccounts.firstOrNull()
            paymentDate = LocalDate.now().toString()
            showPayDialog = true
        }
    }

    val closedProjection = projections.find { it.month == closedMonthKey }
        ?: projections.firstOrNull { (it.month ?: "") <= closedMonthKey && (it.net_total ?: 0.0) > 0.0 }
    val currentOpenProjection = projections.find { it.month == currentOpenMonthKey }

    val closedMonthToPay = closedProjection?.month ?: closedMonthKey
    val closedTotal = closedProjection?.net_total ?: 0.0
    val currentOpenTotal = currentOpenProjection?.net_total ?: 0.0
    val futureTotal = projections
        .filter { (it.month ?: "") > currentOpenMonthKey }
        .sumOf { it.net_total ?: 0.0 }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF090D16))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                TextButton(onClick = onBackClick, contentPadding = PaddingValues(0.dp)) {
                    Text(text = "← Volver a Tarjetas", color = Color(0xFF3B82F6), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // 1. TARJETA VISUAL
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF0F172A))
                            ),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(text = "TARJETA DE CRÉDITO • $currencyCode", fontSize = 10.sp, color = Color(0xFF93C5FD), fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text(text = card.title ?: card.name ?: "Tarjeta", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Black)
                            }
                            Text(text = "💳", fontSize = 28.sp)
                        }

                        Text(
                            text = maskValue ?: "•••• •••• •••• ${card.uid.takeLast(4)}",
                            fontSize = 14.sp,
                            color = Color(0xFFCBD5E1),
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            letterSpacing = 2.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(text = "CIERRE", fontSize = 9.sp, color = Color(0xFF94A3B8), fontWeight = FontWeight.Bold)
                                Text(text = "Día $closingDay", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(text = "VENCIMIENTO", fontSize = 9.sp, color = Color(0xFF94A3B8), fontWeight = FontWeight.Bold)
                                Text(text = "Día $dueDay", fontSize = 12.sp, color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2. RESUMEN CERRADO (A PAGAR) Y RESUMEN ACTUAL (EN CURSO)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                        border = BorderStroke(1.dp, if (closedTotal > 0.0) Color(0xFFEF4444) else Color(0xFF232F48)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { loadDetailsForMonth(closedMonthToPay) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(text = "RESUMEN CERRADO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                            Text(
                                text = formatCycleRangeLabel(closedMonthToPay, closingDay),
                                fontSize = 9.sp,
                                color = Color(0xFFCBD5E1)
                            )
                            val closedTotalText = maskValue ?: "$currencySymbol ${String.format("%,.2f", closedTotal)}"
                            Text(
                                text = closedTotalText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = if (closedTotal > 0.0) Color(0xFFEF4444) else Color(0xFF10B981)
                            )

                            Button(
                                onClick = { openPaymentDialog() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth(),
                                enabled = closedTotal > 0.0
                            ) {
                                Text(
                                    text = if (closedTotal > 0.0) "Pagar Resumen 💸" else "Sin saldo a pagar",
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                        border = BorderStroke(1.dp, Color(0xFF232F48)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { loadDetailsForMonth(currentOpenMonthKey) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(text = "RESUMEN ACTUAL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                            Text(
                                text = formatCycleRangeLabel(currentOpenMonthKey, closingDay),
                                fontSize = 9.sp,
                                color = Color(0xFF93C5FD)
                            )
                            val currentOpenText = maskValue ?: "$currencySymbol ${String.format("%,.2f", currentOpenTotal)}"
                            Text(text = currentOpenText, fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFFF59E0B))
                            Text(
                                text = "Futuros: ${maskValue ?: "$currencySymbol ${String.format("%,.2f", futureTotal)}"}",
                                fontSize = 9.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }

            if (paymentStatusMessage.isNotBlank()) {
                item {
                    Text(text = paymentStatusMessage, fontSize = 12.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                }
            }

            // 3. VENCIMIENTOS / CIERRES POR PERÍODO
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                    border = BorderStroke(1.dp, Color(0xFF232F48)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(text = "📅", fontSize = 14.sp)
                            Text(text = "Períodos de Cierre", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF1F5F9))
                        }

                        val visibleProjections = projections.filter {
                            (it.net_total ?: 0.0) > 0.0 || it.month == closedMonthToPay || it.month == currentOpenMonthKey
                        }.take(4)

                        if (isLoadingProjections) {
                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color(0xFF3B82F6))
                            }
                        } else if (visibleProjections.isEmpty()) {
                            Text(text = "No hay cuotas pendientes registradas.", fontSize = 12.sp, color = Color(0xFF94A3B8))
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                visibleProjections.forEach { proj ->
                                    val mKey = proj.month ?: ""
                                    val formattedAmount = maskValue ?: "$currencySymbol ${String.format("%,.2f", proj.net_total ?: 0.0)}"
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF090D16)),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selectedMonthKey == mKey) Color(0xFF3B82F6) else Color(0xFF232F48)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { loadDetailsForMonth(mKey) }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = formatClosingShortLabel(mKey, closingDay),
                                                fontSize = 10.sp,
                                                color = Color(0xFF94A3B8),
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = formatCycleRangeLabel(mKey, closingDay),
                                                fontSize = 8.sp,
                                                color = Color(0xFF64748B)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(text = formattedAmount, fontSize = 11.sp, color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(text = "Ver detalle 🔍", fontSize = 8.sp, color = Color(0xFF3B82F6))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. DETALLE DE CONSUMOS DEL PERÍODO
            if (selectedMonthKey != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                        border = BorderStroke(1.dp, Color(0xFF3B82F6)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "🛒 Detalle: ${formatClosingShortLabel(selectedMonthKey, closingDay)}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF60A5FA)
                                    )
                                    Text(
                                        text = formatCycleRangeLabel(selectedMonthKey, closingDay),
                                        fontSize = 10.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                                TextButton(onClick = { selectedMonthKey = null }, contentPadding = PaddingValues(0.dp)) {
                                    Text(text = "Cerrar ✕", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                }
                            }

                            if (isLoadingDetails) {
                                Box(modifier = Modifier.fillMaxWidth().padding(10.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color(0xFF3B82F6))
                                }
                            } else if (selectedMonthDetails.isEmpty()) {
                                Text(text = "No hay consumos pendientes en este período.", fontSize = 11.sp, color = Color(0xFF94A3B8))
                            } else {
                                selectedMonthDetails.forEach { detail ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF090D16), RoundedCornerShape(8.dp))
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = detail.description ?: "Gasto", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF1F5F9))
                                            Text(
                                                text = "${detail.purchase_date ?: ""} • ${detail.parent_category_title ?: ""} • Cuota ${detail.installment_number}/${detail.total_installments}",
                                                fontSize = 10.sp,
                                                color = Color(0xFF94A3B8)
                                            )
                                        }
                                        Text(
                                            text = maskValue ?: "$currencySymbol ${String.format("%,.2f", detail.amount ?: 0.0)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFEF4444)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. PLANES VIGENTES EN CUOTAS
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                    border = BorderStroke(1.dp, Color(0xFF232F48)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(text = "📦", fontSize = 14.sp)
                            Text(text = "Planes Vigentes en Cuotas", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF1F5F9))
                        }

                        if (activeInstallments.isEmpty()) {
                            Text(text = "No hay compras en cuotas activas en el ciclo actual.", fontSize = 12.sp, color = Color(0xFF94A3B8))
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeInstallments.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF090D16), RoundedCornerShape(8.dp))
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = item.description ?: "Compra", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF1F5F9))
                                            Text(text = "${card.title ?: card.name ?: "Tarjeta"} • Cuota ${item.installment_number} de ${item.total_installments}", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                        }
                                        Text(
                                            text = maskValue ?: "$currencySymbol ${String.format("%,.2f", item.amount ?: 0.0)} / mes",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFEF4444)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // MODAL DE PAGO DE RESUMEN CERRADO
        if (showPayDialog) {
            AlertDialog(
                onDismissRequest = { showPayDialog = false },
                containerColor = Color(0xFF131B2E),
                title = {
                    Text(text = "💳 Pagar Resumen Cerrado ($currencyCode)", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Período: ${formatClosingShortLabel(closedMonthToPay, closingDay)} (${formatCycleRangeLabel(closedMonthToPay, closingDay)})",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8)
                        )
                        Text(text = "Monto Total: $currencySymbol ${String.format("%,.2f", closedTotal)}", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color(0xFF34D399))

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(text = "Fecha de Pago:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF1F5F9))
                            OutlinedTextField(
                                value = paymentDate,
                                onValueChange = { paymentDate = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF3B82F6),
                                    unfocusedBorderColor = Color(0xFF232F48),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(text = "Pagar desde (Cuenta en $currencyCode):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF1F5F9))

                            if (availableAccounts.isEmpty()) {
                                Text(
                                    text = "No hay cuentas de pago en $currencyCode disponibles.",
                                    fontSize = 11.sp,
                                    color = Color(0xFFEF4444)
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    val selectedAccCode = selectedSourceAccount?.let {
                                        normalizeCardCurrencyCode(it.currencyCode ?: it.currency, it.title ?: it.name)
                                    } ?: currencyCode
                                    val selectedAccSym = cardCurrencySymbol(selectedAccCode)
                                    OutlinedButton(
                                        onClick = { expandedAccountDropdown = true },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                        border = BorderStroke(1.dp, Color(0xFF3B82F6))
                                    ) {
                                        val accLabel = selectedSourceAccount?.title ?: selectedSourceAccount?.name ?: "Seleccionar cuenta"
                                        val accBal = selectedSourceAccount?.balance ?: 0.0
                                        Text(text = "$accLabel ($selectedAccSym ${String.format("%,.2f", accBal)})")
                                    }

                                    DropdownMenu(
                                        expanded = expandedAccountDropdown,
                                        onDismissRequest = { expandedAccountDropdown = false }
                                    ) {
                                        availableAccounts.forEach { acc ->
                                            val accCode = normalizeCardCurrencyCode(acc.currencyCode ?: acc.currency, acc.title ?: acc.name)
                                            val accSym = cardCurrencySymbol(accCode)
                                            DropdownMenuItem(
                                                text = {
                                                    Text(text = "${acc.title ?: acc.name} • $accSym ${String.format("%,.2f", acc.balance)} ($accCode)")
                                                },
                                                onClick = {
                                                    selectedSourceAccount = acc
                                                    expandedAccountDropdown = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    val chosenAcc = selectedSourceAccount
                    val chosenAccCurrency = chosenAcc?.let {
                        normalizeCardCurrencyCode(it.currencyCode ?: it.currency, it.title ?: it.name)
                    }
                    val isSameCurrency = chosenAcc != null && chosenAccCurrency == currencyCode

                    Button(
                        onClick = {
                            scope.launch {
                                isPaying = true
                                try {
                                    val sourceUid = chosenAcc?.uid ?: chosenAcc?.id
                                    val monthStr = closedMonthToPay
                                    val amountToPay = closedTotal

                                    if (sourceUid != null && isSameCurrency && amountToPay > 0.0 && monthStr.isNotBlank()) {
                                        val db = AppDatabase.getDatabase(context)
                                        val pendingDao = db.pendingTransactionDao()
                                        val accountDao = db.accountDao()
                                        val transactionDao = db.transactionDao()
                                        val cardDao = db.creditCardDao()

                                        pendingDao.insertTransaction(
                                            PendingTransactionEntity(
                                                type = "PAY_CREDIT_CARD",
                                                accountUid = sourceUid,
                                                targetAccountUid = cardId,
                                                amount = amountToPay,
                                                comment = monthStr,
                                                date = paymentDate
                                            )
                                        )

                                        val localAccounts = accountDao.getLocalAccounts()
                                        val updatedAccounts = localAccounts.map { acc ->
                                            when (acc.uid) {
                                                sourceUid -> {
                                                    val newBalance = acc.balance - amountToPay
                                                    selectedSourceAccount = selectedSourceAccount?.copy(balance = newBalance)
                                                    acc.copy(balance = newBalance)
                                                }
                                                cardId -> {
                                                    val newCardBalance = acc.balance + amountToPay
                                                    acc.copy(balance = newCardBalance)
                                                }
                                                else -> acc
                                            }
                                        }
                                        accountDao.saveAccounts(updatedAccounts)

                                        cardDao.markInstallmentsAsPaid(cardUid = cardId, month = monthStr)

                                        val currentLocalProjections = cardDao.getLocalProjections()
                                        val updatedLocalProjections = currentLocalProjections.map { lp ->
                                            if (lp.cardUid == cardId && lp.month == monthStr) {
                                                lp.copy(totalExpense = 0.0, netTotal = 0.0)
                                            } else {
                                                lp
                                            }
                                        }
                                        cardDao.saveProjections(updatedLocalProjections)

                                        val txUid = "local_pay_cc_${System.currentTimeMillis()}"
                                        transactionDao.saveTransactions(
                                            listOf(
                                                LocalTransactionEntity(
                                                    uid = txUid,
                                                    type = "EXPENSE",
                                                    accountUid = sourceUid,
                                                    categoryUid = null,
                                                    tag = "Pago Tarjeta",
                                                    amount = amountToPay,
                                                    date = paymentDate,
                                                    comment = "Pago Resumen ${card.title ?: card.name} (${formatClosingShortLabel(monthStr, closingDay)})",
                                                    accountTitle = selectedSourceAccount?.title ?: selectedSourceAccount?.name ?: "Cuenta",
                                                    categoryTitle = "Tarjeta de Crédito"
                                                )
                                            )
                                        )

                                        paymentStatusMessage = "¡${formatClosingShortLabel(monthStr, closingDay)} ($currencyCode) pagado con éxito!"
                                        projections = mapProjectionsForCard(updatedLocalProjections)
                                        if (selectedMonthKey == monthStr) {
                                            selectedMonthDetails = emptyList()
                                        }
                                        onDataChanged()
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    paymentStatusMessage = "Error al procesar el pago local: ${e.message}"
                                } finally {
                                    isPaying = false
                                    showPayDialog = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        enabled = !isPaying && closedTotal > 0.0 && isSameCurrency
                    ) {
                        Text(text = if (isPaying) "Procesando..." else "Confirmar y Pagar", color = Color.White, fontSize = 12.sp)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPayDialog = false }) {
                        Text(text = "Cancelar", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                }
            )
        }
    }
}