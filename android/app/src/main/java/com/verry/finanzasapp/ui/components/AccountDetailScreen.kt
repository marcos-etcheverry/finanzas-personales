package com.verry.finanzasapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.TransactionDto
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun AccountDetailScreen(
    account: AccountDto,
    transactionsList: List<TransactionDto>,
    onBackClick: () -> Unit,
    isPrivacyActive: Boolean,
    modifier: Modifier = Modifier
) {
    val maskValue = if (isPrivacyActive) "••••••••" else null
    var selectedPeriod by remember { mutableStateOf("month") } // "week", "month", "year", "all"

    // 1. Filtrar transacciones de esta cuenta específica
    val accountTransactions = transactionsList.filter { tx ->
        tx.accountUid == account.uid
    }

    // 2. Aplicar filtro por período de fechas
    val currentDate = LocalDate.now()
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    val filteredTransactions = accountTransactions.filter { tx ->
        try {
            val rawDate = tx.date ?: LocalDate.now().toString()
            val txDate = LocalDate.parse(rawDate.take(10), formatter)

            when (selectedPeriod) {
                "week" -> {
                    val startOfWeek = currentDate.with(java.time.DayOfWeek.MONDAY)
                    val endOfWeek = currentDate.with(java.time.DayOfWeek.SUNDAY)
                    !txDate.isBefore(startOfWeek) && !txDate.isAfter(endOfWeek)
                }
                "month" -> txDate.year == currentDate.year && txDate.month == currentDate.month
                "year" -> txDate.year == currentDate.year
                else -> true // "all"
            }
        } catch (e: Exception) {
            true // Fallback defensivo si el formato de fecha difiere
        }
    }.sortedByDescending { it.date ?: "" }

    // 3. Calcular métricas del período filtrado
    val periodIncome = filteredTransactions.filter { it.type?.uppercase() == "INCOME" }.sumOf { it.amount ?: 0.0 }
    val periodExpense = filteredTransactions.filter { it.type?.uppercase() == "EXPENSE" }.sumOf { it.amount ?: 0.0 }
    val periodNet = periodIncome - periodExpense

    // --- FALLBACK DEFENSIVO DE MONEDA ---
    val rawCurrency = (account.currencyCode ?: account.currency ?: "").uppercase()
    val accountTitleUpper = (account.title ?: account.name ?: "").uppercase()
    val accountCurrencyCode = when {
        rawCurrency.isNotBlank() -> rawCurrency
        accountTitleUpper.contains("USD") || accountTitleUpper.contains("DÓLAR") || accountTitleUpper.contains("DOLAR") -> "USD"
        accountTitleUpper.contains("EUR") || accountTitleUpper.contains("EURO") -> "EUR"
        else -> "ARS"
    }
    val currencySymbol = when (accountCurrencyCode) {
        "USD", "US$" -> "US$"
        "EUR", "€" -> "€"
        else -> "$"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Botón volver
        item {
            TextButton(onClick = onBackClick, contentPadding = PaddingValues(0.dp)) {
                Text(text = "← Volver al Listado", color = Color(0xFF3B82F6), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Cabecera de la cuenta y saldo actual
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                border = BorderStroke(1.dp, Color(0xFF232F48)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "AUDITORÍA DE CUENTA", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                    Text(text = account.title ?: account.name ?: "Cuenta", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White)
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

        // Selector de Período (Chips)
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

        // Resumen del período seleccionado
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

        // Listado de movimientos filtrados
        item {
            Text(
                text = "Movimientos en el período (${filteredTransactions.size})",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF1F5F9)
            )
        }

        if (filteredTransactions.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(text = "No hay movimientos para este período.", fontSize = 12.sp, color = Color(0xFF94A3B8))
                }
            }
        } else {
            items(filteredTransactions) { tx ->
                val typeUpper = tx.type?.uppercase() ?: ""

                val (amountColor, sign) = when (typeUpper) {
                    "INCOME" -> Pair(Color(0xFF10B981), "+")
                    "EXPENSE" -> Pair(Color(0xFFEF4444), "-")
                    "TRANSFER" -> {
                        val isInbound = tx.uid.contains("_in_") || (tx.comment?.contains("desde", ignoreCase = true) == true)
                        if (isInbound) Pair(Color(0xFF3B82F6), "+") else Pair(Color(0xFF3B82F6), "-")
                    }
                    else -> Pair(Color.White, "")
                }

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
                            Text(text = "${tx.date ?: ""} • ${tx.categoryTitle ?: "Sin categoría"}", fontSize = 10.sp, color = Color(0xFF94A3B8))
                        }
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