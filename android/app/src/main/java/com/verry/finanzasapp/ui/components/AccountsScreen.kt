package com.verry.finanzasapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.CategoryDto
import com.verry.finanzasapp.network.TransactionDto
import kotlin.math.abs

@Composable
private fun CategoryIconBox(
    iconValue: String,
    fallbackText: String,
    sizeDp: Int,
    cornerDp: Int,
    fontSizeSp: Int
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

@Composable
fun AccountsScreen(
    accountsList: List<AccountDto>,
    categoriesList: List<CategoryDto>,
    transactionsList: List<TransactionDto>,
    onAccountClick: (AccountDto) -> Unit,
    isPrivacyActive: Boolean,
    modifier: Modifier = Modifier,
    onCategoryClick: (CategoryDto) -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf(0) } // 0: Cuentas, 1: Categorías
    val maskValue = if (isPrivacyActive) "••••••••" else null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
            .padding(14.dp)
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color(0xFF131B2E),
            contentColor = Color(0xFF3B82F6),
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Cuentas (${accountsList.size})", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Categorías (${categoriesList.size})", fontWeight = FontWeight.Bold) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedTab == 0) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(accountsList, key = { it.uid }) { account ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                        border = BorderStroke(1.dp, Color(0xFF232F48)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAccountClick(account) }
                    ) {
                        val currencyCode = (account.currencyCode ?: account.currency ?: "ARS").uppercase()
                        val currencySymbol = when (currencyCode) {
                            "USD", "US$" -> "US$"
                            "EUR", "€" -> "€"
                            else -> "$"
                        }
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    modifier = Modifier.size(52.dp),
                                    shape = CircleShape,
                                    color = Color(0xFF232F48)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        val iconValue = listOfNotNull(
                                            account.icon,
                                            account.iconUrl,
                                            account.imagePath
                                        ).firstOrNull { it.isNotBlank() } ?: ""

                                        if (FastImages.looksLikeFile(iconValue) || iconValue.contains("uploads/")) {
                                            FastImages.Image(
                                                iconValue = iconValue,
                                                contentDescription = account.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else if (iconValue.isNotBlank()) {
                                            Text(text = iconValue, fontSize = 22.sp)
                                        } else {
                                            Text(
                                                text = account.title?.take(1)?.uppercase() ?: "C",
                                                color = Color(0xFF3B82F6),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = account.title ?: "Sin nombre",
                                        color = Color(0xFFF1F5F9),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${account.type?.uppercase() ?: "CASH"} • $currencyCode",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = maskValue ?: "$currencySymbol ${String.format("%,.2f", account.balance)}",
                                color = if (account.balance >= 0) Color(0xFF10B981) else Color(0xFFEF4444),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        } else {
            var selectedFilter by remember { mutableStateOf("all") }
            var selectedParentUid by remember { mutableStateOf<String?>(null) }
            var selectedSubUid by remember { mutableStateOf<String?>(null) }
            var isSubCategoriesExpanded by remember { mutableStateOf(false) }

            val parentCategories = categoriesList.filter { it.parent_uid.isNullOrBlank() }
            val filteredParents = parentCategories.filter { cat ->
                val t = (cat.type ?: "expense").lowercase()
                when (selectedFilter) {
                    "expense" -> t.contains("exp") || t.contains("gast") || t.contains("out")
                    "income" -> t.contains("inc") || t.contains("ing") || t.contains("in")
                    else -> true
                }
            }

            LaunchedEffect(selectedFilter, filteredParents) {
                if (filteredParents.isEmpty()) {
                    selectedParentUid = null
                    selectedSubUid = null
                    isSubCategoriesExpanded = false
                } else if (filteredParents.none { it.uid == selectedParentUid }) {
                    selectedParentUid = filteredParents.first().uid
                    selectedSubUid = null
                    isSubCategoriesExpanded = false
                }
            }

            val activeParent = filteredParents.find { it.uid == selectedParentUid }
            val subCategories = activeParent?.let { parent ->
                categoriesList.filter { it.parent_uid == parent.uid }
            } ?: emptyList()

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("all" to "Todas", "expense" to "Gasto", "income" to "Ingreso").forEach { (key, label) ->
                    val active = selectedFilter == key
                    Surface(
                        color = if (active) Color(0xFF3B82F6) else Color(0xFF131B2E),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (active) Color(0xFF3B82F6) else Color(0xFF232F48)),
                        modifier = Modifier.clickable {
                            selectedFilter = key
                            selectedSubUid = null
                            isSubCategoriesExpanded = false
                        }
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.White else Color(0xFF94A3B8),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .width(100.dp)
                        .fillMaxHeight()
                ) {
                    items(filteredParents, key = { it.uid }) { parent ->
                        val isSelected = parent.uid == activeParent?.uid
                        val iconValue = parent.icon ?: parent.iconUrl ?: ""
                        Surface(
                            color = if (isSelected) Color(0xFF3B82F6).copy(alpha = 0.18f) else Color(0xFF131B2E),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(0xFF3B82F6) else Color(0xFF232F48)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedParentUid = parent.uid
                                    selectedSubUid = null
                                    isSubCategoriesExpanded = false
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(6.dp)
                            ) {
                                CategoryIconBox(
                                    iconValue = iconValue,
                                    fallbackText = parent.title ?: "K",
                                    sizeDp = 52,
                                    cornerDp = 12,
                                    fontSizeSp = 22
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = parent.title ?: "",
                                    color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    if (activeParent == null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                            border = BorderStroke(1.dp, Color(0xFF232F48)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No hay categorías para este filtro.",
                                color = Color(0xFF94A3B8),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        val activeSub = subCategories.find { it.uid == selectedSubUid }
                        val targetCategoryForDetail = activeSub ?: activeParent
                        val isIncome = (activeParent.type ?: "").lowercase().let {
                            it.contains("inc") || it.contains("ing") || it.contains("in")
                        }
                        val parentIcon = activeParent.icon ?: activeParent.iconUrl ?: ""

                        val validCategoryUids = remember(activeParent.uid, selectedSubUid, subCategories) {
                            if (selectedSubUid != null) {
                                setOf(selectedSubUid!!)
                            } else {
                                subCategories.map { it.uid }.toSet() + activeParent.uid
                            }
                        }
                        val categoryMovements = remember(validCategoryUids, transactionsList) {
                            transactionsList
                                .filter { tx -> tx.categoryUid != null && tx.categoryUid in validCategoryUids }
                                .sortedByDescending { it.date ?: "" }
                        }
                        val totalMovementsAmount = remember(categoryMovements) {
                            categoryMovements.sumOf { tx -> abs(tx.amount ?: 0.0) }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                            border = BorderStroke(1.dp, Color(0xFF232F48)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                CategoryIconBox(
                                    iconValue = parentIcon,
                                    fallbackText = activeParent.title ?: "K",
                                    sizeDp = 52,
                                    cornerDp = 12,
                                    fontSizeSp = 22
                                )
                                Column {
                                    Text(
                                        text = activeParent.title ?: "Sin nombre",
                                        color = Color(0xFFF1F5F9),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isIncome) "Ingreso • Categoría padre" else "Gasto • Categoría padre",
                                        color = if (isIncome) Color(0xFF10B981) else Color(0xFFEF4444),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                            border = BorderStroke(1.dp, Color(0xFF232F48)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isSubCategoriesExpanded = !isSubCategoriesExpanded }
                                ) {
                                    Text(
                                        text = "Subcategorías (${subCategories.size})",
                                        color = Color(0xFFF1F5F9),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = if (isSubCategoriesExpanded) "▾" else "▸",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                AnimatedVisibility(visible = isSubCategoriesExpanded) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 8.dp)
                                    ) {
                                        if (subCategories.isEmpty()) {
                                            Text(
                                                text = "Sin subcategorías.",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 12.sp
                                            )
                                        } else {
                                            subCategories.forEach { sub ->
                                                val isSubSelected = sub.uid == selectedSubUid
                                                val subIcon = sub.icon ?: sub.iconUrl ?: ""
                                                Surface(
                                                    color = if (isSubSelected) Color(0xFF3B82F6).copy(alpha = 0.16f) else Color(0xFF090D16),
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(
                                                        width = if (isSubSelected) 1.5.dp else 1.dp,
                                                        color = if (isSubSelected) Color(0xFF3B82F6) else Color(0xFF232F48)
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            selectedSubUid = if (isSubSelected) null else sub.uid
                                                        }
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    ) {
                                                        CategoryIconBox(
                                                            iconValue = subIcon,
                                                            fallbackText = sub.title ?: "•",
                                                            sizeDp = 32,
                                                            cornerDp = 8,
                                                            fontSizeSp = 15
                                                        )
                                                        Text(
                                                            text = sub.title ?: "",
                                                            color = Color(0xFFF1F5F9),
                                                            fontSize = 13.sp,
                                                            fontWeight = if (isSubSelected) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                            border = BorderStroke(1.dp, Color(0xFF232F48)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCategoryClick(targetCategoryForDetail) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Movimientos vinculados",
                                            color = Color(0xFFF1F5F9),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${categoryMovements.size} movimiento(s) • Ver pantalla →",
                                            color = Color(0xFF3B82F6),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = maskValue ?: "$ ${String.format("%,.2f", totalMovementsAmount)}",
                                        color = Color(0xFFF1F5F9),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                if (categoryMovements.isEmpty()) {
                                    Text(
                                        text = "No hay movimientos en esta categoría.",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        categoryMovements.forEach { tx ->
                                            val amountAbs = abs(tx.amount ?: 0.0)
                                            val dateShort = (tx.date ?: "").take(10)
                                            val titleText = tx.comment?.takeIf { it.isNotBlank() }
                                                ?: tx.categoryTitle?.takeIf { it.isNotBlank() }
                                                ?: "Movimiento"

                                            Surface(
                                                color = Color(0xFF090D16),
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, Color(0xFF232F48)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = titleText,
                                                            color = Color(0xFFF1F5F9),
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (dateShort.isNotBlank()) {
                                                            Text(
                                                                text = dateShort,
                                                                color = Color(0xFF94A3B8),
                                                                fontSize = 10.sp
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = maskValue ?: "$ ${String.format("%,.2f", amountAbs)}",
                                                        color = Color(0xFFF1F5F9),
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}