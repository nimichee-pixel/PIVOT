package com.example.domain

import android.net.Uri
import com.example.data.model.FloorPlanScan
import com.example.data.model.Retailer
import kotlin.math.ceil

data class CatalogMaterialTemplate(
    val name: String,
    val category: String,
    val unit: String,
    val defaultQty: Double,
    val amazonEst: Double,
    val ebayEst: Double,
    val homeDepotEst: Double,
    val lowesEst: Double
)

object RetailerCatalog {

    val starterCatalog: List<CatalogMaterialTemplate> = listOf(
        CatalogMaterialTemplate("Waterproof LVP Flooring (Oak)", "Flooring", "sq ft", 1000.0, 3.39, 3.15, 2.89, 2.98),
        CatalogMaterialTemplate("Interior Paint - Eggshell (5 Gal)", "Paint", "buckets", 4.0, 179.0, 168.0, 158.0, 162.0),
        CatalogMaterialTemplate("1/2 in. Drywall Sheet (4x8)", "Drywall", "sheets", 30.0, 19.50, 18.25, 14.98, 15.28),
        CatalogMaterialTemplate("2x4x8 Kiln-Dried Stud", "Lumber", "pieces", 60.0, 5.95, 5.50, 3.68, 3.75),
        CatalogMaterialTemplate("Primed MDF Baseboard 5-1/4 in.", "Trim", "ln ft", 350.0, 2.45, 2.20, 1.79, 1.85),
        CatalogMaterialTemplate("6 in. LED Recessed Retrofit (12-Pk)", "Electrical", "packs", 3.0, 68.0, 62.0, 74.0, 72.0),
        CatalogMaterialTemplate("36 in. Shaker Bathroom Vanity", "Fixtures", "each", 2.0, 489.0, 445.0, 529.0, 519.0),
        CatalogMaterialTemplate("Matte Black Kitchen Pull-Down Faucet", "Plumbing", "each", 1.0, 89.0, 79.0, 129.0, 119.0),
        CatalogMaterialTemplate("Shaker Interior Prehung Door (30 in.)", "Doors", "each", 6.0, 215.0, 198.0, 179.0, 184.0),
        CatalogMaterialTemplate("Quartz Countertop Prefab Slab", "Kitchen", "slabs", 2.0, 690.0, 640.0, 595.0, 615.0)
    )

    fun buildRetailerSearchUrl(retailer: Retailer, query: String): String {
        val encoded = Uri.encode(query.trim())
        return when (retailer) {
            Retailer.AMAZON -> "https://www.amazon.com/s?k=$encoded"
            Retailer.EBAY -> "https://www.ebay.com/sch/i.html?_nkw=$encoded"
            Retailer.HOME_DEPOT -> "https://www.homedepot.com/s/$encoded"
            Retailer.LOWES -> "https://www.lowes.com/search?searchTerm=$encoded"
            Retailer.ESTIMATE -> "https://www.google.com/search?q=$encoded+building+materials"
        }
    }

    /**
     * Generates a floor-plan-derived material takeoff from scanned room square footage,
     * wall area, and perimeter linear feet.
     */
    fun generateTakeoffFromFloorPlan(plan: FloorPlanScan): List<CatalogMaterialTemplate> {
        val floorWithWaste = ceil(plan.totalSqft * 1.10).coerceAtLeast(10.0)
        val paintGallons = ceil(plan.wallSqft / 350.0).coerceAtLeast(1.0)
        val baseboardLnFt = ceil(plan.perimeterFt * 1.08).coerceAtLeast(10.0)
        val drywallSheets = ceil(plan.wallSqft / 32.0 * 0.35).coerceAtLeast(4.0) // ~35% patch/replace factor

        return listOf(
            CatalogMaterialTemplate(
                name = "${plan.name} LVP Flooring (+10% waste)",
                category = "Flooring",
                unit = "sq ft",
                defaultQty = floorWithWaste,
                amazonEst = 3.39,
                ebayEst = 3.15,
                homeDepotEst = 2.89,
                lowesEst = 2.98
            ),
            CatalogMaterialTemplate(
                name = "${plan.name} Interior Wall Paint (2 coats)",
                category = "Paint",
                unit = "gal",
                defaultQty = paintGallons * 2,
                amazonEst = 44.0,
                ebayEst = 41.0,
                homeDepotEst = 38.98,
                lowesEst = 39.98
            ),
            CatalogMaterialTemplate(
                name = "${plan.name} Primed Baseboard Trim",
                category = "Trim",
                unit = "ln ft",
                defaultQty = baseboardLnFt,
                amazonEst = 2.45,
                ebayEst = 2.20,
                homeDepotEst = 1.79,
                lowesEst = 1.85
            ),
            CatalogMaterialTemplate(
                name = "${plan.name} Drywall Patch & Wall Sheets",
                category = "Drywall",
                unit = "sheets",
                defaultQty = drywallSheets,
                amazonEst = 19.50,
                ebayEst = 18.25,
                homeDepotEst = 14.98,
                lowesEst = 15.28
            )
        )
    }
}
