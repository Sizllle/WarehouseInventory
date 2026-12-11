package com.sizllle.warehouseinventory.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sizllle.warehouseinventory.model.Product

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailCodeInputSection(
    detailCodeInput: String,
    onDetailCodeInputChange: (String) -> Unit,
    detailCodesList: List<String>,
    onDetailCodesListChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    fun addInputTokens() {
        val tokens = Product.parseDetailCodes(detailCodeInput)
        if (tokens.isNotEmpty()) {
            onDetailCodesListChange((detailCodesList + tokens).distinct())
            onDetailCodeInputChange("")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = detailCodeInput,
                onValueChange = { newValue ->
                    if (newValue.contains(",") || newValue.contains(";") || newValue.contains("\n")) {
                        val parsed = Product.parseDetailCodes(newValue)
                        if (parsed.isNotEmpty()) {
                            onDetailCodesListChange((detailCodesList + parsed).distinct())
                            onDetailCodeInputChange("")
                        } else {
                            onDetailCodeInputChange(newValue)
                        }
                    } else {
                        onDetailCodeInputChange(newValue)
                    }
                },
                label = { Text("Код детали") },
                placeholder = { Text("Код или несколько через запятую") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { addInputTokens() },
                enabled = detailCodeInput.trim().isNotEmpty()
            ) {
                Text("+")
            }
        }

        if (detailCodesList.isNotEmpty()) {
            Text(
                text = "Варианты кода детали:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                detailCodesList.forEach { code ->
                    FilterChip(
                        selected = true,
                        onClick = {
                            onDetailCodesListChange(detailCodesList.filterNot { it.equals(code, ignoreCase = true) })
                        },
                        label = { Text(code) },
                        trailingIcon = {
                            Text(
                                text = "✕",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }
            }
        }
    }
}
