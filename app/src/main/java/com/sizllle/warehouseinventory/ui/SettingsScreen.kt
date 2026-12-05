package com.sizllle.warehouseinventory.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sizllle.warehouseinventory.data.SettingsPreferences
import com.sizllle.warehouseinventory.model.Product

@Composable
fun SettingsScreen(
    onOpenMarkupSettings: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenBoxCodeSettings: () -> Unit = {},
    onOpenCountsSettings: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Настройки",
            style = MaterialTheme.typography.headlineSmall
        )

        OutlinedButton(
            onClick = onOpenMarkupSettings,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Процент наценки")
        }

        OutlinedButton(
            onClick = onOpenBoxCodeSettings,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Настройки кодов коробок")
        }

        OutlinedButton(
            onClick = onOpenCountsSettings,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Отображение счетчиков")
        }

        OutlinedButton(
            onClick = onOpenHistory,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("История последних 30 действий")
        }
    }
}

@Composable
fun CountsSettingsScreen(
    settingsPreferences: SettingsPreferences,
    onBack: () -> Unit
) {
    var countsEnabled by remember {
        mutableStateOf(settingsPreferences.isCountsDisplayEnabled())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Отображение счетчиков",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedButton(onClick = onBack) {
                Text("Назад")
            }
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Показывать счетчики товаров и шаблонов",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Отображать общее количество элементов на страницах Склад, Закупки и Шаблоны с учетом активных фильтров",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = countsEnabled,
                    onCheckedChange = { checked ->
                        countsEnabled = checked
                        settingsPreferences.setCountsDisplayEnabled(checked)
                    }
                )
            }
        }
    }
}

@Composable
fun BoxCodeSettingsScreen(
    settingsPreferences: SettingsPreferences,
    onBack: () -> Unit
) {
    var autoUppercaseEnabled by remember {
        mutableStateOf(settingsPreferences.isAutoUppercaseBoxCodeEnabled())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Настройки кодов коробок",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedButton(onClick = onBack) {
                Text("Назад")
            }
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Автоматический верхний регистр",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Автоматически преобразовывать буквы в верхний регистр при вводе (например, afp3018 → AFP3018)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoUppercaseEnabled,
                    onCheckedChange = { checked ->
                        autoUppercaseEnabled = checked
                        settingsPreferences.setAutoUppercaseBoxCodeEnabled(checked)
                    }
                )
            }
        }
    }
}

@Composable
fun MarkupSettingsScreen(
    settingsPreferences: SettingsPreferences,
    onSettingsChanged: () -> Unit = {},
    onBack: () -> Unit
) {
    val initialPercent = remember { settingsPreferences.getPriceMarkupPercent() }

    var percentText by remember {
        mutableStateOf(
            if (initialPercent > 0.0) SettingsPreferences.formatPercent(initialPercent) else ""
        )
    }
    var activePercent by remember { mutableDoubleStateOf(initialPercent) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var savedBanner by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Процент наценки",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedButton(onClick = onBack) {
                Text("Назад")
            }
        }

        OutlinedTextField(
            value = percentText,
            onValueChange = { input ->
                percentText = input
                errorText = null
                savedBanner = null
            },
            label = { Text("Наценка на товар (%)") },
            placeholder = { Text("Например: 20") },
            singleLine = true,
            isError = errorText != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        if (errorText != null) {
            Text(
                text = errorText!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (savedBanner != null) {
            Text(
                text = savedBanner!!,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Button(
            onClick = {
                val parsed = SettingsPreferences.parsePercentOrNull(percentText)
                if (parsed == null) {
                    errorText = "Введите корректное число (0 или больше)"
                    return@Button
                }
                settingsPreferences.setPriceMarkupPercent(parsed)
                activePercent = parsed
                percentText = if (parsed > 0.0) SettingsPreferences.formatPercent(parsed) else ""
                savedBanner = if (parsed > 0.0) {
                    "Наценка ${SettingsPreferences.formatPercent(parsed)}% сохранена"
                } else {
                    "Наценка сброшена"
                }
                onSettingsChanged()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Сохранить")
        }

        if (activePercent > 0.0) {
            OutlinedButton(
                onClick = {
                    settingsPreferences.setPriceMarkupPercent(0.0)
                    activePercent = 0.0
                    percentText = ""
                    savedBanner = "Наценка сброшена"
                    onSettingsChanged()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Сбросить наценку")
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Пример расчёта",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val sampleBase = 1000.0
                val sampleWithMarkup = SettingsPreferences.applyMarkup(sampleBase, activePercent)
                Text(
                    text = "Текущая наценка: ${SettingsPreferences.formatPercent(activePercent)}%",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Базовая цена: ${Product.formatPrice(sampleBase)} → " +
                            "С учётом наценки: ${Product.formatPrice(sampleWithMarkup)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
