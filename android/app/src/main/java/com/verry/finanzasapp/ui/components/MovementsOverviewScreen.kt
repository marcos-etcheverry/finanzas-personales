package com.verry.finanzasapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.CategoryDto
import com.verry.finanzasapp.network.TransactionDto
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToLong

private data class CategoryGroupSummary(
    val key: String,
    val title: String,
    val iconValue: String,
    val totalAmount: Double,
    val percentage: Float,
    val color: Color,
    val movements: List<TransactionDto>
)

private data class RowVisualStyle(
    val badgeText: String,
    val badgeColor: Color,
    val amountColor: Color,
    val sign: String
)

private val DonutPalette = listOf(
    Color(0xFF3B82F6),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFFEF4444),
    Color(0xFF8B5CF6),
    Color(0xFF06B6D4),
    Color(0xFFEC4899),
    Color(0xFF84CC16)
)

private fun parseOverviewDate(raw: String?): LocalDate? {
    val clean = (raw ?: "").trim().take(10)
    if (clean.isBlank()) return null
    return runCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd/MM/yyyy")) }
        .recoverCatching { LocalDate.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE) }
        .getOrNull()
}

private fun formatOverviewDayHeader(date: LocalDate, today: LocalDate): String {
    if (date == LocalDate.MIN) return "Sin fecha"
    val formatted = date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    return when (date) {
        today -> "Hoy · $formatted"
        today.minusDays(1) -> "Ayer · $formatted"
        else -> formatted
    }
}

private fun stepAnchorDate(anchor: LocalDate, period: String, step: Int): LocalDate {
    return when (period) {
        "day" -> anchor.plusDays(step.toLong())
        "week" -> anchor.plusWeeks(step.toLong())
        "month" -> anchor.plusMonths(step.toLong())
        "year" -> anchor.plusYears(step.toLong())
        else -> anchor
    }
}

private fun isDateInPeriod(date: LocalDate, anchor: LocalDate, period: String): Boolean {
    return when (period) {
        "day" -> date == anchor
        "week" -> {
            val start = anchor.with(DayOfWeek.MONDAY)
            val end = anchor.with(DayOfWeek.SUNDAY)
            !date.isBefore(start) && !date.isAfter(end)
        }
        "month" -> date.year == anchor.year && date.month == anchor.month
        "year" -> date.year == anchor.year
        else -> true
    }
}

private fun formatPeriodLabel(anchor: LocalDate, period: String): String {
    val spanishLocale = Locale("es", "AR")
    return when (period) {
        "day" -> anchor.format(DateTimeFormatter.ofPattern("dd MMM yyyy", spanishLocale))
        "week" -> {
            val start = anchor.with(DayOfWeek.MONDAY)
            val end = anchor.with(DayOfWeek.SUNDAY)
            "${start.dayOfMonth} ${start.format(DateTimeFormatter.ofPattern("MMM", spanishLocale))} – ${end.dayOfMonth} ${end.format(DateTimeFormatter.ofPattern("MMM", spanishLocale))}"
        }
        "month" -> anchor.format(DateTimeFormatter.ofPattern("MMMM yyyy", spanishLocale))
            .replaceFirstChar { it.uppercase() }
        "year" -> anchor.year.toString()
        else -> "Todos los períodos"
    }
}

private fun looksLikeMedia(iconValue: String): Boolean {
    return FastImages.looksLikeFile(iconValue) ||
            iconValue.contains("uploads/") ||
            iconValue.endsWith(".png", true) ||
            iconValue.endsWith(".jpg", true) ||
            iconValue.endsWith(".jpeg", true) ||
            iconValue.endsWith(".webp", true)
}

private fun isInboundTransfer(tx: TransactionDto): Boolean {
    val c = (tx.comment ?: "").trim()
    return tx.uid.contains("_in_") ||
            c.startsWith("Desde ", ignoreCase = true)
}

private fun isOutboundTransfer(tx: TransactionDto): Boolean {
    val c = (tx.comment ?: "").trim()
    return tx.uid.contains("_out_") ||
            c.startsWith("A ", ignoreCase = true)
}

