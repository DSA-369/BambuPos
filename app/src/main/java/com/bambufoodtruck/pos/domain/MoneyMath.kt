package com.bambufoodtruck.pos.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

object MoneyMath {
    fun roundCents(value: Double): Double {
        if (!value.isFinite()) return 0.0
        val clean = if (abs(value) < 1e-9) 0.0 else value
        return BigDecimal.valueOf(clean)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun toCents(value: Double): Long {
        if (!value.isFinite()) return 0L
        val clean = if (abs(value) < 1e-9) 0.0 else value
        return BigDecimal.valueOf(clean)
            .setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2)
            .longValueExact()
    }

    fun fromCents(cents: Long): Double = cents / 100.0

    fun vesToUsdCents(vesAmount: Double, rateVES: Double): Long {
        val safeRate = if (rateVES > 0.0) rateVES else 1.0
        return toCents(vesAmount / safeRate)
    }
}