package com.bambufoodtruck.pos.presentation.pos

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bambufoodtruck.pos.domain.Product
import java.util.Locale
import kotlin.math.round

@Composable
fun WeightCalculatorDialog(
    product: Product,
    exchangeRateVES: Double,
    onDismiss: () -> Unit,
    onConfirmWeight: (Double) -> Unit
) {
    // "WEIGHT" = Ingresar gramos o kilos | "AMOUNT" = Ingresar monto en $ o Bs.
    var calcMode by remember { mutableStateOf("WEIGHT") }
    var weightUnit by remember { mutableStateOf("GRAMS") } // "GRAMS" o "KG"
    var amountCurrency by remember { mutableStateOf("USD") } // "USD" o "VES"
    var inputValue by remember { mutableStateOf("") }

    val numericInput = inputValue.replace(',', '.').toDoubleOrNull() ?: 0.0

    val calculatedKg = when (calcMode) {
        "WEIGHT" -> if (weightUnit == "GRAMS") numericInput / 1000.0 else numericInput
        else -> {
            val usdEquivalent = if (amountCurrency == "VES") {
                if (exchangeRateVES > 0.0) numericInput / exchangeRateVES else 0.0
            } else {
                numericInput
            }
            if (product.priceUSD > 0.0) usdEquivalent / product.priceUSD else 0.0
        }
    }

    val totalUSD = calculatedKg * product.priceUSD
    val totalVES = totalUSD * exchangeRateVES
    val gramsRounded = round(calculatedKg * 1000.0).toInt()
    val exceedsStock = product.trackStock && calculatedKg > (product.stockQuantity + 0.0001)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("⚖️ Pesaje: ${product.name}")
                Text(
                    text = "Precio: $${String.format(Locale.US, "%.2f", product.priceUSD)} / Kg  (Bs. ${String.format(Locale.US, "%.2f", product.priceUSD * exchangeRateVES)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Selector de Modo: Por Peso vs Por Monto
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            calcMode = "WEIGHT"
                            inputValue = ""
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (calcMode == "WEIGHT") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (calcMode == "WEIGHT") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Por Peso (g / Kg)", style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = {
                            calcMode = "AMOUNT"
                            inputValue = ""
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (calcMode == "AMOUNT") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (calcMode == "AMOUNT") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Por Monto ($ / Bs.)", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (calcMode == "WEIGHT") {
                    // Botones rápidos de gramaje común
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                weightUnit = "GRAMS"
                                inputValue = "100"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("100g", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                weightUnit = "GRAMS"
                                inputValue = "250"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("250g", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                weightUnit = "GRAMS"
                                inputValue = "500"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("500g", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                weightUnit = "KG"
                                inputValue = "1"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("1 Kg", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    // Selector de Gramos vs Kilogramos
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                weightUnit = "GRAMS"
                                inputValue = ""
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (weightUnit == "GRAMS") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Gramos (g)")
                        }
                        OutlinedButton(
                            onClick = {
                                weightUnit = "KG"
                                inputValue = ""
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (weightUnit == "KG") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Kilogramos (Kg)")
                        }
                    }

                    OutlinedTextField(
                        value = inputValue,
                        onValueChange = { raw ->
                            val sanitized = raw.replace(',', '.')
                            if (sanitized.isEmpty() || sanitized.matches(Regex("^\\d*\\.?\\d{0,3}$"))) {
                                inputValue = sanitized
                            }
                        },
                        label = {
                            Text(if (weightUnit == "GRAMS") "Peso en gramos (ej: 450)" else "Peso en kilos (ej: 1.250)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    // Modo por Monto ("Dame $2 de queso" o "Bs. 1500")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                amountCurrency = "USD"
                                inputValue = ""
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (amountCurrency == "USD") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Monto en $ USD")
                        }
                        OutlinedButton(
                            onClick = {
                                amountCurrency = "VES"
                                inputValue = ""
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (amountCurrency == "VES") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Monto en Bs. VES")
                        }
                    }

                    OutlinedTextField(
                        value = inputValue,
                        onValueChange = { raw ->
                            val sanitized = raw.replace(',', '.')
                            if (sanitized.isEmpty() || sanitized.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                inputValue = sanitized
                            }
                        },
                        label = {
                            Text(if (amountCurrency == "USD") "Monto solicitado ($ USD)" else "Monto solicitado (Bs. VES)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Tarjeta de Resultado en Tiempo Real
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (exceedsStock) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Peso calculado: ${String.format(Locale.US, "%.3f", calculatedKg)} Kg ($gramsRounded g)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Total USD: $${String.format(Locale.US, "%.2f", totalUSD)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Equivalente VES: Bs. ${String.format(Locale.US, "%.2f", totalVES)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (exceedsStock) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "⚠️ Supera la existencia disponible (${String.format(Locale.US, "%.3f", product.stockQuantity)} Kg)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmWeight(calculatedKg) },
                enabled = calculatedKg >= 0.001 && !exceedsStock
            ) {
                Text("Agregar a la Orden")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}