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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.sizllle.warehouseinventory.data.ActivityLogEntry
import com.sizllle.warehouseinventory.data.SettingsPreferences
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.model.Product
import kotlinx.coroutines.launch

private fun extractBoxCode(details: String): String? {
    if (details.isBlank()) return null
    val regex = "Коробка:\\s*([^,]+)".toRegex(RegexOption.IGNORE_CASE)
    val match = regex.find(details)
    return match?.groupValues?.get(1)?.trim()
}

@Composable
fun ActivityHistoryScreen(
    repository: WarehouseRepository,
    historyPreferences: ActivityHistoryPreferences,
    markupPercent: Double = 0.0,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settingsPreferences = remember { SettingsPreferences(context) }
    val hasMarkup = markupPercent > 0.0

    var entries by remember { mutableStateOf<List<ActivityLogEntry>>(historyPreferences.getHistory()) }
    var showClearDialog by remember { mutableStateOf(false) }

    var selectedProducts by remember { mutableStateOf<List<Product>>(emptyList()) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var selectedGroupTitle by remember { mutableStateOf("") }
    var isLoadingProduct by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }

    fun openProductForDetails(entry: ActivityLogEntry) {
        val boxCode = extractBoxCode(entry.details)
        if (boxCode.isNullOrBlank()) {
            infoMessage = "Запись: ${entry.actionTitle}\nДетали: ${entry.details}"
            return
        }
        scope.launch {
            isLoadingProduct = true
            repository.getProductsByBoxCode(boxCode)
                .onSuccess { list ->
                    isLoadingProduct = false
                    if (list.isEmpty()) {
                        infoMessage = "Товары с кодом коробки «$boxCode» не найдены."
                    } else if (list.size == 1) {
                        selectedProduct = list.first()
                    } else {
                        selectedProducts = list
                        selectedGroupTitle = "Коробка $boxCode (${list.size} шт.)"
                        showGroupDialog = true
                    }
                }
                .onFailure {
                    isLoadingProduct = false
                    infoMessage = "Не удалось загрузить товар: ${it.localizedMessage}"
                }
        }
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
                text = "История действий",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedButton(onClick = onBack) {
                Text("Назад")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Показано последних записей: ${entries.size} / ${ActivityHistoryPreferences.MAX_ITEMS}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (entries.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showClearDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Очистить")
                }
            }
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Действий пока не зафиксировано")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(entries, key = { _, item -> item.id }) { index, entry ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openProductForDetails(entry) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${index + 1} • ${entry.actionTitle}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = entry.timestamp,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (entry.details.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.details,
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

    if (isLoadingProduct) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Загрузка...") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            },
            confirmButton = {}
        )
    }

    if (infoMessage != null) {
        AlertDialog(
            onDismissRequest = { infoMessage = null },
            title = { Text("Информация о действии") },
            text = { Text(infoMessage!!) },
            confirmButton = {
                Button(onClick = { infoMessage = null }) {
                    Text("OK")
                }
            }
        )
    }

    if (showGroupDialog) {
        AlertDialog(
            onDismissRequest = { showGroupDialog = false },
            title = { Text(selectedGroupTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Выберите экземпляр для просмотра подробной информации:")
                    selectedProducts.forEachIndexed { idx, unit ->
                        OutlinedButton(
                            onClick = {
                                showGroupDialog = false
                                selectedProduct = unit
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Экземпляр #${idx + 1} • Код детали: ${unit.detailCode.ifBlank { "—" }}")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = { showGroupDialog = false }) {
                    Text("Закрыть")
                }
            }
        )
    }

    val product = selectedProduct
    if (product != null) {
        AlertDialog(
            onDismissRequest = { selectedProduct = null },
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
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Редактировать")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = { selectedProduct = null }) {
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
            },
            onRecordAction = { title, details ->
                historyPreferences.recordAction(title, details)
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Очистить историю?") },
            text = { Text("Удалить все сохранённые записи последних действий?") },
            confirmButton = {
                Button(
                    onClick = {
                        historyPreferences.clearHistory()
                        entries = emptyList()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Очистить")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}
