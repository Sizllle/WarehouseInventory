package com.sizllle.warehouseinventory.model

data class CarCompatibility(
    val brand: String = "",
    val models: List<String> = emptyList()
) {
    fun formattedLabel(): String {
        val cleanBrand = brand.trim()
        if (cleanBrand.isEmpty()) return ""
        return if (models.isEmpty()) {
            cleanBrand
        } else {
            "$cleanBrand: ${models.joinToString(", ")}"
        }
    }
}