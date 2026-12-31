package com.bambufoodtruck.pos.domain

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

enum class TechnicalProfileType(val code: String, val label: String) {
    NONE("NONE", "Sin ficha"),
    VEHICLE("VEHICLE", "Vehículo / Moto"),
    PET("PET", "Mascota");

    companion object {
        fun fromCode(code: String?): TechnicalProfileType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: NONE
    }
}

/**
 * Ficha técnica automotriz inspirada en CERG Suite (taller y autolavado).
 */
data class VehicleProfile(
    // Identificación del vehículo (campos fijos)
    val plate: String = "",
    val brand: String = "",
    val model: String = "",
    val year: String = "",
    val color: String = "",
    val bodyType: String = "Sedán",
    val vin: String = "",
    val fuelType: String = "Gasolina",
    // Estado de recepción (última visita)
    val mileageKm: String = "",
    val fuelLevelPercent: Int = 50,
    val belongings: String = "",
    val damageNotes: String = "",
    val damageMarksJson: String = "[]",
    // Servicio y alertas preventivas (última visita)
    val serviceType: String = "",
    val nextServiceDate: String = "",
    val nextServiceKm: String = "",
    val notes: String = ""
) {
    val normalizedKey: String
        get() = plate.trim().uppercase(Locale.US)

    val displayTitle: String
        get() {
            val brandModel = listOf(brand.trim(), model.trim())
                .filter { it.isNotBlank() }
                .joinToString(" ")
            return listOf(normalizedKey, brandModel)
                .filter { it.isNotBlank() }
                .joinToString(" - ")
                .ifBlank { "Vehículo sin placa" }
        }
}

/**
 * Ficha técnica de mascotas inspirada en Gespet (Grooming + Clínica Veterinaria opcional).
 */
