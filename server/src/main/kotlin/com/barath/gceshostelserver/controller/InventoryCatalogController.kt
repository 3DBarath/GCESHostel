package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.data.entity.InventoryCategoryEntity
import com.barath.gceshostelserver.data.entity.InventoryItemEntity
import com.barath.gceshostelserver.data.entity.InventoryStockEntity
import com.barath.gceshostelserver.repository.InventoryCategoryRepository
import com.barath.gceshostelserver.repository.InventoryItemRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.InventoryStockRepository
import com.barath.gceshostelserver.security.CurrentUserId
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.http.ResponseEntity
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import jakarta.validation.Valid
import java.time.LocalDateTime

data class CategoryDto(
    val ta: String,
    val en: String
)

data class ItemDto(
    val id: String,
    val categoryKey: String,
    val ta: String,
    val en: String,
    val defaultUnit: String
)

data class CatalogResponse(
    val categories: Map<String, CategoryDto>,
    val items: List<ItemDto>
)

data class SaveCategoryDto(
    val ta: String,
    val en: String
)

data class SaveItemDto(
    val id: String,
    val categoryKey: String,
    val ta: String,
    val en: String,
    val defaultUnit: String? = null
)

data class SaveCatalogRequest(
    val categories: Map<String, SaveCategoryDto> = emptyMap(),
    val items: List<SaveItemDto> = emptyList()
)

data class SaveStockRequest(
    val itemId: String?,
    val name: String,
    val quantity: Double,
    val unit: String,
    val price: Double
)

data class ConsumeStockRequest(
    val itemId: String? = null,
    val name: String? = null,
    val quantity: Double,
    val unit: String,
    val consumeDate: String? = null,
    val note: String? = null
)

