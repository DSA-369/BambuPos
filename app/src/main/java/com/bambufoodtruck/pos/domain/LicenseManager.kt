package com.bambufoodtruck.pos.domain

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Planes comerciales de suscripción de Bambú P.O.S.
 */
enum class LicensePlan(
    val code: String,
    val shortCode: String,
    val displayName: String,
    val durationDays: Int,
    val requiresDeviceBinding: Boolean
) {
    TRIAL_7(
        code = "TRIAL_7",
        shortCode = "TR7",
        displayName = "Demo Inicial Automática (7 días)",
        durationDays = 7,
        requiresDeviceBinding = true
    ),
    DEMO_15(
        code = "DEMO_15",
        shortCode = "D15",
        displayName = "Demo Patrocinada (15 días)",
        durationDays = 15,
        requiresDeviceBinding = true
    ),
    MENSUAL(
        code = "MENSUAL",
        shortCode = "MEN",
        displayName = "Plan Mensual (30 días)",
        durationDays = 30,
        requiresDeviceBinding = false
    ),
    TRIMESTRAL(
        code = "TRIMESTRAL",
        shortCode = "TRI",
        displayName = "Plan Trimestral Promo (90 días)",
        durationDays = 90,
        requiresDeviceBinding = false
    ),
    ANUAL(
        code = "ANUAL",
        shortCode = "ANU",
        displayName = "Plan Anual (365 días)",
        durationDays = 365,
        requiresDeviceBinding = false
    ),
    MASTER(
        code = "MASTER",
        shortCode = "MST",
        displayName = "Licencia MASTER (Control Total)",
        durationDays = 36500,
        requiresDeviceBinding = false
    );

    companion object {
        fun fromShortCode(code: String?): LicensePlan? {
            return entries.firstOrNull { it.shortCode.equals(code?.trim(), ignoreCase = true) }
        }

        /** Planes que el desarrollador puede emitir desde el Generador Maestro */
        fun issuablePlans(): List<LicensePlan> = listOf(
            DEMO_15,
            MENSUAL,
            TRIMESTRAL,
            ANUAL,
            MASTER
        )
    }
}

/**
 * Estados de vigencia del contrato.
 */
enum class LicenseStatus {
    ACTIVE,         // Vigente (> 3 días restantes)
    EXPIRING_SOON,  // Alerta preventiva (0 a 3 días restantes)
    GRACE_PERIOD,   // Vencida dentro de los 5 días de gracia (permite seguir operando con aviso)
    SOFT_LOCKED     // Más de 5 días vencida (bloquea nuevas ventas, mantiene consultas y respaldos)
}

/**
 * Información detallada de la licencia activa en el terminal.
 */
data class LicenseInfo(
    val licenseKey: String = "",
    val plan: LicensePlan = LicensePlan.TRIAL_7,
    val edition: VerticalEdition = VerticalEdition.RETAIL,
    val expirationDateStr: String = "",
    val formattedExpiration: String = "",
    val status: LicenseStatus = LicenseStatus.ACTIVE,
    val daysRemaining: Int = 7,
    val graceDaysLeft: Int = 5,
    val isTrialFallback: Boolean = true,
    val isMaster: Boolean = false,
    val clockTampered: Boolean = false
)

/**
 * Motor Offline-First de generación y validación criptográfica (SHA-256) de licencias.
 * Formato de clave: BAMBU-[EDICION]-[PLAN]-[YYYYMMDD]-[FIRMA8]
 */
object LicenseManager {

    const val GRACE_PERIOD_DAYS = 5
    const val INITIAL_AUTO_TRIAL_DAYS = 7
    const val MASTER_DEV_PIN = "bambumaster2026"
    private const val INTERNAL_SECRET_SALT = "BAMBU_POS_VE_2026_CORE_SIGN_KEY_V2"

    @SuppressLint("HardwareIds")
    fun getDeviceFingerprint(context: Context): String {
        val rawAndroidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ).orEmpty().ifBlank { "UNKNOWN_DEVICE" }

        val digest = MessageDigest.getInstance("SHA-256")
            .digest("DEV|$rawAndroidId|$INTERNAL_SECRET_SALT".toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02X".format(it) }
    }

    fun editionShortCode(edition: VerticalEdition, isMaster: Boolean = false): String {
        if (isMaster) return "ALL"
        return when (edition) {
            VerticalEdition.RETAIL -> "RET"
            VerticalEdition.AUTOMOTRIZ -> "AUT"
            VerticalEdition.PET_VET -> "PET"
        }
    }

    fun editionFromShortCode(code: String?): VerticalEdition? = when (code?.trim()?.uppercase(Locale.US)) {
        "RET", "ALL" -> VerticalEdition.RETAIL
        "AUT" -> VerticalEdition.AUTOMOTRIZ
        "PET" -> VerticalEdition.PET_VET
        else -> null
    }