data class PetProfile(
    // Perfil físico (fijos, salvo weightKg y age)
    val petName: String = "",
    val species: String = "Canino",
    val breed: String = "",
    val sex: String = "",
    val sizeCategory: String = "",
    val weightKg: String = "",
    val color: String = "",
    val coatType: String = "",
    val birthDate: String = "",
    val age: String = "", // Editable solo cuando birthDate está vacía o no se conoce
    val profilePhotoUri: String = "", // Foto de perfil fija (separada de referencePhotoUri C2)
    // Preferencias estéticas (última visita)
    val haircutStyle: String = "",
    val bladeNumber: String = "",
    val shampooType: String = "",
    val referencePhotoUri: String = "", // Preparado para galería de visitas en C2
    // Comportamiento y alertas permanentes (fijos)
    val sociabilityLevel: String = "Sociable",
    val specificFears: String = "",
    val requiresMuzzleOrSpecialHandling: Boolean = false,
    val aestheticHealthAlerts: String = "",
    // Módulo opcional de Clínica Veterinaria (PosModule.VET_CLINIC)
    val reproductiveStatus: String = "",
    val microchipNumber: String = "",
    val vaccinesSummary: String = "",
    val dewormingSummary: String = "",
    val nextSanitaryAlertDate: String = "",
    val soapReason: String = "",
    val soapVitals: String = "",
    val soapDiagnosis: String = "",
    val soapTreatmentPlan: String = "",
    // Observaciones de la última atención
    val notes: String = ""
) {
    val normalizedKey: String
        get() = petName.trim().uppercase(Locale.US)

    val displayTitle: String
        get() {
            val speciesBreed = listOf(species.trim(), breed.trim())
                .filter { it.isNotBlank() }
                .joinToString(" ")
            return listOf(petName.trim(), speciesBreed)
                .filter { it.isNotBlank() }
                .joinToString(" - ")
                .ifBlank { "Mascota sin nombre" }
        }

    fun calculateAgeFromBirthDate(asciiOnly: Boolean = false): String {
        val raw = birthDate.trim().replace("-", "/")
        if (raw.isBlank()) return ""
        val parsedDate = try {
            val fmt = SimpleDateFormat("d/M/yyyy", Locale.US).apply { isLenient = false }
            fmt.parse(raw)
        } catch (_: Exception) {
            null
        } ?: return ""

        val birthCal = Calendar.getInstance().apply {
            time = parsedDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val birthYear = birthCal.get(Calendar.YEAR)
        if (birthYear < 1900 || birthCal.after(todayCal)) return ""

        var years = todayCal.get(Calendar.YEAR) - birthYear
        var months = todayCal.get(Calendar.MONTH) - birthCal.get(Calendar.MONTH)
        var days = todayCal.get(Calendar.DAY_OF_MONTH) - birthCal.get(Calendar.DAY_OF_MONTH)

        if (days < 0) {
            months -= 1
            val prevMonth = Calendar.getInstance().apply {
                time = todayCal.time
                add(Calendar.MONTH, -1)
            }
            days += prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        if (months < 0) {
            years -= 1
            months += 12
        }

        val yearSingular = if (asciiOnly) "anio" else "año"
        val yearPlural = if (asciiOnly) "anios" else "años"
        val daySingular = if (asciiOnly) "dia" else "día"
        val dayPlural = if (asciiOnly) "dias" else "días"

        return when {
            years >= 1 && months > 0 ->
                "$years ${if (years == 1) yearSingular else yearPlural}, $months ${if (months == 1) "mes" else "meses"}"
            years >= 1 ->
                "$years ${if (years == 1) yearSingular else yearPlural}"
            months >= 1 ->
                "$months ${if (months == 1) "mes" else "meses"}"
            else ->
                "$days ${if (days == 1) daySingular else dayPlural}"
        }
    }

    fun hasValidBirthDate(): Boolean = calculateAgeFromBirthDate().isNotBlank()

    fun resolvedAgeDisplay(asciiOnly: Boolean = false): String {
        val computed = calculateAgeFromBirthDate(asciiOnly = asciiOnly)
        return computed.ifBlank { age.trim() }
    }

    fun hasClinicalVetData(): Boolean {
        return listOf(
            reproductiveStatus,
            microchipNumber,
            vaccinesSummary,
            dewormingSummary,
            nextSanitaryAlertDate,
            soapReason,
            soapVitals,
            soapDiagnosis,
            soapTreatmentPlan
        ).any { it.isNotBlank() }
    }
}

/**
 * Snapshot serializable asociado a una cuenta en espera o a una orden cobrada en Room.
 */
data class TechnicalProfileSnapshot(
    val type: TechnicalProfileType = TechnicalProfileType.NONE,
    val vehicle: VehicleProfile? = null,
    val pet: PetProfile? = null
) {
    val isPresent: Boolean
        get() = when (type) {
            TechnicalProfileType.VEHICLE -> vehicle != null && vehicle.plate.isNotBlank()
            TechnicalProfileType.PET -> pet != null && pet.petName.isNotBlank()
            TechnicalProfileType.NONE -> false
        }

    val profileKey: String
        get() = when (type) {
            TechnicalProfileType.VEHICLE -> vehicle?.normalizedKey.orEmpty()
            TechnicalProfileType.PET -> pet?.normalizedKey.orEmpty()
            TechnicalProfileType.NONE -> ""
        }

    val shortSummaryLine: String
        get() = when (type) {
            TechnicalProfileType.VEHICLE -> {
                val v = vehicle ?: return ""
                listOfNotNull(
                    v.normalizedKey.takeIf { it.isNotBlank() }?.let { "Placa $it" },
                    listOf(v.brand, v.model).filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() },
                    v.bodyType.takeIf { it.isNotBlank() },
                    v.mileageKm.takeIf { it.isNotBlank() }?.let { "$it km" }
                ).joinToString(" • ")
            }
            TechnicalProfileType.PET -> {
                val p = pet ?: return ""
                listOfNotNull(
                    p.petName.takeIf { it.isNotBlank() },
                    listOf(p.species, p.breed).filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() },
                    p.resolvedAgeDisplay().takeIf { it.isNotBlank() },
                    p.weightKg.takeIf { it.isNotBlank() }?.let { "$it kg" },
                    if (p.requiresMuzzleOrSpecialHandling) "Manejo esp." else null
                ).joinToString(" • ")
            }
            TechnicalProfileType.NONE -> ""
        }

    /**
     * Conserva campos fijos (incluida la foto de perfil) si llegan vacíos al sobrescribir la última visita.
     * Los datos variables de la visita actual siempre se reemplazan por el nuevo registro.
     */
    fun mergePreservingFixedFrom(previous: TechnicalProfileSnapshot): TechnicalProfileSnapshot {
        if (this.type != previous.type) return this
        return when (type) {
            TechnicalProfileType.VEHICLE -> {
                val cur = vehicle ?: return this
                val prev = previous.vehicle ?: return this
                copy(
                    vehicle = cur.copy(
                        brand = cur.brand.ifBlank { prev.brand },
                        model = cur.model.ifBlank { prev.model },
                        year = cur.year.ifBlank { prev.year },
                        color = cur.color.ifBlank { prev.color },
                        bodyType = cur.bodyType.ifBlank { prev.bodyType },
                        vin = cur.vin.ifBlank { prev.vin },
                        fuelType = cur.fuelType.ifBlank { prev.fuelType }
                    )
                )
            }
            TechnicalProfileType.PET -> {
                val cur = pet ?: return this
                val prev = previous.pet ?: return this
                val effectiveBirthDate = cur.birthDate.ifBlank { prev.birthDate }
                val effectiveManualAge = if (effectiveBirthDate.isNotBlank() &&
                    cur.copy(birthDate = effectiveBirthDate).hasValidBirthDate()
                ) {
                    ""
                } else {
                    cur.age
                }
                copy(
                    pet = cur.copy(
                        species = cur.species.ifBlank { prev.species },
                        breed = cur.breed.ifBlank { prev.breed },
                        color = cur.color.ifBlank { prev.color },
                        sex = cur.sex.ifBlank { prev.sex },
                        sizeCategory = cur.sizeCategory.ifBlank { prev.sizeCategory },
                        coatType = cur.coatType.ifBlank { prev.coatType },
                        sociabilityLevel = cur.sociabilityLevel.ifBlank { prev.sociabilityLevel },
                        specificFears = cur.specificFears.ifBlank { prev.specificFears },
                        aestheticHealthAlerts = cur.aestheticHealthAlerts.ifBlank { prev.aestheticHealthAlerts },
                        birthDate = effectiveBirthDate,
                        age = effectiveManualAge,
                        profilePhotoUri = cur.profilePhotoUri.ifBlank { prev.profilePhotoUri },
                        referencePhotoUri = cur.referencePhotoUri.ifBlank { prev.referencePhotoUri },
                        reproductiveStatus = cur.reproductiveStatus.ifBlank { prev.reproductiveStatus },
                        microchipNumber = cur.microchipNumber.ifBlank { prev.microchipNumber }
                    )
                )
            }
            TechnicalProfileType.NONE -> this
        }
    }

    fun toJson(): String {
        if (!isPresent) return ""
        return when (type) {
            TechnicalProfileType.VEHICLE -> {
                val v = vehicle ?: return ""
                JSONObject().apply {
                    put("plate", v.plate)
                    put("brand", v.brand)
                    put("model", v.model)
                    put("year", v.year)
                    put("color", v.color)
                    put("bodyType", v.bodyType)
                    put("vin", v.vin)
                    put("fuelType", v.fuelType)
                    put("mileageKm", v.mileageKm)
                    put("fuelLevelPercent", v.fuelLevelPercent.coerceIn(0, 100))
                    put("belongings", v.belongings)
                    put("damageNotes", v.damageNotes)
                    put("damageMarksJson", v.damageMarksJson)
                    put("serviceType", v.serviceType)
                    put("nextServiceDate", v.nextServiceDate)
                    put("nextServiceKm", v.nextServiceKm)
                    put("notes", v.notes)
                }.toString()
            }
            TechnicalProfileType.PET -> {
                val p = pet ?: return ""
                JSONObject().apply {
                    put("petName", p.petName)
                    put("species", p.species)
                    put("breed", p.breed)
                    put("sex", p.sex)
                    put("sizeCategory", p.sizeCategory)
                    put("weightKg", p.weightKg)
                    put("color", p.color)
                    put("coatType", p.coatType)
                    put("birthDate", p.birthDate)
                    put("age", p.age)
                    put("profilePhotoUri", p.profilePhotoUri)
                    put("haircutStyle", p.haircutStyle)
                    put("bladeNumber", p.bladeNumber)
                    put("shampooType", p.shampooType)
                    put("referencePhotoUri", p.referencePhotoUri)
                    put("sociabilityLevel", p.sociabilityLevel)
                    put("specificFears", p.specificFears)
                    put("requiresMuzzleOrSpecialHandling", p.requiresMuzzleOrSpecialHandling)
                    put("aestheticHealthAlerts", p.aestheticHealthAlerts)
                    put("reproductiveStatus", p.reproductiveStatus)
                    put("microchipNumber", p.microchipNumber)
                    put("vaccinesSummary", p.vaccinesSummary)
                    put("dewormingSummary", p.dewormingSummary)
                    put("nextSanitaryAlertDate", p.nextSanitaryAlertDate)
                    put("soapReason", p.soapReason)
                    put("soapVitals", p.soapVitals)
                    put("soapDiagnosis", p.soapDiagnosis)
                    put("soapTreatmentPlan", p.soapTreatmentPlan)
                    put("notes", p.notes)
                }.toString()
            }
            TechnicalProfileType.NONE -> ""
        }
    }

    /**
     * Líneas compactas en texto plano (sin emojis) para ticket térmico de 58 mm / 80 mm y MX10.
     */
    fun toTicketLines(includeVetClinic: Boolean = false): List<String> {
        if (!isPresent) return emptyList()
        val lines = mutableListOf<String>()
        when (type) {
            TechnicalProfileType.VEHICLE -> {
                val v = vehicle ?: return emptyList()
                lines.add("VEHICULO: ${v.normalizedKey.ifBlank { "S/P" }}")
                val idLine = listOf(v.brand, v.model, v.year, v.color)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                if (idLine.isNotBlank()) lines.add(idLine)
                val bodyFuel = listOfNotNull(
                    v.bodyType.takeIf { it.isNotBlank() },
                    v.fuelType.takeIf { it.isNotBlank() }
                ).joinToString(" | ")
                if (bodyFuel.isNotBlank()) lines.add("Tipo: $bodyFuel")
                if (v.vin.isNotBlank()) lines.add("VIN: ${v.vin}")
                val checkIn = listOfNotNull(
                    v.mileageKm.takeIf { it.isNotBlank() }?.let { "Km: $it" },
                    "Comb: ${v.fuelLevelPercent.coerceIn(0, 100)}%"
                ).joinToString(" | ")
                lines.add(checkIn)
                if (v.serviceType.isNotBlank()) lines.add("Servicio: ${v.serviceType}")
                if (v.belongings.isNotBlank()) lines.add("Pertenencias: ${v.belongings}")
                if (v.damageNotes.isNotBlank()) lines.add("Recepcion: ${v.damageNotes}")
                if (v.notes.isNotBlank()) lines.add("Obs: ${v.notes}")
            }
            TechnicalProfileType.PET -> {
                val p = pet ?: return emptyList()
                lines.add("MASCOTA: ${p.petName.ifBlank { "N/A" }}")
                val bio = listOf(p.species, p.breed, p.sex, p.color)
                    .filter { it.isNotBlank() }
                    .joinToString(" | ")
                if (bio.isNotBlank()) lines.add(bio)
                val ageLine = listOfNotNull(
                    p.resolvedAgeDisplay(asciiOnly = true).takeIf { it.isNotBlank() }?.let { "Edad: $it" },
                    p.birthDate.takeIf { it.isNotBlank() }?.let { "Nac: $it" }
                ).joinToString(" | ")
                if (ageLine.isNotBlank()) lines.add(ageLine)
                val metrics = listOfNotNull(
                    p.weightKg.takeIf { it.isNotBlank() }?.let { "Peso: $it kg" },
                    p.sizeCategory.takeIf { it.isNotBlank() }?.let { "Tam: $it" }
                ).joinToString(" | ")
                if (metrics.isNotBlank()) lines.add(metrics)
                if (p.coatType.isNotBlank()) lines.add("Manto: ${p.coatType}")
                if (p.haircutStyle.isNotBlank()) lines.add("Corte: ${p.haircutStyle}")
                val groomTools = listOfNotNull(
                    p.bladeNumber.takeIf { it.isNotBlank() }?.let { "Cuchilla: $it" },
                    p.shampooType.takeIf { it.isNotBlank() }?.let { "Champu: $it" }
                ).joinToString(" | ")
                if (groomTools.isNotBlank()) lines.add(groomTools)
                val handling = buildString {
                    append("Manejo: ${p.sociabilityLevel.ifBlank { "Normal" }}")
                    if (p.requiresMuzzleOrSpecialHandling) append(" [ESP./BOZAL]")
                }
                lines.add(handling)
                if (p.specificFears.isNotBlank()) lines.add("Miedos: ${p.specificFears}")
                if (p.aestheticHealthAlerts.isNotBlank()) lines.add("Alertas: ${p.aestheticHealthAlerts}")

                if (includeVetClinic) {
                    val vetLines = buildList {
                        if (p.reproductiveStatus.isNotBlank()) add(p.reproductiveStatus)
                        if (p.microchipNumber.isNotBlank()) add("Chip: ${p.microchipNumber}")
                        if (p.vaccinesSummary.isNotBlank()) add("Vacunas: ${p.vaccinesSummary}")
                        if (p.dewormingSummary.isNotBlank()) add("Desparas.: ${p.dewormingSummary}")
                        if (p.soapReason.isNotBlank()) add("Motivo: ${p.soapReason}")
                        if (p.soapVitals.isNotBlank()) add("Constantes: ${p.soapVitals}")
                        if (p.soapDiagnosis.isNotBlank()) add("Diag.: ${p.soapDiagnosis}")
                        if (p.soapTreatmentPlan.isNotBlank()) add("Receta/Plan: ${p.soapTreatmentPlan}")
                    }
                    if (vetLines.isNotEmpty()) {
                        lines.add("-- CLINICA VET --")
                        lines.addAll(vetLines)
                    }
                }
                if (p.notes.isNotBlank()) lines.add("Obs: ${p.notes}")
            }
            TechnicalProfileType.NONE -> Unit
        }
        return lines
    }

    /**
     * Líneas opcionales de recordatorio (sin emojis) para imprimir al FINAL del ticket térmico.
     */
    fun toTicketReminderLines(includeVetClinic: Boolean = false): List<String> {
        if (!isPresent) return emptyList()
        return when (type) {
            TechnicalProfileType.VEHICLE -> {
                val v = vehicle ?: return emptyList()
                val nextMaint = listOfNotNull(
                    v.nextServiceDate.takeIf { it.isNotBlank() },
                    v.nextServiceKm.takeIf { it.isNotBlank() }?.let { "$it km" }
                ).joinToString(" / ")
                if (nextMaint.isNotBlank()) listOf("PROX. MANT.: $nextMaint") else emptyList()
            }
            TechnicalProfileType.PET -> {
                val p = pet ?: return emptyList()
                if (p.nextSanitaryAlertDate.isNotBlank()) {
                    val label = if (includeVetClinic) "PROX. VACUNA/CONTROL" else "PROX. CONTROL"
                    listOf("$label: ${p.nextSanitaryAlertDate}")
                } else {
                    emptyList()
                }
            }
            TechnicalProfileType.NONE -> emptyList()
        }
    }

    /**
     * Recordatorio único opcional para el FINAL del recibo de WhatsApp.
     */
    fun toWhatsAppReminderLine(includeVetClinic: Boolean = false): String {
        if (!isPresent) return ""
        return when (type) {
            TechnicalProfileType.VEHICLE -> {
                val v = vehicle ?: return ""
                val nextMaint = listOfNotNull(
                    v.nextServiceDate.takeIf { it.isNotBlank() },
                    v.nextServiceKm.takeIf { it.isNotBlank() }?.let { "$it km" }
                ).joinToString(" / ")
                if (nextMaint.isNotBlank()) "📅 *Próximo mantenimiento:* $nextMaint" else ""
            }
            TechnicalProfileType.PET -> {
                val p = pet ?: return ""
                if (p.nextSanitaryAlertDate.isNotBlank()) {
                    val label = if (includeVetClinic) "Próxima vacuna / control" else "Próximo control / cita"
                    "📅 *$label:* ${p.nextSanitaryAlertDate}"
                } else {
                    ""
                }
            }
            TechnicalProfileType.NONE -> ""
        }
    }

    /**
     * Campos de alerta normalizados para indexar en la tabla maestra technical_profiles.
     */
    fun toAlertFields(): Pair<String, String> {
        if (!isPresent) return "" to ""
        return when (type) {
            TechnicalProfileType.VEHICLE -> {
                val v = vehicle ?: return "" to ""
                v.nextServiceDate.trim() to v.nextServiceKm.trim()
            }
            TechnicalProfileType.PET -> {
                val p = pet ?: return "" to ""
                p.nextSanitaryAlertDate.trim() to ""
            }
            TechnicalProfileType.NONE -> "" to ""
        }
    }

    /**
     * Genera la clave única de indexación para technical_profiles y Order.profileKey.
     */
    fun buildProfileKey(ownerPhone: String = ""): String {
        if (!isPresent) return ""
        return when (type) {
            TechnicalProfileType.VEHICLE -> profileKey
            TechnicalProfileType.PET -> {
                val baseKey = profileKey.trim()
                if (baseKey.isBlank()) return ""
                val phoneDigits = ownerPhone.filter { it.isDigit() }
                if (phoneDigits.length >= 4) "$baseKey|${phoneDigits.takeLast(4)}" else baseKey
            }
            TechnicalProfileType.NONE -> ""
        }
    }

    /**
     * Bloque legible para recibos enviados por WhatsApp.
     */
    fun toWhatsAppBlock(includeVetClinic: Boolean = false): String {
        if (!isPresent) return ""
        val sb = StringBuilder()
        when (type) {
            TechnicalProfileType.VEHICLE -> {
                val v = vehicle ?: return ""
                sb.appendLine("🚗 *Ficha del Vehículo*")
                sb.appendLine("• Placa: *${v.normalizedKey.ifBlank { "S/P" }}*")
                val desc = listOf(v.brand, v.model, v.year, v.color)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                if (desc.isNotBlank()) sb.appendLine("• Vehículo: $desc (${v.bodyType})")
                val checkIn = listOfNotNull(
                    v.mileageKm.takeIf { it.isNotBlank() }?.let { "Km: $it" },
                    "Combustible: ${v.fuelLevelPercent.coerceIn(0, 100)}% (${v.fuelType})"
                ).joinToString(" | ")
                sb.appendLine("• Recepción: $checkIn")
                if (v.serviceType.isNotBlank()) sb.appendLine("• Servicio: ${v.serviceType}")
                if (v.belongings.isNotBlank()) sb.appendLine("• Pertenencias: ${v.belongings}")
                if (v.damageNotes.isNotBlank()) sb.appendLine("• Detalles previos: ${v.damageNotes}")
                if (v.notes.isNotBlank()) sb.appendLine("• Notas: ${v.notes}")
            }
            TechnicalProfileType.PET -> {
                val p = pet ?: return ""
                sb.appendLine("🐾 *Ficha de la Mascota*")
                sb.appendLine("• Nombre: *${p.petName.ifBlank { "N/A" }}*")
                val bio = listOf(p.species, p.breed, p.sex, p.color)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (bio.isNotBlank()) sb.appendLine("• Perfil: $bio")
                val ageInfo = listOfNotNull(
                    p.resolvedAgeDisplay().takeIf { it.isNotBlank() }?.let { "Edad: $it" },
                    p.birthDate.takeIf { it.isNotBlank() }?.let { "Nac.: $it" }
                ).joinToString(" • ")
                if (ageInfo.isNotBlank()) sb.appendLine("• $ageInfo")
                val metrics = listOfNotNull(
                    p.weightKg.takeIf { it.isNotBlank() }?.let { "$it kg" },
                    p.sizeCategory.takeIf { it.isNotBlank() },
                    p.coatType.takeIf { it.isNotBlank() }?.let { "Manto $it" }
                ).joinToString(" • ")
                if (metrics.isNotBlank()) sb.appendLine("• Medidas: $metrics")
                if (p.haircutStyle.isNotBlank()) sb.appendLine("• Corte/Estilo: ${p.haircutStyle}")
                if (p.shampooType.isNotBlank()) sb.appendLine("• Champú: ${p.shampooType}")
                if (p.aestheticHealthAlerts.isNotBlank()) sb.appendLine("⚠️ Alertas estéticas: ${p.aestheticHealthAlerts}")

                if (includeVetClinic) {
                    val vetLines = buildList {
                        if (p.vaccinesSummary.isNotBlank()) add("• Vacunas: ${p.vaccinesSummary}")
                        if (p.dewormingSummary.isNotBlank()) add("• Desparasitación: ${p.dewormingSummary}")
                        if (p.soapReason.isNotBlank()) add("• Motivo: ${p.soapReason}")
                        if (p.soapDiagnosis.isNotBlank()) add("• Diagnóstico: ${p.soapDiagnosis}")
                        if (p.soapTreatmentPlan.isNotBlank()) add("• Indicaciones: ${p.soapTreatmentPlan}")
                    }
                    if (vetLines.isNotEmpty()) {
                        sb.appendLine("🩺 *Resumen Clínico*")
                        vetLines.forEach { sb.appendLine(it) }
                    }
                }
                if (p.notes.isNotBlank()) sb.appendLine("• Notas: ${p.notes}")
            }
            TechnicalProfileType.NONE -> Unit
        }
        return sb.toString().trimEnd()
    }

    companion object {
        fun fromJson(typeCode: String?, json: String?): TechnicalProfileSnapshot {
            val type = TechnicalProfileType.fromCode(typeCode)
            if (type == TechnicalProfileType.NONE || json.isNullOrBlank()) {
                return TechnicalProfileSnapshot()
            }
            return try {
                val obj = JSONObject(json)
                when (type) {
                    TechnicalProfileType.VEHICLE -> TechnicalProfileSnapshot(
                        type = type,
                        vehicle = VehicleProfile(
                            plate = obj.optString("plate", ""),
                            brand = obj.optString("brand", ""),
                            model = obj.optString("model", ""),
                            year = obj.optString("year", ""),
                            color = obj.optString("color", ""),
                            bodyType = obj.optString("bodyType", "Sedán"),
                            vin = obj.optString("vin", ""),
                            fuelType = obj.optString("fuelType", "Gasolina"),
                            mileageKm = obj.optString("mileageKm", ""),
                            fuelLevelPercent = obj.optInt("fuelLevelPercent", 50).coerceIn(0, 100),
                            belongings = obj.optString("belongings", ""),
                            damageNotes = obj.optString("damageNotes", ""),
                            damageMarksJson = obj.optString("damageMarksJson", "[]"),
                            serviceType = obj.optString("serviceType", ""),
                            nextServiceDate = obj.optString("nextServiceDate", ""),
                            nextServiceKm = obj.optString("nextServiceKm", ""),
                            notes = obj.optString("notes", "")
                        )
                    )
                    TechnicalProfileType.PET -> TechnicalProfileSnapshot(
                        type = type,
                        pet = PetProfile(
                            petName = obj.optString("petName", ""),
                            species = obj.optString("species", "Canino"),
                            breed = obj.optString("breed", ""),
                            sex = obj.optString("sex", ""),
                            sizeCategory = obj.optString("sizeCategory", ""),
                            weightKg = obj.optString("weightKg", ""),
                            color = obj.optString("color", ""),
                            coatType = obj.optString("coatType", ""),
                            birthDate = obj.optString("birthDate", ""),
                            age = obj.optString("age", ""),
                            profilePhotoUri = obj.optString("profilePhotoUri", ""),
                            haircutStyle = obj.optString("haircutStyle", ""),
                            bladeNumber = obj.optString("bladeNumber", ""),
                            shampooType = obj.optString("shampooType", ""),
                            referencePhotoUri = obj.optString("referencePhotoUri", ""),
                            sociabilityLevel = obj.optString("sociabilityLevel", "Sociable"),
                            specificFears = obj.optString("specificFears", ""),
                            requiresMuzzleOrSpecialHandling = obj.optBoolean("requiresMuzzleOrSpecialHandling", false),
                            aestheticHealthAlerts = obj.optString("aestheticHealthAlerts", ""),
                            reproductiveStatus = obj.optString("reproductiveStatus", ""),
                            microchipNumber = obj.optString("microchipNumber", ""),
                            vaccinesSummary = obj.optString("vaccinesSummary", ""),
                            dewormingSummary = obj.optString("dewormingSummary", ""),
                            nextSanitaryAlertDate = obj.optString("nextSanitaryAlertDate", ""),
                            soapReason = obj.optString("soapReason", ""),
                            soapVitals = obj.optString("soapVitals", ""),
                            soapDiagnosis = obj.optString("soapDiagnosis", ""),
                            soapTreatmentPlan = obj.optString("soapTreatmentPlan", ""),
                            notes = obj.optString("notes", "")
                        )
                    )
                    TechnicalProfileType.NONE -> TechnicalProfileSnapshot()
                }
            } catch (_: Exception) {
                TechnicalProfileSnapshot()
            }
        }
    }
}

/**
 * Registro maestro reutilizable en Room (tabla technical_profiles) listo para C2 y Supabase.
 */
data class TechnicalProfileRecord(
    val id: String = UUID.randomUUID().toString(),
    val profileType: String,
    val profileKey: String,
    val displayName: String,
    val ownerName: String = "",
    val ownerPhone: String = "",
    val profileJson: String,
    val alertDate: String = "",
    val alertKm: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
)