private fun isExplicitTransferLeg(tx: TransactionDto): Boolean {
    return isInboundTransfer(tx) || isOutboundTransfer(tx)
}

private fun deduplicateOverviewTransactions(list: List<TransactionDto>): List<TransactionDto> {
    val byUid = linkedMapOf<String, TransactionDto>()
    for (tx in list) {
        if (tx.uid.isNotBlank()) {
            byUid.putIfAbsent(tx.uid, tx)
        }
    }
    val uniqueByUid = if (byUid.isNotEmpty()) byUid.values.toList() else list

    val nonTransfers = mutableListOf<TransactionDto>()
    val transfers = mutableListOf<TransactionDto>()
    for (tx in uniqueByUid) {
        if ((tx.type ?: "").equals("TRANSFER", ignoreCase = true)) {
            transfers.add(tx)
        } else {
            nonTransfers.add(tx)
        }
    }

    // 1) Deduplicación de Gastos e Ingresos
    val seenStandard = HashSet<String>()
    val cleanStandard = ArrayList<TransactionDto>(nonTransfers.size)
    for (tx in nonTransfers) {
        val normDate = parseOverviewDate(tx.date)?.toString() ?: (tx.date ?: "").trim().take(10)
        val normAmt = (abs(tx.amount ?: 0.0) * 100.0).roundToLong()
        val normType = (tx.type ?: "").trim().uppercase()
        val normAcc = (tx.accountUid ?: tx.accountTitle ?: "").trim().lowercase()
        val normCat = (tx.categoryUid ?: tx.categoryTitle ?: "").trim().lowercase()
        val normLabel = (tx.comment?.trim()?.takeIf { it.isNotBlank() }
            ?: tx.categoryTitle?.trim().orEmpty()).lowercase()
        val semanticKey = "$normType|$normAcc|$normCat|$normDate|$normAmt|$normLabel"
        if (seenStandard.add(semanticKey)) {
            cleanStandard.add(tx)
        }
    }

    // 2) Deduplicación de Transferencias:
    // Evita mostrar el par local ("A Efectivo" / "Desde Galicia") junto con los registros
    // sincronizados genéricos ("Transferencia") de la misma fecha y monto.
    val transfersByDate = transfers.groupBy {
        parseOverviewDate(it.date)?.toString() ?: (it.date ?: "").trim().take(10)
    }

    val cleanTransfers = mutableListOf<TransactionDto>()
    for ((_, dayTransfers) in transfersByDate) {
        val explicitLegs = dayTransfers.filter { isExplicitTransferLeg(it) }
        val genericLegs = dayTransfers.filter { !isExplicitTransferLeg(it) }

        val explicitAmounts = explicitLegs.map { (abs(it.amount ?: 0.0) * 100.0).roundToLong() }.toSet()

        val seenExplicitKeys = HashSet<String>()
        for (leg in explicitLegs) {
            val dir = if (isInboundTransfer(leg)) "IN" else "OUT"
            val accKey = (leg.accountUid ?: leg.accountTitle ?: "").trim().lowercase()
            val amtKey = (abs(leg.amount ?: 0.0) * 100.0).roundToLong()
            val commentKey = (leg.comment ?: "").trim().lowercase()
            if (seenExplicitKeys.add("$dir|$accKey|$amtKey|$commentKey")) {
                cleanTransfers.add(leg)
            }
        }

        val seenGenericKeys = HashSet<String>()
        for (gen in genericLegs) {
            val amtKey = (abs(gen.amount ?: 0.0) * 100.0).roundToLong()
            // Si ya existe un par explícito para ese mismo monto y día, omitimos los genéricos duplicados
            if (amtKey in explicitAmounts) continue

            val accKey = (gen.accountUid ?: gen.accountTitle ?: "").trim().lowercase()
            val commentKey = (gen.comment ?: "").trim().lowercase()
            if (seenGenericKeys.add("$accKey|$amtKey|$commentKey")) {
                cleanTransfers.add(gen)
            }
        }
    }

    return cleanStandard + cleanTransfers
}

