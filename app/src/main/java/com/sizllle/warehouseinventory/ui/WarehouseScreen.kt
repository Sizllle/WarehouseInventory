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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sizllle.warehouseinventory.data.ActivityHistoryPreferences
import com.sizllle.warehouseinventory.data.SearchField
import com.sizllle.warehouseinventory.data.SettingsPreferences
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.model.CarCompatibility
import com.sizllle.warehouseinventory.model.Product
import java.util.Locale
import java.text.SimpleDateFormat
import kotlinx.coroutines.launch

enum class WarehouseSortOption(val label: String) {
    BOX_CODE_ASC("От A до Z"),
    BOX_CODE_DESC("От Z до A"),
    NEWEST_FIRST("От новой до старой"),
    OLDEST_FIRST("От старой до новой")
}

private const val ALL_PRODUCT_TYPES_FILTER = "Все типы"
private const val ALL_WAREHOUSE_BRANDS = "Все марки"
private const val ALL_WAREHOUSE_MODELS = "Все модели"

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

data class WarehouseBoxGroup(
    val boxCode: String,
    val detailCode: String,
    val productType: String,
    val note: String,
    val price: Double?,
    val items: List<Product>
) {
    val count: Int
        get() = items.size

    val locationsSummary: String
        get() = items
            .map { "Ст.${it.rack} / П.${it.shelf}" }
            .distinct()
            .joinToString(", ")

    val latestCreatedAtMillis: Long?
        get() = items.mapNotNull { parseCreatedAtMillis(it.createdAt) }.maxOrNull()

    val earliestCreatedAtMillis: Long?
        get() = items.mapNotNull { parseCreatedAtMillis(it.createdAt) }.minOrNull()
}

private fun sortWarehouseGroups(
    groups: List<WarehouseBoxGroup>,
    sortOption: WarehouseSortOption
): List<WarehouseBoxGroup> {
    return when (sortOption) {
        WarehouseSortOption.BOX_CODE_ASC -> groups.sortedWith(
            compareBy<WarehouseBoxGroup> { it.boxCode.isBlank() }
                .thenBy { it.boxCode.trim().uppercase(Locale.ROOT) }
        )

        WarehouseSortOption.BOX_CODE_DESC -> groups.sortedWith(
            compareBy<WarehouseBoxGroup> { it.boxCode.isBlank() }
                .thenByDescending { it.boxCode.trim().uppercase(Locale.ROOT) }
        )

        WarehouseSortOption.NEWEST_FIRST -> groups.sortedWith(
            compareBy<WarehouseBoxGroup> { it.latestCreatedAtMillis == null }
                .thenByDescending { it.latestCreatedAtMillis ?: 0L }
                .thenBy { it.boxCode.trim().uppercase(Locale.ROOT) }
        )

        WarehouseSortOption.OLDEST_FIRST -> groups.sortedWith(
            compareBy<WarehouseBoxGroup> { it.earliestCreatedAtMillis == null }
                .thenBy { it.earliestCreatedAtMillis ?: Long.MAX_VALUE }
                .thenBy { it.boxCode.trim().uppercase(Locale.ROOT) }
        )
    }
}

private fun matchesProductTypeFilter(
    item: Product,
    selectedTypeFilter: String
): Boolean {
    if (selectedTypeFilter == ALL_PRODUCT_TYPES_FILTER) return true
    val itemType = item.productType.trim()
    return if (selectedTypeFilter.equals("Не указано", ignoreCase = true)) {
        itemType.isEmpty() || itemType.equals("Не указано", ignoreCase = true)
    } else {
        itemType.equals(selectedTypeFilter, ignoreCase = true)
    }
}

