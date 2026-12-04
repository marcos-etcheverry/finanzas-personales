package com.verry.finanzasapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.verry.finanzasapp.network.TransactionDto
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private fun parseDetailTxDate(raw: String?): LocalDate? {
    val clean = (raw ?: "").trim().take(10)
    if (clean.isBlank()) return null
    return runCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yyyy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE) }
        .getOrNull()
}

private fun formatDetailDateHeader(date: LocalDate, today: LocalDate): String {
    if (date == LocalDate.MIN) return "Sin fecha"
    val formatted = date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    return when (date) {
        today -> "Hoy · $formatted"
        today.minusDays(1) -> "Ayer · $formatted"
        else -> formatted
    }
}

@Composable
fun TransactionDetailScreen(
    title: String,
    transactions: List<TransactionDto>,
    totalAmount: Double,
    onBackClick: () -> Unit,
    isPrivacyActive: Boolean,
    modifier: Modifier = Modifier
) {
    val maskValue = if (isPrivacyActive) "••••••••" else null
    val isIncome = title.contains("Ingreso", ignoreCase = true)
    val accentColor = if (isIncome) Color(0xFF10B981) else Color(0xFFEF4444)
    val today = remember { LocalDate.now() }

    fun getCurrencySymbol(accountTitle: String?): String {
        val upper = (accountTitle ?: "").uppercase()
        return when {
            upper.contains("USD") || upper.contains("DÓLAR") || upper.contains("DOLAR") -> "US$"
            upper.contains("EUR") || upper.contains("EURO") -> "EUR"
            else -> "$"
        }
    }

    val globalCurrencySymbol = getCurrencySymbol(transactions.firstOrNull()?.accountTitle)

    val sortedTransactions = remember(transactions) {
        transactions.sortedByDescending { parseDetailTxDate(it.date) ?: LocalDate.MIN }
    }

    val groupedByDate = remember(sortedTransactions) {
        sortedTransactions
            .groupBy { parseDetailTxDate(it.date) ?: LocalDate.MIN }
            .toSortedMap(compareByDescending { it })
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
                Text(text = "← Volver al Dashboard", color = Color(0xFF3B82F6), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                border = BorderStroke(1.dp, Color(0xFF232F48)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = title.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                    Text(
                        text = maskValue ?: "$globalCurrencySymbol ${String.format("%,.2f", totalAmount)}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor
                    )
                    Text(text = "Total de movimientos en el período: ${sortedTransactions.size}", fontSize = 11.sp, color = Color(0xFF94A3B8))
                }
            }
        }

        item {
            Text(
                text = "Movimientos por fecha",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF1F5F9)
            )
        }

        if (groupedByDate.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(text = "No hay transacciones registradas para este período.", fontSize = 12.sp, color = Color(0xFF94A3B8))
                }
            }
        } else {
            groupedByDate.forEach { (groupDate, dayTxList) ->
                val daySum = dayTxList.sumOf { it.amount ?: 0.0 }
                val daySign = if (isIncome) "+" else "-"

                item(key = "header_$groupDate") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDetailDateHeader(groupDate, today),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF93C5FD)
                        )
                        Text(
                            text = maskValue ?: "$daySign$globalCurrencySymbol ${String.format("%,.2f", abs(daySum))}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                }

                items(dayTxList, key = { it.uid }) { tx ->
                    val sign = if (isIncome) "+" else "-"
                    val txCurrencySymbol = getCurrencySymbol(tx.accountTitle)

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                        border = BorderStroke(1.dp, Color(0xFF232F48)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = tx.comment ?: tx.categoryTitle ?: "Movimiento", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(text = "${tx.accountTitle ?: "Cuenta"} • ${tx.categoryTitle ?: "Sin categoría"}", fontSize = 10.sp, color = Color(0xFF94A3B8))
                            }
                            Text(
                                text = maskValue ?: "$sign $txCurrencySymbol ${String.format("%,.2f", tx.amount ?: 0.0)}",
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