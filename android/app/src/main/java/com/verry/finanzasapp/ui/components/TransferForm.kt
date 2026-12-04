package com.verry.finanzasapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.verry.finanzasapp.network.AccountDto
import com.verry.finanzasapp.network.ServerConfig
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private fun normalizeCurrencyCode(raw: String?): String {
    val code = (raw ?: "ARS").trim().uppercase()
    return when {
        code.contains("USD") || code.contains("US$") || code.contains("DOL") -> "USD"
        code.contains("EUR") || code.contains("€") -> "EUR"
        else -> "ARS"
    }
}

private fun currencySymbolFor(code: String): String = when (code) {
    "USD" -> "US$"
    "EUR" -> "€"
    else -> "$"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferForm(
    cashAccounts: List<AccountDto>,
    sourceAccount: AccountDto?,
    onSourceSelected: (AccountDto) -> Unit,
    targetAccount: AccountDto?,
    onTargetSelected: (AccountDto) -> Unit,
    transferAmountText: String,
    onAmountChange: (String) -> Unit,
    exchangeRateText: String,
    onExchangeRateChange: (String) -> Unit,
    dateText: String,
    onDateChange: (String) -> Unit,
    commentText: String,
    onCommentChange: (String) -> Unit,
    isLoading: Boolean,
    onSubmit: () -> Unit
) {
    val context = LocalContext.current
    var expandedSourceDropdown by remember { mutableStateOf(false) }
    var expandedTargetDropdown by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var shouldRefocusAmountAfterSubmit by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val amountFocusRequester = remember { FocusRequester() }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yy") }

    fun dismissAmountKeyboard() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    val sourceCurrencyCode = normalizeCurrencyCode(sourceAccount?.currencyCode ?: sourceAccount?.currency)
    val targetCurrencyCode = normalizeCurrencyCode(targetAccount?.currencyCode ?: targetAccount?.currency)
    val isCrossCurrency = sourceAccount != null && targetAccount != null && sourceCurrencyCode != targetCurrencyCode
    val sourceSymbol = currencySymbolFor(sourceCurrencyCode)
    val targetSymbol = currencySymbolFor(targetCurrencyCode)

    // Si entra en transferencia multimoneda y el campo de cotización está vacío, precarga el guardado
    LaunchedEffect(isCrossCurrency, sourceCurrencyCode, targetCurrencyCode) {
        if (isCrossCurrency) {
            val cachedRate = ServerConfig.getExchangeRate(context)
            if (exchangeRateText.isBlank()) {
                onExchangeRateChange(
                    if (cachedRate % 1.0 == 0.0) cachedRate.toInt().toString() else String.format("%.2f", cachedRate)
                )
            }
            val liveRate = ServerConfig.fetchAndCacheDollarRate(context)
            if (exchangeRateText.isBlank() || exchangeRateText.toDoubleOrNull() == cachedRate) {
                onExchangeRateChange(
                    if (liveRate % 1.0 == 0.0) liveRate.toInt().toString() else String.format("%.2f", liveRate)
                )
            }
        }
    }

    val fromAmountVal = transferAmountText.toDoubleOrNull() ?: 0.0
    val rateVal = exchangeRateText.toDoubleOrNull() ?: 0.0

    val calculatedTargetAmount: Double? = remember(isCrossCurrency, fromAmountVal, rateVal, sourceCurrencyCode, targetCurrencyCode) {
        if (!isCrossCurrency || fromAmountVal <= 0.0 || rateVal <= 0.0) return@remember null
        when {
            sourceCurrencyCode == "ARS" && targetCurrencyCode == "USD" -> fromAmountVal / rateVal
            sourceCurrencyCode == "USD" && targetCurrencyCode == "ARS" -> fromAmountVal * rateVal
            else -> fromAmountVal / rateVal
        }
    }

    LaunchedEffect(Unit) {
        delay(150)
        runCatching {
            amountFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LaunchedEffect(transferAmountText, isLoading) {
        if (transferAmountText.isEmpty() && !isLoading && shouldRefocusAmountAfterSubmit) {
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
        // 1. MONTO ORIGEN A TRANSFERIR
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = sourceSymbol,
                style = TextStyle(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF94A3B8)
                )
            )

            OutlinedTextField(
                value = transferAmountText,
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

        // 2. CUENTA ORIGEN
        AccountSelectorCard(
            label = "Cuenta Origen (Sale dinero)",
            placeholder = "Seleccionar cuenta origen",
            selectedAccount = sourceAccount,
            accountsList = cashAccounts,
            expanded = expandedSourceDropdown,
            onExpandedChange = {
                dismissAmountKeyboard()
                expandedSourceDropdown = it
            },
            onAccountSelected = {
                dismissAmountKeyboard()
                onSourceSelected(it)
                expandedSourceDropdown = false
            }
        )

        // 3. CUENTA DESTINO
        AccountSelectorCard(
            label = "Cuenta Destino (Entra dinero)",
            placeholder = "Seleccionar cuenta destino",
            selectedAccount = targetAccount,
            accountsList = cashAccounts,
            expanded = expandedTargetDropdown,
            onExpandedChange = {
                dismissAmountKeyboard()
                expandedTargetDropdown = it
            },
            onAccountSelected = {
                dismissAmountKeyboard()
                onTargetSelected(it)
                expandedTargetDropdown = false
            }
        )

        // 3B. COTIZACIÓN Y CONVERSIÓN AUTOMÁTICA SI CAMBIA LA MONEDA
        if (isCrossCurrency) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131B2E)),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF232F48)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Conversión $sourceCurrencyCode → $targetCurrencyCode",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF3B82F6)
                    )

                    OutlinedTextField(
                        value = exchangeRateText,
                        onValueChange = { newText ->
                            val normalized = newText.replace(',', '.')
                            val parts = normalized.split('.')
                            val isValid = when {
                                parts.size > 2 -> false
                                parts.size == 2 && parts[1].length > 4 -> false
                                else -> normalized.all { it.isDigit() || it == '.' }
                            }
                            if (isValid || normalized.isEmpty()) {
                                onExchangeRateChange(normalized)
                            }
                        },
                        label = { Text("Cotización ($sourceCurrencyCode por 1 $targetCurrencyCode)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Acreditar en destino:",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8)
                        )
                        Text(
                            text = if (calculatedTargetAmount != null) {
                                "$targetSymbol ${String.format("%,.2f", calculatedTargetAmount)}"
                            } else {
                                "$targetSymbol 0.00"
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF10B981)
                        )
                    }
                }
            }
        }

        // 4. FECHA CON CALENDARIO AL TOCAR (dd/MM/yy)
        val displayDate = remember(dateText) {
            runCatching {
                LocalDate.parse(dateText.take(10), dateFormatter).format(dateFormatter)
            }.getOrElse {
                runCatching {
                    LocalDate.parse(dateText.take(10), DateTimeFormatter.ISO_LOCAL_DATE).format(dateFormatter)
                }.getOrElse { dateText }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = displayDate,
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

        // 5. COMENTARIO OPCIONAL
        OutlinedTextField(
            value = commentText,
            onValueChange = onCommentChange,
            label = { Text("Comentario / Detalle (opcional)") },
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // 6. BOTÓN DE ENVÍO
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
                text = if (isLoading) "Transfiriendo..." else "Ejecutar Transferencia",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }

    // CALENDARIO / DATE PICKER AL TOCAR FECHA
    if (showDatePicker) {
        val initialMillis = remember(dateText) {
            val parsedLocalDate = runCatching {
                LocalDate.parse(dateText.take(10), dateFormatter)
            }.getOrElse {
                runCatching {
                    LocalDate.parse(dateText.take(10), DateTimeFormatter.ISO_LOCAL_DATE)
                }.getOrElse { LocalDate.now() }
            }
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
                            onDateChange(picked.format(dateFormatter))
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
}

@Composable
private fun AccountSelectorCard(
    label: String,
    placeholder: String,
    selectedAccount: AccountDto?,
    accountsList: List<AccountDto>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onAccountSelected: (AccountDto) -> Unit
) {
    val itemCode = normalizeCurrencyCode(selectedAccount?.currencyCode ?: selectedAccount?.currency)
    val accSym = currencySymbolFor(itemCode)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = Color(0xFF94A3B8),
            fontWeight = FontWeight.Medium
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExpandedChange(true) },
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
                                text = selectedAccount?.title ?: placeholder,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF1F5F9),
                                maxLines = 1
                            )
                            if (selectedAccount != null) {
                                Text(
                                    text = "$accSym ${String.format("%,.2f", selectedAccount.balance)} ($itemCode)",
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
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
                modifier = Modifier.background(Color(0xFF131B2E))
            ) {
                accountsList.forEach { account ->
                    val code = normalizeCurrencyCode(account.currencyCode ?: account.currency)
                    val itemSym = currencySymbolFor(code)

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
                                        text = "$itemSym ${String.format("%,.2f", account.balance)} ($code)",
                                        fontSize = 11.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                            }
                        },
                        onClick = { onAccountSelected(account) }
                    )
                }
            }
        }
    }
}