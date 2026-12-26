package com.sizllle.warehouseinventory.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.sizllle.warehouseinventory.model.CarCompatibility
import com.sizllle.warehouseinventory.model.Product
import com.sizllle.warehouseinventory.model.ProductTemplate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.tasks.await

enum class SearchField(val label: String) {
    ALL("Все поля"),
    BOX_CODE("Код коробки"),
    DETAIL_CODE("Код детали"),
    PRODUCT_TYPE("Тип товара"),
    MANUFACTURER("Производитель"),
    CAR_BRAND("Марка машины"),
    DESCRIPTION("По описанию")
}

class WarehouseRepository(
    firestore: FirebaseFirestore? = null
) {
    private val firestore: FirebaseFirestore? = firestore ?: try {
        FirebaseFirestore.getInstance()
    } catch (_: Exception) {
        null
    }

    private val productsCollection
        get() = firestore?.collection("products")

    private val templatesCollection
        get() = firestore?.collection("product_templates")

    private fun normalizeProductType(productType: String): String {
        val trimmed = productType.trim()
        return if (trimmed.isEmpty() || trimmed.equals("не указано", ignoreCase = true)) "" else trimmed
    }

    private fun normalizeManufacturer(manufacturer: String): String {
        val trimmed = manufacturer.trim()
        return if (trimmed.isEmpty() || trimmed.equals("не указано", ignoreCase = true)) "" else trimmed
    }

    private fun normalizeCompatibilities(
        compatibilities: List<CarCompatibility>,
        fallbackBrand: String
    ): List<CarCompatibility> {
        val cleaned = compatibilities.mapNotNull { entry ->
            val brand = entry.brand.trim()
            if (brand.isEmpty() || brand.equals("не указано", ignoreCase = true)) {
                null
            } else {
                val models = entry.models
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                CarCompatibility(brand = brand, models = models)
            }
        }

        if (cleaned.isNotEmpty()) return cleaned

        val cleanFallback = fallbackBrand.trim()
        if (cleanFallback.isNotEmpty() && !cleanFallback.equals("не указано", ignoreCase = true)) {
            return listOf(CarCompatibility(brand = cleanFallback, models = emptyList()))
        }
        return emptyList()
    }

    private fun compatibilitiesToFirestore(list: List<CarCompatibility>): List<Map<String, Any>> {
        return list.map {
            mapOf(
                "brand" to it.brand,
                "models" to it.models
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.getCompatibilities(): List<CarCompatibility> {
        val raw = get("vehicleCompatibilities") as? List<*> ?: return emptyList()
        return raw.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            val brand = (map["brand"] as? String)?.trim().orEmpty()
            if (brand.isEmpty()) return@mapNotNull null
            val models = (map["models"] as? List<*>)
                ?.mapNotNull { m -> (m as? String)?.trim()?.takeIf { it.isNotEmpty() } }
                ?.distinct()
                .orEmpty()
            CarCompatibility(brand = brand, models = models)
        }
    }

    private fun formatCurrentDateTime(): String {
        val formatter = SimpleDateFormat("HH:mm dd.MM.yyyy", Locale.getDefault())
        return formatter.format(Date())
    }

    private fun buildKeywords(
        boxCode: String,
        detailCode: String,
        unitManufacturer: String,
        productType: String,
        manufacturer: String,
        compatibilities: List<CarCompatibility>,
        note: String
    ): List<String> {
        val vehicleTokens = compatibilities.flatMap { listOf(it.brand) + it.models }
        val detailTokens = Product.parseDetailCodes(detailCode)
        return (listOf(boxCode, detailCode, unitManufacturer, productType, manufacturer, note) + detailTokens + vehicleTokens)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && it != "не указано" }
            .distinct()
    }

    private fun mapProductDoc(doc: DocumentSnapshot, defaultStatus: String): Product {
        val compatibilities = doc.getCompatibilities()
        val legacyBrand = doc.getString("carBrand").orEmpty()
        val effectiveBrand = compatibilities.firstOrNull()?.brand ?: legacyBrand
        val rawCat = doc.getString("category").orEmpty()
        val effectiveCat = if (rawCat.isBlank()) Product.CATEGORY_GENERATOR else rawCat

        return Product(
            id = doc.id,
            boxCode = doc.getString("boxCode").orEmpty(),
            detailCode = doc.getString("detailCode").orEmpty(),
            category = effectiveCat,
            unitManufacturer = doc.getString("unitManufacturer").orEmpty(),
            productType = doc.getString("productType").orEmpty(),
            manufacturer = doc.getString("manufacturer").orEmpty(),
            carBrand = effectiveBrand,
            vehicleCompatibilities = if (compatibilities.isNotEmpty()) {
                compatibilities
            } else if (legacyBrand.isNotBlank()) {
                listOf(CarCompatibility(brand = legacyBrand, models = emptyList()))
            } else {
                emptyList()
            },
            characteristics = doc.getString("characteristics").orEmpty(),
            note = doc.getString("note").orEmpty(),
            price = doc.getDouble("price"),
            rack = (doc.getLong("rack") ?: 1L).toInt(),
            shelf = (doc.getLong("shelf") ?: 1L).toInt(),
            status = doc.getString("status") ?: defaultStatus,
            createdAt = doc.getString("createdAt").orEmpty(),
            usedAt = doc.getString("usedAt").orEmpty(),
            orderedAt = doc.getString("orderedAt").orEmpty()
        )
    }

    private fun mapTemplateDoc(doc: DocumentSnapshot): ProductTemplate {
        val compatibilities = doc.getCompatibilities()
        val legacyBrand = doc.getString("carBrand").orEmpty()
        val effectiveBrand = compatibilities.firstOrNull()?.brand ?: legacyBrand
        val rawCat = doc.getString("category").orEmpty()
        val effectiveCat = if (rawCat.isBlank()) Product.CATEGORY_GENERATOR else rawCat

        return ProductTemplate(
            id = doc.id,
            boxCode = doc.getString("boxCode").orEmpty(),
            detailCode = doc.getString("detailCode").orEmpty(),
            category = effectiveCat,
            unitManufacturer = doc.getString("unitManufacturer").orEmpty(),
            productType = doc.getString("productType").orEmpty(),
            manufacturer = doc.getString("manufacturer").orEmpty(),
            carBrand = effectiveBrand,
            vehicleCompatibilities = if (compatibilities.isNotEmpty()) {
                compatibilities
            } else if (legacyBrand.isNotBlank()) {
                listOf(CarCompatibility(brand = legacyBrand, models = emptyList()))
            } else {
                emptyList()
            },
            characteristics = doc.getString("characteristics").orEmpty(),
            note = doc.getString("note").orEmpty(),
            price = doc.getDouble("price"),
            defaultRack = (doc.getLong("defaultRack") ?: 1L).toInt(),
            defaultShelf = (doc.getLong("defaultShelf") ?: 1L).toInt(),
            createdAt = doc.getString("createdAt").orEmpty()
        )
    }

    suspend fun addProduct(
        boxCode: String,
        detailCode: String,
        category: String = Product.CATEGORY_GENERATOR,
        unitManufacturer: String = "",
        productType: String,
        manufacturer: String,
        carBrand: String,
        vehicleCompatibilities: List<CarCompatibility> = emptyList(),
        characteristics: String,
        note: String,
        price: Double?,
        rack: Int,
        shelf: Int,
        quantity: Int = 1,
        appliedTemplatePrice: Double? = null
    ): Result<Unit> {
        return try {
            val cleanBoxCode = boxCode.trim()
            if (cleanBoxCode.isEmpty()) {
                return Result.failure(IllegalArgumentException("Код коробки обязателен"))
            }
            if (quantity <= 0) {
                return Result.failure(IllegalArgumentException("Количество должно быть больше 0"))
            }
            if (price != null && price < 0.0) {
                return Result.failure(IllegalArgumentException("Цена не может быть отрицательной"))
            }

            val cleanProductType = normalizeProductType(productType)
            val cleanManufacturer = normalizeManufacturer(manufacturer)
            val cleanUnitManufacturer = normalizeManufacturer(unitManufacturer)
            val normalizedCompat = normalizeCompatibilities(vehicleCompatibilities, carBrand)
            val cleanCarBrand = normalizedCompat.firstOrNull()?.brand
                ?: if (carBrand == "Не указано") "" else carBrand.trim()
            val cleanNote = Product.limitWords(note)
            val createdAtTimestamp = formatCurrentDateTime()
            val collection = productsCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            val db = firestore
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))

            val keywords = buildKeywords(
                boxCode = cleanBoxCode,
                detailCode = detailCode,
                unitManufacturer = cleanUnitManufacturer,
                productType = cleanProductType,
                manufacturer = cleanManufacturer,
                compatibilities = normalizedCompat,
                note = cleanNote
            )

            val existingBoxSnapshot = collection
                .whereEqualTo("boxCodeLower", cleanBoxCode.lowercase())
                .get()
                .await()

            val templateSnapshot = templatesCollection
                ?.whereEqualTo("boxCodeLower", cleanBoxCode.lowercase())
                ?.limit(1)
                ?.get()
                ?.await()
            val templateDoc = templateSnapshot?.documents?.firstOrNull()
            val existingTemplatePrice = templateDoc?.getDouble("price")

            val effectivePriceForNewItems = price ?: existingTemplatePrice
            val shouldPropagatePriceToExisting = price != null && (
                    appliedTemplatePrice != null ||
                            existingBoxSnapshot.documents.any { it.getDouble("price") == null }
                    )

            val batch = db.batch()

            if (shouldPropagatePriceToExisting) {
                for (existingDoc in existingBoxSnapshot.documents) {
                    val currentDocPrice = existingDoc.getDouble("price")
                    if (appliedTemplatePrice != null || currentDocPrice == null) {
                        batch.update(existingDoc.reference, "price", price)
                    }
                }
            }

            if (templateDoc != null && price != null) {
                if (appliedTemplatePrice != null || existingTemplatePrice == null) {
                    batch.update(templateDoc.reference, "price", price)
                }
            }

            repeat(quantity) {
                val docRef = collection.document()
                val data = hashMapOf(
                    "boxCode" to cleanBoxCode,
                    "boxCodeLower" to cleanBoxCode.lowercase(),
                    "detailCode" to detailCode.trim(),
                    "detailCodeLower" to detailCode.trim().lowercase(),
                    "category" to category.trim(),
                    "unitManufacturer" to cleanUnitManufacturer,
                    "unitManufacturerLower" to cleanUnitManufacturer.lowercase(),
                    "productType" to cleanProductType,
                    "productTypeLower" to cleanProductType.lowercase(),
                    "manufacturer" to cleanManufacturer,
                    "manufacturerLower" to cleanManufacturer.lowercase(),
                    "carBrand" to cleanCarBrand,
                    "carBrandLower" to cleanCarBrand.lowercase(),
                    "vehicleCompatibilities" to compatibilitiesToFirestore(normalizedCompat),
                    "characteristics" to characteristics.trim(),
                    "note" to cleanNote,
                    "price" to effectivePriceForNewItems,
                    "rack" to rack,
                    "shelf" to shelf,
                    "status" to Product.STATUS_IN_STOCK,
                    "createdAt" to createdAtTimestamp,
                    "usedAt" to "",
                    "searchKeywords" to keywords
                )
                batch.set(docRef, data)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProduct(
        targetProduct: Product,
        boxCode: String,
        detailCode: String,
        category: String,
        unitManufacturer: String,
        productType: String,
        manufacturer: String,
        vehicleCompatibilities: List<CarCompatibility>,
        characteristics: String,
        note: String,
        price: Double?,
        rack: Int,
        shelf: Int,
        applyToAllInBox: Boolean,
        updateTemplate: Boolean
    ): Result<Unit> {
        return try {
            val cleanBoxCode = boxCode.trim()
            if (cleanBoxCode.isEmpty()) {
                return Result.failure(IllegalArgumentException("Код коробки обязателен"))
            }
            if (targetProduct.id.isBlank()) {
                return Result.failure(IllegalArgumentException("Некорректный ID товара"))
            }
            if (price != null && price < 0.0) {
                return Result.failure(IllegalArgumentException("Цена не может быть отрицательной"))
            }

            val cleanDetailCode = detailCode.trim()
            val cleanProductType = normalizeProductType(productType)
            val cleanManufacturer = normalizeManufacturer(manufacturer)
            val cleanUnitManufacturer = normalizeManufacturer(unitManufacturer)
            val normalizedCompat = normalizeCompatibilities(vehicleCompatibilities, targetProduct.carBrand)
            val cleanCarBrand = normalizedCompat.firstOrNull()?.brand.orEmpty()
            val cleanNote = Product.limitWords(note)
            val cleanCharacteristics = characteristics.trim()
            val compatFirestore = compatibilitiesToFirestore(normalizedCompat)
            val keywords = buildKeywords(
                boxCode = cleanBoxCode,
                detailCode = cleanDetailCode,
                unitManufacturer = cleanUnitManufacturer,
                productType = cleanProductType,
                manufacturer = cleanManufacturer,
                compatibilities = normalizedCompat,
                note = cleanNote
            )

            val collection = productsCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            val db = firestore
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))

            val batch = db.batch()

            val docsToUpdate = if (applyToAllInBox) {
                val oldLower = targetProduct.boxCode.trim().lowercase()
                val snapshot = collection
                    .whereEqualTo("boxCodeLower", oldLower)
                    .get()
                    .await()
                if (snapshot.documents.isEmpty()) {
                    listOf(collection.document(targetProduct.id))
                } else {
                    snapshot.documents.map { it.reference }
                }
            } else {
                listOf(collection.document(targetProduct.id))
            }

            for (docRef in docsToUpdate) {
                val updates = mutableMapOf<String, Any?>(
                    "boxCode" to cleanBoxCode,
                    "boxCodeLower" to cleanBoxCode.lowercase(),
                    "detailCode" to cleanDetailCode,
                    "detailCodeLower" to cleanDetailCode.lowercase(),
                    "category" to category.trim(),
                    "unitManufacturer" to cleanUnitManufacturer,
                    "unitManufacturerLower" to cleanUnitManufacturer.lowercase(),
                    "productType" to cleanProductType,
                    "productTypeLower" to cleanProductType.lowercase(),
                    "manufacturer" to cleanManufacturer,
                    "manufacturerLower" to cleanManufacturer.lowercase(),
                    "carBrand" to cleanCarBrand,
                    "carBrandLower" to cleanCarBrand.lowercase(),
                    "vehicleCompatibilities" to compatFirestore,
                    "characteristics" to cleanCharacteristics,
                    "note" to cleanNote,
                    "price" to price,
                    "searchKeywords" to keywords
                )
                if (!applyToAllInBox || docRef.id == targetProduct.id) {
                    updates["rack"] = rack
                    updates["shelf"] = shelf
                }
                batch.update(docRef, updates)
            }

            if (updateTemplate) {
                val tplCollection = templatesCollection
                    ?: return Result.failure(IllegalStateException("Firestore не доступен"))
                val existingTplSnapshot = tplCollection
                    .whereEqualTo("boxCodeLower", cleanBoxCode.lowercase())
                    .limit(1)
                    .get()
                    .await()
                val existingTplDoc = existingTplSnapshot.documents.firstOrNull()
                val tplData = hashMapOf<String, Any?>(
                    "boxCode" to cleanBoxCode,
                    "boxCodeLower" to cleanBoxCode.lowercase(),
                    "detailCode" to cleanDetailCode,
                    "category" to category.trim(),
                    "unitManufacturer" to cleanUnitManufacturer,
                    "productType" to cleanProductType,
                    "manufacturer" to cleanManufacturer,
                    "carBrand" to cleanCarBrand,
                    "vehicleCompatibilities" to compatFirestore,
                    "characteristics" to cleanCharacteristics,
                    "note" to cleanNote,
                    "price" to price,
                    "defaultRack" to rack,
                    "defaultShelf" to shelf
                )
                if (existingTplDoc != null) {
                    batch.set(existingTplDoc.reference, tplData)
                } else {
                    batch.set(tplCollection.document(), tplData)
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun applyTemplateChangesToProducts(
        boxCode: String,
        template: ProductTemplate
    ): Result<Int> {
        return try {
            val cleanBoxCode = boxCode.trim()
            if (cleanBoxCode.isEmpty()) {
                return Result.failure(IllegalArgumentException("Код коробки пуст"))
            }

            val collection = productsCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            val db = firestore
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))

            val snapshot = collection
                .whereEqualTo("boxCodeLower", cleanBoxCode.lowercase())
                .get()
                .await()

            if (snapshot.documents.isEmpty()) {
                return Result.success(0)
            }

            val cleanProductType = normalizeProductType(template.productType)
            val cleanManufacturer = normalizeManufacturer(template.manufacturer)
            val cleanUnitManufacturer = normalizeManufacturer(template.unitManufacturer)
            val normalizedCompat = normalizeCompatibilities(
                template.vehicleCompatibilities,
                template.carBrand
            )
            val cleanCarBrand = normalizedCompat.firstOrNull()?.brand.orEmpty()
            val cleanNote = Product.limitWords(template.note)
            val cleanDetailCode = template.detailCode.trim()
            val cleanCharacteristics = template.characteristics.trim()
            val compatFirestore = compatibilitiesToFirestore(normalizedCompat)
            val keywords = buildKeywords(
                boxCode = cleanBoxCode,
                detailCode = cleanDetailCode,
                unitManufacturer = cleanUnitManufacturer,
                productType = cleanProductType,
                manufacturer = cleanManufacturer,
                compatibilities = normalizedCompat,
                note = cleanNote
            )

            val batch = db.batch()
            for (doc in snapshot.documents) {
                val updates = mutableMapOf<String, Any?>(
                    "boxCode" to cleanBoxCode,
                    "boxCodeLower" to cleanBoxCode.lowercase(),
                    "detailCode" to cleanDetailCode,
                    "detailCodeLower" to cleanDetailCode.lowercase(),
                    "category" to template.category.trim(),
                    "unitManufacturer" to cleanUnitManufacturer,
                    "unitManufacturerLower" to cleanUnitManufacturer.lowercase(),
                    "productType" to cleanProductType,
                    "productTypeLower" to cleanProductType.lowercase(),
                    "manufacturer" to cleanManufacturer,
                    "manufacturerLower" to cleanManufacturer.lowercase(),
                    "carBrand" to cleanCarBrand,
                    "carBrandLower" to cleanCarBrand.lowercase(),
                    "vehicleCompatibilities" to compatFirestore,
                    "characteristics" to cleanCharacteristics,
                    "note" to cleanNote,
                    "searchKeywords" to keywords
                )
                if (template.price != null) {
                    updates["price"] = template.price
                }
                batch.update(doc.reference, updates)
            }

            batch.commit().await()
            Result.success(snapshot.documents.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getInStockProducts(
        query: String = "",
        searchField: SearchField = SearchField.ALL
    ): Result<List<Product>> {
        return try {
            val collection = productsCollection ?: return Result.success(emptyList())
            val snapshot = collection
                .whereEqualTo("status", Product.STATUS_IN_STOCK)
                .get()
                .await()

            val allInStock = snapshot.documents.map { doc ->
                mapProductDoc(doc, Product.STATUS_IN_STOCK)
            }

            val q = query.trim().lowercase()
            if (q.isEmpty()) {
                return Result.success(allInStock)
            }

            val filtered = allInStock.filter { item ->
                val vehicleSearchText = item.formattedVehicles()
                when (searchField) {
                    SearchField.ALL -> listOf(
                        item.boxCode,
                        item.detailCode,
                        item.productType,
                        item.manufacturer,
                        vehicleSearchText,
                        item.note,
                        item.characteristics,
                        item.price?.let { Product.formatPrice(it) }.orEmpty()
                    ).any { it.lowercase().contains(q) }

                    SearchField.BOX_CODE -> item.boxCode.lowercase().contains(q)
                    SearchField.DETAIL_CODE -> item.detailCode.lowercase().contains(q)
                    SearchField.PRODUCT_TYPE -> item.productType.lowercase().contains(q)
                    SearchField.MANUFACTURER -> item.manufacturer.lowercase().contains(q)
                    SearchField.CAR_BRAND -> vehicleSearchText.lowercase().contains(q)
                    SearchField.DESCRIPTION -> (item.note + " " + item.characteristics).lowercase().contains(q)
                }
            }

            Result.success(filtered)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAsUsed(productId: String): Result<Unit> {
        return try {
            val collection = productsCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            val usedAtTimestamp = formatCurrentDateTime()
            collection.document(productId)
                .update(
                    mapOf(
                        "status" to Product.STATUS_TO_ORDER,
                        "usedAt" to usedAtTimestamp
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun returnToStock(productId: String): Result<Unit> {
        return try {
            val collection = productsCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            collection.document(productId)
                .update(
                    mapOf(
                        "status" to Product.STATUS_IN_STOCK,
                        "usedAt" to ""
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun returnToStockByBoxCode(boxCode: String, count: Int? = null): Result<Unit> {
        return try {
            val collection = productsCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            val db = firestore
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))

            val snapshot = collection
                .whereEqualTo("status", Product.STATUS_TO_ORDER)
                .whereEqualTo("boxCode", boxCode)
                .get()
                .await()

            val targetDocs = if (count != null) {
                snapshot.documents.take(count.coerceAtLeast(0))
            } else {
                snapshot.documents
            }

            if (targetDocs.isEmpty()) return Result.success(Unit)

            val batch = db.batch()
            for (doc in targetDocs) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "status" to Product.STATUS_IN_STOCK,
                        "usedAt" to ""
                    )
                )
            }
            batch.commit().await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        return try {
            val collection = productsCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            collection.document(productId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getToOrderProducts(): Result<List<Product>> {
        return try {
            val collection = productsCollection ?: return Result.success(emptyList())
            val snapshot = collection
                .whereEqualTo("status", Product.STATUS_TO_ORDER)
                .get()
                .await()

            val items = snapshot.documents.map { doc ->
                mapProductDoc(doc, Product.STATUS_TO_ORDER)
            }

            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAsOrderedByBoxCode(boxCode: String): Result<Unit> {
        return try {
            val collection = productsCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            val db = firestore
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))

            val snapshot = collection
                .whereEqualTo("status", Product.STATUS_TO_ORDER)
                .whereEqualTo("boxCode", boxCode)
                .get()
                .await()

            val orderedAtTimestamp = formatCurrentDateTime()
            val batch = db.batch()
            for (doc in snapshot.documents) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "status" to Product.STATUS_ORDER_HISTORY,
                        "orderedAt" to orderedAtTimestamp
                    )
                )
            }
            batch.commit().await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseDateMillis(raw: String): Long? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        return try {
            val formatter = SimpleDateFormat("HH:mm dd.MM.yyyy", Locale.getDefault()).apply {
                isLenient = false
            }
            formatter.parse(clean)?.time
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getOrderHistoryProducts(): Result<List<Product>> {
        return try {
            val collection = productsCollection ?: return Result.success(emptyList())
            val snapshot = collection
                .whereEqualTo("status", Product.STATUS_ORDER_HISTORY)
                .get()
                .await()

            val now = System.currentTimeMillis()
            val sevenDaysMillis = 7L * 24 * 60 * 60 * 1000L
            val validProducts = mutableListOf<Product>()

            val db = firestore
            val batch = db?.batch()

            for (doc in snapshot.documents) {
                val product = mapProductDoc(doc, Product.STATUS_ORDER_HISTORY)
                val orderedTime = parseDateMillis(product.orderedAt)
                if (orderedTime != null && (now - orderedTime > sevenDaysMillis)) {
                    batch?.delete(doc.reference)
                } else {
                    validProducts.add(product)
                }
            }

            batch?.commit()?.await()

            Result.success(validProducts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // -- Working with templates --

    suspend fun getTemplates(): Result<List<ProductTemplate>> {
        return try {
            val collection = templatesCollection ?: return Result.success(emptyList())
            val snapshot = collection.get().await()
            val list = snapshot.documents.map { doc ->
                mapTemplateDoc(doc)
            }.sortedBy { it.boxCode.lowercase() }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun findTemplateByBoxCode(boxCode: String): Result<ProductTemplate?> {
        return try {
            val cleanLower = boxCode.trim().lowercase()
            if (cleanLower.isEmpty()) return Result.success(null)

            val collection = templatesCollection ?: return Result.success(null)
            val snapshot = collection
                .whereEqualTo("boxCodeLower", cleanLower)
                .limit(1)
                .get()
                .await()

            val doc = snapshot.documents.firstOrNull() ?: return Result.success(null)
            Result.success(mapTemplateDoc(doc))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createTemplate(
        boxCode: String,
        detailCode: String,
        category: String = Product.CATEGORY_GENERATOR,
        unitManufacturer: String = "",
        productType: String,
        manufacturer: String,
        carBrand: String,
        vehicleCompatibilities: List<CarCompatibility> = emptyList(),
        characteristics: String,
        note: String,
        price: Double?,
        defaultRack: Int,
        defaultShelf: Int
    ): Result<Unit> {
        return try {
            val cleanBoxCode = boxCode.trim()
            if (cleanBoxCode.isEmpty()) {
                return Result.failure(IllegalArgumentException("Укажите код товара (коробки)"))
            }
            if (price != null && price < 0.0) {
                return Result.failure(IllegalArgumentException("Цена не может быть отрицательной"))
            }

            val collection = templatesCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))

            val existing = collection
                .whereEqualTo("boxCodeLower", cleanBoxCode.lowercase())
                .limit(1)
                .get()
                .await()

            if (!existing.isEmpty) {
                return Result.failure(
                    IllegalStateException("Шаблон для кода «$cleanBoxCode» уже существует")
                )
            }

            val cleanProductType = normalizeProductType(productType)
            val cleanManufacturer = normalizeManufacturer(manufacturer)
            val cleanUnitManufacturer = normalizeManufacturer(unitManufacturer)
            val normalizedCompat = normalizeCompatibilities(vehicleCompatibilities, carBrand)
            val cleanCarBrand = normalizedCompat.firstOrNull()?.brand
                ?: if (carBrand == "Не указано") "" else carBrand.trim()
            val cleanNote = Product.limitWords(note)
            val docRef = collection.document()
            val data = hashMapOf(
                "boxCode" to cleanBoxCode,
                "boxCodeLower" to cleanBoxCode.lowercase(),
                "detailCode" to detailCode.trim(),
                "category" to category.trim(),
                "unitManufacturer" to cleanUnitManufacturer,
                "unitManufacturerLower" to cleanUnitManufacturer.lowercase(),
                "productType" to cleanProductType,
                "manufacturer" to cleanManufacturer,
                "carBrand" to cleanCarBrand,
                "vehicleCompatibilities" to compatibilitiesToFirestore(normalizedCompat),
                "characteristics" to characteristics.trim(),
                "note" to cleanNote,
                "price" to price,
                "defaultRack" to defaultRack,
                "defaultShelf" to defaultShelf,
                "createdAt" to formatCurrentDateTime()
            )
            docRef.set(data).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTemplate(template: ProductTemplate): Result<Unit> {
        return try {
            val cleanBoxCode = template.boxCode.trim()
            if (cleanBoxCode.isEmpty()) {
                return Result.failure(IllegalArgumentException("Код товара не может быть пустым"))
            }
            if (template.id.isBlank()) {
                return Result.failure(IllegalArgumentException("Некорректный ID шаблона"))
            }
            if (template.price != null && template.price < 0.0) {
                return Result.failure(IllegalArgumentException("Цена не может быть отрицательной"))
            }

            val collection = templatesCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))

            val duplicateSnapshot = collection
                .whereEqualTo("boxCodeLower", cleanBoxCode.lowercase())
                .get()
                .await()

            val hasConflict = duplicateSnapshot.documents.any { it.id != template.id }
            if (hasConflict) {
                return Result.failure(
                    IllegalStateException("Шаблон для кода «$cleanBoxCode» уже существует")
                )
            }

            val cleanProductType = normalizeProductType(template.productType)
            val cleanManufacturer = normalizeManufacturer(template.manufacturer)
            val cleanUnitManufacturer = normalizeManufacturer(template.unitManufacturer)
            val normalizedCompat = normalizeCompatibilities(
                template.vehicleCompatibilities,
                template.carBrand
            )
            val cleanCarBrand = normalizedCompat.firstOrNull()?.brand
                ?: if (template.carBrand == "Не указано") "" else template.carBrand.trim()
            val cleanNote = Product.limitWords(template.note)
            val data = hashMapOf(
                "boxCode" to cleanBoxCode,
                "boxCodeLower" to cleanBoxCode.lowercase(),
                "detailCode" to template.detailCode.trim(),
                "category" to template.category.trim(),
                "unitManufacturer" to cleanUnitManufacturer,
                "unitManufacturerLower" to cleanUnitManufacturer.lowercase(),
                "productType" to cleanProductType,
                "manufacturer" to cleanManufacturer,
                "carBrand" to cleanCarBrand,
                "vehicleCompatibilities" to compatibilitiesToFirestore(normalizedCompat),
                "characteristics" to template.characteristics.trim(),
                "note" to cleanNote,
                "price" to template.price,
                "defaultRack" to template.defaultRack,
                "defaultShelf" to template.defaultShelf
            )

            collection.document(template.id).set(data).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTemplate(templateId: String): Result<Unit> {
        return try {
            val collection = templatesCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            collection.document(templateId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getProductsByBoxCode(boxCode: String): Result<List<Product>> {
        return try {
            val clean = boxCode.trim()
            if (clean.isEmpty()) return Result.success(emptyList())
            val collection = productsCollection ?: return Result.success(emptyList())
            val snapshot = collection
                .whereEqualTo("boxCodeLower", clean.lowercase())
                .get()
                .await()
            val list = snapshot.documents.map { doc ->
                mapProductDoc(doc, Product.STATUS_IN_STOCK)
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}