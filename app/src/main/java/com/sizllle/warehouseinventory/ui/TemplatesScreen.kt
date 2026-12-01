package com.sizllle.warehouseinventory.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.model.Product
import com.sizllle.warehouseinventory.model.ProductTemplate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(
    repository: WarehouseRepository,
    onBackToAdd: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var templates by remember { mutableStateOf<List<ProductTemplate>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var detailTemplate by remember { mutableStateOf<ProductTemplate?>(null) }
    var editingTemplate by remember { mutableStateOf<ProductTemplate?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ProductTemplate?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    fun loadTemplates() {
        scope.launch {
            isLoading = true
            errorMessage = null
            repository.getTemplates()
                .onSuccess { templates = it }
                .onFailure { errorMessage = it.localizedMessage ?: "Ошибка загрузки шаблонов" }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadTemplates()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Шаблоны товаров",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedButton(onClick = onBackToAdd) {
                Text("К добавлению")
            }
        }

        Button(
            onClick = {
                editingTemplate = null
                isCreatingNew = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("+ Создать шаблон")
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (templates.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Шаблонов пока нет")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(templates, key = { it.id }) { tpl ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { detailTemplate = tpl }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Код: ${tpl.boxCode}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Деталь: ${tpl.detailCode.ifBlank { "—" }}" +
                                        if (tpl.productType.isNotBlank()) " • ${tpl.productType}" else "",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (tpl.price != null) {
                                Text(
                                    text = "Цена: ${Product.formatPrice(tpl.price)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (tpl.note.isNotBlank()) {
                                Text(
                                    text = "Примечание: ${tpl.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "По умолчанию: Стеллаж ${tpl.defaultRack} — Полка ${tpl.defaultShelf}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    val selected = detailTemplate
    if (selected != null) {
        AlertDialog(
            onDismissRequest = { detailTemplate = null },
            title = { Text("Шаблон: ${selected.boxCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Код товара: ${selected.boxCode}", fontWeight = FontWeight.Bold)
                    Text("Код детали: ${selected.detailCode.ifBlank { "Не указан" }}")
                    Text("Тип товара: ${selected.productType.ifBlank { "Не указан" }}")
                    Text("Производитель: ${selected.manufacturer.ifBlank { "Не указан" }}")
                    Text("Марка машины: ${selected.carBrand.ifBlank { "Не указана" }}")
                    if (selected.price != null) {
                        Text("Цена: ${Product.formatPrice(selected.price)}")
                    }
                    Text("Стеллаж и полка: Стеллаж ${selected.defaultRack} — Полка ${selected.defaultShelf}")
                    if (selected.note.isNotBlank()) {
                        Text("Примечание: ${selected.note}")
                    }
                    if (selected.characteristics.isNotBlank()) {
                        Text("Характеристики:\n${selected.characteristics}")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                detailTemplate = null
                                isCreatingNew = false
                                editingTemplate = selected
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Изменить")
                        }
                        OutlinedButton(
                            onClick = {
                                detailTemplate = null
                                deleteTarget = selected
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Удалить")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = { detailTemplate = null }) {
                    Text("Закрыть")
                }
            }
        )
    }

    if (isCreatingNew || editingTemplate != null) {
        val current = editingTemplate
        var boxCode by remember(current, isCreatingNew) { mutableStateOf(current?.boxCode.orEmpty()) }
        var detailCode by remember(current, isCreatingNew) { mutableStateOf(current?.detailCode.orEmpty()) }
        var productType by remember(current, isCreatingNew) {
            mutableStateOf(
                current?.productType?.takeIf { it.isNotBlank() } ?: Product.PRODUCT_TYPES.first()
            )
        }
        var productTypeExpanded by remember { mutableStateOf(false) }
        var manufacturer by remember(current, isCreatingNew) { mutableStateOf(current?.manufacturer.orEmpty()) }
        var carBrand by remember(current, isCreatingNew) {
            mutableStateOf(
                current?.carBrand?.takeIf { it.isNotBlank() } ?: Product.CAR_BRANDS.first()
            )
        }
        var carBrandExpanded by remember { mutableStateOf(false) }
        var priceText by remember(current, isCreatingNew) {
            mutableStateOf(Product.formatPrice(current?.price))
        }
        var note by remember(current, isCreatingNew) { mutableStateOf(current?.note.orEmpty()) }
        var characteristics by remember(current, isCreatingNew) { mutableStateOf(current?.characteristics.orEmpty()) }
        var rack by remember(current, isCreatingNew) { mutableIntStateOf(current?.defaultRack ?: 1) }
        var rackExpanded by remember { mutableStateOf(false) }
        var shelf by remember(current, isCreatingNew) { mutableIntStateOf(current?.defaultShelf ?: 1) }
        var shelfExpanded by remember { mutableStateOf(false) }
        var formError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {
                if (!isBusy) {
                    isCreatingNew = false
                    editingTemplate = null
                }
            },
            title = { Text(if (current == null) "Новый шаблон" else "Редактировать шаблон") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = boxCode,
                        onValueChange = {
                            boxCode = it
                            formError = null
                        },
                        label = { Text("Код товара (коробки) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = detailCode,
                        onValueChange = { detailCode = it },
                        label = { Text("Код детали") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(
                        expanded = productTypeExpanded,
                        onExpandedChange = { productTypeExpanded = !productTypeExpanded }
                    ) {
                        OutlinedTextField(
                            value = productType,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Тип товара") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productTypeExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = productTypeExpanded,
                            onDismissRequest = { productTypeExpanded = false }
                        ) {
                            Product.PRODUCT_TYPES.forEach { typeOption ->
                                DropdownMenuItem(
                                    text = { Text(typeOption) },
                                    onClick = {
                                        productType = typeOption
                                        productTypeExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = manufacturer,
                        onValueChange = { manufacturer = it },
                        label = { Text("Производитель") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(
                        expanded = carBrandExpanded,
                        onExpandedChange = { carBrandExpanded = !carBrandExpanded }
                    ) {
                        OutlinedTextField(
                            value = carBrand,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Марка машины") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = carBrandExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = carBrandExpanded,
                            onDismissRequest = { carBrandExpanded = false }
                        ) {
                            Product.CAR_BRANDS.forEach { brand ->
                                DropdownMenuItem(
                                    text = { Text(brand) },
                                    onClick = {
                                        carBrand = brand
                                        carBrandExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = {
                            priceText = it
                            formError = null
                        },
                        label = { Text("Цена (необязательно)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = rackExpanded,
                            onExpandedChange = { rackExpanded = !rackExpanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = "Стеллаж $rack",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Стеллаж") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = rackExpanded) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = rackExpanded,
                                onDismissRequest = { rackExpanded = false }
                            ) {
                                (1..8).forEach { r ->
                                    DropdownMenuItem(
                                        text = { Text("Стеллаж $r") },
                                        onClick = {
                                            rack = r
                                            rackExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = shelfExpanded,
                            onExpandedChange = { shelfExpanded = !shelfExpanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = "Полка $shelf",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Полка") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = shelfExpanded) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = shelfExpanded,
                                onDismissRequest = { shelfExpanded = false }
                            ) {
                                (1..9).forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text("Полка $s") },
                                        onClick = {
                                            shelf = s
                                            shelfExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { input ->
                            note = if (Product.countWords(input) <= Product.MAX_NOTE_WORDS) {
                                input
                            } else {
                                Product.limitWords(input)
                            }
                        },
                        label = { Text("Примечание (до ${Product.MAX_NOTE_WORDS} слов)") },
                        supportingText = {
                            Text("${Product.countWords(note)} / ${Product.MAX_NOTE_WORDS} слов")
                        },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = characteristics,
                        onValueChange = { characteristics = it },
                        label = { Text("Характеристики") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (formError != null) {
                        Text(
                            text = formError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (boxCode.isBlank()) {
                            formError = "Код товара обязателен"
                            return@Button
                        }
                        if (priceText.isNotBlank() && Product.parsePriceOrNull(priceText) == null) {
                            formError = "Введите корректную цену"
                            return@Button
                        }
                        val parsedPrice = Product.parsePriceOrNull(priceText)
                        isBusy = true
                        scope.launch {
                            val actionResult = if (current == null) {
                                repository.createTemplate(
                                    boxCode = boxCode,
                                    detailCode = detailCode,
                                    productType = productType,
                                    manufacturer = manufacturer,
                                    carBrand = carBrand,
                                    characteristics = characteristics,
                                    note = note,
                                    price = parsedPrice,
                                    defaultRack = rack,
                                    defaultShelf = shelf
                                )
                            } else {
                                repository.updateTemplate(
                                    current.copy(
                                        boxCode = boxCode.trim(),
                                        detailCode = detailCode.trim(),
                                        productType = if (productType == "Не указано") "" else productType.trim(),
                                        manufacturer = manufacturer.trim(),
                                        carBrand = if (carBrand == "Не указано") "" else carBrand.trim(),
                                        characteristics = characteristics.trim(),
                                        note = Product.limitWords(note),
                                        price = parsedPrice,
                                        defaultRack = rack,
                                        defaultShelf = shelf
                                    )
                                )
                            }
                            isBusy = false
                            actionResult
                                .onSuccess {
                                    isCreatingNew = false
                                    editingTemplate = null
                                    loadTemplates()
                                }
                                .onFailure { err ->
                                    formError = err.localizedMessage ?: "Ошибка сохранения шаблона"
                                }
                        }
                    },
                    enabled = !isBusy
                ) {
                    Text(if (isBusy) "Сохранение..." else "Сохранить")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        isCreatingNew = false
                        editingTemplate = null
                    },
                    enabled = !isBusy
                ) {
                    Text("Отмена")
                }
            }
        )
    }

    val toDelete = deleteTarget
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) deleteTarget = null },
            title = { Text("Удалить шаблон?") },
            text = { Text("Удалить шаблон для кода товара «${toDelete.boxCode}»?") },
            confirmButton = {
                Button(
                    onClick = {
                        isBusy = true
                        scope.launch {
                            repository.deleteTemplate(toDelete.id)
                                .onSuccess {
                                    isBusy = false
                                    deleteTarget = null
                                    loadTemplates()
                                }
                                .onFailure { err ->
                                    isBusy = false
                                    deleteTarget = null
                                    errorMessage = err.localizedMessage ?: "Ошибка удаления"
                                }
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(if (isBusy) "Удаление..." else "Да, удалить")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { deleteTarget = null },
                    enabled = !isBusy
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}