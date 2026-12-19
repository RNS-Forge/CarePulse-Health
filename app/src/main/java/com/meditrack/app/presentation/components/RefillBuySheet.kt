package com.meditrack.app.presentation.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meditrack.app.data.remote.QuickCommerceProduct
import com.meditrack.app.data.remote.QuickCommerceSearchResult
import com.meditrack.app.data.remote.QuickCommerceService
import com.meditrack.app.domain.model.Medicine
import com.meditrack.app.presentation.theme.CarePulseCyan
import com.meditrack.app.presentation.theme.CarePulseEmerald
import com.meditrack.app.presentation.theme.CarePulseNavy
import com.meditrack.app.presentation.theme.CarePulseRose
import com.meditrack.app.presentation.theme.CarePulseTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefillBuySheet(
    medicine: Medicine,
    selectedPlatform: String,
    isLoading: Boolean,
    searchResult: QuickCommerceSearchResult?,
    onSelectPlatform: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val isDark = isCarePulseDark()
    val accentTeal = if (isDark) CarePulseCyan else CarePulseTeal
    val titleCol = if (isDark) Color(0xFFEDF2F4) else CarePulseNavy
    val subCol = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    fun openUrl(url: String, fallbackUrl: String? = null) {
        val opened = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.isSuccess
        if (!opened && !fallbackUrl.isNullOrBlank()) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) Color(0xFF0A2338) else Color(0xFFF8F9FA)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.ShoppingCart,
                    contentDescription = null,
                    tint = accentTeal,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Buy ${medicine.name}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleCol
                    )
                    Text(
                        text = "${medicine.dosage} • Stock left: ${medicine.remainingStock}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (medicine.remainingStock == 0) CarePulseRose else subCol
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickCommerceService.SUPPORTED_PLATFORMS.forEach { platform ->
                    FilterChip(
                        selected = selectedPlatform == platform,
                        onClick = { onSelectPlatform(platform) },
                        label = { Text(platform) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentTeal.copy(alpha = 0.16f),
                            selectedLabelColor = accentTeal
                        )
                    )
                }
            }

            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = accentTeal, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Finding live prices on $selectedPlatform...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = subCol
                    )
                }
            } else if (searchResult != null) {
                searchResult.errorNote?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = subCol
                    )
                }

                searchResult.products.forEach { product ->
                    QuickCommerceProductCard(
                        product = product,
                        accentTeal = accentTeal,
                        titleCol = titleCol,
                        subCol = subCol,
                        onBuyClick = {
                            openUrl(
                                url = product.deeplink,
                                fallbackUrl = searchResult.fallbackLinks.firstOrNull()?.second
                            )
                        }
                    )
                }

                if (searchResult.fallbackLinks.isNotEmpty()) {
                    Text(
                        text = "DIRECT PHARMACY SEARCH",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentTeal
                    )
                    searchResult.fallbackLinks.forEach { (storeName, url) ->
                        OutlinedButton(
                            onClick = { openUrl(url) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .semantics { contentDescription = "Buy ${medicine.name} on $storeName" },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, accentTeal.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Search & Buy on $storeName",
                                color = accentTeal,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = null,
                                tint = accentTeal,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCommerceProductCard(
    product: QuickCommerceProduct,
    accentTeal: Color,
    titleCol: Color,
    subCol: Color,
    onBuyClick: () -> Unit
) {
    CarePulseGlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = titleCol,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(product.brand, product.quantity)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = subCol
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val currencySymbol = if (product.currency == "INR") "₹" else "${product.currency} "
                    product.offerPrice?.let { price ->
                        Text(
                            text = "$currencySymbol${formatPrice(price)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = CarePulseEmerald
                        )
                    }
                    if (product.mrp != null && (product.offerPrice == null || product.mrp > product.offerPrice)) {
                        Text(
                            text = "$currencySymbol${formatPrice(product.mrp)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = subCol,
                            textDecoration = TextDecoration.LineThrough
                        )
                    }
                    if (!product.available) {
                        Text(
                            text = "Out of stock",
                            style = MaterialTheme.typography.labelSmall,
                            color = CarePulseRose,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Button(
                onClick = onBuyClick,
                enabled = product.available,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentTeal),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Buy Now", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

private fun formatPrice(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.2f", value)
