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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sizllle.warehouseinventory.data.ActivityHistoryPreferences
import com.sizllle.warehouseinventory.data.SettingsPreferences
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.model.Product
import kotlinx.coroutines.launch

data class OrderHistoryGroupItem(
    val boxCode: String,
    val detailCode: String,
    val price: Double?,
    val orderedAtSummary: String,
    val items: List<Product>
) {
    val count: Int
        get() = items.size

    val totalGroupPrice: Double?
        get() {
            val pricedItems = items.mapNotNull { it.price }
            if (pricedItems.isEmpty()) return null
            return pricedItems.sum()
        }
}

@Composable
fun OrderHistoryScreen(
    repository: WarehouseRepository,
    historyPreferences: ActivityHistoryPreferences? = null,
    markupPercent: Double = 0.0,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settingsPreferences = remember { SettingsPreferences(context) }
    val showCounts = remember(settingsPreferences) {
        settingsPreferences.isCountsDisplayEnabled()
    }
    val hasMarkup = markupPercent > 0.0

    var historyItems by remember { mutableStateOf<List<OrderHistoryGroupItem>>(emptyList()) }
    var totalHistorySum by remember { mutableStateOf(0.0) }
    var hasAnyPrice by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var selectedGroup by remember { mutableStateOf<OrderHistoryGroupItem?>(null) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val totalHistoryItemsCount = remember(historyItems) {
        historyItems.sumOf { it.count }
    }

    fun loadHistory() {
        scope.launch {
            isLoading = true
            errorText = null
            repository.getOrderHistoryProducts()
                .onSuccess { list ->
                    val pricedValues = list.mapNotNull { it.price }
                    hasAnyPrice = pricedValues.isNotEmpty()
                    totalHistorySum = pricedValues.sum()

                    val grouped = list
                        .groupBy { it.boxCode }
                        .map { (boxCode, itemsInGroup) ->
                            val firstDetail = itemsInGroup
                                .firstOrNull { it.detailCode.isNotBlank() }
                                ?.detailCode
                                .orEmpty()
                            val firstPrice = itemsInGroup.firstOrNull { it.price != null }?.price
                            val orderedDates = itemsInGroup
                                .map { it.orderedAt.trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                                .joinToString(", ")
                            OrderHistoryGroupItem(
                                boxCode = boxCode,
                                detailCode = firstDetail,
                                price = firstPrice,
                                orderedAtSummary = orderedDates,
                                items = itemsInGroup
                            )
                        }
                        .sortedByDescending { it.items.maxOfOrNull { p -> p.orderedAt } ?: "" }
                    historyItems = grouped
                }
                .onFailure {
                    errorText = it.localizedMessage ?: "Ошибка загрузки истории заказов"
                }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadHistory()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "История заказов (7 дней)",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedButton(onClick = onBack) {
                Text("Назад")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Итого в истории заказов:",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    if (showCounts) {
                        Text(
                            text = "Количество: $totalHistoryItemsCount шт. (${historyItems.size} поз.)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val effectiveTotal = SettingsPreferences.applyMarkup(totalHistorySum, markupPercent)
                Text(
                    text = if (hasAnyPrice) Product.formatPrice(effectiveTotal) else "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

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
        } else if (historyItems.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("История заказов пуста")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(historyItems, key = { it.boxCode }) { group ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedProduct = null
                                selectedGroup = group
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                LabeledBoxCodeText(
                                    labelPrefix = "Коробка: ",
                                    boxCode = group.boxCode,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Деталь: ${group.detailCode.ifBlank { "—" }}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Заказано: ${group.count} шт.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Время заказа: ${group.orderedAtSummary.ifBlank { "Не указано" }}",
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
    if (activeGroup != null && selectedProduct == null) {
        if (activeGroup.items.size == 1) {
            selectedProduct = activeGroup.items.first()
        } else {
            AlertDialog(
                onDismissRequest = { selectedGroup = null },
                title = { Text("Коробка ${activeGroup.boxCode} (${activeGroup.count} шт.)") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Выберите экземпляр для просмотра подробной информации:",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        activeGroup.items.forEachIndexed { index, unit ->
                            OutlinedButton(
                                onClick = { selectedProduct = unit },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "#${index + 1} • Заказ: ${unit.orderedAt.ifBlank { "—" }}"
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
    }

    val product = selectedProduct
    if (product != null) {
        AlertDialog(
            onDismissRequest = {
                selectedProduct = null
                selectedGroup = null
            },
            title = { Text("Карточка заказанного товара") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabeledBoxCodeText(
                        labelPrefix = "Код коробки: ",
                        boxCode = product.boxCode,
                        fontWeight = FontWeight.Bold
                    )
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
                        } else {
                            Text(
                                text = "Цена: ${Product.formatPrice(product.price)}",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text("Локация: Стеллаж ${product.rack} — Полка ${product.shelf}")
                    Text("Время и дата добавления: ${product.createdAt.ifBlank { "Не указано" }}")
                    Text("Время и дата использования: ${product.usedAt.ifBlank { "Не указано" }}")
                    Text("Время и дата заказа: ${product.orderedAt.ifBlank { "Не указано" }}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
                            selectedGroup = null
                            editingProduct = product
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Редактировать")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        selectedProduct = null
                        selectedGroup = null
                    }
                ) {
                    Text("Закрыть")
                }
            }
        )
    }

    val itemToEdit = editingProduct
    if (itemToEdit != null) {
        EditProductDialog(
            itemToEdit = itemToEdit,
            repository = repository,
            settingsPreferences = settingsPreferences,
            scope = scope,
            onDismiss = { editingProduct = null },
            onSaved = {
                editingProduct = null
                loadHistory()
            },
            onRecordAction = { title, details ->
                historyPreferences?.recordAction(title, details)
            }
        )
    }
}
