package com.sizllle.warehouseinventory.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sizllle.warehouseinventory.data.SettingsPreferences
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.model.CarCompatibility
import com.sizllle.warehouseinventory.model.Product
import com.sizllle.warehouseinventory.model.ProductTemplate
import com.sizllle.warehouseinventory.data.ActivityHistoryPreferences
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddProductScreen(
    repository: WarehouseRepository,
    historyPreferences: ActivityHistoryPreferences? = null,
    onProductAdded: () -> Unit = {},
    onOpenTemplates: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settingsPreferences = remember { SettingsPreferences(context) }

    var boxCode by remember { mutableStateOf("") }
    var detailCodeInput by remember { mutableStateOf("") }
    var detailCodesList by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedCategory by remember { mutableStateOf(Product.CATEGORY_NONE) }
    var productType by remember { mutableStateOf(Product.PRODUCT_TYPES.first()) }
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

    var manufacturer by remember { mutableStateOf(Product.MANUFACTURERS.first()) }
    var manufacturerExpanded by remember { mutableStateOf(false) }
    var customManufacturer by remember { mutableStateOf("") }

    var unitManufacturer by remember { mutableStateOf(Product.UNIT_MANUFACTURERS.first()) }
    var unitManufacturerExpanded by remember { mutableStateOf(false) }
    var customUnitManufacturer by remember { mutableStateOf("") }

    var carBrand by remember { mutableStateOf(Product.CAR_BRANDS.first()) }
    var carBrandExpanded by remember { mutableStateOf(false) }
    var selectedModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var customModelText by remember { mutableStateOf("") }
    var compatibilities by remember { mutableStateOf<List<CarCompatibility>>(emptyList()) }

    var priceText by remember { mutableStateOf("") }
    var characteristics by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    var rack by remember { mutableIntStateOf(1) }
    var rackExpanded by remember { mutableStateOf(false) }

    var shelf by remember { mutableIntStateOf(1) }
    var shelfExpanded by remember { mutableStateOf(false) }

    var quantityText by remember { mutableStateOf("1") }

    var matchedTemplate by remember { mutableStateOf<ProductTemplate?>(null) }
    var dismissedTemplateCode by remember { mutableStateOf<String?>(null) }
    var appliedTemplatePrice by remember { mutableStateOf<Double?>(null) }

    var showPriceDecreaseDialog by remember { mutableStateOf(false) }
    var pendingPreviousPrice by remember { mutableStateOf<Double?>(null) }
    var pendingNewPrice by remember { mutableStateOf<Double?>(null) }

    var isSaving by remember { mutableStateOf(false) }
    var isSavingTemplate by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val parsedQuantity = quantityText.toIntOrNull() ?: 0
    val noteWordCount = Product.countWords(note)
    val availableModelsForBrand = remember(carBrand) {
        Product.CAR_MODELS_BY_BRAND[carBrand].orEmpty()
    }

    fun addCurrentBrandAndModelsToList() {
        val cleanBrand = carBrand.trim()
        if (cleanBrand.isEmpty() || cleanBrand.equals("Не указано", ignoreCase = true)) {
            isError = true
            statusMessage = "Сначала выберите марку машины"
            return
        }
        val extraModels = customModelText
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val combinedModels = (selectedModels + extraModels).distinct()

        val existingIndex = compatibilities.indexOfFirst {
            it.brand.equals(cleanBrand, ignoreCase = true)
        }
        compatibilities = if (existingIndex >= 0) {
            val currentEntry = compatibilities[existingIndex]
            val mergedModels = (currentEntry.models + combinedModels).distinct()
            compatibilities.toMutableList().apply {
                this[existingIndex] = currentEntry.copy(models = mergedModels)
            }
        } else {
            compatibilities + CarCompatibility(brand = cleanBrand, models = combinedModels)
        }

        selectedModels = emptyList()
        customModelText = ""
        isError = false
        statusMessage = null
    }

    fun effectiveCompatibilitiesForSave(): List<CarCompatibility> {
        val extraModels = customModelText
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val combinedModels = (selectedModels + extraModels).distinct()
        val cleanBrand = carBrand.trim()

        if (cleanBrand.isNotEmpty() && !cleanBrand.equals("Не указано", ignoreCase = true)) {
            val existingIndex = compatibilities.indexOfFirst {
                it.brand.equals(cleanBrand, ignoreCase = true)
            }
            return if (existingIndex >= 0) {
                val existing = compatibilities[existingIndex]
                compatibilities.toMutableList().apply {
                    this[existingIndex] = existing.copy(
                        models = (existing.models + combinedModels).distinct()
                    )
                }
            } else {
                compatibilities + CarCompatibility(brand = cleanBrand, models = combinedModels)
            }
        }
        return compatibilities
    }

    fun performSaveProduct(finalPrice: Double?, templatePriceRef: Double?) {
        val qtyToAdd = parsedQuantity
        val finalCompatibilities = effectiveCompatibilitiesForSave()
        val primaryBrand = finalCompatibilities.firstOrNull()?.brand
            ?: if (carBrand == "Не указано") "" else carBrand.trim()
        val effectiveManufacturer = if (manufacturer.equals("Другое", ignoreCase = true)) {
            customManufacturer.trim()
        } else {
            manufacturer
        }
        val effectiveUnitManufacturer = if (unitManufacturer.equals("Другое", ignoreCase = true)) {
            customUnitManufacturer.trim()
        } else {
            unitManufacturer
        }
        val savedBoxCode = boxCode.trim()

        isError = false
        isSaving = true
        statusMessage = null
        val effectiveDetailCode = Product.formatDetailCodes(
            detailCodesList + Product.parseDetailCodes(detailCodeInput)
        )

        scope.launch {
            val result = repository.addProduct(
                boxCode = savedBoxCode,
                detailCode = effectiveDetailCode,
                category = selectedCategory,
                unitManufacturer = effectiveUnitManufacturer,
                productType = productType,
                manufacturer = effectiveManufacturer,
                carBrand = primaryBrand,
                vehicleCompatibilities = finalCompatibilities,
                characteristics = characteristics,
                note = note,
                price = finalPrice,
                rack = rack,
                shelf = shelf,
                quantity = qtyToAdd,
                appliedTemplatePrice = templatePriceRef
            )
            isSaving = false
            result.onSuccess {
                boxCode = ""
                detailCodeInput = ""
                detailCodesList = emptyList()
                selectedCategory = Product.CATEGORY_NONE
                productType = Product.PRODUCT_TYPES.first()
                manufacturer = Product.MANUFACTURERS.first()
                customManufacturer = ""
                unitManufacturer = Product.UNIT_MANUFACTURERS.first()
                customUnitManufacturer = ""
                carBrand = Product.CAR_BRANDS.first()
                selectedModels = emptyList()
                customModelText = ""
                compatibilities = emptyList()
                priceText = ""
                characteristics = ""
                note = ""
                quantityText = "1"
                matchedTemplate = null
                dismissedTemplateCode = null
                appliedTemplatePrice = null
                statusMessage = if (qtyToAdd == 1) {
                    "Товар добавлен на склад"
                } else {
                    "Добавлено товаров на склад: $qtyToAdd шт."
                }
                historyPreferences?.recordAction(
                    actionTitle = "Добавление товара на склад",
                    details = "Коробка: $savedBoxCode, кол-во: $qtyToAdd шт., Стеллаж $rack — Полка $shelf"
                )
                onProductAdded()
            }.onFailure { err ->
                isError = true
                statusMessage = "Ошибка: ${err.localizedMessage ?: "не удалось сохранить"}"
            }
        }
    }

    LaunchedEffect(boxCode) {
        val trimmed = boxCode.trim()
        if (trimmed.isEmpty()) {
            matchedTemplate = null
            dismissedTemplateCode = null
            appliedTemplatePrice = null
            return@LaunchedEffect
        }
        if (dismissedTemplateCode.equals(trimmed, ignoreCase = true)) {
            matchedTemplate = null
            return@LaunchedEffect
        }
        repository.findTemplateByBoxCode(trimmed)
            .onSuccess { tpl ->
                matchedTemplate = tpl
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Добавить товар на склад",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedButton(
                onClick = onOpenTemplates,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Шаблоны")
            }
        }

        OutlinedTextField(
            value = boxCode,
            onValueChange = { input ->
                val enabled = settingsPreferences.isAutoUppercaseBoxCodeEnabled()
                boxCode = if (enabled) input.uppercase(Locale.ROOT) else input
                appliedTemplatePrice = null
                statusMessage = null
            },
            label = { Text("Код коробки *") },
            singleLine = true,
            isError = isError && boxCode.isBlank(),
            modifier = Modifier.fillMaxWidth()
        )

        val tpl = matchedTemplate
        if (tpl != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Найден шаблон для «${tpl.boxCode}». Заполнить поля из шаблона?",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                boxCode = tpl.boxCode
                                selectedCategory = tpl.category.ifBlank { Product.CATEGORY_GENERATOR }
                                detailCodesList = Product.parseDetailCodes(tpl.detailCode)
                                detailCodeInput = ""
                                productType = tpl.productType.takeIf { it.isNotBlank() }
                                    ?: Product.GENERATOR_PRODUCT_TYPES.first()
                                val cleanTplManuf = tpl.manufacturer.trim()
                                if (cleanTplManuf.isNotBlank() && Product.MANUFACTURERS.contains(cleanTplManuf)) {
                                    manufacturer = cleanTplManuf
                                    customManufacturer = ""
                                } else if (cleanTplManuf.isNotBlank()) {
                                    manufacturer = "Другое"
                                    customManufacturer = cleanTplManuf
                                } else {
                                    manufacturer = Product.MANUFACTURERS.first()
                                    customManufacturer = ""
                                }
                                val cleanUnitManuf = tpl.unitManufacturer.trim()
                                if (cleanUnitManuf.isNotBlank() && Product.UNIT_MANUFACTURERS.contains(cleanUnitManuf)) {
                                    unitManufacturer = cleanUnitManuf
                                    customUnitManufacturer = ""
                                } else if (cleanUnitManuf.isNotBlank()) {
                                    unitManufacturer = "Другое"
                                    customUnitManufacturer = cleanUnitManuf
                                } else {
                                    unitManufacturer = Product.UNIT_MANUFACTURERS.first()
                                    customUnitManufacturer = ""
                                }
                                val tplCompat = if (tpl.vehicleCompatibilities.isNotEmpty()) {
                                    tpl.vehicleCompatibilities
                                } else if (tpl.carBrand.isNotBlank()) {
                                    listOf(CarCompatibility(brand = tpl.carBrand, models = emptyList()))
                                } else {
                                    emptyList()
                                }
                                compatibilities = tplCompat
                                carBrand = tplCompat.firstOrNull()?.brand
                                    ?: tpl.carBrand.takeIf { it.isNotBlank() }
                                            ?: Product.CAR_BRANDS.first()
                                selectedModels = emptyList()
                                customModelText = ""
                                priceText = Product.formatPrice(tpl.price)
                                appliedTemplatePrice = tpl.price
                                characteristics = tpl.characteristics
                                note = Product.limitWords(tpl.note)
                                rack = tpl.defaultRack.coerceIn(1, 8)
                                shelf = tpl.defaultShelf.coerceIn(1, 9)
                                matchedTemplate = null
                                dismissedTemplateCode = tpl.boxCode
                                statusMessage = "Поля заполнены по шаблону"
                                isError = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Заполнить")
                        }
                        OutlinedButton(
                            onClick = {
                                dismissedTemplateCode = boxCode.trim()
                                matchedTemplate = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Не сейчас")
                        }
                    }
                }
            }
        }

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
                currentProductTypes.forEach { typeOption ->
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

        ExposedDropdownMenuBox(
            expanded = manufacturerExpanded,
            onExpandedChange = { manufacturerExpanded = !manufacturerExpanded },
            modifier = Modifier.fillMaxWidth()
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
                Product.MANUFACTURERS.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            manufacturer = option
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
            onExpandedChange = { unitManufacturerExpanded = !unitManufacturerExpanded },
            modifier = Modifier.fillMaxWidth()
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
                Product.UNIT_MANUFACTURERS.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            unitManufacturer = option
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

        // Car make and model
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                                    if (!carBrand.equals(brand, ignoreCase = true)) {
                                        selectedModels = emptyList()
                                    }
                                    carBrand = brand
                                    carBrandExpanded = false
                                }
                            )
                        }
                    }
                }

                if (!carBrand.equals("Не указано", ignoreCase = true)) {
                    if (availableModelsForBrand.isNotEmpty()) {
                        Text(
                            text = "Модели $carBrand (по желанию, можно выбрать несколько):",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            availableModelsForBrand.forEach { modelName ->
                                val isSelected = selectedModels.any {
                                    it.equals(modelName, ignoreCase = true)
                                }
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedModels = if (isSelected) {
                                            selectedModels.filterNot {
                                                it.equals(modelName, ignoreCase = true)
                                            }
                                        } else {
                                            selectedModels + modelName
                                        }
                                    },
                                    label = { Text(modelName) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customModelText,
                        onValueChange = { customModelText = it },
                        label = { Text("Другая модель (по желанию)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = { addCurrentBrandAndModelsToList() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Добавить марку/модели в список")
                    }
                }

                if (compatibilities.isNotEmpty()) {
                    Text(
                        text = "Привязанные марки и модели:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    compatibilities.forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "• ${entry.formattedLabel()}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    compatibilities = compatibilities.filterIndexed { i, _ -> i != index }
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
            onValueChange = { input ->
                priceText = input
                statusMessage = null
            },
            label = { Text("Цена (необязательно)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                    label = { Text("Стеллаж *") },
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
                    label = { Text("Полка *") },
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    val current = quantityText.toIntOrNull() ?: 1
                    if (current > 1) {
                        quantityText = (current - 1).toString()
                    }
                },
                modifier = Modifier.height(52.dp)
            ) {
                Text("−")
            }

            OutlinedTextField(
                value = quantityText,
                onValueChange = { input ->
                    if (input.isEmpty() || input.all { it.isDigit() }) {
                        quantityText = input
                        statusMessage = null
                    }
                },
                label = { Text("Количество *") },
                singleLine = true,
                isError = isError && parsedQuantity <= 0,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )

            OutlinedButton(
                onClick = {
                    val current = quantityText.toIntOrNull() ?: 0
                    quantityText = (current + 1).toString()
                },
                modifier = Modifier.height(52.dp)
            ) {
                Text("+")
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { input ->
                val newWordCount = Product.countWords(input)
                if (newWordCount <= Product.MAX_NOTE_WORDS) {
                    note = input
                } else {
                    note = Product.limitWords(input)
                }
            },
            label = { Text("Примечание (до ${Product.MAX_NOTE_WORDS} слов)") },
            supportingText = {
                Text("$noteWordCount / ${Product.MAX_NOTE_WORDS} слов")
            },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = characteristics,
            onValueChange = { characteristics = it },
            label = { Text("Характеристики") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        if (statusMessage != null) {
            Text(
                text = statusMessage!!,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Button(
            onClick = {
                if (boxCode.isBlank()) {
                    isError = true
                    statusMessage = "Укажите код коробки"
                    return@Button
                }
                if (parsedQuantity <= 0) {
                    isError = true
                    statusMessage = "Укажите количество (от 1 и выше)"
                    return@Button
                }
                if (priceText.isNotBlank() && Product.parsePriceOrNull(priceText) == null) {
                    isError = true
                    statusMessage = "Введите корректную цену"
                    return@Button
                }

                val enteredPrice = Product.parsePriceOrNull(priceText)
                val prevTemplatePrice = appliedTemplatePrice

                if (prevTemplatePrice != null && enteredPrice != null && enteredPrice < prevTemplatePrice) {
                    pendingPreviousPrice = prevTemplatePrice
                    pendingNewPrice = enteredPrice
                    showPriceDecreaseDialog = true
                    return@Button
                }

                performSaveProduct(
                    finalPrice = enteredPrice,
                    templatePriceRef = prevTemplatePrice
                )
            },
            enabled = !isSaving && !isSavingTemplate,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(if (isSaving) "Сохранение..." else "Сохранить товар")
        }

        OutlinedButton(
            onClick = {
                if (boxCode.isBlank()) {
                    isError = true
                    statusMessage = "Укажите код товара для создания шаблона"
                    return@OutlinedButton
                }
                if (priceText.isNotBlank() && Product.parsePriceOrNull(priceText) == null) {
                    isError = true
                    statusMessage = "Введите корректную цену"
                    return@OutlinedButton
                }

                val finalCompatibilities = effectiveCompatibilitiesForSave()
                val primaryBrand = finalCompatibilities.firstOrNull()?.brand
                    ?: if (carBrand == "Не указано") "" else carBrand.trim()

                val effectiveUnitManufacturer = if (unitManufacturer.equals("Другое", ignoreCase = true)) {
                    customUnitManufacturer.trim()
                } else {
                    unitManufacturer
                }

                isError = false
                isSavingTemplate = true
                statusMessage = null

                scope.launch {
                    val effectiveDetailCode = Product.formatDetailCodes(
                        detailCodesList + Product.parseDetailCodes(detailCodeInput)
                    )
                    val result = repository.createTemplate(
                        boxCode = boxCode,
                        detailCode = effectiveDetailCode,
                        category = selectedCategory,
                        unitManufacturer = effectiveUnitManufacturer,
                        productType = productType,
                        manufacturer = manufacturer,
                        carBrand = primaryBrand,
                        vehicleCompatibilities = finalCompatibilities,
                        characteristics = characteristics,
                        note = note,
                        price = Product.parsePriceOrNull(priceText),
                        defaultRack = rack,
                        defaultShelf = shelf
                    )
                    isSavingTemplate = false
                    result.onSuccess {
                        historyPreferences?.recordAction(
                            actionTitle = "Создание шаблона",
                            details = "Коробка: ${boxCode.trim()}"
                        )
                        dismissedTemplateCode = boxCode.trim()
                        matchedTemplate = null
                        statusMessage = "Шаблон для «${boxCode.trim()}» создан"
                    }.onFailure { err ->
                        isError = true
                        statusMessage = err.localizedMessage ?: "Не удалось создать шаблон"
                    }
                }
            },
            enabled = !isSaving && !isSavingTemplate,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(if (isSavingTemplate) "Создание шаблона..." else "Создать шаблон")
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showPriceDecreaseDialog) {
        val prevVal = pendingPreviousPrice
        val newVal = pendingNewPrice
        AlertDialog(
            onDismissRequest = {
                if (!isSaving) {
                    showPriceDecreaseDialog = false
                }
            },
            title = { Text("Понижение цены") },
            text = {
                Text(
                    "Вы хотите понизить цену товара с ${Product.formatPrice(prevVal)} на ${Product.formatPrice(newVal)}. " +
                            "Точно ли хотите это сделать?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPriceDecreaseDialog = false
                        performSaveProduct(
                            finalPrice = newVal,
                            templatePriceRef = prevVal
                        )
                    },
                    enabled = !isSaving
                ) {
                    Text("Да, понизить")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showPriceDecreaseDialog = false },
                    enabled = !isSaving
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}