@RestController
@RequestMapping("/api/inventory")
class InventoryCatalogController(
    private val inventoryCategoryRepository: InventoryCategoryRepository,
    private val inventoryItemRepository: InventoryItemRepository,
    private val userRepository: UserRepository,
    private val objectMapper: ObjectMapper,
    private val inventoryStockRepository: InventoryStockRepository
) {

    // Helper method to validate that caller is either a Mess Staff or higher Administrator
    private fun validateMessStaffAccess(requesterId: String) {
        val user = userRepository.findById(requesterId)
            .orElseThrow { ResourceNotFoundException("User", requesterId) }
        val allowedRoles = setOf("STAFF_MESS", "STAFF_ADMIN", "HEAD", "DEV_ADMIN")
        if (user.role !in allowedRoles) {
            throw PermissionDeniedException("Access denied: Only mess staff or administrators can perform this operation")
        }
    }

    // ── Original Batch APIs (Preserved for compatibility) ─────────────────────

    @GetMapping("/catalog")
    fun getCatalog(): ResponseEntity<CatalogResponse> {
        var categories = inventoryCategoryRepository.findAll()
        var items = inventoryItemRepository.findAll()

        if (categories.isEmpty()) {
            seedDefaultCatalog()
            categories = inventoryCategoryRepository.findAll()
            items = inventoryItemRepository.findAll()
        }

        val categoriesMap = categories.associate {
            it.categoryKey to CategoryDto(it.nameTa, it.nameEn)
        }

        val itemsList = items.map {
            ItemDto(it.id, it.categoryKey, it.nameTa, it.nameEn, it.defaultUnit)
        }

        return ResponseEntity.ok()
            .header("Content-Type", "application/json")
            .body(CatalogResponse(categoriesMap, itemsList))
    }

    @PostMapping("/catalog")
    @Transactional
    fun saveCatalog(
        @CurrentUserId requesterId: String,
        @Valid @RequestBody catalogJson: String
    ): ResponseEntity<Map<String, Any>> {
        validateMessStaffAccess(requesterId)

        val request = try {
            objectMapper.readValue(catalogJson, SaveCatalogRequest::class.java)
        } catch (e: Exception) {
            return ResponseEntity.badRequest().body(mapOf("success" to false, "message" to "Invalid JSON format: ${e.message}"))
        }

        // 1. Save/update categories
        val newCategories = request.categories.map { (key, cat) ->
            InventoryCategoryEntity(key, cat.ta, cat.en)
        }
        inventoryCategoryRepository.saveAll(newCategories)

        // 2. Identify items to save and delete
        val newItems = request.items.map { item ->
            InventoryItemEntity(
                id = item.id,
                categoryKey = item.categoryKey,
                nameTa = item.ta,
                nameEn = item.en,
                defaultUnit = item.defaultUnit ?: "kg"
            )
        }

        val requestItemIds = newItems.map { it.id }.toSet()
        val existingItems = inventoryItemRepository.findAll()
        val itemsToDelete = existingItems.filter { it.id !in requestItemIds }

        // 3. Delete old items first to prevent constraint violations
        inventoryItemRepository.deleteAll(itemsToDelete)

        // 4. Save/update items
        inventoryItemRepository.saveAll(newItems)

        // 5. Identify and delete old categories
        val requestCategoryKeys = newCategories.map { it.categoryKey }.toSet()
        val existingCategories = inventoryCategoryRepository.findAll()
        val categoriesToDelete = existingCategories.filter { it.categoryKey !in requestCategoryKeys }
        inventoryCategoryRepository.deleteAll(categoriesToDelete)

        return ResponseEntity.ok(mapOf("success" to true, "message" to "Catalog updated successfully"))
    }

    // ── Row-Level Category CRUD Endpoints ────────────────────────────────────────

    @GetMapping("/categories")
    fun getAllCategories(
        @CurrentUserId requesterId: String
    ): ResponseEntity<ApiResponse<List<InventoryCategoryEntity>>> {
        validateMessStaffAccess(requesterId)
        val categories = inventoryCategoryRepository.findAll()
        return ResponseEntity.ok(ApiResponse(success = true, data = categories))
    }

    @GetMapping("/categories/{key}")
    fun getCategoryByKey(
        @CurrentUserId requesterId: String,
        @PathVariable key: String
    ): ResponseEntity<ApiResponse<InventoryCategoryEntity>> {
        validateMessStaffAccess(requesterId)
        val category = inventoryCategoryRepository.findById(key)
            .orElseThrow { ResourceNotFoundException("Inventory Category", key) }
        return ResponseEntity.ok(ApiResponse(success = true, data = category))
    }

    @PostMapping("/categories")
    @Transactional
    fun createCategory(
        @CurrentUserId requesterId: String,
        @Valid @RequestBody category: InventoryCategoryEntity
    ): ResponseEntity<ApiResponse<InventoryCategoryEntity>> {
        validateMessStaffAccess(requesterId)
        if (inventoryCategoryRepository.existsById(category.categoryKey)) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Category key '${category.categoryKey}' already exists")
            )
        }
        val saved = inventoryCategoryRepository.save(category)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Category created successfully", data = saved))
    }

    @PutMapping("/categories/{key}")
    @Transactional
    fun updateCategory(
        @CurrentUserId requesterId: String,
        @PathVariable key: String,
        @Valid @RequestBody request: SaveCategoryDto
    ): ResponseEntity<ApiResponse<InventoryCategoryEntity>> {
        validateMessStaffAccess(requesterId)
        val category = inventoryCategoryRepository.findById(key)
            .orElseThrow { ResourceNotFoundException("Inventory Category", key) }
        
        category.nameTa = request.ta
        category.nameEn = request.en
        val updated = inventoryCategoryRepository.save(category)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Category updated successfully", data = updated))
    }

    @DeleteMapping("/categories/{key}")
    @Transactional
    fun deleteCategory(
        @CurrentUserId requesterId: String,
        @PathVariable key: String
    ): ResponseEntity<ApiResponse<String>> {
        validateMessStaffAccess(requesterId)
        if (!inventoryCategoryRepository.existsById(key)) {
            throw ResourceNotFoundException("Inventory Category", key)
        }
        inventoryCategoryRepository.deleteById(key)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Category '$key' deleted successfully", data = key))
    }

    // ── Row-Level Item CRUD Endpoints ────────────────────────────────────────────

    @GetMapping("/items")
    fun getAllItems(
        @CurrentUserId requesterId: String
    ): ResponseEntity<ApiResponse<List<InventoryItemEntity>>> {
        validateMessStaffAccess(requesterId)
        val items = inventoryItemRepository.findAll()
        return ResponseEntity.ok(ApiResponse(success = true, data = items))
    }

    @GetMapping("/items/{id}")
    fun getItemById(
        @CurrentUserId requesterId: String,
        @PathVariable id: String
    ): ResponseEntity<ApiResponse<InventoryItemEntity>> {
        validateMessStaffAccess(requesterId)
        val item = inventoryItemRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("Inventory Item", id) }
        return ResponseEntity.ok(ApiResponse(success = true, data = item))
    }

    @PostMapping("/items")
    @Transactional
    fun createItem(
        @CurrentUserId requesterId: String,
        @Valid @RequestBody item: InventoryItemEntity
    ): ResponseEntity<ApiResponse<InventoryItemEntity>> {
        validateMessStaffAccess(requesterId)
        if (inventoryItemRepository.existsById(item.id)) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Item ID '${item.id}' already exists")
            )
        }
        if (!inventoryCategoryRepository.existsById(item.categoryKey)) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Target Category key '${item.categoryKey}' does not exist")
            )
        }
        val saved = inventoryItemRepository.save(item)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Item created successfully", data = saved))
    }

    @PutMapping("/items/{id}")
    @Transactional
    fun updateItem(
        @CurrentUserId requesterId: String,
        @PathVariable id: String,
        @Valid @RequestBody request: SaveItemDto
    ): ResponseEntity<ApiResponse<InventoryItemEntity>> {
        validateMessStaffAccess(requesterId)
        val item = inventoryItemRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("Inventory Item", id) }

        if (!inventoryCategoryRepository.existsById(request.categoryKey)) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Target Category key '${request.categoryKey}' does not exist")
            )
        }

        item.categoryKey = request.categoryKey
        item.nameTa = request.ta
        item.nameEn = request.en
        if (request.defaultUnit != null) {
            item.defaultUnit = request.defaultUnit
        }

        val updated = inventoryItemRepository.save(item)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Item updated successfully", data = updated))
    }

    @DeleteMapping("/items/{id}")
    @Transactional
    fun deleteItem(
        @CurrentUserId requesterId: String,
        @PathVariable id: String
    ): ResponseEntity<ApiResponse<String>> {
        validateMessStaffAccess(requesterId)
        if (!inventoryItemRepository.existsById(id)) {
            throw ResourceNotFoundException("Inventory Item", id)
        }
        inventoryItemRepository.deleteById(id)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Item '$id' deleted successfully", data = id))
    }

    // ── DB Initialization Helper ───────────────────────────────────────────

    private fun seedDefaultCatalog() {
        try {
            val resourceStream = this::class.java.classLoader.getResourceAsStream("default-catalog.json")
            if (resourceStream != null) {
                val catalogData = objectMapper.readValue(resourceStream, SaveCatalogRequest::class.java)
                
                val defaultCategories = catalogData.categories.map { (key, cat) ->
                    InventoryCategoryEntity(key, cat.ta, cat.en)
                }
                inventoryCategoryRepository.saveAll(defaultCategories)

                val defaultItems = catalogData.items.map { item ->
                    InventoryItemEntity(
                        id = item.id,
                        categoryKey = item.categoryKey,
                        nameTa = item.ta,
                        nameEn = item.en,
                        defaultUnit = item.defaultUnit ?: "kg"
                    )
                }
                inventoryItemRepository.saveAll(defaultItems)
                return
            }
        } catch (e: Exception) {
            // Fall back to hardcoded list if resource fails
        }
        seedHardcodedCatalogFallback()
    }

    private fun seedHardcodedCatalogFallback() {
        val defaultCategories = listOf(
            InventoryCategoryEntity("catVeg", "காய்கறிகள்", "Vegetables"),
            InventoryCategoryEntity("catSpice", "மசாலா பொருட்கள்", "Spices"),
            InventoryCategoryEntity("catGrain", "தானியங்கள் & மாவு", "Grains & Flours"),
            InventoryCategoryEntity("catPulse", "பருப்பு வகைகள்", "Pulses")
        )
        inventoryCategoryRepository.saveAll(defaultCategories)
        val defaultItems = listOf(
            InventoryItemEntity("item1", "catVeg", "கத்தரிக்காய்", "Brinjal", "kg"),
            InventoryItemEntity("item2", "catVeg", "பெரிய வெங்காயம்", "Onion", "kg"),
            InventoryItemEntity("item3", "catVeg", "தக்காளி", "Tomato", "kg"),
            InventoryItemEntity("item4", "catVeg", "உருளைக் கிழங்கு", "Potato", "kg"),
            InventoryItemEntity("item5", "catVeg", "சின்ன வெங்காயம்", "Shallots", "kg"),
            InventoryItemEntity("item6", "catVeg", "மிளகாய்", "Chili", "kg"),
            InventoryItemEntity("item7", "catVeg", "இஞ்சி", "Ginger", "kg"),
            InventoryItemEntity("item8", "catVeg", "பூண்டு", "Garlic", "kg"),
            InventoryItemEntity("item9", "catSpice", "மஞ்சள் தூள்", "Turmeric Powder", "kg"),
            InventoryItemEntity("item10", "catSpice", "வரமிளகாய்", "Red Chili", "kg"),
            InventoryItemEntity("item11", "catSpice", "சீரகம்", "Cumin", "kg"),
            InventoryItemEntity("item12", "catSpice", "கடுகு", "Mustard", "kg"),
            InventoryItemEntity("item13", "catSpice", "மிளகு", "Pepper", "kg"),
            InventoryItemEntity("item14", "catSpice", "மிளகாய் தூள்", "Chili Powder", "kg"),
            InventoryItemEntity("item15", "catSpice", "மல்லித் தூள்", "Coriander Powder", "kg"),
            InventoryItemEntity("item16", "catGrain", "புழுங்கல் அரிசி", "Boiled Rice", "kg"),
            InventoryItemEntity("item17", "catGrain", "பச்சரிசி", "Raw Rice", "kg"),
            InventoryItemEntity("item18", "catGrain", "இட்லி அரிசி", "Idli Rice", "kg"),
            InventoryItemEntity("item19", "catGrain", "கோதுமை மாவு", "Wheat Flour", "kg"),
            InventoryItemEntity("item20", "catGrain", "மைதா மாவு", "Maida", "kg"),
            InventoryItemEntity("item21", "catGrain", "ரவை", "Rava", "kg"),
            InventoryItemEntity("item22", "catGrain", "சேமியா", "Vermicelli", "kg"),
            InventoryItemEntity("item23", "catPulse", "து. பருப்பு", "Toor Dal", "kg"),
            InventoryItemEntity("item24", "catPulse", "பாசிப்பருப்பு", "Moong Dal", "kg"),
            InventoryItemEntity("item25", "catPulse", "உளுந்து", "Urad Dal", "kg"),
            InventoryItemEntity("item26", "catPulse", "பொட்டுகடலை", "Roasted Gram", "kg"),
            InventoryItemEntity("item27", "catPulse", "முந்திரி பருப்பு", "Cashew Nut", "kg")
        )
        inventoryItemRepository.saveAll(defaultItems)
    }

    // ── Inventory Stock CRUD Endpoints ───────────────────────────────────────────

    @GetMapping("/stock")
    fun getAllStock(
        @CurrentUserId requesterId: String
    ): ResponseEntity<ApiResponse<List<InventoryStockEntity>>> {
        validateMessStaffAccess(requesterId)
        val stock = inventoryStockRepository.findAll()
        return ResponseEntity.ok(ApiResponse(success = true, data = stock))
    }

    @PostMapping("/stock")
    @Transactional
    fun createOrUpsertStock(
        @CurrentUserId requesterId: String,
        @Valid @RequestBody request: SaveStockRequest
    ): ResponseEntity<ApiResponse<InventoryStockEntity>> {
        validateMessStaffAccess(requesterId)

        if (request.quantity <= 0.0) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Quantity must be greater than zero")
            )
        }

        if (request.price < 0.0) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Price cannot be negative")
            )
        }

        val allowedUnits = setOf("kg", "g", "Nos", "Bag", "Ltr")
        if (request.unit !in allowedUnits) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Invalid unit '${request.unit}'. Allowed units: ${allowedUnits.joinToString()}")
            )
        }

        if (request.itemId != null && !inventoryItemRepository.existsById(request.itemId)) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Item ID '${request.itemId}' does not exist in catalog")
            )
        }

        val roundedQty = Math.round(request.quantity * 100.0) / 100.0
        val roundedPrice = Math.round(request.price * 100.0) / 100.0

        // Try to find existing stock item by itemId and unit, or customName and unit
        val existingStock = if (request.itemId != null) {
            inventoryStockRepository.findByItemIdAndUnit(request.itemId, request.unit)
        } else {
            inventoryStockRepository.findByCustomNameIgnoreCaseAndUnit(request.name, request.unit)
        }

        val stockToSave = if (existingStock.isPresent) {
            val stock = existingStock.get()
            stock.quantity = Math.round((stock.quantity + roundedQty) * 100.0) / 100.0
            stock.price = roundedPrice
            stock.calculateTotalValue()
            stock.updatedAt = LocalDateTime.now()
            stock
        } else {
            InventoryStockEntity(
                itemId = request.itemId,
                customName = if (request.itemId == null) request.name else null,
                quantity = roundedQty,
                unit = request.unit,
                price = roundedPrice,
                totalValue = Math.round(roundedQty * roundedPrice * 100.0) / 100.0,
                updatedAt = LocalDateTime.now()
            )
        }

        val saved = inventoryStockRepository.save(stockToSave)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Stock item updated successfully", data = saved))
    }

    @PostMapping("/stock/consume")
    @Transactional
    fun consumeStock(
        @CurrentUserId requesterId: String,
        @Valid @RequestBody request: ConsumeStockRequest
    ): ResponseEntity<ApiResponse<InventoryStockEntity>> {
        validateMessStaffAccess(requesterId)

        if (request.quantity <= 0.0) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Quantity must be greater than zero")
            )
        }

        val allowedUnits = setOf("kg", "g", "Nos", "Bag", "Ltr")
        if (request.unit !in allowedUnits) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Invalid unit '${request.unit}'. Allowed units: ${allowedUnits.joinToString()}")
            )
        }

        val existingStock = if (request.itemId != null) {
            inventoryStockRepository.findByItemIdAndUnit(request.itemId, request.unit)
        } else if (!request.name.isNullOrBlank()) {
            inventoryStockRepository.findByCustomNameIgnoreCaseAndUnit(request.name, request.unit)
        } else {
            java.util.Optional.empty()
        }

        if (existingStock.isEmpty) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Item not found in stock for unit '${request.unit}'")
            )
        }

        val stock = existingStock.get()
        val consumeQty = Math.round(request.quantity * 100.0) / 100.0
        if (stock.quantity < consumeQty) {
            return ResponseEntity.badRequest().body(
                ApiResponse(
                    success = false,
                    message = "Requested quantity ($consumeQty) exceeds available stock (${stock.quantity})"
                )
            )
        }

        stock.quantity = Math.round((stock.quantity - consumeQty) * 100.0) / 100.0
        stock.calculateTotalValue()
        stock.updatedAt = LocalDateTime.now()

        val saved = if (stock.quantity <= 0.0) {
            stock.quantity = 0.0
            stock.totalValue = 0.0
            inventoryStockRepository.delete(stock)
            stock
        } else {
            inventoryStockRepository.save(stock)
        }

        return ResponseEntity.ok(ApiResponse(success = true, message = "Stock consumed successfully", data = saved))
    }

    @PutMapping("/stock/{id}")
    @Transactional
    fun updateStock(
        @CurrentUserId requesterId: String,
        @PathVariable id: Long,
        @Valid @RequestBody request: SaveStockRequest
    ): ResponseEntity<ApiResponse<InventoryStockEntity>> {
        validateMessStaffAccess(requesterId)
        val stock = inventoryStockRepository.findById(id)
            .orElseThrow { ResourceNotFoundException("Inventory Stock", id.toString()) }

        if (request.itemId != null && !inventoryItemRepository.existsById(request.itemId)) {
            return ResponseEntity.badRequest().body(
                ApiResponse(success = false, message = "Item ID '${request.itemId}' does not exist in catalog")
            )
        }

        stock.itemId = request.itemId
        stock.customName = if (request.itemId == null) request.name else null
        stock.quantity = request.quantity
        stock.unit = request.unit
        stock.price = request.price
        stock.calculateTotalValue()
        stock.updatedAt = LocalDateTime.now()

        val updated = inventoryStockRepository.save(stock)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Stock item updated successfully", data = updated))
    }

    @DeleteMapping("/stock/{id}")
    @Transactional
    fun deleteStock(
        @CurrentUserId requesterId: String,
        @PathVariable id: Long
    ): ResponseEntity<ApiResponse<Long>> {
        validateMessStaffAccess(requesterId)
        if (!inventoryStockRepository.existsById(id)) {
            throw ResourceNotFoundException("Inventory Stock", id.toString())
        }
        inventoryStockRepository.deleteById(id)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Stock item deleted successfully", data = id))
    }
}

