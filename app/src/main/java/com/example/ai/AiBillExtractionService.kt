package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class ExtractedDietEntry(
    val vendorName: String,
    val accountNumber: String = "",
    val ifscCode: String = "",
    val bankName: String = "",
    val branchName: String = "",
    val panNumber: String = "",
    val invoiceNumber: String = "",
    val billDate: String = "",
    val grossAmount: String = "0.00",
    val itPercent: String = "1",
    val gstAmount: String = "0.00",
    val advanceAmount: String = "0.00",
    val isAdvance: Boolean = false,
    val remarks: String = ""
)

data class ExtractedPmuLine(
    val itemName: String,
    val unit: String = "Kg",
    val mrpRate: String = "0.00",
    val revisedRate: String = "",
    val discountPercent: String = "0",
    val quantity: String = "1",
    val amount: String = "",
    val remarks: String = ""
)

data class AiExtractedBillData(
    val billMonth: String = "",
    val billYear: Int = 0,
    val indentNumber: String = "",
    val indentDate: String = "",
    val procNumber: String = "",
    val procDate: String = "",
    val dietEntries: List<ExtractedDietEntry> = emptyList(),
    val pmuItems: List<ExtractedPmuLine> = emptyList(),
    val summaryNotes: String = ""
)

sealed interface AiExtractionUiState {
    data object Idle : AiExtractionUiState
    data class Loading(val statusText: String) : AiExtractionUiState
    data class Success(val data: AiExtractedBillData, val sourceLabel: String) : AiExtractionUiState
    data class Error(val message: String) : AiExtractionUiState
}

class AiBillExtractionService {

