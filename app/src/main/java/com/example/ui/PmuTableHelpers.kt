package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.db.PmuBillLineEntity
import com.example.data.db.PmuItemMasterEntity
import com.example.domain.FinancialCalculator
import com.example.ui.theme.JetBrainsMono
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Editable in-memory row model backing the Commodity Codes Bill Entry table.
 */
data class EditableCommodityRow(
    val localKey: Long,
    val itemMasterId: Long? = null,
    val itemName: String = "",
    val unit: String = "Kg",
    val scheduleRate: String = "",
    val revisedRate: String = "",
    val quantity: String = "",
    val amount: String = "0.00",
    val remarks: String = ""
) {
    fun recomputeAmount(): EditableCommodityRow {
        val rev = FinancialCalculator.parseDecimal(revisedRate.ifBlank { scheduleRate })
        val qty = FinancialCalculator.parseDecimal(quantity)
        val total = rev.multiply(qty).setScale(2, RoundingMode.HALF_UP)
        return copy(amount = if (rev == BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) && qty == BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)) "0.00" else total.toPlainString())
    }

    fun toEntity(billId: Long, slNo: Int): PmuBillLineEntity {
        val sched = FinancialCalculator.parseDecimal(scheduleRate)
        val rev = FinancialCalculator.parseDecimal(revisedRate.ifBlank { scheduleRate })
        val qty = FinancialCalculator.parseDecimal(quantity)
        val disc = if (sched > BigDecimal.ZERO && sched >= rev) {
            sched.subtract(rev).multiply(BigDecimal("100")).divide(sched, 2, RoundingMode.HALF_UP)
        } else BigDecimal.ZERO
        val amt = FinancialCalculator.parseDecimal(amount).let {
            if (it > BigDecimal.ZERO) it.setScale(2, RoundingMode.HALF_UP)
            else rev.multiply(qty).setScale(2, RoundingMode.HALF_UP)
        }
        return PmuBillLineEntity(
            id = 0L,
            billId = billId,
            slNo = slNo,
            itemMasterId = itemMasterId,
            itemName = itemName.trim(),
            unit = unit.ifBlank { "Kg" },
            mrpRate = sched.setScale(2, RoundingMode.HALF_UP).toPlainString(),
            discountPercent = disc.stripTrailingZeros().toPlainString(),
            rateAfterDiscount = rev.setScale(2, RoundingMode.HALF_UP).toPlainString(),
            quantity = qty.setScale(2, RoundingMode.HALF_UP).toPlainString(),
            amount = amt.toPlainString(),
            remarks = remarks
        )
    }

    companion object {
        fun fromEntity(entity: PmuBillLineEntity, key: Long): EditableCommodityRow = EditableCommodityRow(
            localKey = key,
            itemMasterId = entity.itemMasterId,
            itemName = entity.itemName,
            unit = entity.unit,
            scheduleRate = entity.mrpRate,
            revisedRate = entity.rateAfterDiscount,
            quantity = entity.quantity,
            amount = entity.amount,
            remarks = entity.remarks
        )
    }
}

fun decodeBillBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun CommodityMasterPickerDialog(
    items: List<PmuItemMasterEntity>,
    onDismiss: () -> Unit,
    onSelect: (PmuItemMasterEntity) -> Unit
) {
    val tactile = LocalTactileFeedback.current
    var catFilter by remember { mutableStateOf("ALL") }
    var query by remember { mutableStateOf("") }
    val filtered = remember(items, catFilter, query) {
        items.filter { item ->
            (catFilter == "ALL" || item.categoryCode == catFilter) &&
                (query.isBlank() || item.itemName.contains(query, ignoreCase = true) || item.brand.contains(query, ignoreCase = true))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Commodity Code / Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL" to "All", "A" to "Cat A", "B" to "Cat B", "C" to "Cat C").forEach { (code, lbl) ->
                        FilterChip(
                            selected = catFilter == code,
                            onClick = {
                                tactile?.playTap()
                                catFilter = code
                            },
                            label = { Text(lbl) }
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search commodity name...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(filtered, key = { it.id }) { m ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    tactile?.playTap()
                                    onSelect(m)
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            Text("${m.itemName} (${m.unit})", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Schedule ₹${m.mrpRate} • Disc ${m.discountPercent}% → Revised ₹${m.finalRate}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = {
                tactile?.playTap()
                onDismiss()
            }) { Text("Close") }
        }
    )
}
