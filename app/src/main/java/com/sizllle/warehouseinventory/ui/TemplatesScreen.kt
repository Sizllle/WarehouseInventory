package com.sizllle.warehouseinventory.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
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
import com.sizllle.warehouseinventory.data.ActivityHistoryPreferences
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.model.CarCompatibility
import com.sizllle.warehouseinventory.model.Product
import com.sizllle.warehouseinventory.model.ProductTemplate
import com.sizllle.warehouseinventory.data.SettingsPreferences
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.launch

private const val ALL_TEMPLATE_TYPES = "Все типы"
private const val ALL_TEMPLATE_MANUFACTURERS = "Все производители"
private const val ALL_TEMPLATE_BRANDS = "Все марки"
private const val ALL_TEMPLATE_MODELS = "Все модели"

private fun parseCreatedAtMillis(raw: String): Long? {
    val clean = raw.trim()
    if (clean.isEmpty()) return null
    return try {
        val formatter = SimpleDateFormat("HH:mm dd.MM.yyyy", Locale.getDefault()).apply {
            isLenient = false
        }
        formatter.parse(clean)?.time
    } catch (_: Exception) {
        null
    }
}

private fun sortTemplates(
    templates: List<ProductTemplate>,
    sortOption: WarehouseSortOption
): List<ProductTemplate> {
    return when (sortOption) {
        WarehouseSortOption.BOX_CODE_ASC -> templates.sortedWith(
            compareBy<ProductTemplate> { it.boxCode.isBlank() }
                .thenBy { it.boxCode.trim().uppercase(Locale.ROOT) }
        )

        WarehouseSortOption.BOX_CODE_DESC -> templates.sortedWith(
            compareBy<ProductTemplate> { it.boxCode.isBlank() }
                .thenByDescending { it.boxCode.trim().uppercase(Locale.ROOT) }
        )

        WarehouseSortOption.NEWEST_FIRST -> templates.sortedWith(
            compareBy<ProductTemplate> { parseCreatedAtMillis(it.createdAt) == null }
                .thenByDescending { parseCreatedAtMillis(it.createdAt) ?: 0L }
                .thenBy { it.boxCode.trim().uppercase(Locale.ROOT) }
        )

        WarehouseSortOption.OLDEST_FIRST -> templates.sortedWith(
            compareBy<ProductTemplate> { parseCreatedAtMillis(it.createdAt) == null }
                .thenBy { parseCreatedAtMillis(it.createdAt) ?: Long.MAX_VALUE }
                .thenBy { it.boxCode.trim().uppercase(Locale.ROOT) }
        )
    }
}

private fun templateVehiclesText(tpl: ProductTemplate): String {
    return tpl.vehicleCompatibilities
        .mapNotNull { it.formattedLabel().takeIf { s -> s.isNotBlank() } }
        .joinToString(" • ")
        .ifBlank { tpl.carBrand.trim() }
}