    companion object {
        private const val TAG = "AiBillExtractor"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    private val billExtractionSchema = Schema.obj(
        properties = mapOf(
            "billMonth" to Schema.string(description = "Uppercase month name if mentioned, e.g. NOVEMBER, else empty string"),
            "billYear" to Schema.integer(description = "4-digit year if mentioned, else 0"),
            "indentNumber" to Schema.string(description = "Indent IR number if present, else empty string"),
            "indentDate" to Schema.string(description = "Indent date DD-MM-YYYY if present, else empty string"),
            "procNumber" to Schema.string(description = "Proceedings number if present, else empty string"),
            "procDate" to Schema.string(description = "Proceedings date DD-MM-YYYY if present, else empty string"),
            "dietEntries" to Schema.array(
                description = "Vendor diet/advance bill entries extracted from voice or bill image",
                items = Schema.obj(
                    properties = mapOf(
                        "vendorName" to Schema.string(description = "Vendor or party name"),
                        "accountNumber" to Schema.string(description = "Bank account number as exact text digits, empty if not given"),
                        "ifscCode" to Schema.string(description = "11-char uppercase IFSC code if given, else empty"),
                        "bankName" to Schema.string(description = "Bank name if given, else empty"),
                        "branchName" to Schema.string(description = "Branch name if given, else empty"),
                        "panNumber" to Schema.string(description = "10-char PAN if given, else empty"),
                        "invoiceNumber" to Schema.string(description = "Invoice or bill number as exact text"),
                        "billDate" to Schema.string(description = "Bill date DD-MM-YYYY if given"),
                        "grossAmount" to Schema.string(description = "Gross amount as plain decimal string without commas or symbols, e.g. 14314"),
                        "itPercent" to Schema.string(description = "IT TDS percentage as number string e.g. 0, 1, or 2"),
                        "gstAmount" to Schema.string(description = "GST amount as plain decimal string, default 0"),
                        "advanceAmount" to Schema.string(description = "Advance amount if Principal LPG/Rice/Mutton advance, default 0"),
                        "isAdvance" to Schema.boolean(description = "True only if this row is a Principal Advance Receipt entry (LPG/Rice/Mutton)"),
                        "remarks" to Schema.string(description = "Any brief remark or breakdown expression")
                    ),
                    optionalProperties = listOf(
                        "accountNumber", "ifscCode", "bankName", "branchName", "panNumber",
                        "invoiceNumber", "billDate", "gstAmount", "advanceAmount", "isAdvance", "remarks"
                    )
                )
            ),
            "pmuItems" to Schema.array(
                description = "Kirana / PMU / NACOF / Commodity Codes provision line items with Schedule Rate (MRP), Revised Rate (Rate After Discount), discount %, quantity, and amount",
                items = Schema.obj(
                    properties = mapOf(
                        "itemName" to Schema.string(description = "Provision, Commodity, or Kirana item name"),
                        "unit" to Schema.string(description = "Unit such as Kg, Litres, Pkt, No"),
                        "mrpRate" to Schema.string(description = "Schedule Rate or MRP rate per unit as plain decimal string e.g. 222.00"),
                        "revisedRate" to Schema.string(description = "Revised Rate or Rate After Discount per unit as plain decimal string if printed on bill, else empty string"),
                        "discountPercent" to Schema.string(description = "Discount percentage number string without % sign e.g. 12 or 0"),
                        "quantity" to Schema.string(description = "Quantity as plain decimal string e.g. 272.00"),
                        "amount" to Schema.string(description = "Line total amount if printed on bill, else empty string"),
                        "remarks" to Schema.string(description = "Optional remarks")
                    ),
                    optionalProperties = listOf("unit", "revisedRate", "discountPercent", "amount", "remarks")
                )
            ),
            "summaryNotes" to Schema.string(description = "Short 1-sentence summary of what was extracted for operator verification")
        ),
        optionalProperties = listOf("billMonth", "billYear", "indentNumber", "indentDate", "procNumber", "procDate")
    )

    private val systemPrompt = content {
        text(
            """
            You are a precision financial data extractor for Telangana Minorities Residential Educational Institutions Society (TGMREIS).
            Extract vendor Diet bill entries and/or Kirana/PMU/NACOF provision line items from spoken transcripts or bill/invoice photographs.
            STRICT RULES:
            - Never invent amounts, account numbers, IFSC codes, or PAN numbers that are not present in the input.
            - Keep accountNumber, ifscCode, panNumber, and invoiceNumber strictly as exact text strings (never strip leading zeros).
            - Format numeric amounts as plain decimal strings without commas or currency symbols (e.g., "14314" or "195.36").
            - If the user mentions a known vendor name from the provided vendor list, normalize vendorName to match the registered vendor name cleanly.
            - If the user speaks or scans grocery/kirana/NACOF items (oil, dall, rice, spices, sugar, ghee, soap, etc. with MRP/discount/quantity), put them in pmuItems.
            - If the user speaks or scans vendor bills (vegetables, fruits, milk, chicken, eggs, mutton, LPG, bread, etc. with gross/IT/bank), put them in dietEntries.
            - Default itPercent to "1" for individual vendors, "2" for distributors/firms/agencies, and "0" for Principal advance accounts unless explicitly specified in input.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = billExtractionSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun extractFromVoiceOrText(
        transcript: String,
        knownVendorNames: List<String>,
        knownPmuItemNames: List<String>
    ): AiExtractedBillData {
        val promptText = buildString {
            appendLine("Extract all TGMREIS Diet vendor bills and/or PMU/Kirana stock items from this operator dictation:")
            appendLine()
            appendLine("SPOKEN/TYPED INPUT:")
            appendLine(transcript.trim())
            appendLine()
            if (knownVendorNames.isNotEmpty()) {
                appendLine("REGISTERED VENDORS IN DATABASE: ${knownVendorNames.take(30).joinToString(", ")}")
            }
            if (knownPmuItemNames.isNotEmpty()) {
                appendLine("KNOWN PMU/KIRANA ITEMS: ${knownPmuItemNames.take(40).joinToString(", ")}")
            }
        }

        val rawJson = streamStructuredJson(content { text(promptText) })
        return parseExtractedJson(rawJson)
    }

    suspend fun extractFromBillImage(
        bitmap: Bitmap,
        extraHint: String,
        knownVendorNames: List<String>,
        knownPmuItemNames: List<String>
    ): AiExtractedBillData {
        val scaled = scaleBitmapSafely(bitmap, maxDim = 1600)
        val promptContent = content {
            image(scaled)
            text(
                buildString {
                    appendLine("Read this official bill, invoice, stock sheet, or handwritten receipt carefully.")
                    appendLine("Extract every vendor Diet bill row into dietEntries and every Kirana/PMU/NACOF provision line item into pmuItems.")
                    appendLine("Also extract billMonth, billYear, indentNumber, indentDate, procNumber, or procDate if visible.")
                    if (extraHint.isNotBlank()) {
                        appendLine("OPERATOR NOTE: ${extraHint.trim()}")
                    }
                    if (knownVendorNames.isNotEmpty()) {
                        appendLine("REGISTERED VENDORS: ${knownVendorNames.take(30).joinToString(", ")}")
                    }
                    if (knownPmuItemNames.isNotEmpty()) {
                        appendLine("KNOWN PMU ITEMS: ${knownPmuItemNames.take(40).joinToString(", ")}")
                    }
                }
            )
        }

        val rawJson = streamStructuredJson(promptContent)
        return parseExtractedJson(rawJson)
    }

    private suspend fun streamStructuredJson(inputContent: Content): String {
        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini AI returned an empty response. Please try again with clearer audio or bill image.")
        }
        return jsonText
    }

    private fun parseExtractedJson(rawJson: String): AiExtractedBillData {
        val root = JSONObject(rawJson)
        val dietList = mutableListOf<ExtractedDietEntry>()
        val dietArr = root.optJSONArray("dietEntries") ?: JSONArray()
        for (i in 0 until dietArr.length()) {
            val o = dietArr.optJSONObject(i) ?: continue
            val name = o.optString("vendorName").trim()
            if (name.isEmpty()) continue
            dietList.add(
                ExtractedDietEntry(
                    vendorName = name,
                    accountNumber = o.optString("accountNumber").trim(),
                    ifscCode = o.optString("ifscCode").trim().uppercase(),
                    bankName = o.optString("bankName").trim().uppercase(),
                    branchName = o.optString("branchName").trim().uppercase(),
                    panNumber = o.optString("panNumber").trim().uppercase(),
                    invoiceNumber = o.optString("invoiceNumber").trim(),
                    billDate = o.optString("billDate").trim(),
                    grossAmount = cleanNumericString(o.optString("grossAmount", "0")),
                    itPercent = cleanNumericString(o.optString("itPercent", "1")),
                    gstAmount = cleanNumericString(o.optString("gstAmount", "0")),
                    advanceAmount = cleanNumericString(o.optString("advanceAmount", "0")),
                    isAdvance = o.optBoolean("isAdvance", false),
                    remarks = o.optString("remarks").trim()
                )
            )
        }

        val pmuList = mutableListOf<ExtractedPmuLine>()
        val pmuArr = root.optJSONArray("pmuItems") ?: JSONArray()
        for (i in 0 until pmuArr.length()) {
            val o = pmuArr.optJSONObject(i) ?: continue
            val itemName = o.optString("itemName").trim()
            if (itemName.isEmpty()) continue
            val rawMrp = cleanNumericString(o.optString("mrpRate", "0"))
            val rawRevised = o.optString("revisedRate", "").trim().let { if (it.isBlank()) "" else cleanNumericString(it) }
            val rawAmt = o.optString("amount", "").trim().let { if (it.isBlank()) "" else cleanNumericString(it) }
            pmuList.add(
                ExtractedPmuLine(
                    itemName = itemName,
                    unit = o.optString("unit", "Kg").trim().ifBlank { "Kg" },
                    mrpRate = if (rawMrp == "0" && rawRevised.isNotBlank()) rawRevised else rawMrp,
                    revisedRate = rawRevised,
                    discountPercent = cleanNumericString(o.optString("discountPercent", "0")),
                    quantity = cleanNumericString(o.optString("quantity", "1")),
                    amount = rawAmt,
                    remarks = o.optString("remarks").trim()
                )
            )
        }

        return AiExtractedBillData(
            billMonth = root.optString("billMonth").trim().uppercase(),
            billYear = root.optInt("billYear", 0),
            indentNumber = root.optString("indentNumber").trim(),
            indentDate = root.optString("indentDate").trim(),
            procNumber = root.optString("procNumber").trim(),
            procDate = root.optString("procDate").trim(),
            dietEntries = dietList,
            pmuItems = pmuList,
            summaryNotes = root.optString("summaryNotes").trim()
        )
    }

    private fun cleanNumericString(raw: String): String {
        val cleaned = raw.replace(",", "").replace("₹", "").replace("Rs.", "", ignoreCase = true)
            .replace("%", "").trim()
        return cleaned.ifBlank { "0" }
    }

    private fun scaleBitmapSafely(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