private fun visualStyleForTx(tx: TransactionDto): RowVisualStyle {
    return when ((tx.type ?: "EXPENSE").uppercase()) {
        "INCOME" -> RowVisualStyle(
            badgeText = "Ingreso",
            badgeColor = Color(0xFF10B981),
            amountColor = Color(0xFF10B981),
            sign = "+"
        )
        "TRANSFER" -> {
            val inbound = isInboundTransfer(tx)
            if (inbound) {
                RowVisualStyle(
                    badgeText = "Entrada · Transf.",
                    badgeColor = Color(0xFF38BDF8),
                    amountColor = Color(0xFF38BDF8),
                    sign = "+"
                )
            } else {
                RowVisualStyle(
                    badgeText = "Salida · Transf.",
                    badgeColor = Color(0xFF3B82F6),
                    amountColor = Color(0xFF3B82F6),
                    sign = "-"
                )
            }
        }
        else -> RowVisualStyle(
            badgeText = "Gasto",
            badgeColor = Color(0xFFEF4444),
            amountColor = Color(0xFFEF4444),
            sign = "-"
        )
    }
}

@Composable
private fun DonutChartWithTotal(
    slices: List<CategoryGroupSummary>,
    centerText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(196.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val strokeWidth = 24.dp.toPx()
            val diameter = min(size.width, size.height) - strokeWidth
            val topLeft = Offset(
                x = (size.width - diameter) / 2f,
                y = (size.height - diameter) / 2f
            )
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = Color(0xFF1E293B),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )

            if (slices.isNotEmpty()) {
                var currentAngle = -90f
                slices.forEach { slice ->
                    val sweep = (slice.percentage / 100f) * 360f
                    if (sweep > 0.5f) {
                        drawArc(
                            color = slice.color,
                            startAngle = currentAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                    currentAngle += sweep
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = if (slices.isEmpty()) "Sin movimientos" else "Total período",
                fontSize = 10.sp,
                color = accentColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun MovementsOverviewScreen(
    transactionsList: List<TransactionDto>,
    categoriesList: List<CategoryDto>,
    accountsList: List<AccountDto>,
    isPrivacyActive: Boolean,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val maskValue = if (isPrivacyActive) "••••••••" else null
    var selectedType by remember { mutableStateOf("EXPENSE") } // "EXPENSE" | "INCOME" | "TRANSFER" | "ALL"
    var selectedPeriod by remember { mutableStateOf("month") } // "day" | "week" | "month" | "year"
    var anchorDate by remember { mutableStateOf(LocalDate.now()) }

    val uniqueTransactions = remember(transactionsList) {
        deduplicateOverviewTransactions(transactionsList)
    }

    val accountMap = remember(accountsList) { accountsList.associateBy { it.uid } }
    val categoryMap = remember(categoriesList) { categoriesList.associateBy { it.uid } }
    val today = remember { LocalDate.now() }

    fun symbolForAccount(accountUid: String?): String {
        val acc = accountUid?.let { accountMap[it] }
        val raw = (acc?.currencyCode ?: acc?.currency ?: "").uppercase()
        val titleUp = (acc?.title ?: acc?.name ?: "").uppercase()
        return when {
            raw.contains("USD") || raw.contains("US$") || raw.contains("DOL") || titleUp.contains("USD") -> "US$"
            raw.contains("EUR") || raw.contains("€") || titleUp.contains("EUR") -> "€"
            else -> "$"
        }
    }

    val periodTransactions = remember(uniqueTransactions, selectedType, selectedPeriod, anchorDate) {
        uniqueTransactions.filter { tx ->
            val txType = (tx.type ?: "").uppercase()
            val matchesType = when (selectedType) {
                "ALL" -> txType in setOf("EXPENSE", "INCOME", "TRANSFER")
                else -> txType == selectedType
            }
            if (!matchesType) return@filter false
            val parsedDate = parseOverviewDate(tx.date) ?: return@filter true
            isDateInPeriod(parsedDate, anchorDate, selectedPeriod)
        }.sortedWith(
            compareByDescending<TransactionDto> { parseOverviewDate(it.date) ?: LocalDate.MIN }
                .thenBy { if (isInboundTransfer(it)) 1 else 0 }
        )
    }

    val groupedByDate = remember(periodTransactions) {
        periodTransactions
            .groupBy { parseOverviewDate(it.date) ?: LocalDate.MIN }
            .toSortedMap(compareByDescending { it })
    }

    val totalAmount = remember(periodTransactions, selectedType) {
        if (selectedType == "TRANSFER") {
            val outbound = periodTransactions.filter { !isInboundTransfer(it) }
            val baseList = outbound.ifEmpty { periodTransactions }
            baseList.sumOf { abs(it.amount ?: 0.0) }
        } else {
            periodTransactions.sumOf { abs(it.amount ?: 0.0) }
        }
    }

    val groupedCategories = remember(periodTransactions, categoryMap, totalAmount, selectedType) {
        if (selectedType == "ALL" || periodTransactions.isEmpty() || totalAmount <= 0.0) {
            return@remember emptyList<CategoryGroupSummary>()
        }

        val sourceForDonut = if (selectedType == "TRANSFER") {
            val outbound = periodTransactions.filter { !isInboundTransfer(it) }
            outbound.ifEmpty { periodTransactions }
        } else {
            periodTransactions
        }

        val groups = sourceForDonut.groupBy { tx ->
            if (selectedType == "TRANSFER") {
                "transfer"
            } else {
                val cat = tx.categoryUid?.let { categoryMap[it] }
                val parent = cat?.parent_uid?.let { categoryMap[it] }
                parent?.uid ?: cat?.uid ?: (tx.categoryTitle?.takeIf { it.isNotBlank() } ?: "other")
            }
        }

        groups.entries.mapIndexed { idx, (key, items) ->
            val sum = items.sumOf { abs(it.amount ?: 0.0) }
            val pct = ((sum / totalAmount) * 100.0).toFloat()
            val sampleTx = items.first()
            val catObj = sampleTx.categoryUid?.let { categoryMap[it] }
            val parentObj = catObj?.parent_uid?.let { categoryMap[it] } ?: catObj

            val title = if (selectedType == "TRANSFER") {
                "Transferencias"
            } else {
                parentObj?.title?.takeIf { it.isNotBlank() }
                    ?: sampleTx.categoryTitle?.takeIf { it.isNotBlank() }
                    ?: "Otros"
            }

            val iconVal = if (selectedType == "TRANSFER") {
                "⇄"
            } else {
                parentObj?.icon ?: parentObj?.iconUrl ?: ""
            }

            CategoryGroupSummary(
                key = key,
                title = title,
                iconValue = iconVal,
                totalAmount = sum,
                percentage = pct,
                color = DonutPalette[idx % DonutPalette.size],
                movements = items
            )
        }.sortedByDescending { it.totalAmount }
    }

    val activeSymbol = remember(periodTransactions) {
        symbolForAccount(periodTransactions.firstOrNull()?.accountUid)
    }

    val accentColor = when (selectedType) {
        "INCOME" -> Color(0xFF10B981)
        "TRANSFER" -> Color(0xFF38BDF8)
        "ALL" -> Color(0xFF3B82F6)
        else -> Color(0xFFEF4444)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Pestañas Gastos / Ingresos / Transf. / Todo
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "EXPENSE" to "Gastos",
                        "INCOME" to "Ingresos",
                        "TRANSFER" to "Transf.",
                        "ALL" to "Todo"
                    ).forEach { (typeKey, label) ->
                        val active = selectedType == typeKey
                        Surface(
                            color = if (active) Color(0xFF131B2E) else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active) Color(0xFF3B82F6) else Color(0xFF232F48)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedType = typeKey }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) Color.White else Color(0xFF94A3B8),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Tarjeta de período + Donut (en Gastos, Ingresos y Transferencias)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                    border = BorderStroke(1.dp, Color(0xFF232F48)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "day" to "Día",
                                "week" to "Semana",
                                "month" to "Mes",
                                "year" to "Año"
                            ).forEach { (pKey, pLabel) ->
                                val isSel = selectedPeriod == pKey
                                Surface(
                                    color = if (isSel) Color(0xFF3B82F6) else Color(0xFF090D16),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            selectedPeriod = pKey
                                            anchorDate = LocalDate.now()
                                        }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = pLabel,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) Color.White else Color(0xFF94A3B8)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(
                                onClick = { anchorDate = stepAnchorDate(anchorDate, selectedPeriod, -1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = "Período anterior",
                                    tint = Color(0xFF94A3B8)
                                )
                            }

                            Text(
                                text = formatPeriodLabel(anchorDate, selectedPeriod),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF1F5F9)
                            )

                            IconButton(
                                onClick = { anchorDate = stepAnchorDate(anchorDate, selectedPeriod, 1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Período siguiente",
                                    tint = Color(0xFF94A3B8)
                                )
                            }
                        }

                        if (selectedType != "ALL") {
                            DonutChartWithTotal(
                                slices = groupedCategories,
                                centerText = maskValue ?: "$activeSymbol ${String.format("%,.2f", totalAmount)}",
                                accentColor = accentColor
                            )
                        } else {
                            Text(
                                text = "${periodTransactions.size} movimiento(s) en ${groupedByDate.size} día(s)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF93C5FD)
                            )
                        }
                    }
                }
            }

            // Encabezado del listado agrupado por fecha para TODAS las pestañas
            item {
                val sectionTitle = when (selectedType) {
                    "INCOME" -> "Ingresos por fecha (${periodTransactions.size})"
                    "TRANSFER" -> "Transferencias por fecha (${periodTransactions.size})"
                    "ALL" -> "Movimientos consolidados por fecha (${periodTransactions.size})"
                    else -> "Gastos por fecha (${periodTransactions.size})"
                }
                Text(
                    text = sectionTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF1F5F9)
                )
            }

            if (groupedByDate.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                        border = BorderStroke(1.dp, Color(0xFF232F48)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            Text(
                                text = "No hay movimientos en este período.",
                                fontSize = 12.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            } else {
                groupedByDate.forEach { (groupDate, dayMovements) ->
                    item(key = "day_header_${selectedType}_$groupDate") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatOverviewDayHeader(groupDate, today),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF93C5FD)
                            )
                            Text(
                                text = "${dayMovements.size} mov.",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    items(
                        dayMovements,
                        key = { "${selectedType}_${it.uid}_${it.hashCode()}" }
                    ) { tx ->
                        val typeUpper = (tx.type ?: "EXPENSE").uppercase()
                        val txSym = symbolForAccount(tx.accountUid)
                        val style = visualStyleForTx(tx)
                        val catObj = tx.categoryUid?.let { categoryMap[it] }
                        val iconVal = if (typeUpper == "TRANSFER") {
                            "⇄"
                        } else {
                            catObj?.icon ?: catObj?.iconUrl ?: ""
                        }
                        val isImage = looksLikeMedia(iconVal)

                        val titleText = tx.comment?.takeIf { it.isNotBlank() }
                            ?: tx.categoryTitle?.takeIf { it.isNotBlank() }
                            ?: style.badgeText

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                            border = BorderStroke(1.dp, Color(0xFF232F48)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = style.badgeColor.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, style.badgeColor.copy(alpha = 0.45f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        if (isImage) {
                                            FastImages.Image(
                                                iconValue = iconVal,
                                                contentDescription = titleText,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else if (iconVal.isNotBlank()) {
                                            Text(text = iconVal, fontSize = 18.sp)
                                        } else {
                                            Text(
                                                text = titleText.take(1).uppercase(),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = style.badgeColor
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = titleText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = style.badgeText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = style.badgeColor
                                        )
                                        Text(
                                            text = "• ${tx.accountTitle ?: accountMap[tx.accountUid]?.title ?: "Cuenta"}",
                                            fontSize = 10.sp,
                                            color = Color(0xFF94A3B8),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    text = maskValue ?: "${style.sign} $txSym ${String.format("%,.2f", abs(tx.amount ?: 0.0))}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = style.amountColor
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAddClick,
            containerColor = Color(0xFFF59E0B),
            contentColor = Color(0xFF090D16),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Añadir movimiento",
                modifier = Modifier.size(26.dp)
            )
        }
    }
}