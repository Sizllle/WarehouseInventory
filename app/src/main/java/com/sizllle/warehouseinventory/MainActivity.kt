package com.sizllle.warehouseinventory

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.ui.AddProductScreen
import com.sizllle.warehouseinventory.ui.OrdersScreen
import com.sizllle.warehouseinventory.ui.TemplatesScreen
import com.sizllle.warehouseinventory.ui.WarehouseScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repository = WarehouseRepository()

        setContent {
            MaterialTheme {
                var selectedTab by remember { mutableIntStateOf(0) }
                var refreshCounter by remember { mutableIntStateOf(0) }
                var showTemplatesScreen by remember { mutableStateOf(false) }

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == 0 && !showTemplatesScreen,
                                onClick = {
                                    showTemplatesScreen = false
                                    selectedTab = 0
                                    refreshCounter++
                                },
                                icon = {
                                    Icon(
                                        painterResource(id = R.drawable.ic_search),
                                        contentDescription = null
                                    )
                                },
                                label = { Text("Склад") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1 || showTemplatesScreen,
                                onClick = {
                                    showTemplatesScreen = false
                                    selectedTab = 1
                                },
                                icon = {
                                    Icon(
                                        painterResource(id = R.drawable.ic_add),
                                        contentDescription = null
                                    )
                                },
                                label = { Text("Добавить") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2 && !showTemplatesScreen,
                                onClick = {
                                    showTemplatesScreen = false
                                    selectedTab = 2
                                    refreshCounter++
                                },
                                icon = {
                                    Icon(
                                        painterResource(id = R.drawable.ic_shopping_cart),
                                        contentDescription = null
                                    )
                                },
                                label = { Text("Закупки") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        if (selectedTab == 1 && showTemplatesScreen) {
                            TemplatesScreen(
                                repository = repository,
                                onBackToAdd = { showTemplatesScreen = false }
                            )
                        } else {
                            when (selectedTab) {
                                0 -> WarehouseScreen(
                                    repository = repository,
                                    refreshTrigger = refreshCounter
                                )

                                1 -> AddProductScreen(
                                    repository = repository,
                                    onProductAdded = { refreshCounter++ },
                                    onOpenTemplates = { showTemplatesScreen = true }
                                )

                                2 -> OrdersScreen(
                                    repository = repository,
                                    refreshTrigger = refreshCounter
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}