package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.data.entity.InventoryCatalogEntity
import com.barath.gceshostelserver.repository.InventoryCatalogRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/inventory")
class InventoryCatalogController(
    private val inventoryCatalogRepository: InventoryCatalogRepository
) {

    @GetMapping("/catalog")
    fun getCatalog(): ResponseEntity<String> {
        val catalog = inventoryCatalogRepository.findById("GLOBAL")
            .orElseGet {
                val defaultJson = """
                {
                  "categories": {
                    "catVeg": { "ta": "காய்கறிகள்", "en": "Vegetables" },
                    "catSpice": { "ta": "மசாலா பொருட்கள்", "en": "Spices" },
                    "catGrain": { "ta": "தானியங்கள் & மாவு", "en": "Grains & Flours" },
                    "catPulse": { "ta": "பருப்பு வகைகள்", "en": "Pulses" }
                  },
                  "items": [
                    { "id": "item1", "categoryKey": "catVeg", "ta": "கத்தரிக்காய்", "en": "Brinjal" },
                    { "id": "item2", "categoryKey": "catVeg", "ta": "பெரிய வெங்காயம்", "en": "Onion" },
                    { "id": "item3", "categoryKey": "catVeg", "ta": "தக்காளி", "en": "Tomato" },
                    { "id": "item4", "categoryKey": "catVeg", "ta": "உருளைக் கிழங்கு", "en": "Potato" },
                    { "id": "item5", "categoryKey": "catVeg", "ta": "சின்ன வெங்காயம்", "en": "Shallots" },
                    { "id": "item6", "categoryKey": "catVeg", "ta": "மிளகாய்", "en": "Chili" },
                    { "id": "item7", "categoryKey": "catVeg", "ta": "இஞ்சி", "en": "Ginger" },
                    { "id": "item8", "categoryKey": "catVeg", "ta": "பூண்டு", "en": "Garlic" },
                    { "id": "item9", "categoryKey": "catSpice", "ta": "மஞ்சள் தூள்", "en": "Turmeric Powder" },
                    { "id": "item10", "categoryKey": "catSpice", "ta": "வரமிளகாய்", "en": "Red Chili" },
                    { "id": "item11", "categoryKey": "catSpice", "ta": "சீரகம்", "en": "Cumin" },
                    { "id": "item12", "categoryKey": "catSpice", "ta": "கடுகு", "en": "Mustard" },
                    { "id": "item13", "categoryKey": "catSpice", "ta": "மிளகு", "en": "Pepper" },
                    { "id": "item14", "categoryKey": "catSpice", "ta": "மிளகாய் தூள்", "en": "Chili Powder" },
                    { "id": "item15", "categoryKey": "catSpice", "ta": "மல்லித் தூள்", "en": "Coriander Powder" },
                    { "id": "item16", "categoryKey": "catGrain", "ta": "புழுங்கல் அரிசி", "en": "Boiled Rice" },
                    { "id": "item17", "categoryKey": "catGrain", "ta": "பச்சரிசி", "en": "Raw Rice" },
                    { "id": "item18", "categoryKey": "catGrain", "ta": "இட்லி அரிசி", "en": "Idli Rice" },
                    { "id": "item19", "categoryKey": "catGrain", "ta": "கோதுமை மாவு", "en": "Wheat Flour" },
                    { "id": "item20", "categoryKey": "catGrain", "ta": "மைதா மாவு", "en": "Maida" },
                    { "id": "item21", "categoryKey": "catGrain", "ta": "ரவை", "en": "Rava" },
                    { "id": "item22", "categoryKey": "catGrain", "ta": "சேமியா", "en": "Vermicelli" },
                    { "id": "item23", "categoryKey": "catPulse", "ta": "து. பருப்பு", "en": "Toor Dal" },
                    { "id": "item24", "categoryKey": "catPulse", "ta": "பாசிப்பருப்பு", "en": "Moong Dal" },
                    { "id": "item25", "categoryKey": "catPulse", "ta": "உளுந்து", "en": "Urad Dal" },
                    { "id": "item26", "categoryKey": "catPulse", "ta": "பொட்டுகடலை", "en": "Roasted Gram" },
                    { "id": "item27", "categoryKey": "catPulse", "ta": "முந்திரி பருப்பு", "en": "Cashew Nut" }
                  ]
                }
                """.trimIndent()
                val defaultEntity = InventoryCatalogEntity("GLOBAL", defaultJson)
                inventoryCatalogRepository.save(defaultEntity)
            }
        return ResponseEntity.ok()
            .header("Content-Type", "application/json")
            .body(catalog.catalogJson)
    }

    @PostMapping("/catalog")
    fun saveCatalog(@RequestBody catalogJson: String): ResponseEntity<Map<String, Any>> {
        val entity = inventoryCatalogRepository.findById("GLOBAL")
            .orElse(InventoryCatalogEntity("GLOBAL"))
        entity.catalogJson = catalogJson
        inventoryCatalogRepository.save(entity)
        return ResponseEntity.ok(mapOf("success" to true, "message" to "Catalog updated successfully"))
    }
}