    fun normalizeTaxId(taxId: String?): String {
        return taxId.orEmpty()
            .uppercase(Locale.US)
            .replace("-", "")
            .replace(" ", "")
            .trim()
    }

    fun normalizeDeviceId(deviceId: String?): String {
        return deviceId.orEmpty()
            .uppercase(Locale.US)
            .replace("-", "")
            .replace(" ", "")
            .trim()
    }

    fun calculateExpirationDate(daysFromNow: Int, nowMillis: Long = System.currentTimeMillis()): String {
        if (daysFromNow >= 36500) return "99991231"
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, daysFromNow)
        }
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
        return fmt.format(cal.time)
    }

    fun formatDisplayDate(yyyyMMdd: String): String {
        if (yyyyMMdd == "99991231") return "Sin Vencimiento (Master)"
        return if (yyyyMMdd.length == 8) {
            "${yyyyMMdd.substring(6, 8)}/${yyyyMMdd.substring(4, 6)}/${yyyyMMdd.substring(0, 4)}"
        } else {
            yyyyMMdd
        }
    }

    /**
     * Genera una licencia firmada con SHA-256:
     * - MASTER: acceso total multi-edición sin vencimiento.
     * - DEMO_15: amarrada a RIF + ID único del dispositivo Android.
     * - MENSUAL / TRIMESTRAL / ANUAL: amarrada al RIF del comercio + Edición contratada.
     */
    fun generateLicenseKey(
        edition: VerticalEdition,
        plan: LicensePlan,
        taxId: String,
        deviceId: String,
        expirationDateStr: String
    ): String {
        val isMaster = plan == LicensePlan.MASTER
        val edCode = editionShortCode(edition, isMaster)
        val plCode = plan.shortCode
        val cleanDate = if (isMaster) "99991231" else expirationDateStr.trim()
        val sig = computeSignature(edCode, plCode, cleanDate, taxId, deviceId)
        return "BAMBU-$edCode-$plCode-$cleanDate-$sig"
    }

    private fun computeSignature(
        editionShort: String,
        planShort: String,
        expirationDateStr: String,
        taxId: String,
        deviceId: String
    ): String {
        val cleanTax = normalizeTaxId(taxId).ifBlank { "GENERIC" }
        val cleanDev = normalizeDeviceId(deviceId).ifBlank { "ANYDEV" }

        val rawPayload = when (planShort) {
            LicensePlan.MASTER.shortCode -> "MASTER|ALL|$expirationDateStr|$INTERNAL_SECRET_SALT"
            LicensePlan.DEMO_15.shortCode -> "$editionShort|$planShort|$expirationDateStr|$cleanTax|$cleanDev|$INTERNAL_SECRET_SALT"
            else -> "$editionShort|$planShort|$expirationDateStr|$cleanTax|$INTERNAL_SECRET_SALT"
        }

        val digest = MessageDigest.getInstance("SHA-256").digest(rawPayload.toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02X".format(it) }
    }

    /**
     * Valida estructura, firma criptográfica, RIF/Dispositivo y vigencia de una clave.
     */
    fun validateAndParse(
        rawKey: String,
        currentTaxId: String,
        currentDeviceId: String,
        effectiveNowMillis: Long = System.currentTimeMillis(),
        clockTampered: Boolean = false
    ): Result<LicenseInfo> {
        val cleaned = rawKey.trim().uppercase(Locale.US)
        val parts = cleaned.split("-")
        if (parts.size != 5 || parts[0] != "BAMBU") {
            return Result.failure(IllegalArgumentException("Formato inválido. Debe ser BAMBU-XXX-XXX-YYYYMMDD-XXXXXXXX"))
        }

        val edCode = parts[1]
        val plan = LicensePlan.fromShortCode(parts[2])
            ?: return Result.failure(IllegalArgumentException("Plan desconocido (${parts[2]})"))
        val edition = editionFromShortCode(edCode)
            ?: return Result.failure(IllegalArgumentException("Edición desconocida (${parts[1]})"))
        val dateStr = parts[3]
        val providedSig = parts[4]
        val isMaster = plan == LicensePlan.MASTER || edCode == "ALL"

        val expMillis = parseDateToMidnightMillis(dateStr)
            ?: return Result.failure(IllegalArgumentException("Fecha inválida ($dateStr)"))

        val expectedSig = computeSignature(
            editionShort = edCode,
            planShort = plan.shortCode,
            expirationDateStr = dateStr,
            taxId = currentTaxId,
            deviceId = currentDeviceId
        )

        if (providedSig != expectedSig) {
            val detail = when (plan) {
                LicensePlan.DEMO_15 -> "Esta Demo de 15 días no coincide con el RIF ($currentTaxId) o con el ID de este equipo ($currentDeviceId)."
                LicensePlan.MASTER -> "Firma de Licencia Master inválida."
                else -> "Esta licencia no corresponde al RIF configurado ($currentTaxId)."
            }
            return Result.failure(IllegalArgumentException(detail))
        }

        if (isMaster) {
            return Result.success(
                LicenseInfo(
                    licenseKey = cleaned,
                    plan = LicensePlan.MASTER,
                    edition = edition,
                    expirationDateStr = dateStr,
                    formattedExpiration = formatDisplayDate(dateStr),
                    status = LicenseStatus.ACTIVE,
                    daysRemaining = 9999,
                    graceDaysLeft = GRACE_PERIOD_DAYS,
                    isTrialFallback = false,
                    isMaster = true,
                    clockTampered = false
                )
            )
        }

        val info = buildStatusFromExpiration(
            licenseKey = cleaned,
            plan = plan,
            edition = edition,
            expirationDateStr = dateStr,
            expMidnightMillis = expMillis,
            effectiveNowMillis = effectiveNowMillis,
            isTrialFallback = false,
            clockTampered = clockTampered
        )
        return Result.success(info)
    }

    /**
     * Evalúa el estado actual de la licencia guardada o calcula la Demo inicial automática de 7 días en Retail.
     */
    fun evaluateStoredLicense(
        storedKey: String?,
        trialStartMillis: Long,
        currentTaxId: String,
        currentDeviceId: String,
        effectiveNowMillis: Long = System.currentTimeMillis(),
        clockTampered: Boolean = false
    ): LicenseInfo {
        if (!storedKey.isNullOrBlank()) {
            val parsed = validateAndParse(
                rawKey = storedKey,
                currentTaxId = currentTaxId,
                currentDeviceId = currentDeviceId,
                effectiveNowMillis = effectiveNowMillis,
                clockTampered = clockTampered
            )
            if (parsed.isSuccess) {
                return parsed.getOrThrow()
            }
        }

        // Si no hay clave válida, opera bajo la Demo inicial automática de 7 días exclusivamente en Retail
        val startCal = Calendar.getInstance().apply {
            timeInMillis = if (trialStartMillis > 0L) trialStartMillis else effectiveNowMillis
            add(Calendar.DAY_OF_YEAR, INITIAL_AUTO_TRIAL_DAYS)
        }
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
        val trialExpStr = fmt.format(startCal.time)
        val trialExpMidnight = parseDateToMidnightMillis(trialExpStr) ?: effectiveNowMillis

        return buildStatusFromExpiration(
            licenseKey = "",
            plan = LicensePlan.TRIAL_7,
            edition = VerticalEdition.RETAIL,
            expirationDateStr = trialExpStr,
            expMidnightMillis = trialExpMidnight,
            effectiveNowMillis = effectiveNowMillis,
            isTrialFallback = true,
            clockTampered = clockTampered
        )
    }

    private fun buildStatusFromExpiration(
        licenseKey: String,
        plan: LicensePlan,
        edition: VerticalEdition,
        expirationDateStr: String,
        expMidnightMillis: Long,
        effectiveNowMillis: Long,
        isTrialFallback: Boolean,
        clockTampered: Boolean
    ): LicenseInfo {
        val nowMidnight = toMidnightMillis(effectiveNowMillis)
        val diffDays = ((expMidnightMillis - nowMidnight) / (24.0 * 60.0 * 60.0 * 1000.0)).roundToInt()

        val status: LicenseStatus
        val graceLeft: Int

        when {
            diffDays > 3 -> {
                status = LicenseStatus.ACTIVE
                graceLeft = GRACE_PERIOD_DAYS
            }
            diffDays >= 0 -> {
                status = LicenseStatus.EXPIRING_SOON
                graceLeft = GRACE_PERIOD_DAYS
            }
            diffDays >= -GRACE_PERIOD_DAYS -> {
                status = LicenseStatus.GRACE_PERIOD
                graceLeft = (GRACE_PERIOD_DAYS + diffDays).coerceAtLeast(0)
            }
            else -> {
                status = LicenseStatus.SOFT_LOCKED
                graceLeft = 0
            }
        }

        return LicenseInfo(
            licenseKey = licenseKey,
            plan = plan,
            edition = edition,
            expirationDateStr = expirationDateStr,
            formattedExpiration = formatDisplayDate(expirationDateStr),
            status = status,
            daysRemaining = diffDays,
            graceDaysLeft = graceLeft,
            isTrialFallback = isTrialFallback,
            isMaster = false,
            clockTampered = clockTampered
        )
    }

    private fun parseDateToMidnightMillis(yyyyMMdd: String): Long? {
        if (yyyyMMdd.length != 8 || !yyyyMMdd.all { it.isDigit() }) return null
        return try {
            val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { isLenient = false }
            val date = fmt.parse(yyyyMMdd) ?: return null
            toMidnightMillis(date.time)
        } catch (_: Exception) {
            null
        }
    }

    private fun toMidnightMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}