private fun matchesTemplateFilters(
    tpl: ProductTemplate,
    boxQuery: String,
    typeFilter: String,
    manufacturerFilter: String,
    brandFilter: String,
    modelFilter: String
): Boolean {
    val q = boxQuery.trim().lowercase()
    if (q.isNotEmpty() && !tpl.boxCode.lowercase().contains(q)) {
        return false
    }

    if (typeFilter != ALL_TEMPLATE_TYPES) {
        val tplType = tpl.productType.trim()
        val matchesType = if (typeFilter.equals("Не указано", ignoreCase = true)) {
            tplType.isEmpty() || tplType.equals("Не указано", ignoreCase = true)
        } else {
            tplType.equals(typeFilter, ignoreCase = true)
        }
        if (!matchesType) return false
    }

    if (manufacturerFilter != ALL_TEMPLATE_MANUFACTURERS) {
        val tplManuf = tpl.manufacturer.trim()
        val matchesManuf = if (manufacturerFilter.equals("Не указано", ignoreCase = true)) {
            tplManuf.isEmpty() || tplManuf.equals("Не указано", ignoreCase = true)
        } else {
            tplManuf.equals(manufacturerFilter, ignoreCase = true)
        }
        if (!matchesManuf) return false
    }

    if (brandFilter != ALL_TEMPLATE_BRANDS) {
        val compatList = if (tpl.vehicleCompatibilities.isNotEmpty()) {
            tpl.vehicleCompatibilities
        } else if (tpl.carBrand.isNotBlank()) {
            listOf(CarCompatibility(brand = tpl.carBrand.trim(), models = emptyList()))
        } else {
            emptyList()
        }

        val matchingEntries = compatList.filter { it.brand.equals(brandFilter, ignoreCase = true) }
        if (matchingEntries.isEmpty()) return false

        if (modelFilter != ALL_TEMPLATE_MODELS) {
            val hasModel = matchingEntries.any { entry ->
                entry.models.any { it.equals(modelFilter, ignoreCase = true) }
            }
            if (!hasModel) return false
        }
    }

    return true
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TemplatesScreen(
    repository: WarehouseRepository,
    historyPreferences: ActivityHistoryPreferences? = null,
    onBackToAdd: () -> Unit = {},
    onProductsUpdated: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settingsPreferences = remember { SettingsPreferences(context) }
    val showCounts = remember(settingsPreferences) {
        settingsPreferences.isCountsDisplayEnabled()
    }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val typeFilterOptions = remember {
        listOf(ALL_TEMPLATE_TYPES) + Product.PRODUCT_TYPES
    }
    val manufacturerFilterOptions = remember {
        listOf(ALL_TEMPLATE_MANUFACTURERS) + Product.MANUFACTURERS
    }
    val brandFilterOptions = remember {
        listOf(ALL_TEMPLATE_BRANDS) + Product.CAR_BRANDS.filterNot {
            it.equals("Не указано", ignoreCase = true)
        }
    }
    val sortOptions = remember { WarehouseSortOption.entries }

    var templates by remember { mutableStateOf<List<ProductTemplate>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    // Search, sorting and filters
    var boxQuery by remember { mutableStateOf("") }
    var selectedSort by remember { mutableStateOf(WarehouseSortOption.NEWEST_FIRST) }
    var sortExpanded by remember { mutableStateOf(false) }

    var selectedTypeFilter by remember { mutableStateOf(ALL_TEMPLATE_TYPES) }
    var typeFilterExpanded by remember { mutableStateOf(false) }

    var selectedManufacturerFilter by remember { mutableStateOf(ALL_TEMPLATE_MANUFACTURERS) }
    var manufacturerFilterExpanded by remember { mutableStateOf(false) }

    var selectedBrandFilter by remember { mutableStateOf(ALL_TEMPLATE_BRANDS) }
    var brandFilterExpanded by remember { mutableStateOf(false) }

    var selectedModelFilter by remember { mutableStateOf(ALL_TEMPLATE_MODELS) }
    var modelFilterExpanded by remember { mutableStateOf(false) }

    val availableModelsForFilter = remember(templates, selectedBrandFilter) {
        if (selectedBrandFilter == ALL_TEMPLATE_BRANDS) {
            emptyList()
        } else {
            val fromCatalog = Product.CAR_MODELS_BY_BRAND[selectedBrandFilter].orEmpty()
            val fromTemplates = templates.flatMap { tpl ->
                tpl.vehicleCompatibilities
                    .filter { it.brand.equals(selectedBrandFilter, ignoreCase = true) }
                    .flatMap { it.models }
            }
            (fromCatalog + fromTemplates)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
    }

    val filteredTemplates = remember(
        templates,
        boxQuery,
        selectedTypeFilter,
        selectedManufacturerFilter,
        selectedBrandFilter,
        selectedModelFilter,
        selectedSort
    ) {
        val filtered = templates.filter { tpl ->
            matchesTemplateFilters(
                tpl = tpl,
                boxQuery = boxQuery,
                typeFilter = selectedTypeFilter,
                manufacturerFilter = selectedManufacturerFilter,
                brandFilter = selectedBrandFilter,
                modelFilter = selectedModelFilter
            )
        }
        sortTemplates(filtered, selectedSort)
    }

    val hasActiveFilters = boxQuery.isNotBlank() ||
            selectedTypeFilter != ALL_TEMPLATE_TYPES ||
            selectedManufacturerFilter != ALL_TEMPLATE_MANUFACTURERS ||
            selectedBrandFilter != ALL_TEMPLATE_BRANDS ||
            selectedModelFilter != ALL_TEMPLATE_MODELS ||
            selectedSort != WarehouseSortOption.NEWEST_FIRST

    var detailTemplate by remember { mutableStateOf<ProductTemplate?>(null) }
    var editingTemplate by remember { mutableStateOf<ProductTemplate?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ProductTemplate?>(null) }
    var pendingApplyToProductsTemplate by remember { mutableStateOf<ProductTemplate?>(null) }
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

    fun resetFilters() {
        boxQuery = ""
        selectedSort = WarehouseSortOption.NEWEST_FIRST
        selectedTypeFilter = ALL_TEMPLATE_TYPES
        selectedManufacturerFilter = ALL_TEMPLATE_MANUFACTURERS
        selectedBrandFilter = ALL_TEMPLATE_BRANDS
        selectedModelFilter = ALL_TEMPLATE_MODELS
    }

    LaunchedEffect(Unit) {
        loadTemplates()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(340.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Фильтры и сортировка",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(onClick = { scope.launch { drawerState.close() } }) {
                            Text("✕ Закрыть")
                        }
                    }

                    // Sorting Dropdown
                    ExposedDropdownMenuBox(
                        expanded = sortExpanded,
                        onExpandedChange = { sortExpanded = !sortExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedSort.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Сортировка") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sortExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = sortExpanded,
                            onDismissRequest = { sortExpanded = false }
                        ) {
                            sortOptions.forEach { sortOption ->
                                DropdownMenuItem(
                                    text = { Text(sortOption.label) },
                                    onClick = {
                                        selectedSort = sortOption
                                        sortExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Type Filter
                    ExposedDropdownMenuBox(
                        expanded = typeFilterExpanded,
                        onExpandedChange = { typeFilterExpanded = !typeFilterExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedTypeFilter,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Тип товара") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeFilterExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = typeFilterExpanded,
                            onDismissRequest = { typeFilterExpanded = false }
                        ) {
                            typeFilterOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        selectedTypeFilter = option
                                        typeFilterExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Manufacturer Filter
                    ExposedDropdownMenuBox(
                        expanded = manufacturerFilterExpanded,
                        onExpandedChange = { manufacturerFilterExpanded = !manufacturerFilterExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedManufacturerFilter,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Производитель") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = manufacturerFilterExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = manufacturerFilterExpanded,
                            onDismissRequest = { manufacturerFilterExpanded = false }
                        ) {
                            manufacturerFilterOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        selectedManufacturerFilter = option
                                        manufacturerFilterExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Brand Filter
                    ExposedDropdownMenuBox(
                        expanded = brandFilterExpanded,
                        onExpandedChange = { brandFilterExpanded = !brandFilterExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedBrandFilter,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Марка машины") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = brandFilterExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = brandFilterExpanded,
                            onDismissRequest = { brandFilterExpanded = false }
                        ) {
                            brandFilterOptions.forEach { brand ->
                                DropdownMenuItem(
                                    text = { Text(brand) },
                                    onClick = {
                                        if (!selectedBrandFilter.equals(brand, ignoreCase = true)) {
                                            selectedModelFilter = ALL_TEMPLATE_MODELS
                                        }
                                        selectedBrandFilter = brand
                                        brandFilterExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Model Filter
                    ExposedDropdownMenuBox(
                        expanded = modelFilterExpanded && selectedBrandFilter != ALL_TEMPLATE_BRANDS,
                        onExpandedChange = {
                            if (selectedBrandFilter != ALL_TEMPLATE_BRANDS) {
                                modelFilterExpanded = !modelFilterExpanded
                            }
                        }
                    ) {
                        OutlinedTextField(
                            value = selectedModelFilter,
                            onValueChange = {},
                            readOnly = true,
                            enabled = selectedBrandFilter != ALL_TEMPLATE_BRANDS,
                            label = { Text("Модель машины") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(
                                    expanded = modelFilterExpanded && selectedBrandFilter != ALL_TEMPLATE_BRANDS
                                )
                            },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = modelFilterExpanded && selectedBrandFilter != ALL_TEMPLATE_BRANDS,
                            onDismissRequest = { modelFilterExpanded = false }
                        ) {
                            (listOf(ALL_TEMPLATE_MODELS) + availableModelsForFilter).forEach { modelOpt ->
                                DropdownMenuItem(
                                    text = { Text(modelOpt) },
                                    onClick = {
                                        selectedModelFilter = modelOpt
                                        modelFilterExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasActiveFilters) {
                            OutlinedButton(
                                onClick = { resetFilters() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Сбросить")
                            }
                        }
                        Button(
                            onClick = { scope.launch { drawerState.close() } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Применить")
                        }
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Шаблоны товаров",
                    style = MaterialTheme.typography.headlineSmall
                )
                OutlinedButton(
                    onClick = { scope.launch { drawerState.open() } },
                    colors = if (hasActiveFilters) ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    ) else ButtonDefaults.outlinedButtonColors(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (hasActiveFilters) "Фильтры (активно)" else "Фильтры")
                }
            }

            OutlinedTextField(
                value = boxQuery,
                onValueChange = { input ->
                    val enabled = settingsPreferences.isAutoUppercaseBoxCodeEnabled()
                    boxQuery = if (enabled) input.uppercase(Locale.ROOT) else input
                },
                label = { Text("Поиск по коду коробки") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    editingTemplate = null
                    isCreatingNew = true
                    infoMessage = null
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("+ Создать шаблон")
            }

            if (showCounts || hasActiveFilters) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Найдено шаблонов: ${filteredTemplates.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasActiveFilters) {
                        OutlinedButton(onClick = { resetFilters() }) {
                            Text("Сбросить фильтры")
                        }
                    }
                }
            }

            if (infoMessage != null) {
                Text(
                    text = infoMessage!!,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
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
            } else if (filteredTemplates.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (templates.isEmpty()) "Шаблонов пока нет" else "Шаблоны не найдены")
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredTemplates, key = { it.id }) { tpl ->
                        val vehiclesPreview = templateVehiclesText(tpl)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    detailTemplate = tpl
                                    infoMessage = null
                                }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LabeledBoxCodeText(
                                        labelPrefix = "Шаблон: ",
                                        boxCode = tpl.boxCode,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (tpl.price != null) {
                                        Text(
                                            text = Product.formatPrice(tpl.price),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(
                                    text = "Деталь: ${tpl.detailCode.ifBlank { "—" }}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (tpl.unitManufacturer.isNotBlank() && !tpl.unitManufacturer.equals("Не указано", ignoreCase = true)) {
                                    Text(
                                        text = "Агрегат: ${tpl.unitManufacturer}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "Тип: ${tpl.productType.ifBlank { "Не указан" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Производитель: ${tpl.manufacturer.ifBlank { "Не указан" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (vehiclesPreview.isNotBlank()) {
                                    Text(
                                        text = "Авто: $vehiclesPreview",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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
            title = { Text("Шаблон коробки ${selected.boxCode}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LabeledBoxCodeText(
                        labelPrefix = "Код товара: ",
                        boxCode = selected.boxCode,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Код детали: ${selected.detailCode.ifBlank { "Не указан" }}")
                    if (selected.unitManufacturer.isNotBlank() && !selected.unitManufacturer.equals("Не указано", ignoreCase = true)) {
                        Text("Производитель агрегата: ${selected.unitManufacturer}", fontWeight = FontWeight.SemiBold)
                    }
                    Text("Тип товара: ${selected.productType.ifBlank { "Не указан" }}")
                    Text("Производитель: ${selected.manufacturer.ifBlank { "Не указан" }}")
                    Text("Автомобили: ${templateVehiclesText(selected).ifBlank { "Не указаны" }}")
                    if (selected.price != null) {
                        Text("Цена по умолчанию: ${Product.formatPrice(selected.price)}", fontWeight = FontWeight.SemiBold)
                    }
                    Text("Расположение по умолчанию: Стеллаж ${selected.defaultRack} — Полка ${selected.defaultShelf}")
                    if (selected.note.isNotBlank()) {
                        Text("Примечание: ${selected.note}", fontWeight = FontWeight.Medium)
                    }
                    if (selected.characteristics.isNotBlank()) {
                        Text("Характеристики:\n${selected.characteristics}")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            pendingApplyToProductsTemplate = selected
                            detailTemplate = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Применить шаблон к товарам")
                    }

                    OutlinedButton(
                        onClick = {
                            detailTemplate = null
                            editingTemplate = selected
                            isCreatingNew = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Редактировать шаблон")
                    }

                    OutlinedButton(
                        onClick = {
                            deleteTarget = selected
                            detailTemplate = null
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Удалить шаблон")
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

    val tplToEdit = editingTemplate
    if (tplToEdit != null || isCreatingNew) {
        val current = tplToEdit
        val initialCompat = remember(current, isCreatingNew) {
            if (current?.vehicleCompatibilities?.isNotEmpty() == true) {
                current.vehicleCompatibilities
            } else if (current?.carBrand?.isNotBlank() == true) {
                listOf(CarCompatibility(brand = current.carBrand, models = emptyList()))
            } else {
                emptyList()
            }
        }

        var boxCode by remember(current, isCreatingNew) { mutableStateOf(current?.boxCode.orEmpty()) }
        var detailCodeInput by remember(current, isCreatingNew) { mutableStateOf("") }
        var detailCodesList by remember(current, isCreatingNew) { mutableStateOf(Product.parseDetailCodes(current?.detailCode.orEmpty())) }
        var selectedCategory by remember(current, isCreatingNew) { mutableStateOf(current?.category?.ifBlank { Product.CATEGORY_NONE } ?: Product.CATEGORY_NONE) }
        var productType by remember(current, isCreatingNew) {
            mutableStateOf(
                current?.productType?.takeIf { it.isNotBlank() } ?: Product.PRODUCT_TYPES.first()
            )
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

        var manufacturer by remember(current, isCreatingNew) {
            mutableStateOf(
                current?.manufacturer?.takeIf { it.isNotBlank() } ?: Product.MANUFACTURERS.first()
            )
        }
        var manufacturerExpanded by remember { mutableStateOf(false) }

        var unitManufacturer by remember(current, isCreatingNew) {
            mutableStateOf(
                current?.unitManufacturer?.takeIf { it.isNotBlank() } ?: Product.UNIT_MANUFACTURERS.first()
            )
        }
        var unitManufacturerExpanded by remember { mutableStateOf(false) }
        var customUnitManufacturer by remember(current, isCreatingNew) {
            mutableStateOf(if (!Product.UNIT_MANUFACTURERS.contains(current?.unitManufacturer.orEmpty()) && current?.unitManufacturer.orEmpty().isNotBlank()) current?.unitManufacturer.orEmpty() else "")
        }

        var compatibilities by remember(current, isCreatingNew) { mutableStateOf(initialCompat) }
        var selectedBrand by remember(current, isCreatingNew) { mutableStateOf(Product.CAR_BRANDS.first()) }
        var brandDropdownExpanded by remember { mutableStateOf(false) }
        var selectedModels by remember(current, isCreatingNew) { mutableStateOf<List<String>>(emptyList()) }
        var customModelText by remember(current, isCreatingNew) { mutableStateOf("") }
        var vehicleError by remember { mutableStateOf<String?>(null) }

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

        val availableModelsForBrand = remember(selectedBrand) {
            Product.CAR_MODELS_BY_BRAND[selectedBrand].orEmpty()
        }

        fun addBrandAndModels() {
            val cleanBrand = selectedBrand.trim()
            if (cleanBrand.isEmpty() || cleanBrand.equals("Не указано", ignoreCase = true)) {
                vehicleError = "Выберите марку машины"
                return
            }
            val extraModels = customModelText
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val combinedModels = (selectedModels + extraModels).distinct()

            val existingIdx = compatibilities.indexOfFirst {
                it.brand.equals(cleanBrand, ignoreCase = true)
            }
            compatibilities = if (existingIdx >= 0) {
                val item = compatibilities[existingIdx]
                compatibilities.toMutableList().apply {
                    this[existingIdx] = item.copy(models = (item.models + combinedModels).distinct())
                }
            } else {
                compatibilities + CarCompatibility(brand = cleanBrand, models = combinedModels)
            }
            selectedModels = emptyList()
            customModelText = ""
            vehicleError = null
        }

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
                        onValueChange = { input ->
                            val enabled = settingsPreferences.isAutoUppercaseBoxCodeEnabled()
                            boxCode = if (enabled) input.uppercase(Locale.ROOT) else input
                            formError = null
                        },
                        label = { Text("Код товара (коробки) *") },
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
                                expanded = brandDropdownExpanded,
                                onExpandedChange = { brandDropdownExpanded = !brandDropdownExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedBrand,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Марка машины") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = brandDropdownExpanded) },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = brandDropdownExpanded,
                                    onDismissRequest = { brandDropdownExpanded = false }
                                ) {
                                    Product.CAR_BRANDS.forEach { brand ->
                                        DropdownMenuItem(
                                            text = { Text(brand) },
                                            onClick = {
                                                selectedBrand = brand
                                                brandDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            if (selectedBrand.isNotBlank() && !selectedBrand.equals("Не указано", ignoreCase = true)) {
                                val availableForBrand = remember(selectedBrand) {
                                    Product.CAR_MODELS_BY_BRAND[selectedBrand].orEmpty()
                                }
                                if (availableForBrand.isNotEmpty()) {
                                    Text(
                                        text = "Модели для $selectedBrand:",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        availableForBrand.forEach { modelName ->
                                            val isSelected = selectedModels.any { it.equals(modelName, ignoreCase = true) }
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    selectedModels = if (isSelected) {
                                                        selectedModels.filterNot { it.equals(modelName, ignoreCase = true) }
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
                                    label = { Text("Другие модели (через запятую)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            OutlinedButton(
                                onClick = { addBrandAndModels() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("+ Добавить марку/модели в список")
                            }

                            if (vehicleError != null) {
                                Text(
                                    text = vehicleError!!,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    if (compatibilities.isNotEmpty()) {
                        Text(
                            text = "Привязанные марки и модели:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        compatibilities.forEachIndexed { idx, entry ->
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
                                        compatibilities = compatibilities.filterIndexed { index, _ -> index != idx }
                                    }
                                ) {
                                    Text("Удалить")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Цена по умолчанию (₽)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                        val cleanManufacturer = if (manufacturer == "Не указано") "" else manufacturer.trim()
                        val effectiveUnitManuf = if (unitManufacturer.equals("Другое", ignoreCase = true)) customUnitManufacturer.trim() else unitManufacturer
                        val primaryBrand = compatibilities.firstOrNull()?.brand.orEmpty()
                        val finalDetailCode = Product.formatDetailCodes(
                            detailCodesList + Product.parseDetailCodes(detailCodeInput)
                        )

                        isBusy = true
                        scope.launch {
                            if (current == null) {
                                repository.createTemplate(
                                    boxCode = boxCode,
                                    detailCode = finalDetailCode,
                                    category = selectedCategory,
                                    unitManufacturer = effectiveUnitManuf,
                                    productType = productType,
                                    manufacturer = cleanManufacturer,
                                    carBrand = primaryBrand,
                                    vehicleCompatibilities = compatibilities,
                                    characteristics = characteristics,
                                    note = note,
                                    price = parsedPrice,
                                    defaultRack = rack,
                                    defaultShelf = shelf
                                ).onSuccess {
                                    historyPreferences?.recordAction(
                                        actionTitle = "Создание шаблона",
                                        details = "Код коробки: ${boxCode.trim()}"
                                    )
                                    isBusy = false
                                    isCreatingNew = false
                                    infoMessage = "Шаблон сохранён"
                                    loadTemplates()
                                }.onFailure { err ->
                                    isBusy = false
                                    formError = err.localizedMessage ?: "Ошибка сохранения шаблона"
                                }
                            } else {
                                val updatedTpl = current.copy(
                                    boxCode = boxCode.trim(),
                                    detailCode = finalDetailCode,
                                    category = selectedCategory,
                                    unitManufacturer = effectiveUnitManuf,
                                    productType = if (productType == "Не указано") "" else productType.trim(),
                                    manufacturer = cleanManufacturer,
                                    carBrand = primaryBrand,
                                    vehicleCompatibilities = compatibilities,
                                    characteristics = characteristics.trim(),
                                    note = Product.limitWords(note),
                                    price = parsedPrice,
                                    defaultRack = rack,
                                    defaultShelf = shelf
                                )
                                repository.updateTemplate(updatedTpl)
                                    .onSuccess {
                                        historyPreferences?.recordAction(
                                            actionTitle = "Редактирование шаблона",
                                            details = "Код коробки: ${updatedTpl.boxCode}"
                                        )
                                        isBusy = false
                                        editingTemplate = null
                                        infoMessage = "Шаблон обновлен"
                                        loadTemplates()
                                    }
                                    .onFailure { err ->
                                        isBusy = false
                                        formError = err.localizedMessage ?: "Ошибка обновления шаблона"
                                    }
                            }
                        }
                    },
                    enabled = !isBusy
                ) {
                    Text(if (current == null) "Создать" else "Сохранить")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        if (!isBusy) {
                            isCreatingNew = false
                            editingTemplate = null
                        }
                    }
                ) {
                    Text("Отмена")
                }
            }
        )
    }

    val applyTarget = pendingApplyToProductsTemplate
    if (applyTarget != null) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) pendingApplyToProductsTemplate = null },
            title = { Text("Применить шаблон к товарам?") },
            text = { Text("Все товары на складе с кодом коробки «${applyTarget.boxCode}» будут обновлены данными из этого шаблона.") },
            confirmButton = {
                Button(
                    onClick = {
                        isBusy = true
                        scope.launch {
                            repository.applyTemplateChangesToProducts(applyTarget.boxCode, applyTarget)
                                .onSuccess { count ->
                                    historyPreferences?.recordAction(
                                        actionTitle = "Применение шаблона к товарам",
                                        details = "Коробка: ${applyTarget.boxCode}, обновлено товаров: $count"
                                    )
                                    isBusy = false
                                    pendingApplyToProductsTemplate = null
                                    infoMessage = "Шаблон применен к $count товарам на складе"
                                    onProductsUpdated()
                                }
                                .onFailure {
                                    isBusy = false
                                    pendingApplyToProductsTemplate = null
                                    errorMessage = it.localizedMessage ?: "Ошибка применения шаблона"
                                }
                        }
                    },
                    enabled = !isBusy
                ) {
                    Text("Применить")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { if (!isBusy) pendingApplyToProductsTemplate = null },
                    enabled = !isBusy
                ) {
                    Text("Отмена")
                }
            }
        )
    }

    val tplToDelete = deleteTarget
    if (tplToDelete != null) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) deleteTarget = null },
            title = { Text("Удалить шаблон?") },
            text = { Text("Шаблон «${tplToDelete.boxCode}» будет удален.") },
            confirmButton = {
                Button(
                    onClick = {
                        isBusy = true
                        scope.launch {
                            repository.deleteTemplate(tplToDelete.id)
                                .onSuccess {
                                    historyPreferences?.recordAction(
                                        actionTitle = "Удаление шаблона",
                                        details = "Код коробки: ${tplToDelete.boxCode}"
                                    )
                                    isBusy = false
                                    deleteTarget = null
                                    infoMessage = "Шаблон удален"
                                    loadTemplates()
                                }
                                .onFailure {
                                    isBusy = false
                                    deleteTarget = null
                                    errorMessage = it.localizedMessage ?: "Ошибка удаления шаблона"
                                }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    enabled = !isBusy
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { if (!isBusy) deleteTarget = null },
                    enabled = !isBusy
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}
