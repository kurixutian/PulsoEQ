package com.kurixutian.pulso.data

import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqFilterType

data class AutoEqCatalogEntry(
    val id: String,
    val name: String,
    val category: String,
    val preampDb: Float,
    val bands: List<PeqBand>
)

/**
 * Offline curated AutoEQ starter catalog with fast case-insensitive search.
 * Zero network dependencies; users can apply directly or import custom `.txt` files.
 */
object AutoEqCatalog {
    val entries: List<AutoEqCatalogEntry> = listOf(
        entry("harman_oe_2018", "Harman Over-Ear 2018", "Target", -4.0f,
            b(PeqFilterType.LSC, 105f, 4.0f, 0.71f), b(PeqFilterType.PK, 200f, -1.5f, 1.0f),
            b(PeqFilterType.PK, 3000f, 2.5f, 1.4f), b(PeqFilterType.HSC, 8000f, -1.5f, 0.71f)),
        entry("harman_ie_2019", "Harman IE 2019", "Target", -4.5f,
            b(PeqFilterType.LSC, 105f, 4.5f, 0.71f), b(PeqFilterType.PK, 3200f, 3.0f, 1.5f),
            b(PeqFilterType.PK, 6000f, -1.5f, 2.0f)),
        entry("sony_xm5", "Sony WH-1000XM5", "Bluetooth", -3.2f,
            b(PeqFilterType.LSC, 90f, -2.5f, 0.71f), b(PeqFilterType.PK, 220f, -3.0f, 1.1f),
            b(PeqFilterType.PK, 2800f, 3.2f, 1.8f), b(PeqFilterType.HSC, 9500f, 2.0f, 0.71f)),
        entry("sony_xm4", "Sony WH-1000XM4", "Bluetooth", -3.8f,
            b(PeqFilterType.LSC, 100f, -3.5f, 0.71f), b(PeqFilterType.PK, 250f, -3.2f, 1.2f),
            b(PeqFilterType.PK, 3100f, 3.8f, 1.7f), b(PeqFilterType.HSC, 8500f, 2.2f, 0.71f)),
        entry("airpods_pro_2", "Apple AirPods Pro 2", "TWS", -2.5f,
            b(PeqFilterType.PK, 160f, -1.5f, 1.2f), b(PeqFilterType.PK, 2600f, 2.0f, 1.8f),
            b(PeqFilterType.HSC, 9000f, 2.5f, 0.71f)),
        entry("galaxy_buds2_pro", "Samsung Galaxy Buds2 Pro", "TWS", -2.0f,
            b(PeqFilterType.LSC, 90f, -1.5f, 0.71f), b(PeqFilterType.PK, 6500f, -2.0f, 2.8f),
            b(PeqFilterType.HSC, 11000f, 1.5f, 0.71f)),
        entry("moondrop_chu2", "Moondrop Chu II", "IEM", -2.2f,
            b(PeqFilterType.LSC, 85f, -1.2f, 0.71f), b(PeqFilterType.PK, 1800f, 1.6f, 1.5f),
            b(PeqFilterType.PK, 5500f, -1.8f, 2.5f), b(PeqFilterType.HSC, 10000f, 1.2f, 0.71f)),
        entry("moondrop_aria", "Moondrop Aria", "IEM", -2.6f,
            b(PeqFilterType.LSC, 105f, 1.5f, 0.71f), b(PeqFilterType.PK, 1600f, 1.8f, 1.8f),
            b(PeqFilterType.PK, 4200f, -2.0f, 2.2f), b(PeqFilterType.HSC, 11000f, 2.2f, 0.71f)),
        entry("moondrop_blessing3", "Moondrop Blessing 3", "IEM", -3.0f,
            b(PeqFilterType.LSC, 95f, 3.0f, 0.71f), b(PeqFilterType.PK, 250f, -1.0f, 1.4f),
            b(PeqFilterType.PK, 5800f, -1.5f, 2.4f)),
        entry("truthear_hexa", "Truthear Hexa", "IEM", -2.8f,
            b(PeqFilterType.LSC, 95f, 2.8f, 0.71f), b(PeqFilterType.PK, 2400f, -1.2f, 1.8f),
            b(PeqFilterType.HSC, 9500f, 1.4f, 0.71f)),
        entry("truthear_zero_red", "Truthear Zero:RED", "IEM", -2.0f,
            b(PeqFilterType.LSC, 80f, 1.8f, 0.71f), b(PeqFilterType.PK, 3000f, 1.2f, 2.0f),
            b(PeqFilterType.HSC, 10000f, 1.5f, 0.71f)),
        entry("salnotes_zero", "7Hz Salnotes Zero", "IEM", -3.0f,
            b(PeqFilterType.LSC, 100f, 3.0f, 0.71f), b(PeqFilterType.PK, 2600f, -1.5f, 2.2f),
            b(PeqFilterType.PK, 6200f, -1.8f, 3.0f)),
        entry("tangzu_waner", "Tangzu Wan'er SG", "IEM", -2.4f,
            b(PeqFilterType.LSC, 85f, 1.2f, 0.71f), b(PeqFilterType.PK, 280f, -1.4f, 1.3f),
            b(PeqFilterType.PK, 3500f, 1.6f, 2.0f), b(PeqFilterType.HSC, 9500f, 2.0f, 0.71f)),
        entry("kz_zsn_pro", "KZ ZSN Pro", "IEM", -3.5f,
            b(PeqFilterType.LSC, 105f, -2.5f, 0.71f), b(PeqFilterType.PK, 420f, 2.5f, 1.1f),
            b(PeqFilterType.PK, 4800f, -4.5f, 2.2f), b(PeqFilterType.PK, 8500f, -3.5f, 3.0f)),
        entry("sennheiser_hd600", "Sennheiser HD 600", "Open-Back", -5.5f,
            b(PeqFilterType.LSC, 105f, 5.5f, 0.71f), b(PeqFilterType.PK, 3200f, -2.0f, 2.0f),
            b(PeqFilterType.HSC, 10000f, 1.5f, 0.71f)),
        entry("sennheiser_hd650", "Sennheiser HD 650", "Open-Back", -5.0f,
            b(PeqFilterType.LSC, 105f, 5.0f, 0.71f), b(PeqFilterType.PK, 250f, -1.8f, 1.0f),
            b(PeqFilterType.PK, 3500f, 1.5f, 1.8f), b(PeqFilterType.HSC, 9500f, 2.2f, 0.71f)),
        entry("ath_m50x", "Audio-Technica ATH-M50x", "Closed-Back", -3.5f,
            b(PeqFilterType.LSC, 100f, -2.5f, 0.71f), b(PeqFilterType.PK, 200f, -2.2f, 1.3f),
            b(PeqFilterType.PK, 1600f, 2.8f, 1.6f), b(PeqFilterType.PK, 4800f, -2.8f, 3.0f)),
        entry("koss_porta_pro", "Koss Porta Pro", "On-Ear", -4.0f,
            b(PeqFilterType.PK, 120f, -3.5f, 0.9f), b(PeqFilterType.PK, 2400f, 2.2f, 1.6f),
            b(PeqFilterType.PK, 4500f, 3.8f, 1.4f), b(PeqFilterType.HSC, 10000f, 3.0f, 0.71f)),
        entry("beyer_dt770", "Beyerdynamic DT 770 Pro", "Closed-Back", -4.2f,
            b(PeqFilterType.PK, 180f, -2.0f, 1.3f), b(PeqFilterType.PK, 3800f, 3.5f, 1.8f),
            b(PeqFilterType.PK, 8500f, -5.0f, 3.2f)),
        entry("beyer_dt990", "Beyerdynamic DT 990 Pro", "Open-Back", -4.5f,
            b(PeqFilterType.LSC, 105f, 3.0f, 0.71f), b(PeqFilterType.PK, 200f, -2.5f, 1.0f),
            b(PeqFilterType.PK, 8200f, -6.0f, 2.8f)),
        entry("hifiman_sundara", "HiFiMAN Sundara", "Planar", -4.5f,
            b(PeqFilterType.LSC, 105f, 4.5f, 0.71f), b(PeqFilterType.PK, 2000f, 1.8f, 1.6f),
            b(PeqFilterType.PK, 6200f, -1.8f, 2.8f)),
        entry("sennheiser_ie200", "Sennheiser IE 200", "IEM", -2.5f,
            b(PeqFilterType.LSC, 100f, 2.5f, 0.71f), b(PeqFilterType.PK, 3000f, 1.5f, 2.0f),
            b(PeqFilterType.PK, 6000f, -2.0f, 2.8f)),
        entry("sony_wf_xm5", "Sony WF-1000XM5", "TWS", -2.8f,
            b(PeqFilterType.LSC, 90f, -2.0f, 0.71f), b(PeqFilterType.PK, 240f, -2.2f, 1.2f),
            b(PeqFilterType.PK, 3000f, 2.6f, 1.7f), b(PeqFilterType.HSC, 9000f, 1.8f, 0.71f)),
        entry("pixel_buds_pro", "Google Pixel Buds Pro", "TWS", -2.5f,
            b(PeqFilterType.LSC, 95f, -1.8f, 0.71f), b(PeqFilterType.PK, 2200f, 2.2f, 1.5f),
            b(PeqFilterType.HSC, 8000f, 2.0f, 0.71f)),
        entry("studio_ref_flat", "Studio Reference Flat", "Reference", 0f,
            b(PeqFilterType.PK, 1000f, 0f, 1.41f))
    )

    fun search(query: String): List<AutoEqCatalogEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return entries
        return entries.filter {
            it.name.lowercase().contains(q) || it.category.lowercase().contains(q)
        }
    }

    private fun entry(
        id: String,
        name: String,
        category: String,
        preampDb: Float,
        vararg bands: PeqBand
    ) = AutoEqCatalogEntry(id, name, category, preampDb, bands.toList())

    private fun b(type: PeqFilterType, freq: Float, gain: Float, q: Float) =
        PeqBand(enabled = true, type = type, frequencyHz = freq, gainDb = gain, q = q)
}
