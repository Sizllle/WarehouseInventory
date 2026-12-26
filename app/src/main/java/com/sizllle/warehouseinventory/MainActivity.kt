package com.sizllle.warehouseinventory

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.sizllle.warehouseinventory.data.ActivityHistoryPreferences
import com.sizllle.warehouseinventory.data.SettingsPreferences
import com.sizllle.warehouseinventory.data.WarehouseRepository
import com.sizllle.warehouseinventory.ui.ActivityHistoryScreen
import com.sizllle.warehouseinventory.ui.AddProductScreen
import com.sizllle.warehouseinventory.ui.BoxCodeSettingsScreen
import com.sizllle.warehouseinventory.ui.CountsSettingsScreen
import com.sizllle.warehouseinventory.ui.MarkupSettingsScreen
import com.sizllle.warehouseinventory.ui.OrderHistoryScreen
import com.sizllle.warehouseinventory.ui.OrdersScreen
import com.sizllle.warehouseinventory.ui.SettingsScreen
import com.sizllle.warehouseinventory.ui.TemplatesScreen
import com.sizllle.warehouseinventory.ui.WarehouseScreen
import com.sizllle.warehouseinventory.ui.theme.WarehouseInventoryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Use SystemBarStyle.auto to automatically adapt system bar icons (clock, battery, nav buttons)
        // to have dark text/icons on light backgrounds and light text/icons on dark backgrounds.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val repository = WarehouseRepository()
        val settingsPreferences = SettingsPreferences(applicationContext)
        val historyPreferences = ActivityHistoryPreferences(applicationContext)

        setContent {
            WarehouseInventoryTheme {
                var selectedTab by remember { mutableIntStateOf(0) }
                var refreshCounter by remember { mutableIntStateOf(0) }
                var showTemplatesScreen by remember { mutableStateOf(false) }
                var markupPercent by remember {
                    mutableDoubleStateOf(settingsPreferences.getPriceMarkupPercent())
                }
                var showHistoryScreen by remember { mutableStateOf(false) }
                var showMarkupSettingsScreen by remember { mutableStateOf(false) }
                var showBoxCodeSettingsScreen by remember { mutableStateOf(false) }
                var showCountsSettingsScreen by remember { mutableStateOf(false) }
                var showOrderHistoryScreen by remember { mutableStateOf(false) }

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == 0 && !showTemplatesScreen && !showHistoryScreen && !showMarkupSettingsScreen && !showBoxCodeSettingsScreen && !showCountsSettingsScreen && !showOrderHistoryScreen,
                                onClick = {
                                    showTemplatesScreen = false
                                    showHistoryScreen = false
                                    showMarkupSettingsScreen = false
                                    showBoxCodeSettingsScreen = false
                                    showCountsSettingsScreen = false
                                    showOrderHistoryScreen = false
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
                                selected = (selectedTab == 1 || showTemplatesScreen) && !showHistoryScreen && !showMarkupSettingsScreen && !showBoxCodeSettingsScreen && !showCountsSettingsScreen && !showOrderHistoryScreen,
                                onClick = {
                                    showTemplatesScreen = false
                                    showHistoryScreen = false
                                    showMarkupSettingsScreen = false
                                    showBoxCodeSettingsScreen = false
                                    showCountsSettingsScreen = false
                                    showOrderHistoryScreen = false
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
                                selected = (selectedTab == 2 || showOrderHistoryScreen) && !showTemplatesScreen && !showHistoryScreen && !showMarkupSettingsScreen && !showBoxCodeSettingsScreen && !showCountsSettingsScreen,
                                onClick = {
                                    showTemplatesScreen = false
                                    showHistoryScreen = false
                                    showMarkupSettingsScreen = false
                                    showBoxCodeSettingsScreen = false
                                    showCountsSettingsScreen = false
                                    showOrderHistoryScreen = false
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
                            NavigationBarItem(
                                selected = (selectedTab == 3 || showHistoryScreen || showMarkupSettingsScreen || showBoxCodeSettingsScreen || showCountsSettingsScreen) && !showTemplatesScreen && !showOrderHistoryScreen,
                                onClick = {
                                    showTemplatesScreen = false
                                    showHistoryScreen = false
                                    showMarkupSettingsScreen = false
                                    showBoxCodeSettingsScreen = false
                                    showCountsSettingsScreen = false
                                    showOrderHistoryScreen = false
                                    selectedTab = 3
                                },
                                icon = {
                                    Icon(
                                        painterResource(id = R.drawable.ic_settings),
                                        contentDescription = null
                                    )
                                },
                                label = { Text("Настройки") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        if (selectedTab == 1 && showTemplatesScreen) {
                            TemplatesScreen(
                                repository = repository,
                                historyPreferences = historyPreferences,
                                onBackToAdd = { showTemplatesScreen = false }
                            )
                        } else if (selectedTab == 2 && showOrderHistoryScreen) {
                            OrderHistoryScreen(
                                repository = repository,
                                historyPreferences = historyPreferences,
                                markupPercent = markupPercent,
                                onBack = { showOrderHistoryScreen = false }
                            )
                        } else if (selectedTab == 3 && showHistoryScreen) {
                            ActivityHistoryScreen(
                                repository = repository,
                                historyPreferences = historyPreferences,
                                markupPercent = markupPercent,
                                onBack = { showHistoryScreen = false }
                            )
                        } else if (selectedTab == 3 && showMarkupSettingsScreen) {
                            MarkupSettingsScreen(
                                settingsPreferences = settingsPreferences,
                                onSettingsChanged = {
                                    markupPercent = settingsPreferences.getPriceMarkupPercent()
                                },
                                onBack = { showMarkupSettingsScreen = false }
                            )
                        } else if (selectedTab == 3 && showBoxCodeSettingsScreen) {
                            BoxCodeSettingsScreen(
                                settingsPreferences = settingsPreferences,
                                onBack = { showBoxCodeSettingsScreen = false }
                            )
                        } else if (selectedTab == 3 && showCountsSettingsScreen) {
                            CountsSettingsScreen(
                                settingsPreferences = settingsPreferences,
                                onBack = { showCountsSettingsScreen = false }
                            )
                        } else {
                            when (selectedTab) {
                                0 -> WarehouseScreen(
                                    repository = repository,
                                    historyPreferences = historyPreferences,
                                    markupPercent = markupPercent,
                                    refreshTrigger = refreshCounter
                                )

                                1 -> AddProductScreen(
                                    repository = repository,
                                    historyPreferences = historyPreferences,
                                    onProductAdded = { refreshCounter++ },
                                    onOpenTemplates = { showTemplatesScreen = true }
                                )

                                2 -> OrdersScreen(
                                    repository = repository,
                                    historyPreferences = historyPreferences,
                                    markupPercent = markupPercent,
                                    refreshTrigger = refreshCounter,
                                    onOpenOrderHistory = { showOrderHistoryScreen = true }
                                )

                                3 -> SettingsScreen(
                                    onOpenMarkupSettings = { showMarkupSettingsScreen = true },
                                    onOpenHistory = { showHistoryScreen = true },
                                    onOpenBoxCodeSettings = { showBoxCodeSettingsScreen = true },
                                    onOpenCountsSettings = { showCountsSettingsScreen = true }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}