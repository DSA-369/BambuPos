package com.bambufoodtruck.pos.presentation.pos

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bambufoodtruck.pos.domain.PetProfile
import com.bambufoodtruck.pos.domain.PosModule
import com.bambufoodtruck.pos.domain.TechnicalProfileRecord
import com.bambufoodtruck.pos.domain.TechnicalProfileSnapshot
import com.bambufoodtruck.pos.domain.TechnicalProfileType
import com.bambufoodtruck.pos.domain.VehicleProfile

@Composable
fun TechnicalProfileDialog(
    state: PosUiState,
    onDismiss: () -> Unit,
    onSave: (TechnicalProfileSnapshot, String, String, String?) -> Unit,
    onClear: () -> Unit
) {
    val canVehicle = state.canUseVehicleProfile
    val canPet = state.canUsePetProfile
    val includeVetClinic = state.isModuleEnabled(PosModule.VET_CLINIC)

    val initialType = remember(state.isTechnicalProfileDialogVisible) {
        when {
            state.activeTechnicalProfile.type == TechnicalProfileType.VEHICLE && canVehicle -> TechnicalProfileType.VEHICLE
            state.activeTechnicalProfile.type == TechnicalProfileType.PET && canPet -> TechnicalProfileType.PET
            canVehicle -> TechnicalProfileType.VEHICLE
            canPet -> TechnicalProfileType.PET
            else -> TechnicalProfileType.NONE
        }
    }

    var selectedType by remember(state.isTechnicalProfileDialogVisible) { mutableStateOf(initialType) }
    var vehicleDraft by remember(state.isTechnicalProfileDialogVisible) {
        mutableStateOf(state.activeTechnicalProfile.vehicle ?: VehicleProfile())
    }
    var petDraft by remember(state.isTechnicalProfileDialogVisible) {
        mutableStateOf(state.activeTechnicalProfile.pet ?: PetProfile())
    }
    var ownerName by remember(state.isTechnicalProfileDialogVisible) {
        mutableStateOf(
            if (state.isHoldOrderFormVisible) state.holdFormCustomerName else state.customerName
        )
    }
    var ownerPhone by remember(state.isTechnicalProfileDialogVisible) {
        mutableStateOf(
            if (state.isHoldOrderFormVisible) state.holdFormCustomerPhone else state.customerPhone
        )
    }
    val initialProfileId = remember(state.isTechnicalProfileDialogVisible) {
        if (state.activeTechnicalProfileId != null) {
            state.activeTechnicalProfileId
        } else if (state.activeTechnicalProfile.isPresent) {
            val initPhone = if (state.isHoldOrderFormVisible) state.holdFormCustomerPhone else state.customerPhone
            val initKey = state.activeTechnicalProfile.buildProfileKey(initPhone).trim()
            state.savedTechnicalProfiles.firstOrNull { rec ->
                rec.profileType.equals(initialType.code, ignoreCase = true) &&
                        rec.profileKey.equals(initKey, ignoreCase = true)
            }?.id
        } else {
            null
        }
    }
    var editingProfileId by remember(state.isTechnicalProfileDialogVisible) {
        mutableStateOf(initialProfileId)
    }

    val matchingSavedProfiles = remember(
        state.savedTechnicalProfiles,
        selectedType,
        vehicleDraft.plate,
        petDraft.petName,
        ownerName
    ) {
        val rawQuery = when (selectedType) {
            TechnicalProfileType.VEHICLE -> vehicleDraft.plate.trim()
            TechnicalProfileType.PET -> petDraft.petName.trim()
            TechnicalProfileType.NONE -> ""
        }
        val byType = state.savedTechnicalProfiles.filter {
            it.profileType.equals(selectedType.code, ignoreCase = true)
        }
        if (rawQuery.isBlank()) {
            byType.take(3)
        } else {
            byType.filter { rec ->
                rec.profileKey.contains(rawQuery, ignoreCase = true) ||
                        rec.displayName.contains(rawQuery, ignoreCase = true) ||
                        rec.ownerName.contains(rawQuery, ignoreCase = true) ||
                        rec.ownerPhone.contains(rawQuery, ignoreCase = true)
            }.take(5)
        }
    }

    val currentSnapshot = when (selectedType) {
        TechnicalProfileType.VEHICLE -> TechnicalProfileSnapshot(
            type = TechnicalProfileType.VEHICLE,
            vehicle = vehicleDraft
        )
        TechnicalProfileType.PET -> TechnicalProfileSnapshot(
            type = TechnicalProfileType.PET,
            pet = petDraft
        )
        TechnicalProfileType.NONE -> TechnicalProfileSnapshot()
    }
    val targetKey = currentSnapshot.buildProfileKey(ownerPhone.trim()).trim()
    val keyCollision = remember(state.savedTechnicalProfiles, selectedType, targetKey, editingProfileId) {
        editingProfileId != null && targetKey.isNotBlank() &&
                state.savedTechnicalProfiles.any { rec ->
                    rec.profileType.equals(selectedType.code, ignoreCase = true) &&
                            rec.profileKey.equals(targetKey, ignoreCase = true) &&
                            rec.id != editingProfileId
                }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (selectedType) {
                    TechnicalProfileType.VEHICLE -> "🚗 Ficha Técnica de Vehículo"
                    TechnicalProfileType.PET -> if (includeVetClinic) "🐾 Ficha Mascota + Clínica Vet" else "🐾 Ficha Técnica de Mascota"
                    TechnicalProfileType.NONE -> "Ficha Técnica"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canVehicle && canPet) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (selectedType == TechnicalProfileType.VEHICLE) {
                            Button(
                                onClick = { selectedType = TechnicalProfileType.VEHICLE },
                                modifier = Modifier.weight(1f)
                            ) { Text("🚗 Vehículo", style = MaterialTheme.typography.labelSmall) }
                            OutlinedButton(
                                onClick = {
                                    selectedType = TechnicalProfileType.PET
                                    editingProfileId = null
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("🐾 Mascota", style = MaterialTheme.typography.labelSmall) }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    selectedType = TechnicalProfileType.VEHICLE
                                    editingProfileId = null
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("🚗 Vehículo", style = MaterialTheme.typography.labelSmall) }
                            Button(
                                onClick = { selectedType = TechnicalProfileType.PET },
                                modifier = Modifier.weight(1f)
                            ) { Text("🐾 Mascota", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }

                // Sugerencias / Autocompletado desde la tabla maestra technical_profiles
                if (matchingSavedProfiles.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "📂 Fichas guardadas (toca para cargar):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            matchingSavedProfiles.forEach { rec: TechnicalProfileRecord ->
                                OutlinedButton(
                                    onClick = {
                                        val loaded = TechnicalProfileSnapshot.fromJson(rec.profileType, rec.profileJson)
                                        when (selectedType) {
                                            TechnicalProfileType.VEHICLE -> loaded.vehicle?.let { vehicleDraft = it }
                                            TechnicalProfileType.PET -> loaded.pet?.let { petDraft = it }
                                            TechnicalProfileType.NONE -> Unit
                                        }
                                        editingProfileId = rec.id
                                        if (rec.ownerName.isNotBlank()) ownerName = rec.ownerName
                                        if (rec.ownerPhone.isNotBlank()) ownerPhone = rec.ownerPhone
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val meta = listOf(rec.displayName, rec.ownerName)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                    Text(meta.ifBlank { rec.profileKey }, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                if (editingProfileId != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "✏️ Editando ficha existente (se actualizará si cambias placa/teléfono)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { editingProfileId = null }) {
                                Text("Nueva", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                when (selectedType) {
                    TechnicalProfileType.VEHICLE -> {
                        OutlinedTextField(
                            value = vehicleDraft.plate,
                            onValueChange = { vehicleDraft = vehicleDraft.copy(plate = it.uppercase()) },
                            label = { Text("Placa *") },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = vehicleDraft.brand,
                                onValueChange = { vehicleDraft = vehicleDraft.copy(brand = it) },
                                label = { Text("Marca") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = vehicleDraft.model,
                                onValueChange = { vehicleDraft = vehicleDraft.copy(model = it) },
                                label = { Text("Modelo") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = vehicleDraft.year,
                                onValueChange = { vehicleDraft = vehicleDraft.copy(year = it) },
                                label = { Text("Año") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = vehicleDraft.color,
                                onValueChange = { vehicleDraft = vehicleDraft.copy(color = it) },
                                label = { Text("Color") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text("Carrocería:", style = MaterialTheme.typography.labelSmall)
                        ProfileChoiceRow(
                            options = listOf("Sedán", "SUV", "Pickup", "Hatchback", "Moto", "Van", "Otro"),
                            selected = vehicleDraft.bodyType,
                            onSelect = { vehicleDraft = vehicleDraft.copy(bodyType = it) }
                        )
                        OutlinedTextField(
                            value = vehicleDraft.vin,
                            onValueChange = { vehicleDraft = vehicleDraft.copy(vin = it.uppercase()) },
                            label = { Text("VIN / Serial carrocería (Opcional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Combustible:", style = MaterialTheme.typography.labelSmall)
                        ProfileChoiceRow(
                            options = listOf("Gasolina", "Diésel", "Eléctrico", "Híbrido", "Gas"),
                            selected = vehicleDraft.fuelType,
                            onSelect = { vehicleDraft = vehicleDraft.copy(fuelType = it) }
                        )
                        OutlinedTextField(
                            value = vehicleDraft.mileageKm,
                            onValueChange = { vehicleDraft = vehicleDraft.copy(mileageKm = it) },
                            label = { Text("Kilometraje actual (km)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Nivel de combustible: ${vehicleDraft.fuelLevelPercent}%",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Slider(
                            value = vehicleDraft.fuelLevelPercent.toFloat(),
                            onValueChange = { vehicleDraft = vehicleDraft.copy(fuelLevelPercent = it.toInt()) },
                            valueRange = 0f..100f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(0, 25, 50, 75, 100).forEach { pct ->
                                OutlinedButton(
                                    onClick = { vehicleDraft = vehicleDraft.copy(fuelLevelPercent = pct) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("$pct%", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = vehicleDraft.serviceType,
                            onValueChange = { vehicleDraft = vehicleDraft.copy(serviceType = it) },
                            label = { Text("Servicio a realizar") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = vehicleDraft.belongings,
                            onValueChange = { vehicleDraft = vehicleDraft.copy(belongings = it) },
                            label = { Text("Pertenencias declaradas") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = vehicleDraft.damageNotes,
                            onValueChange = { vehicleDraft = vehicleDraft.copy(damageNotes = it) },
                            label = { Text("Detalles / golpes previos en recepción") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = vehicleDraft.notes,
                            onValueChange = { vehicleDraft = vehicleDraft.copy(notes = it) },
                            label = { Text("Notas generales") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "📅 Recordatorio opcional (va al final del recibo):",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = vehicleDraft.nextServiceDate,
                                onValueChange = { vehicleDraft = vehicleDraft.copy(nextServiceDate = it) },
                                label = { Text("Próx. mant. (fecha)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = vehicleDraft.nextServiceKm,
                                onValueChange = { vehicleDraft = vehicleDraft.copy(nextServiceKm = it) },
                                label = { Text("Próx. mant. (km)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    TechnicalProfileType.PET -> {
                        OutlinedTextField(
                            value = petDraft.petName,
                            onValueChange = { petDraft = petDraft.copy(petName = it) },
                            label = { Text("Nombre de la mascota *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Especie:", style = MaterialTheme.typography.labelSmall)
                        ProfileChoiceRow(
                            options = listOf("Canino", "Felino", "Ave", "Exótico", "Otro"),
                            selected = petDraft.species,
                            onSelect = { petDraft = petDraft.copy(species = it) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = petDraft.breed,
                                onValueChange = { petDraft = petDraft.copy(breed = it) },
                                label = { Text("Raza") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = petDraft.color,
                                onValueChange = { petDraft = petDraft.copy(color = it) },
                                label = { Text("Color") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = petDraft.weightKg,
                                onValueChange = { petDraft = petDraft.copy(weightKg = it) },
                                label = { Text("Peso (kg)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = petDraft.coatType,
                                onValueChange = { petDraft = petDraft.copy(coatType = it) },
                                label = { Text("Tipo de manto") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = petDraft.age,
                                onValueChange = { petDraft = petDraft.copy(age = it) },
                                label = { Text("Edad (ej. 3 años)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = petDraft.birthDate,
                                onValueChange = { petDraft = petDraft.copy(birthDate = it) },
                                label = { Text("Nac. (dd/mm/aaaa)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text("Sexo:", style = MaterialTheme.typography.labelSmall)
                        ProfileChoiceRow(
                            options = listOf("Macho", "Hembra"),
                            selected = petDraft.sex,
                            onSelect = { petDraft = petDraft.copy(sex = it) }
                        )
                        Text("Tamaño:", style = MaterialTheme.typography.labelSmall)
                        ProfileChoiceRow(
                            options = listOf("Mini", "Pequeño", "Mediano", "Grande", "Gigante"),
                            selected = petDraft.sizeCategory,
                            onSelect = { petDraft = petDraft.copy(sizeCategory = it) }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Text("✂️ Preferencias de Grooming:", style = MaterialTheme.typography.labelLarge)
                        OutlinedTextField(
                            value = petDraft.haircutStyle,
                            onValueChange = { petDraft = petDraft.copy(haircutStyle = it) },
                            label = { Text("Estilo de corte") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = petDraft.bladeNumber,
                                onValueChange = { petDraft = petDraft.copy(bladeNumber = it) },
                                label = { Text("N° cuchilla") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = petDraft.shampooType,
                                onValueChange = { petDraft = petDraft.copy(shampooType = it) },
                                label = { Text("Champú") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text("Sociabilidad / manejo:", style = MaterialTheme.typography.labelSmall)
                        ProfileChoiceRow(
                            options = listOf("Sociable", "Tímido", "Nervioso", "Reactivo"),
                            selected = petDraft.sociabilityLevel,
                            onSelect = { petDraft = petDraft.copy(sociabilityLevel = it) }
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = petDraft.requiresMuzzleOrSpecialHandling,
                                onCheckedChange = { petDraft = petDraft.copy(requiresMuzzleOrSpecialHandling = it) }
                            )
                            Text("Requiere bozal o manejo especial", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedTextField(
                            value = petDraft.specificFears,
                            onValueChange = { petDraft = petDraft.copy(specificFears = it) },
                            label = { Text("Miedos específicos (secador, agua, uñas...)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = petDraft.aestheticHealthAlerts,
                            onValueChange = { petDraft = petDraft.copy(aestheticHealthAlerts = it) },
                            label = { Text("Alertas estéticas (piel, oídos, nudos...)") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Módulo ligero de Clínica Veterinaria (PosModule.VET_CLINIC) — 5 campos clínicos + recordatorio abajo = 6 campos
                        if (includeVetClinic) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = "🩺 Clínica Veterinaria (Consulta Ligera):",
                                style = MaterialTheme.typography.labelLarge
                            )
                            OutlinedTextField(
                                value = petDraft.vaccinesSummary,
                                onValueChange = { petDraft = petDraft.copy(vaccinesSummary = it) },
                                label = { Text("Vacunas aplicadas") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = petDraft.dewormingSummary,
                                onValueChange = { petDraft = petDraft.copy(dewormingSummary = it) },
                                label = { Text("Desparasitación") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = petDraft.soapReason,
                                onValueChange = { petDraft = petDraft.copy(soapReason = it) },
                                label = { Text("Motivo de consulta") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = petDraft.soapDiagnosis,
                                onValueChange = { petDraft = petDraft.copy(soapDiagnosis = it) },
                                label = { Text("Diagnóstico") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = petDraft.soapTreatmentPlan,
                                onValueChange = { petDraft = petDraft.copy(soapTreatmentPlan = it) },
                                label = { Text("Tratamiento / Indicaciones") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = petDraft.notes,
                            onValueChange = { petDraft = petDraft.copy(notes = it) },
                            label = { Text("Notas generales") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "📅 Recordatorio opcional (va al final del recibo):",
                            style = MaterialTheme.typography.labelLarge
                        )
                        OutlinedTextField(
                            value = petDraft.nextSanitaryAlertDate,
                            onValueChange = { petDraft = petDraft.copy(nextSanitaryAlertDate = it) },
                            label = {
                                Text(
                                    if (includeVetClinic) "Próxima vacuna / control (dd/mm/aaaa)"
                                    else "Próximo control / cita (dd/mm/aaaa)"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    TechnicalProfileType.NONE -> Unit
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "👤 Propietario / Tutor (sincronizado con cliente):",
                    style = MaterialTheme.typography.labelSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text("Nombre") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ownerPhone,
                        onValueChange = { ownerPhone = it },
                        label = { Text("WhatsApp") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (keyCollision) {
                    Text(
                        text = "⚠️ Ya existe otra ficha guardada con la clave \"$targetKey\". Cárgala desde arriba o pulsa \"Nueva\".",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (state.activeTechnicalProfile.isPresent) {
                    Spacer(modifier = Modifier.height(2.dp))
                    TextButton(
                        onClick = onClear,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("🗑️ Quitar ficha de esta orden")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(currentSnapshot, ownerName.trim(), ownerPhone.trim(), editingProfileId) },
                enabled = currentSnapshot.isPresent && !keyCollision
            ) {
                Text("Guardar Ficha")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun ProfileChoiceRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { option ->
            val isSelected = selected.equals(option, ignoreCase = true)
            if (isSelected) {
                Button(onClick = { onSelect(option) }) {
                    Text(option, style = MaterialTheme.typography.labelSmall)
                }
            } else {
                OutlinedButton(onClick = { onSelect(option) }) {
                    Text(option, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}