package com.verry.finanzasapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.CategoryDto
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseIncomeForm(
    operationMode: String,
    accountsList: List<AccountDto>,
    selectedAccount: AccountDto?,
    onAccountSelected: (AccountDto) -> Unit,
    isCreditCardSelected: Boolean,
    selectedInstallments: Int,
    onInstallmentsSelected: (Int) -> Unit,
    mainCategories: List<CategoryDto>,
    selectedMainCategory: CategoryDto?,
    onMainCategorySelected: (CategoryDto) -> Unit,
    subCategories: List<CategoryDto>,
    selectedSubCategory: CategoryDto?,
    onSubCategorySelected: (CategoryDto) -> Unit,
    amountText: String,
    onAmountChange: (String) -> Unit,
    dateText: String,
    onDateChange: (String) -> Unit,
    tagText: String,
    onTagChange: (String) -> Unit,
    commentText: String,
    onCommentChange: (String) -> Unit,
    isLoading: Boolean,
    onSubmit: () -> Unit
) {
    var expandedAccount by remember { mutableStateOf(false) }
    var expandedInstallments by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showSubCategoryDialog by remember { mutableStateOf(false) }
    var pendingParentForSubPopup by remember { mutableStateOf<CategoryDto?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var shouldRefocusAmountAfterSubmit by remember { mutableStateOf(false) }

    val installmentOptions = listOf(1, 2, 3, 6, 12)
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isoDateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yy") }

    fun dismissAmountKeyboard() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    // Abre el popup de subcategorías cuando se toca una categoría padre
    fun handleMainCategoryClick(category: CategoryDto) {
        dismissAmountKeyboard()
        onMainCategorySelected(category)
        pendingParentForSubPopup = category
        showSubCategoryDialog = true
    }

    // Si la categoría recién elegida no tiene subcategorías, cierra el popup automáticamente
    LaunchedEffect(pendingParentForSubPopup?.uid, selectedMainCategory?.uid, subCategories) {
        val pending = pendingParentForSubPopup
        if (pending != null && selectedMainCategory?.uid == pending.uid) {
            if (subCategories.isEmpty()) {
                showSubCategoryDialog = false
                pendingParentForSubPopup = null
            }
        }
    }

    val rawCurrency = selectedAccount?.currencyCode ?: selectedAccount?.currency ?: "ARS"
    val selectedCurrencyCode = rawCurrency.uppercase()
    val selectedSymbol = when {
        selectedCurrencyCode.contains("USD") || selectedCurrencyCode.contains("US$") || selectedCurrencyCode.contains("DOL") -> "US$"
        selectedCurrencyCode.contains("EUR") || selectedCurrencyCode.contains("€") -> "€"
        else -> "$"
    }
    val amountFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(150)
        runCatching {
            amountFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LaunchedEffect(amountText, isLoading) {
        if (amountText.isEmpty() && !isLoading && shouldRefocusAmountAfterSubmit) {
            shouldRefocusAmountAfterSubmit = false
            delay(80)
            runCatching {
                amountFocusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color(0xFF3B82F6),
        unfocusedBorderColor = Color(0xFF232F48),
        focusedContainerColor = Color(0xFF090D16),
        unfocusedContainerColor = Color(0xFF090D16),
        focusedTextColor = Color(0xFFF1F5F9),
        unfocusedTextColor = Color(0xFFF1F5F9),
        focusedLabelColor = Color(0xFF3B82F6),
        unfocusedLabelColor = Color(0xFF94A3B8)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { dismissAmountKeyboard() })
            }
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        // 1. MONTO E ICONO DE CATEGORÍA/SUBCATEGORÍA SELECCIONADA
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val activeCategory = selectedSubCategory ?: selectedMainCategory

            if (activeCategory != null) {
                Surface(
                    modifier = Modifier
                        .size(64.dp)
                        .clickable {
                            dismissAmountKeyboard()
                            if (selectedMainCategory != null && subCategories.isNotEmpty()) {
                                showSubCategoryDialog = true
                            }
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(2.dp, Color(0xFF3B82F6))
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        val iconValue = activeCategory.icon ?: activeCategory.iconUrl ?: ""
                        if (FastImages.looksLikeFile(iconValue) || iconValue.contains("uploads/") || iconValue.endsWith(".png", true) || iconValue.endsWith(".jpg", true) || iconValue.endsWith(".jpeg", true) || iconValue.endsWith(".webp", true)) {
                            FastImages.Image(
                                iconValue = iconValue,
                                contentDescription = activeCategory.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else if (iconValue.isNotBlank()) {
                            Text(text = iconValue, fontSize = 22.sp)
                        } else {
                            Text(
                                text = activeCategory.title?.take(2)?.uppercase() ?: "C",
                                fontSize = 12.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Text(
                text = selectedSymbol,
                style = TextStyle(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF94A3B8)
                )
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { newText ->
                    val normalized = newText.replace(',', '.')
                    val parts = normalized.split('.')
                    val isValid = when {
                        parts.size > 2 -> false
                        parts.size == 2 && parts[1].length > 2 -> false
                        else -> normalized.all { it.isDigit() || it == '.' }
                    }
                    if (isValid || normalized.isEmpty()) {
                        onAmountChange(normalized)
                    }
                },
                placeholder = {
                    Text(
                        text = "0",
                        style = TextStyle(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569)
                        )
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF1F5F9)
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    disabledBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(amountFocusRequester)
            )
        }

        // 2. SELECTOR DE CUENTA Y FECHA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(1.15f)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            dismissAmountKeyboard()
                            expandedAccount = true
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF131B2E),
                    border = BorderStroke(1.dp, Color(0xFF232F48))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                modifier = Modifier.size(32.dp),
                                shape = CircleShape,
                                color = Color(0xFF232F48)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    val iconValue = listOfNotNull(
                                        selectedAccount?.icon,
                                        selectedAccount?.iconUrl,
                                        selectedAccount?.imagePath
                                    ).firstOrNull { it.isNotBlank() } ?: ""

                                    if (FastImages.looksLikeFile(iconValue) || iconValue.contains("uploads/")) {
                                        FastImages.Image(
                                            iconValue = iconValue,
                                            contentDescription = selectedAccount?.title,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else if (iconValue.isNotBlank()) {
                                        Text(text = iconValue, fontSize = 14.sp)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalance,
                                            contentDescription = null,
                                            tint = Color(0xFF3B82F6),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            Column {
                                Text(
                                    text = selectedAccount?.title ?: "Seleccionar cuenta",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF1F5F9),
                                    maxLines = 1
                                )
                                if (selectedAccount != null) {
                                    Text(
                                        text = "$selectedSymbol ${String.format("%,.2f", selectedAccount.balance)}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = expandedAccount,
                    onDismissRequest = { expandedAccount = false },
                    modifier = Modifier.background(Color(0xFF131B2E))
                ) {
                    accountsList.forEach { account ->
                        val accCode = (account.currencyCode ?: account.currency ?: "ARS").uppercase()
                        val accSym = when (accCode) {
                            "USD", "US$" -> "US$"
                            "EUR", "€" -> "€"
                            else -> "$"
                        }

                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(32.dp),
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
                                                Text(text = iconValue, fontSize = 14.sp)
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.AccountBalance,
                                                    contentDescription = null,
                                                    tint = Color(0xFF3B82F6),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = account.title ?: "Cuenta",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "$accSym ${String.format("%,.2f", account.balance)}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                            },
                            onClick = {
                                dismissAmountKeyboard()
                                onAccountSelected(account)
                                expandedAccount = false
                            }
                        )
                    }
                }
            }

            // CAMPO DE FECHA CON CALENDARIO AL TOCAR
            Box(modifier = Modifier.weight(0.95f)) {
                OutlinedTextField(
                    value = dateText,
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    label = { Text("Fecha", fontSize = 11.sp) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Seleccionar fecha",
                            tint = Color(0xFF3B82F6)
                        )
                    },
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable {
                            dismissAmountKeyboard()
                            showDatePicker = true
                        }
                )
            }
        }

        // 3. SELECTOR VISUAL DE CATEGORÍA PRINCIPAL (SOLO CATEGORÍAS VISIBLES)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        append("Categoría")
                        if (selectedMainCategory != null) {
                            append(": ${selectedMainCategory.title}")
                            if (selectedSubCategory != null && selectedSubCategory.parent_uid == selectedMainCategory.uid) {
                                append(" › ${selectedSubCategory.title}")
                            }
                        }
                    },
                    fontSize = 13.sp,
                    color = Color(0xFF94A3B8),
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (selectedMainCategory != null && subCategories.isNotEmpty()) {
                    Text(
                        text = "Cambiar subcat.",
                        fontSize = 11.sp,
                        color = Color(0xFF3B82F6),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            dismissAmountKeyboard()
                            showSubCategoryDialog = true
                        }
                    )
                }
            }

            val topCategories = mainCategories.take(7)
            val itemsList = topCategories + listOf(null)
            val chunkedItems = itemsList.chunked(2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                chunkedItems.forEach { columnItems ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        columnItems.forEach { category ->
                            if (category == null) {
                                CategoryTile(
                                    title = "Más",
                                    iconValue = "",
                                    isSelected = false,
                                    isMoreButton = true,
                                    onClick = {
                                        dismissAmountKeyboard()
                                        showCategoryDialog = true
                                    }
                                )
                            } else {
                                val isSelected = selectedMainCategory?.uid == category.uid
                                CategoryTile(
                                    title = category.title ?: "",
                                    iconValue = category.icon ?: category.iconUrl ?: "",
                                    isSelected = isSelected,
                                    isMoreButton = false,
                                    onClick = { handleMainCategoryClick(category) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. CUOTAS (Solo si es Gasto con Tarjeta de Crédito)
        if (operationMode == "EXPENSE" && isCreditCardSelected) {
            ExposedDropdownMenuBox(
                expanded = expandedInstallments,
                onExpandedChange = {
                    dismissAmountKeyboard()
                    expandedInstallments = !expandedInstallments
                }
            ) {
                OutlinedTextField(
                    value = "$selectedInstallments Cuota(s)",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Financiación en Cuotas") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedInstallments) },
                    colors = textFieldColors,
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = expandedInstallments,
                    onDismissRequest = { expandedInstallments = false }
                ) {
                    installmentOptions.forEach { inst ->
                        DropdownMenuItem(
                            text = { Text("$inst Cuota(s)") },
                            onClick = {
                                dismissAmountKeyboard()
                                onInstallmentsSelected(inst)
                                expandedInstallments = false
                            }
                        )
                    }
                }
            }
        }

        // 5. COMENTARIO OPCIONAL
        OutlinedTextField(
            value = commentText,
            onValueChange = onCommentChange,
            label = { Text("Comentario / Detalle") },
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // BOTÓN DE ENVÍO
        Button(
            onClick = {
                dismissAmountKeyboard()
                shouldRefocusAmountAfterSubmit = true
                onSubmit()
            },
            enabled = !isLoading,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = if (isLoading) "Guardando..." else "Guardar Movimiento",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }

    // POPUP DE SUBCATEGORÍAS AL TOCAR UNA CATEGORÍA
    if (showSubCategoryDialog && selectedMainCategory != null && subCategories.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = {
                showSubCategoryDialog = false
                pendingParentForSubPopup = null
            },
            containerColor = Color(0xFF0F172A),
            title = {
                Column {
                    Text(
                        text = selectedMainCategory.title ?: "Subcategorías",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "Seleccioná una subcategoría",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    subCategories.forEach { sub ->
                        val isSubSelected = selectedSubCategory?.uid == sub.uid
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSubSelected) Color(0xFF10B981).copy(alpha = 0.18f) else Color(0xFF131B2E),
                            border = BorderStroke(
                                width = if (isSubSelected) 2.dp else 1.dp,
                                color = if (isSubSelected) Color(0xFF10B981) else Color(0xFF232F48)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    dismissAmountKeyboard()
                                    onSubCategorySelected(sub)
                                    showSubCategoryDialog = false
                                    pendingParentForSubPopup = null
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF1E293B),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        val iconValue = sub.icon ?: sub.iconUrl ?: ""
                                        if (FastImages.looksLikeFile(iconValue) || iconValue.contains("uploads/") || iconValue.endsWith(".png", true) || iconValue.endsWith(".jpg", true) || iconValue.endsWith(".jpeg", true) || iconValue.endsWith(".webp", true)) {
                                            FastImages.Image(
                                                iconValue = iconValue,
                                                contentDescription = sub.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else if (iconValue.isNotBlank()) {
                                            Text(text = iconValue, fontSize = 20.sp)
                                        } else {
                                            Text(
                                                text = sub.title?.take(2)?.uppercase() ?: "SUB",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = sub.title ?: "Sin nombre",
                                    color = Color.White,
                                    fontWeight = if (isSubSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        // Permite dejar solo la categoría padre sin subcategoría
                        onMainCategorySelected(selectedMainCategory)
                        showSubCategoryDialog = false
                        pendingParentForSubPopup = null
                    }
                ) {
                    Text("Usar solo ${selectedMainCategory.title ?: "categoría"}", color = Color(0xFF3B82F6))
                }
            }
        )
    }

    // CALENDARIO / DATE PICKER AL TOCAR FECHA
    if (showDatePicker) {
        val initialMillis = remember(dateText) {
            val parsedLocalDate = runCatching {
                LocalDate.parse(dateText.take(10), isoDateFormatter)
            }.getOrElse { LocalDate.now() }
            parsedLocalDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onDateChange(picked.format(isoDateFormatter))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Aceptar", color = Color(0xFF3B82F6), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar", color = Color(0xFF94A3B8))
                }
            },
            colors = DatePickerDefaults.colors(
                containerColor = Color(0xFF131B2E)
            )
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // POPUP / DIÁLOGO PARA SELECCIONAR CUALQUIER CATEGORÍA
    if (showCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            containerColor = Color(0xFF0F172A),
            title = {
                Text(text = "Todas las Categorías", color = Color.White, fontSize = 16.sp)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mainCategories.forEach { category ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    showCategoryDialog = false
                                    handleMainCategoryClick(category)
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF1E293B),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    val iconValue = category.icon ?: category.iconUrl ?: ""
                                    if (FastImages.looksLikeFile(iconValue) || iconValue.contains("uploads/") || iconValue.endsWith(".png", true) || iconValue.endsWith(".jpg", true) || iconValue.endsWith(".jpeg", true) || iconValue.endsWith(".webp", true)) {
                                        FastImages.Image(
                                            iconValue = iconValue,
                                            contentDescription = category.title,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else if (iconValue.isNotBlank()) {
                                        Text(text = iconValue, fontSize = 20.sp)
                                    } else {
                                        Text(
                                            text = category.title?.take(1)?.uppercase() ?: "C",
                                            color = Color(0xFF3B82F6),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            }
                            Text(
                                text = category.title ?: "Sin nombre",
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryDialog = false }) {
                    Text("Cerrar", color = Color(0xFF3B82F6))
                }
            }
        )
    }
}

@Composable
fun CategoryTile(
    title: String,
    iconValue: String,
    isSelected: Boolean,
    isMoreButton: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) Color(0xFF3B82F6) else Color.Transparent
    val containerColor = when {
        isMoreButton -> Color(0xFF1E293B)
        isSelected -> Color(0xFF3B82F6).copy(alpha = 0.2f)
        else -> Color(0xFF131B2E)
    }
    val border = if (isMoreButton) BorderStroke(1.dp, Color(0xFF334155)) else BorderStroke(2.dp, borderColor)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(76.dp)
            .clickable(onClick = onClick)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            modifier = Modifier.size(80.dp),
            border = border
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (isMoreButton) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = "Más",
                        tint = Color(0xFF3B82F6),
                        modifier = Modifier.size(32.dp)
                    )
                } else {
                    if (FastImages.looksLikeFile(iconValue) || iconValue.contains("uploads/") || iconValue.endsWith(".png", true) || iconValue.endsWith(".jpg", true) || iconValue.endsWith(".jpeg", true) || iconValue.endsWith(".webp", true)) {
                        FastImages.Image(
                            iconValue = iconValue,
                            contentDescription = title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else if (iconValue.isNotBlank()) {
                        Text(text = iconValue, fontSize = 28.sp)
                    } else {
                        Text(
                            text = title.take(2).uppercase(),
                            fontSize = 14.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = title,
            fontSize = 11.sp,
            color = if (isSelected) Color(0xFF3B82F6) else Color(0xFFF1F5F9),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}