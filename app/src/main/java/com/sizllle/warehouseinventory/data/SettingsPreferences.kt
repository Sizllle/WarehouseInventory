package com.sizllle.warehouseinventory.data

import android.content.Context
import com.sizllle.warehouseinventory.model.Product
import java.util.Locale

class SettingsPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("warehouse_settings", Context.MODE_PRIVATE)

    fun getPriceMarkupPercent(): Double {
        val raw = prefs.getFloat(KEY_PRICE_MARKUP_PERCENT, 0f).toDouble()
        return if (raw.isFinite() && raw > 0.0) raw else 0.0
    }

    fun setPriceMarkupPercent(percent: Double) {
        val clean = if (percent.isFinite() && percent > 0.0) percent else 0.0
        prefs.edit().putFloat(KEY_PRICE_MARKUP_PERCENT, clean.toFloat()).apply()
    }

    fun isAutoUppercaseBoxCodeEnabled(): Boolean {
        return prefs.getBoolean(KEY_AUTO_UPPERCASE_BOX_CODE, true)
    }

    fun setAutoUppercaseBoxCodeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPPERCASE_BOX_CODE, enabled).apply()
    }

    fun isCountsDisplayEnabled(): Boolean {
        return prefs.getBoolean(KEY_SHOW_COUNTS, true)
    }

    fun setCountsDisplayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_COUNTS, enabled).apply()
    }

    companion object {
        private const val KEY_PRICE_MARKUP_PERCENT = "price_markup_percent"
        private const val KEY_AUTO_UPPERCASE_BOX_CODE = "auto_uppercase_box_code"
        private const val KEY_SHOW_COUNTS = "show_item_template_counts"

        fun applyMarkup(basePrice: Double?, markupPercent: Double): Double? {
            if (basePrice == null) return null
            if (!markupPercent.isFinite() || markupPercent <= 0.0) return basePrice
            return basePrice * (1.0 + markupPercent / 100.0)
        }

        fun formatPercent(percent: Double): String {
            if (!percent.isFinite() || percent <= 0.0) return "0"
            return if (percent % 1.0 == 0.0) {
                percent.toLong().toString()
            } else {
                String.format(Locale.getDefault(), "%.1f", percent)
            }
        }

        fun parsePercentOrNull(raw: String): Double? {
            val normalized = raw.trim().replace(',', '.').replace("%", "").trim()
            if (normalized.isEmpty()) return 0.0
            val parsed = normalized.toDoubleOrNull() ?: return null
            return if (parsed.isFinite() && parsed >= 0.0) parsed else null
        }

        fun formatWithMarkup(basePrice: Double?, markupPercent: Double): String {
            val effective = applyMarkup(basePrice, markupPercent) ?: return ""
            return Product.formatPrice(effective)
        }
    }
}