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
    val price: Double? = null,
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
        const val MAX_NOTE_WORDS = 20

        val PRODUCT_TYPES = listOf(
            "Не указано",
            "Муфта",
            "Шкив",
            "Регулятор",
            "Диодный мост",
            "Диодный мост и регулятор",
            "Обмотка (ротор)",
            "Якорь (статор)",
            "Подшипники",
            "Другое"
        )

        val CAR_BRANDS = listOf(
            "Не указано",
            "Acura",
            "Audi",
            "BMW",
            "BYD",
            "Buick",
            "Cadillac",
            "Chery",
            "Chevrolet",
            "Citroën",
            "Dodge",
            "Fiat",
            "Ford",
            "Geely",
            "Genesis",
            "GMC",
            "Great Wall",
            "Honda",
            "Hyundai",
            "Infiniti",
            "Jaguar",
            "Jeep",
            "Kia",
            "Land Rover",
            "Lexus",
            "Lincoln",
            "Mazda",
            "Mercedes-Benz",
            "MG",
            "MINI",
            "Mitsubishi",
            "Nissan",
            "Opel",
            "Peugeot",
            "RAM",
            "Renault",
            "SEAT",
            "Škoda",
            "Subaru",
            "Suzuki",
            "Toyota",
            "Volkswagen",
            "Volvo",
            "Ланос",
            "Сэнс",
            "Жигуль",
            "Таврия",
            "Другая"
        )

        val MANUFACTURERS = listOf(
            "Не указано",
            "AS",
            "BOSCH",
            "CARGO",
            "GEBE",
            "GENON",
            "KOYO",
            "MOBILETRON",
            "PLUS LINE",
            "PROFIT",
            "SEG",
            "TRANSPO",
            "VALEO",
            "WAI",
            "ZEN",
            "ВТН(советская)",
            "Другое"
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

        fun parsePriceOrNull(raw: String): Double? {
            val normalized = raw.trim().replace(',', '.').replace(Regex("\\s+"), "")
            if (normalized.isEmpty()) return null
            val parsed = normalized.toDoubleOrNull() ?: return null
            return if (parsed.isFinite() && parsed >= 0.0) parsed else null
        }

        fun formatPrice(price: Double?): String {
            if (price == null) return ""
            return if (price % 1.0 == 0.0) {
                price.toLong().toString()
            } else {
                String.format(java.util.Locale.getDefault(), "%.2f", price)
            }
        }
    }
}