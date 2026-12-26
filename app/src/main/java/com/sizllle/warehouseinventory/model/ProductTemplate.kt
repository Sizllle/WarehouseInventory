package com.sizllle.warehouseinventory.model

data class ProductTemplate(
    val id: String = "",
    val boxCode: String = "",
    val detailCode: String = "",
    val category: String = Product.CATEGORY_GENERATOR,
    val unitManufacturer: String = "",
    val productType: String = "",
    val manufacturer: String = "",
    val carBrand: String = "",
    val vehicleCompatibilities: List<CarCompatibility> = emptyList(),
    val characteristics: String = "",
    val note: String = "",
    val price: Double? = null,
    val defaultRack: Int = 1,
    val defaultShelf: Int = 1,
    val createdAt: String = ""
) {
    fun detailCodesList(): List<String> {
        return Product.parseDetailCodes(detailCode)
    }
}