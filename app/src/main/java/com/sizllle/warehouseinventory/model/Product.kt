package com.sizllle.warehouseinventory.model

data class Product(
    val id: String = "",
    val boxCode: String = "",
    val detailCode: String = "",
    val productType: String = "",
    val manufacturer: String = "",
    val carBrand: String = "",
    val characteristics: String = "",
    val note: String = "",
    val rack: Int = 1,
    val shelf: Int = 1,
    val status: String = STATUS_IN_STOCK,
    val createdAt: String = "",
    val usedAt: String = "",
    val searchKeywords: List<String> = emptyList()
    ) {
    companion object {
        const val STATUS_IN_STOCK = "in_stock"
        const val STATUS_TO_ORDER = "to_order"
        const val MAX_NOTE_WORDS = 15

        val PRODUCT_TYPES = listOf(
            "Не указано",
            "Муфта",
            "Шкив",
            "Регулятор",
            "Диодный мост",
            "Обмотка (ротор)",
            "Якорь (статор)",
            "Другое"
        )

        val CAR_BRANDS = listOf(
            "Не указано",
            "Audi",
            "BMW",
            "Mercedes-Benz",
            "Volkswagen",
            "Toyota",
            "Hyundai",
            "Honda",
            "Kia",
            "Ford",
            "Skoda",
            "Renault",
            "Ланос",
            "Сэнс",
            "Жигуль",
            "Таврия",
            "Другая"
        )

        fun countWords(text: String): Int {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return 0
            return trimmed.split(Regex("\\s+")).size
        }

        fun limitWords(text: String, maxWords: Int = MAX_NOTE_WORDS): String {
            val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.size <= maxWords) return text.trim()
            return words.take(maxWords).joinToString(" ")
        }
    }
}