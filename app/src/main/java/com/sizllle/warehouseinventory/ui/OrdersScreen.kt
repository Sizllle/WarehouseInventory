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

data class OrderGroupItem(
    val boxCode: String,
    val detailCode: String,
    val price: Double?,
    val usedAtSummary: String,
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
fun OrdersScreen(
    repository: WarehouseRepository,
    historyPreferences: ActivityHistoryPreferences? = null,
    markupPercent: Double = 0.0,
    refreshTrigger: Int = 0,
    onOpenOrderHistory: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settingsPreferences = remember { SettingsPreferences(context) }
    val showCounts = remember(settingsPreferences) {
        settingsPreferences.isCountsDisplayEnabled()
    }
    val hasMarkup = markupPercent > 0.0

    var orderItems by remember { mutableStateOf<List<OrderGroupItem>>(emptyList()) }
    var totalOrderSum by remember { mutableStateOf(0.0) }
    var hasAnyPrice by remember { mutableStateOf(false) }

    val totalOrderItemsCount = remember(orderItems) {
        orderItems.sumOf { it.count }
    }

    var isLoading by remember { mutableStateOf(false) }
    var busyBoxCode by remember { mutableStateOf<String?>(null) }
    var returnDialogGroup by remember { mutableStateOf<OrderGroupItem?>(null) }
    var selectedGroup by remember { mutableStateOf<OrderGroupItem?>(null) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var removeTargetProduct by remember { mutableStateOf<Product?>(null) }
    var isRemovingProduct by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun loadOrders() {
        scope.launch {
            isLoading = true
            errorText = null
            repository.getToOrderProducts()
                .onSuccess { list ->
                    val pricedValues = list.mapNotNull { it.price }
                    hasAnyPrice = pricedValues.isNotEmpty()
                    totalOrderSum = pricedValues.sum()

                    val grouped = list
                        .groupBy { it.boxCode }
                        .map { (boxCode, itemsInGroup) ->
                            val allDetails = itemsInGroup
                                .flatMap { it.detailCodesList() }
                                .distinct()
                                .joinToString(", ")
                            val firstPrice = itemsInGroup.firstOrNull { it.price != null }?.price
                            val usedDates = itemsInGroup
                                .map { it.usedAt.trim() }
                                .filter { it.isNotEmpty() }
                                .distinct()
                                .joinToString(", ")
                            OrderGroupItem(
                                boxCode = boxCode,
                                detailCode = allDetails,
                                price = firstPrice,
                                usedAtSummary = usedDates,
                                items = itemsInGroup
                            )
                        }
                        .sortedBy { it.boxCode }
                    orderItems = grouped

                    val currentBoxCode = selectedGroup?.boxCode
                    selectedGroup = if (currentBoxCode != null) {
                        grouped.firstOrNull { it.boxCode == currentBoxCode }
                    } else {
                        null
                    }
                }
                .onFailure {
                    errorText = it.localizedMessage ?: "Ошибка загрузки списка закупок"
                }
            isLoading = false
        }
    }

    fun returnItemsToStock(boxCode: String, countToReturn: Int?) {
        busyBoxCode = boxCode
        scope.launch {
            repository.returnToStockByBoxCode(boxCode = boxCode, count = countToReturn)
                .onSuccess {
                    historyPreferences?.recordAction(
                        actionTitle = "Возврат из закупок на склад",
                        details = "Коробка: $boxCode" + (countToReturn?.let { " ($it шт.)" } ?: " (все)")
                    )
                    busyBoxCode = null
                    returnDialogGroup = null
                    selectedProduct = null
                    loadOrders()
                }
                .onFailure {
                    busyBoxCode = null
                    returnDialogGroup = null
                    errorText = it.localizedMessage ?: "Ошибка возврата на склад"
                }
        }
    }

    LaunchedEffect(refreshTrigger) {
        loadOrders()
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
                text = "Товары к заказу",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedButton(onClick = onOpenOrderHistory) {
                Text("История заказов")
            }
        }
        if (showCounts) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Всего к заказу: $totalOrderItemsCount товаров (позиций: ${orderItems.size})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                Text(
                    text = if (hasMarkup) {
                        "Итого (+${SettingsPreferences.formatPercent(markupPercent)}%):"
                    } else {
                        "Итого к заказу:"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                val effectiveTotal = SettingsPreferences.applyMarkup(totalOrderSum, markupPercent)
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
        } else if (orderItems.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Список закупок пуст")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(orderItems, key = { it.boxCode }) { group ->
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
                                    text = "К заказу: ${group.count} шт.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (group.price != null) {
                                    val unitPriceText = Product.formatPrice(
                                        SettingsPreferences.applyMarkup(group.price, markupPercent)
                                    )
                                    val sumText = group.totalGroupPrice?.let {
                                        Product.formatPrice(
                                            SettingsPreferences.applyMarkup(it, markupPercent)
                                        )
                                    }
                                    val priceLabel = if (hasMarkup) {
                                        "Цена (+${SettingsPreferences.formatPercent(markupPercent)}%)"
                                    } else {
                                        "Цена"
                                    }
                                    Text(
                                        text = if (group.count > 1 && sumText != null) {
                                            "$priceLabel: $unitPriceText (сумма: $sumText)"
                                        } else {
                                            "$priceLabel: $unitPriceText"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "Использован: ${group.usedAtSummary.ifBlank { "Не указано" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = {
                                        busyBoxCode = group.boxCode
                                        scope.launch {
                                            repository.markAsOrderedByBoxCode(group.boxCode)
                                                .onSuccess {
                                                    historyPreferences?.recordAction(
                                                        actionTitle = "Отмечено как заказанное",
                                                        details = "Коробка: ${group.boxCode} (${group.count} шт.)"
                                                    )
                                                    busyBoxCode = null
                                                    loadOrders()
                                                }
                                                .onFailure {
                                                    busyBoxCode = null
                                                    errorText = it.localizedMessage ?: "Ошибка удаления"
                                                }
                                        }
                                    },
                                    enabled = busyBoxCode == null
                                ) {
                                    Text(if (busyBoxCode == group.boxCode) "..." else "Заказал")
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (group.count == 1) {
                                            returnItemsToStock(group.boxCode, countToReturn = 1)
                                        } else {
                                            returnDialogGroup = group
                                        }
                                    },
                                    enabled = busyBoxCode == null
                                ) {
                                    Text("Вернуть")
                                }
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
                                    text = "#${index + 1} • Ст.${unit.rack}/П.${unit.shelf}" +
                                            if (unit.usedAt.isNotBlank()) " • ${unit.usedAt}" else ""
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
            title = { Text("Карточка товара") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Код коробки: ${product.boxCode}", fontWeight = FontWeight.Bold)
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
                    Text("Время и дата добавления: ${product.createdAt.ifBlank { "Не указано" }}")
                    Text("Время и дата использования: ${product.usedAt.ifBlank { "Не указано" }}")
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
                        enabled = busyBoxCode == null && !isRemovingProduct,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Редактировать")
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            removeTargetProduct = product
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        enabled = busyBoxCode == null && !isRemovingProduct,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Убрать из закупок")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        returnItemsToStock(product.boxCode, countToReturn = 1)
                    },
                    enabled = busyBoxCode == null && !isRemovingProduct
                ) {
                    Text("Вернуть на склад")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        selectedProduct = null
                        selectedGroup = null
                    },
                    enabled = busyBoxCode == null && !isRemovingProduct
                ) {
                    Text("Закрыть")
                }
            }
        )
    }

    val tplToRemove = removeTargetProduct
    if (tplToRemove != null) {
        AlertDialog(
            onDismissRequest = { if (!isRemovingProduct) removeTargetProduct = null },
            title = { Text("Убрать товар из закупок?") },
            text = {
                Text(
                    "Товар с кодом коробки «${tplToRemove.boxCode}» будет удалён из списка закупок без переноса в историю заказов."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        isRemovingProduct = true
                        scope.launch {
                            repository.deleteProduct(tplToRemove.id)
                                .onSuccess {
                                    historyPreferences?.recordAction(
                                        actionTitle = "Удаление из закупок",
                                        details = "Коробка: ${tplToRemove.boxCode.trim()}"
                                    )
                                    isRemovingProduct = false
                                    removeTargetProduct = null
                                    selectedProduct = null
                                    selectedGroup = null
                                    loadOrders()
                                }
                                .onFailure { err ->
                                    isRemovingProduct = false
                                    removeTargetProduct = null
                                    errorText = err.localizedMessage ?: "Ошибка удаления товара"
                                }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    enabled = !isRemovingProduct
                ) {
                    Text(if (isRemovingProduct) "Удаление..." else "Убрать")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { if (!isRemovingProduct) removeTargetProduct = null },
                    enabled = !isRemovingProduct
                ) {
                    Text("Отмена")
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
                loadOrders()
            },
            onRecordAction = { title, details ->
                historyPreferences?.recordAction(title, details)
            }
        )
    }

    val groupForReturn = returnDialogGroup
    if (groupForReturn != null) {
        AlertDialog(
            onDismissRequest = { if (busyBoxCode == null) returnDialogGroup = null },
            title = { Text("Вернуть на склад?") },
            text = {
                Text(
                    "В закупках числится ${groupForReturn.count} шт. коробки «${groupForReturn.boxCode}». " +
                            "Сколько вернуть обратно на склад?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        returnItemsToStock(groupForReturn.boxCode, countToReturn = groupForReturn.count)
                    },
                    enabled = busyBoxCode == null
                ) {
                    Text("Все (${groupForReturn.count} шт.)")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            returnItemsToStock(groupForReturn.boxCode, countToReturn = 1)
                        },
                        enabled = busyBoxCode == null
                    ) {
                        Text("1 шт.")
                    }
                    OutlinedButton(
                        onClick = { returnDialogGroup = null },
                        enabled = busyBoxCode == null
                    ) {
                        Text("Отмена")
                    }
                }
            }
        )
    }
}