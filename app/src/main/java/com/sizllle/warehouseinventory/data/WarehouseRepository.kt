package com.sizllle.warehouseinventory.data

import com.google.firebase.firestore.FirebaseFirestore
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
    CAR_BRAND("Марка машины")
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

    private fun formatCurrentDateTime(): String {
        val formatter = SimpleDateFormat("HH:mm dd.MM.yyyy", Locale.getDefault())
        return formatter.format(Date())
    }

    private fun buildKeywords(
        boxCode: String,
        detailCode: String,
        productType: String,
        manufacturer: String,
        carBrand: String,
        note: String
    ): List<String> {
        return listOf(boxCode, detailCode, productType, manufacturer, carBrand, note)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && it != "не указано" }
            .distinct()
    }

    suspend fun addProduct(
        boxCode: String,
        detailCode: String,
        productType: String,
        manufacturer: String,
        carBrand: String,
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
            val cleanCarBrand = if (carBrand == "Не указано") "" else carBrand.trim()
            val cleanNote = Product.limitWords(note)
            val createdAtTimestamp = formatCurrentDateTime()
            val collection = productsCollection
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))
            val db = firestore
                ?: return Result.failure(IllegalStateException("Firestore не доступен"))

            val keywords = buildKeywords(
                boxCode = cleanBoxCode,
                detailCode = detailCode,
                productType = cleanProductType,
                manufacturer = manufacturer,
                carBrand = cleanCarBrand,
                note = cleanNote
            )

            // Loading existing products by box code and template (if any)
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
                    "productType" to cleanProductType,
                    "productTypeLower" to cleanProductType.lowercase(),
                    "manufacturer" to manufacturer.trim(),
                    "manufacturerLower" to manufacturer.trim().lowercase(),
                    "carBrand" to cleanCarBrand,
                    "carBrandLower" to cleanCarBrand.lowercase(),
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
                Product(
                    id = doc.id,
                    boxCode = doc.getString("boxCode").orEmpty(),
                    detailCode = doc.getString("detailCode").orEmpty(),
                    productType = doc.getString("productType").orEmpty(),
                    manufacturer = doc.getString("manufacturer").orEmpty(),
                    carBrand = doc.getString("carBrand").orEmpty(),
                    characteristics = doc.getString("characteristics").orEmpty(),
                    note = doc.getString("note").orEmpty(),
                    price = doc.getDouble("price"),
                    rack = (doc.getLong("rack") ?: 1L).toInt(),
                    shelf = (doc.getLong("shelf") ?: 1L).toInt(),
                    status = doc.getString("status") ?: Product.STATUS_IN_STOCK,
                    createdAt = doc.getString("createdAt").orEmpty(),
                    usedAt = doc.getString("usedAt").orEmpty()
                )
            }

            val q = query.trim().lowercase()
            if (q.isEmpty()) {
                return Result.success(allInStock)
            }

            val filtered = allInStock.filter { item ->
                when (searchField) {
                    SearchField.ALL -> listOf(
                        item.boxCode,
                        item.detailCode,
                        item.productType,
                        item.manufacturer,
                        item.carBrand,
                        item.note,
                        item.price?.let { Product.formatPrice(it) }.orEmpty()
                    ).any { it.lowercase().contains(q) }

                    SearchField.BOX_CODE -> item.boxCode.lowercase().contains(q)
                    SearchField.DETAIL_CODE -> item.detailCode.lowercase().contains(q)
                    SearchField.PRODUCT_TYPE -> item.productType.lowercase().contains(q)
                    SearchField.MANUFACTURER -> item.manufacturer.lowercase().contains(q)
                    SearchField.CAR_BRAND -> item.carBrand.lowercase().contains(q)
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
                Product(
                    id = doc.id,
                    boxCode = doc.getString("boxCode").orEmpty(),
                    detailCode = doc.getString("detailCode").orEmpty(),
                    productType = doc.getString("productType").orEmpty(),
                    manufacturer = doc.getString("manufacturer").orEmpty(),
                    carBrand = doc.getString("carBrand").orEmpty(),
                    characteristics = doc.getString("characteristics").orEmpty(),
                    note = doc.getString("note").orEmpty(),
                    price = doc.getDouble("price"),
                    rack = (doc.getLong("rack") ?: 1L).toInt(),
                    shelf = (doc.getLong("shelf") ?: 1L).toInt(),
                    status = doc.getString("status") ?: Product.STATUS_TO_ORDER,
                    createdAt = doc.getString("createdAt").orEmpty(),
                    usedAt = doc.getString("usedAt").orEmpty()
                )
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

            val batch = db.batch()
            for (doc in snapshot.documents) {
                batch.delete(doc.reference)
            }
            batch.commit().await()

            Result.success(Unit)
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
                ProductTemplate(
                    id = doc.id,
                    boxCode = doc.getString("boxCode").orEmpty(),
                    detailCode = doc.getString("detailCode").orEmpty(),
                    productType = doc.getString("productType").orEmpty(),
                    manufacturer = doc.getString("manufacturer").orEmpty(),
                    carBrand = doc.getString("carBrand").orEmpty(),
                    characteristics = doc.getString("characteristics").orEmpty(),
                    note = doc.getString("note").orEmpty(),
                    price = doc.getDouble("price"),
                    defaultRack = (doc.getLong("defaultRack") ?: 1L).toInt(),
                    defaultShelf = (doc.getLong("defaultShelf") ?: 1L).toInt()
                )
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
            Result.success(
                ProductTemplate(
                    id = doc.id,
                    boxCode = doc.getString("boxCode").orEmpty(),
                    detailCode = doc.getString("detailCode").orEmpty(),
                    productType = doc.getString("productType").orEmpty(),
                    manufacturer = doc.getString("manufacturer").orEmpty(),
                    carBrand = doc.getString("carBrand").orEmpty(),
                    characteristics = doc.getString("characteristics").orEmpty(),
                    note = doc.getString("note").orEmpty(),
                    price = doc.getDouble("price"),
                    defaultRack = (doc.getLong("defaultRack") ?: 1L).toInt(),
                    defaultShelf = (doc.getLong("defaultShelf") ?: 1L).toInt()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createTemplate(
        boxCode: String,
        detailCode: String,
        productType: String,
        manufacturer: String,
        carBrand: String,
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
            val cleanCarBrand = if (carBrand == "Не указано") "" else carBrand.trim()
            val cleanNote = Product.limitWords(note)
            val docRef = collection.document()
            val data = hashMapOf(
                "boxCode" to cleanBoxCode,
                "boxCodeLower" to cleanBoxCode.lowercase(),
                "detailCode" to detailCode.trim(),
                "productType" to cleanProductType,
                "manufacturer" to manufacturer.trim(),
                "carBrand" to cleanCarBrand,
                "characteristics" to characteristics.trim(),
                "note" to cleanNote,
                "price" to price,
                "defaultRack" to defaultRack,
                "defaultShelf" to defaultShelf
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
            val cleanCarBrand = if (template.carBrand == "Не указано") "" else template.carBrand.trim()
            val cleanNote = Product.limitWords(template.note)
            val data = hashMapOf(
                "boxCode" to cleanBoxCode,
                "boxCodeLower" to cleanBoxCode.lowercase(),
                "detailCode" to template.detailCode.trim(),
                "productType" to cleanProductType,
                "manufacturer" to template.manufacturer.trim(),
                "carBrand" to cleanCarBrand,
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
}