private fun matchesWarehouseCarFilter(
    item: Product,
    brandFilter: String,
    modelFilter: String
): Boolean {
    if (brandFilter == ALL_WAREHOUSE_BRANDS) return true

    val compatList = if (item.vehicleCompatibilities.isNotEmpty()) {
        item.vehicleCompatibilities
    } else if (item.carBrand.isNotBlank()) {
        listOf(CarCompatibility(brand = item.carBrand.trim(), models = emptyList()))
    } else {
        emptyList()
    }

    val matchingEntries = compatList.filter { it.brand.equals(brandFilter, ignoreCase = true) }
    if (matchingEntries.isEmpty()) return false

    if (modelFilter != ALL_WAREHOUSE_MODELS) {
        val hasModel = matchingEntries.any { entry ->
            entry.models.any { it.equals(modelFilter, ignoreCase = true) }
        }
        if (!hasModel) return false
    }

    return true
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WarehouseScreen(
    repository: WarehouseRepository,
    historyPreferences: ActivityHistoryPreferences? = null,
    markupPercent: Double = 0.0,
    refreshTrigger: Int = 0
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settingsPreferences = remember { SettingsPreferences(context) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val hasMarkup = markupPercent > 0.0

    val typeFilterOptions = remember {
        listOf(ALL_PRODUCT_TYPES_FILTER) + Product.PRODUCT_TYPES
    }
    val brandFilterOptions = remember {
        listOf(ALL_WAREHOUSE_BRANDS) + Product.CAR_BRANDS.filterNot {
            it.equals("Не указано", ignoreCase = true)
        }
    }

    var query by remember { mutableStateOf("") }
    var selectedField by remember { mutableStateOf(SearchField.ALL) }
    var fieldDropdownExpanded by remember { mutableStateOf(false) }

    var selectedTypeFilter by remember { mutableStateOf(ALL_PRODUCT_TYPES_FILTER) }
    var typeFilterDropdownExpanded by remember { mutableStateOf(false) }

    var selectedBrandFilter by remember { mutableStateOf(ALL_WAREHOUSE_BRANDS) }
    var brandFilterExpanded by remember { mutableStateOf(false) }

    var selectedModelFilter by remember { mutableStateOf(ALL_WAREHOUSE_MODELS) }
    var modelFilterExpanded by remember { mutableStateOf(false) }

    var selectedSort by remember { mutableStateOf(WarehouseSortOption.NEWEST_FIRST) }
    var sortDropdownExpanded by remember { mutableStateOf(false) }

    var rawProducts by remember { mutableStateOf<List<Product>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var selectedGroup by remember { mutableStateOf<WarehouseBoxGroup?>(null) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var isMarkingUsed by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var isSavingEdit by remember { mutableStateOf(false) }

    val showCounts = remember(settingsPreferences) {
        settingsPreferences.isCountsDisplayEnabled()
    }

    val availableModelsForWarehouseFilter = remember(rawProducts, selectedBrandFilter) {
        if (selectedBrandFilter == ALL_WAREHOUSE_BRANDS) {
            emptyList()
        } else {
            val fromCatalog = Product.CAR_MODELS_BY_BRAND[selectedBrandFilter].orEmpty()
            val fromProducts = rawProducts.flatMap { item ->
                item.vehicleCompatibilities
                    .filter { it.brand.equals(selectedBrandFilter, ignoreCase = true) }
                    .flatMap { it.models }
            }
            (fromCatalog + fromProducts)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
    }

    val listState = rememberLazyListState()

    LaunchedEffect(selectedSort, selectedTypeFilter, selectedBrandFilter, selectedModelFilter, selectedField, query) {
        listState.scrollToItem(index = 0)
    }

    val groups = remember(rawProducts, selectedTypeFilter, selectedBrandFilter, selectedModelFilter, selectedSort) {
        val filteredItems = rawProducts.filter { item ->
            matchesProductTypeFilter(item, selectedTypeFilter) &&
                    matchesWarehouseCarFilter(item, selectedBrandFilter, selectedModelFilter)
        }
        val builtGroups = filteredItems
            .groupBy { it.boxCode }
            .map { (boxCode, boxItems) ->
                val allDetails = boxItems
                    .flatMap { it.detailCodesList() }
                    .distinct()
                    .joinToString(", ")
                val firstType = boxItems
                    .firstOrNull { it.productType.isNotBlank() }
                    ?.productType
                    .orEmpty()
                val firstNote = boxItems
                    .firstOrNull { it.note.isNotBlank() }
                    ?.note
                    .orEmpty()
                val resolvedPrice = boxItems.firstOrNull { it.price != null }?.price
                WarehouseBoxGroup(
                    boxCode = boxCode,
                    detailCode = allDetails,
                    productType = firstType,
                    note = firstNote,
                    price = resolvedPrice,
                    items = boxItems
                )
            }
        sortWarehouseGroups(builtGroups, selectedSort)
    }

    val totalItemCount = remember(groups) {
        groups.sumOf { it.count }
    }

    val hasActiveFilters = query.isNotBlank() ||
            selectedField != SearchField.ALL ||
            selectedTypeFilter != ALL_PRODUCT_TYPES_FILTER ||
            selectedBrandFilter != ALL_WAREHOUSE_BRANDS ||
            selectedModelFilter != ALL_WAREHOUSE_MODELS ||
            selectedSort != WarehouseSortOption.NEWEST_FIRST

    fun resetFilters() {
        query = ""
        selectedField = SearchField.ALL
        selectedTypeFilter = ALL_PRODUCT_TYPES_FILTER
        selectedBrandFilter = ALL_WAREHOUSE_BRANDS
        selectedModelFilter = ALL_WAREHOUSE_MODELS
        selectedSort = WarehouseSortOption.NEWEST_FIRST
    }

    LaunchedEffect(groups) {
        val currentBoxCode = selectedGroup?.boxCode
        selectedGroup = if (currentBoxCode != null) {
            groups.firstOrNull { it.boxCode == currentBoxCode }
        } else {
            null
        }
    }

    fun loadProducts() {
        scope.launch {
            isLoading = true
            errorText = null
            repository.getInStockProducts(query = query, searchField = selectedField)
                .onSuccess { list -> rawProducts = list }
                .onFailure { errorText = it.localizedMessage ?: "Ошибка загрузки" }
            isLoading = false
        }
    }

    LaunchedEffect(query, selectedField, refreshTrigger) {
        loadProducts()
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

                    // Search field dropdown
                    ExposedDropdownMenuBox(
                        expanded = fieldDropdownExpanded,
                        onExpandedChange = { fieldDropdownExpanded = !fieldDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedField.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Искать по") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fieldDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = fieldDropdownExpanded,
                            onDismissRequest = { fieldDropdownExpanded = false }
                        ) {
                            SearchField.entries.forEach { field ->
                                DropdownMenuItem(
                                    text = { Text(field.label) },
                                    onClick = {
                                        selectedField = field
                                        fieldDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Type filter dropdown
                    ExposedDropdownMenuBox(
                        expanded = typeFilterDropdownExpanded,
                        onExpandedChange = { typeFilterDropdownExpanded = !typeFilterDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedTypeFilter,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Тип товара") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeFilterDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = typeFilterDropdownExpanded,
                            onDismissRequest = { typeFilterDropdownExpanded = false }
                        ) {
                            typeFilterOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        selectedTypeFilter = option
                                        typeFilterDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Brand Filter dropdown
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
                                            selectedModelFilter = ALL_WAREHOUSE_MODELS
                                        }
                                        selectedBrandFilter = brand
                                        brandFilterExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Model Filter dropdown
                    ExposedDropdownMenuBox(
                        expanded = modelFilterExpanded && selectedBrandFilter != ALL_WAREHOUSE_BRANDS,
                        onExpandedChange = {
                            if (selectedBrandFilter != ALL_WAREHOUSE_BRANDS) {
                                modelFilterExpanded = !modelFilterExpanded
                            }
                        }
                    ) {
                        OutlinedTextField(
                            value = selectedModelFilter,
                            onValueChange = {},
                            readOnly = true,
                            enabled = selectedBrandFilter != ALL_WAREHOUSE_BRANDS,
                            label = { Text("Модель машины") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(
                                    expanded = modelFilterExpanded && selectedBrandFilter != ALL_WAREHOUSE_BRANDS
                                )
                            },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = modelFilterExpanded && selectedBrandFilter != ALL_WAREHOUSE_BRANDS,
                            onDismissRequest = { modelFilterExpanded = false }
                        ) {
                            (listOf(ALL_WAREHOUSE_MODELS) + availableModelsForWarehouseFilter).forEach { modelOpt ->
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

                    // Sorting dropdown
                    ExposedDropdownMenuBox(
                        expanded = sortDropdownExpanded,
                        onExpandedChange = { sortDropdownExpanded = !sortDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedSort.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Сортировка") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sortDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = sortDropdownExpanded,
                            onDismissRequest = { sortDropdownExpanded = false }
                        ) {
                            WarehouseSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        selectedSort = option
                                        sortDropdownExpanded = false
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Склад",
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
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(onClick = { loadProducts() }) {
                    Text("Обновить")
                }
            }

            // Search input moved to top of the page
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Поиск товара") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (showCounts || hasActiveFilters) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Всего товаров: $totalItemCount (позиций: ${groups.size})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    if (hasActiveFilters) {
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(onClick = { resetFilters() }) {
                            Text("Сбросить")
                        }
                    }
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (groups.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Товаров не найдено")
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(groups, key = { it.boxCode }) { group ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showDeleteConfirmation = false
                                    selectedProduct = null
                                    selectedGroup = group
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LabeledBoxCodeText(
                                        labelPrefix = "Код коробки: ",
                                        boxCode = group.boxCode,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "В наличии ${group.count} шт.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "Деталь: ${group.detailCode.ifBlank { "—" }}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Тип товара: ${group.productType.ifBlank { "Не указан" }}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (group.price != null) {
                                    val displayedPrice = SettingsPreferences.applyMarkup(group.price, markupPercent)
                                    Text(
                                        text = if (hasMarkup) {
                                            "Цена (+${SettingsPreferences.formatPercent(markupPercent)}%): ${Product.formatPrice(displayedPrice)}"
                                        } else {
                                            "Цена: ${Product.formatPrice(displayedPrice)}"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (group.note.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Примечание: ${group.note}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Локации: ${group.locationsSummary}",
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

    val activeGroup = selectedGroup
    if (activeGroup != null && selectedProduct == null && editingProduct == null) {
        val dialogTitle = buildAnnotatedString {
            append("Коробка ")
            append(buildHighlightedBoxCodeString(activeGroup.boxCode))
            append(" (${activeGroup.count} шт.)")
        }

        AlertDialog(
            onDismissRequest = { selectedGroup = null },
            title = { Text(text = dialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Выберите экземпляр для просмотра или списания:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    activeGroup.items.forEachIndexed { index, unit ->
                        OutlinedButton(
                            onClick = {
                                showDeleteConfirmation = false
                                selectedProduct = unit
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "#${index + 1} • Ст.${unit.rack}/П.${unit.shelf}" +
                                        if (unit.createdAt.isNotBlank()) " • ${unit.createdAt}" else ""
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = { selectedGroup = null }) {
                    Text("Закрыть")
                }
            }
        )
    }

    val product = selectedProduct
    if (product != null && !showDeleteConfirmation && editingProduct == null) {
        AlertDialog(
            onDismissRequest = { if (!isMarkingUsed && !isDeleting) selectedProduct = null },
            title = { Text("Карточка товара") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabeledBoxCodeText(
                        labelPrefix = "Код коробки: ",
                        boxCode = product.boxCode,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Код детали: ${product.detailCode.ifBlank { "Не указан" }}")
                    if (product.unitManufacturer.isNotBlank() && !product.unitManufacturer.equals("Не указано", ignoreCase = true)) {
                        Text("Производитель агрегата: ${product.unitManufacturer}", fontWeight = FontWeight.SemiBold)
                    }
                    Text("Тип товара: ${product.productType.ifBlank { "Не указан" }}")
                    Text("Производитель: ${product.manufacturer.ifBlank { "Не указан" }}")
                    Text("Автомобили: ${product.formattedVehicles().ifBlank { "Не указаны" }}")
                    if (product.price != null) {
                        val withMarkup = SettingsPreferences.applyMarkup(product.price, markupPercent)
                        if (hasMarkup) {
                            Text(
                                text = "Цена (+${SettingsPreferences.formatPercent(markupPercent)}%): ${Product.formatPrice(withMarkup)}",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Цена без процентов: ${Product.formatPrice(product.price)}"
                            )
                        } else {
                            Text(
                                text = "Цена: ${Product.formatPrice(product.price)}",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text("Локация: Стеллаж ${product.rack} — Полка ${product.shelf}")
                    Text("Дата и время добавления: ${product.createdAt.ifBlank { "Не указано" }}")
                    if (product.note.isNotBlank()) {
                        Text("Примечание: ${product.note}", fontWeight = FontWeight.Medium)
                    }
                    if (product.characteristics.isNotBlank()) {
                        Text("Характеристики:\n${product.characteristics}")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            selectedProduct = null
                            editingProduct = product
                        },
                        enabled = !isMarkingUsed && !isDeleting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Редактировать")
                    }

                    OutlinedButton(
                        onClick = { showDeleteConfirmation = true },
                        enabled = !isMarkingUsed && !isDeleting,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Удалить")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isMarkingUsed = true
                        scope.launch {
                            repository.markAsUsed(product.id)
                                .onSuccess {
                                    historyPreferences?.recordAction(
                                        actionTitle = "Перенос в «Закупки»",
                                        details = "Коробка: ${product.boxCode} (Стеллаж ${product.rack} — Полка ${product.shelf})"
                                    )
                                    isMarkingUsed = false
                                    selectedProduct = null
                                    loadProducts()
                                }
                                .onFailure {
                                    isMarkingUsed = false
                                    errorText = it.localizedMessage ?: "Ошибка списания"
                                    selectedProduct = null
                                }
                        }
                    },
                    enabled = !isMarkingUsed && !isDeleting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(if (isMarkingUsed) "Списание..." else "Использовал")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { selectedProduct = null },
                    enabled = !isMarkingUsed && !isDeleting
                ) {
                    Text("Закрыть")
                }
            }
        )
    }

    val itemToEdit = editingProduct
    if (itemToEdit != null) {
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
            onDismissRequest = { if (!isSavingEdit) editingProduct = null },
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
                                historyPreferences?.recordAction(
                                    actionTitle = "Редактирование товара",
                                    details = "Коробка: ${boxCode.trim()}" +
                                            (if (applyToAllInBox) " (ко всем по коду)" else " (только 1 шт.)") +
                                            (if (updateTemplateCheckbox) " + обновлён шаблон" else "")
                                )
                                isSavingEdit = false
                                editingProduct = null
                                loadProducts()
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
                    onClick = { editingProduct = null },
                    enabled = !isSavingEdit
                ) {
                    Text("Отмена")
                }
            }
        )
    }

    if (product != null && showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!isDeleting) showDeleteConfirmation = false },
            title = { Text("Удалить товар?") },
            text = {
                Text(
                    "Вы точно хотите безвозвратно удалить товар «${product.boxCode}» " +
                            "(Стеллаж ${product.rack} — Полка ${product.shelf})?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        isDeleting = true
                        scope.launch {
                            repository.deleteProduct(product.id)
                                .onSuccess {
                                    historyPreferences?.recordAction(
                                        actionTitle = "Удаление товара со склада",
                                        details = "Коробка: ${product.boxCode} (Стеллаж ${product.rack} — Полка ${product.shelf})"
                                    )
                                    isDeleting = false
                                    showDeleteConfirmation = false
                                    selectedProduct = null
                                    loadProducts()
                                }
                                .onFailure {
                                    isDeleting = false
                                    showDeleteConfirmation = false
                                    errorText = it.localizedMessage ?: "Ошибка удаления"
                                }
                        }
                    },
                    enabled = !isDeleting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(if (isDeleting) "Удаление..." else "Да, удалить")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDeleteConfirmation = false },
                    enabled = !isDeleting
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}
