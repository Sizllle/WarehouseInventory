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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sizllle.warehouseinventory.data.SearchField
import com.sizllle.warehouseinventory.data.SettingsPreferences
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.model.Product
import java.util.Locale
import kotlinx.coroutines.launch

enum class WarehouseSortOption(val label: String) {
    BOX_CODE_ASC("От A до Z"),
    BOX_CODE_DESC("От Z до A")
}

private const val ALL_PRODUCT_TYPES_FILTER = "Все типы"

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseScreen(
    repository: WarehouseRepository,
    markupPercent: Double = 0.0,
    refreshTrigger: Int = 0
) {
    val scope = rememberCoroutineScope()
    val hasMarkup = markupPercent > 0.0

    val typeFilterOptions = remember {
        listOf(ALL_PRODUCT_TYPES_FILTER) + Product.PRODUCT_TYPES
    }

    var query by remember { mutableStateOf("") }
    var selectedField by remember { mutableStateOf(SearchField.BOX_CODE) }
    var fieldDropdownExpanded by remember { mutableStateOf(false) }

    var selectedTypeFilter by remember { mutableStateOf(ALL_PRODUCT_TYPES_FILTER) }
    var typeFilterDropdownExpanded by remember { mutableStateOf(false) }

    var selectedSort by remember { mutableStateOf(WarehouseSortOption.BOX_CODE_ASC) }
    var sortDropdownExpanded by remember { mutableStateOf(false) }

    var rawProducts by remember { mutableStateOf<List<Product>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var selectedGroup by remember { mutableStateOf<WarehouseBoxGroup?>(null) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var isMarkingUsed by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    val groups = remember(rawProducts, selectedTypeFilter, selectedSort) {
        val filteredItems = rawProducts.filter { matchesProductTypeFilter(it, selectedTypeFilter) }
        val builtGroups = filteredItems
            .groupBy { it.boxCode }
            .map { (boxCode, boxItems) ->
                val firstDetail = boxItems
                    .firstOrNull { it.detailCode.isNotBlank() }
                    ?.detailCode
                    .orEmpty()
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
                    detailCode = firstDetail,
                    productType = firstType,
                    note = firstNote,
                    price = resolvedPrice,
                    items = boxItems
                )
            }
        sortWarehouseGroups(builtGroups, selectedSort)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Поиск товара") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExposedDropdownMenuBox(
                expanded = fieldDropdownExpanded,
                onExpandedChange = { fieldDropdownExpanded = !fieldDropdownExpanded },
                modifier = Modifier.weight(1f)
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

            OutlinedButton(onClick = { loadProducts() }) {
                Text("Обновить")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExposedDropdownMenuBox(
                expanded = typeFilterDropdownExpanded,
                onExpandedChange = { typeFilterDropdownExpanded = !typeFilterDropdownExpanded },
                modifier = Modifier.weight(1f)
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

            ExposedDropdownMenuBox(
                expanded = sortDropdownExpanded,
                onExpandedChange = { sortDropdownExpanded = !sortDropdownExpanded },
                modifier = Modifier.weight(1f)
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
                                Text(
                                    text = "Коробка: ${group.boxCode}",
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

    val activeGroup = selectedGroup
    if (activeGroup != null && selectedProduct == null) {
        AlertDialog(
            onDismissRequest = { selectedGroup = null },
            title = { Text("Коробка ${activeGroup.boxCode} (${activeGroup.count} шт.)") },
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
    if (product != null && !showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!isMarkingUsed && !isDeleting) selectedProduct = null },
            title = { Text("Карточка товара") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Код коробки: ${product.boxCode}", fontWeight = FontWeight.Bold)
                    Text("Код детали: ${product.detailCode.ifBlank { "Не указан" }}")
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
                    Text("Время и дата добавления: ${product.createdAt.ifBlank { "Не указано" }}")
                    if (product.note.isNotBlank()) {
                        Text("Примечание: ${product.note}", fontWeight = FontWeight.Medium)
                    }
                    if (product.characteristics.isNotBlank()) {
                        Text("Характеристики:\n${product.characteristics}")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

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