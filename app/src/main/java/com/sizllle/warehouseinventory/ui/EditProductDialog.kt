package com.sizllle.warehouseinventory.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sizllle.warehouseinventory.data.SettingsPreferences
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.model.CarCompatibility
import com.sizllle.warehouseinventory.model.Product
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProductDialog(
    itemToEdit: Product,
    repository: WarehouseRepository,
    settingsPreferences: SettingsPreferences,
    scope: CoroutineScope,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onRecordAction: (actionTitle: String, details: String) -> Unit = { _, _ -> }
) {
    val initialCompat = remember(itemToEdit) {
        if (itemToEdit.vehicleCompatibilities.isNotEmpty()) {
            itemToEdit.vehicleCompatibilities
        } else if (itemToEdit.carBrand.isNotBlank()) {
            listOf(CarCompatibility(brand = itemToEdit.carBrand, models = emptyList()))
        } else {
            emptyList()
        }
    }

    var boxCode by remember(itemToEdit) { mutableStateOf(itemToEdit.boxCode) }
    var detailCodeInput by remember(itemToEdit) { mutableStateOf("") }
    var detailCodesList by remember(itemToEdit) { mutableStateOf(Product.parseDetailCodes(itemToEdit.detailCode)) }
    var selectedCategory by remember(itemToEdit) { mutableStateOf(itemToEdit.category.ifBlank { Product.CATEGORY_GENERATOR }) }
    var productType by remember(itemToEdit) {
        mutableStateOf(itemToEdit.productType.takeIf { it.isNotBlank() } ?: Product.GENERATOR_PRODUCT_TYPES.first())
    }
    var productTypeExpanded by remember { mutableStateOf(false) }

    val currentProductTypes = remember(selectedCategory) {
        when (selectedCategory) {
            Product.CATEGORY_GENERATOR -> Product.GENERATOR_PRODUCT_TYPES
            Product.CATEGORY_STARTER -> Product.STARTER_PRODUCT_TYPES
            else -> Product.PRODUCT_TYPES
        }
    }

    LaunchedEffect(selectedCategory) {
        if (!currentProductTypes.contains(productType) && productType.isNotBlank()) {
            productType = currentProductTypes.firstOrNull() ?: "Не указано"
        }
    }

    var manufacturer by remember(itemToEdit) {
        mutableStateOf(itemToEdit.manufacturer.takeIf { it.isNotBlank() } ?: Product.MANUFACTURERS.first())
    }
    var manufacturerExpanded by remember { mutableStateOf(false) }
    var customManufacturer by remember(itemToEdit) {
        mutableStateOf(if (!Product.MANUFACTURERS.contains(itemToEdit.manufacturer) && itemToEdit.manufacturer.isNotBlank()) itemToEdit.manufacturer else "")
    }

    var unitManufacturer by remember(itemToEdit) {
        mutableStateOf(itemToEdit.unitManufacturer.takeIf { it.isNotBlank() } ?: Product.UNIT_MANUFACTURERS.first())
    }
    var unitManufacturerExpanded by remember { mutableStateOf(false) }
    var customUnitManufacturer by remember(itemToEdit) {
        mutableStateOf(if (!Product.UNIT_MANUFACTURERS.contains(itemToEdit.unitManufacturer) && itemToEdit.unitManufacturer.isNotBlank()) itemToEdit.unitManufacturer else "")
    }

    var compatibilities by remember(itemToEdit) { mutableStateOf(initialCompat) }
    var selectedBrand by remember(itemToEdit) { mutableStateOf(Product.CAR_BRANDS.first()) }
    var brandExpanded by remember { mutableStateOf(false) }
    var selectedModels by remember(itemToEdit) { mutableStateOf<List<String>>(emptyList()) }
    var customModelText by remember(itemToEdit) { mutableStateOf("") }

    var priceText by remember(itemToEdit) { mutableStateOf(Product.formatPrice(itemToEdit.price)) }
    var note by remember(itemToEdit) { mutableStateOf(itemToEdit.note) }
    var characteristics by remember(itemToEdit) { mutableStateOf(itemToEdit.characteristics) }
    var rack by remember(itemToEdit) { mutableIntStateOf(itemToEdit.rack.coerceIn(1, 8)) }
    var rackExpanded by remember { mutableStateOf(false) }
    var shelf by remember(itemToEdit) { mutableIntStateOf(itemToEdit.shelf.coerceIn(1, 9)) }
    var shelfExpanded by remember { mutableStateOf(false) }

    var applyToAllInBox by remember(itemToEdit) { mutableStateOf(false) }
    var updateTemplateCheckbox by remember(itemToEdit) { mutableStateOf(false) }
    var editError by remember { mutableStateOf<String?>(null) }
    var isSavingEdit by remember { mutableStateOf(false) }

    val availableModels = remember(selectedBrand) {
        Product.CAR_MODELS_BY_BRAND[selectedBrand].orEmpty()
    }

    fun addBrandModelsToEditList() {
        val cleanBrand = selectedBrand.trim()
        if (cleanBrand.isEmpty() || cleanBrand.equals("Не указано", ignoreCase = true)) {
            editError = "Выберите марку машины для добавления"
            return
        }
        val extra = customModelText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val merged = (selectedModels + extra).distinct()
        val idx = compatibilities.indexOfFirst { it.brand.equals(cleanBrand, ignoreCase = true) }
        compatibilities = if (idx >= 0) {
            val cur = compatibilities[idx]
            compatibilities.toMutableList().apply {
                this[idx] = cur.copy(models = (cur.models + merged).distinct())
            }
        } else {
            compatibilities + CarCompatibility(brand = cleanBrand, models = merged)
        }
        selectedModels = emptyList()
        customModelText = ""
        editError = null
    }

    AlertDialog(
        onDismissRequest = { if (!isSavingEdit) onDismiss() },
        title = { Text("Редактировать товар") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = boxCode,
                    onValueChange = { input ->
                        val enabled = settingsPreferences.isAutoUppercaseBoxCodeEnabled()
                        boxCode = if (enabled) input.uppercase(Locale.ROOT) else input
                        editError = null
                    },
                    label = { Text("Код коробки *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Категория товара:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Product.PRODUCT_CATEGORIES.forEach { categoryOpt ->
                        val isSelected = selectedCategory == categoryOpt
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = categoryOpt },
                            label = { Text(categoryOpt) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                DetailCodeInputSection(
                    detailCodeInput = detailCodeInput,
                    onDetailCodeInputChange = { detailCodeInput = it },
                    detailCodesList = detailCodesList,
                    onDetailCodesListChange = { detailCodesList = it }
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
                        currentProductTypes.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt) },
                                onClick = {
                                    productType = opt
                                    productTypeExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = manufacturerExpanded,
                    onExpandedChange = { manufacturerExpanded = !manufacturerExpanded }
                ) {
                    OutlinedTextField(
                        value = manufacturer,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Производитель") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = manufacturerExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = manufacturerExpanded,
                        onDismissRequest = { manufacturerExpanded = false }
                    ) {
                        Product.MANUFACTURERS.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt) },
                                onClick = {
                                    manufacturer = opt
                                    manufacturerExpanded = false
                                }
                            )
                        }
                    }
                }

                if (manufacturer.equals("Другое", ignoreCase = true)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customManufacturer,
                        onValueChange = { customManufacturer = it },
                        label = { Text("Введите производителя") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = unitManufacturerExpanded,
                    onExpandedChange = { unitManufacturerExpanded = !unitManufacturerExpanded }
                ) {
                    OutlinedTextField(
                        value = unitManufacturer,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Производитель генератора / стартера") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitManufacturerExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = unitManufacturerExpanded,
                        onDismissRequest = { unitManufacturerExpanded = false }
                    ) {
                        Product.UNIT_MANUFACTURERS.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt) },
                                onClick = {
                                    unitManufacturer = opt
                                    unitManufacturerExpanded = false
                                }
                            )
                        }
                    }
                }

                if (unitManufacturer.equals("Другое", ignoreCase = true)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customUnitManufacturer,
                        onValueChange = { customUnitManufacturer = it },
                        label = { Text("Введите производителя агрегата") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Марки и модели машин",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        ExposedDropdownMenuBox(
                            expanded = brandExpanded,
                            onExpandedChange = { brandExpanded = !brandExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedBrand,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Марка машины") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = brandExpanded) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = brandExpanded,
                                onDismissRequest = { brandExpanded = false }
                            ) {
                                Product.CAR_BRANDS.forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text(b) },
                                        onClick = {
                                            if (!selectedBrand.equals(b, ignoreCase = true)) {
                                                selectedModels = emptyList()
                                            }
                                            selectedBrand = b
                                            brandExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        if (!selectedBrand.equals("Не указано", ignoreCase = true)) {
                            if (availableModels.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    availableModels.forEach { m ->
                                        val picked = selectedModels.any { it.equals(m, ignoreCase = true) }
                                        FilterChip(
                                            selected = picked,
                                            onClick = {
                                                selectedModels = if (picked) {
                                                    selectedModels.filterNot { it.equals(m, ignoreCase = true) }
                                                } else {
                                                    selectedModels + m
                                                }
                                            },
                                            label = { Text(m) }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = customModelText,
                                onValueChange = { customModelText = it },
                                label = { Text("Свои модели (через запятую)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = { addBrandModelsToEditList() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("+ Добавить марку/модели в список")
                            }
                        }

                        if (compatibilities.isNotEmpty()) {
                            compatibilities.forEachIndexed { i, entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "• ${entry.formattedLabel()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            compatibilities = compatibilities.filterIndexed { idx, _ -> idx != i }
                                        }
                                    ) {
                                        Text("Убрать")
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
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

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Применить изменения:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !applyToAllInBox,
                                onClick = { applyToAllInBox = false },
                                label = { Text("Только этому") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = applyToAllInBox,
                                onClick = { applyToAllInBox = true },
                                label = { Text("Ко всем по коду") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { updateTemplateCheckbox = !updateTemplateCheckbox }
                        ) {
                            Checkbox(
                                checked = updateTemplateCheckbox,
                                onCheckedChange = { updateTemplateCheckbox = it }
                            )
                            Text(
                                text = "Внести изменения в шаблон по этому коду коробки",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                if (editError != null) {
                    Text(
                        text = editError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val effectiveManuf = if (manufacturer.equals("Другое", ignoreCase = true)) {
                        customManufacturer.trim()
                    } else {
                        manufacturer
                    }
                    val effectiveUnitManuf = if (unitManufacturer.equals("Другое", ignoreCase = true)) {
                        customUnitManufacturer.trim()
                    } else {
                        unitManufacturer
                    }
                    if (boxCode.isBlank()) {
                        editError = "Код коробки обязателен"
                        return@Button
                    }
                    if (priceText.isNotBlank() && Product.parsePriceOrNull(priceText) == null) {
                        editError = "Введите корректную цену"
                        return@Button
                    }
                    isSavingEdit = true
                    scope.launch {
                        val finalDetailCode = Product.formatDetailCodes(
                            detailCodesList + Product.parseDetailCodes(detailCodeInput)
                        )
                        repository.updateProduct(
                            targetProduct = itemToEdit,
                            boxCode = boxCode,
                            detailCode = finalDetailCode,
                            category = selectedCategory,
                            unitManufacturer = effectiveUnitManuf,
                            productType = productType,
                            manufacturer = effectiveManuf,
                            vehicleCompatibilities = compatibilities,
                            characteristics = characteristics,
                            note = note,
                            price = Product.parsePriceOrNull(priceText),
                            rack = rack,
                            shelf = shelf,
                            applyToAllInBox = applyToAllInBox,
                            updateTemplate = updateTemplateCheckbox
                        ).onSuccess {
                            onRecordAction(
                                "Редактирование товара",
                                "Коробка: ${boxCode.trim()}" +
                                        (if (applyToAllInBox) " (ко всем по коду)" else " (только 1 шт.)") +
                                        (if (updateTemplateCheckbox) " + обновлён шаблон" else "")
                            )
                            isSavingEdit = false
                            onSaved()
                        }.onFailure { err ->
                            isSavingEdit = false
                            editError = err.localizedMessage ?: "Ошибка сохранения"
                        }
                    }
                },
                enabled = !isSavingEdit
            ) {
                Text(if (isSavingEdit) "Сохранение..." else "Сохранить")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSavingEdit
            ) {
                Text("Отмена")
            }
        }
    )
}
