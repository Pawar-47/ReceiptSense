package com.receiptsense.ocr

import com.receiptsense.core.util.Money as MoneyUtil
import com.receiptsense.domain.intelligence.OfflineClassifier
import com.receiptsense.domain.intelligence.OfflineDictionaries
import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Turns OCR text into *suggestions*. Every field is optional and editable; nothing here ever
 * overwrites something the person explicitly entered.
 *
 * Uses structural line analysis paired with 100%-offline product, brand, synonym, currency,
 * date, and policy dictionaries to extract multi-item purchases, per-item warranty/return terms,
 * exchange windows, and automatic product categories without any network calls.
 */
object ReceiptParser {

    /** One purchased line of an itemised receipt. */
    data class Item(
        val name: String,
        val quantity: Int? = null,
        val totalMinor: Long? = null,
        /** Unit price when the line prints one apart from the line total ("2 @ 500.00 = 1000.00"). */
        val unitPriceMinor: Long? = null,
        val warrantyMonths: Int? = null,
        val warrantyEnd: LocalDate? = null,
        val returnDays: Int? = null,
        val returnBy: LocalDate? = null,
        val exchangeDays: Int? = null,
        val exchangeBy: LocalDate? = null,
        val categoryName: String? = null,
        val subcategory: String? = null,
        val brand: String? = null,
        /** The model number printed for this product alone, when the receipt names one. */
        val modelNumber: String? = null,
        /** The serial number or IMEI printed for this product alone, when the receipt gives one. */
        val serialNumber: String? = null,
        /** The line of the receipt this product was read from; its policy lines follow it. */
        val lineIndex: Int? = null,
        /** The receipt line this product was read from, kept so a wrong mapping can be traced. */
        val sourceLine: String? = null,
    )

    data class Suggestion(
        val merchant: String? = null,
        val product: String? = null,
        val orderNumber: String? = null,
        val serialNumber: String? = null,
        val date: LocalDate? = null,
        val totalMinor: Long? = null,
        val subtotalMinor: Long? = null,
        val taxMinor: Long? = null,
        /** Values the receipt itself contradicts, and how they were read to agree with it. */
        val repaired: List<String> = emptyList(),
        /** Inconsistencies the parser refused to guess through: the user should check these fields. */
        val warnings: List<String> = emptyList(),
        val currencyCode: String? = null,
        val returnBy: LocalDate? = null,
        val warrantyEnd: LocalDate? = null,
        val items: List<Item> = emptyList(),
        val exchangeBy: LocalDate? = null,
        val noReturns: Boolean = false,
        val exchangeOnly: Boolean = false,
        val policySummary: String? = null,
        val categoryName: String? = null,
        val subcategory: String? = null,
    )

    private const val MERCHANT_SEARCH_LINES = 14

    // --- text normalization ------------------------------------------------------

    private val diacritics = Regex("\\p{M}+")
    private val whitespace = Regex("\\s+")
    /** Two or more whitespace characters: a column gap on the receipt, not a word space. */
    private val wideGap = Regex("""\s{2,}""")
    /** A count set off by a column gap at the start of a raw line: "2   Coffee Mug   12.00". */
    private val leadingGappedCount = Regex("""^\s*\d{1,2}\s{2,}\S""")
    private val leaderDots = Regex("""[.·•]{2,}|[-_=]{3,}""")
    private val quantityPrefix = Regex("""^\s*(\d{1,3})\s*[xX×*]\s+""")
    private val quantityLabel = Regex("""\b(?:qty|quantity|count)\s*[:.]?\s*(\d{1,3})\b""", RegexOption.IGNORE_CASE)
    private val trailingQuantity = Regex("""(?:^|\s)(\d{1,2})\s*$""")
    /** A count printed between two wide column gaps on the raw OCR line. */
    private val gappedCount = Regex("""\s{2,}(\d{1,2})\s{2,}""")
    /** A count in front of a product: "2  Coffee Mug" (wide gap) or "2 Coffee Mug" when priced twice. */
    private val leadingCount = Regex("""^(\d{1,2})(\s+)(?=\p{L})""")
    /** A duration right after a number: "1.5 years" is a warranty length, not a price. */
    private val durationWord =
        Regex("""^\s*(?:years?|yrs?|months?|mos?|days?|weeks?|wks?)\b""", RegexOption.IGNORE_CASE)
    /**
     * Where a product's own name ends: a printed duration ("1.5 years"), or a return, refund or
     * exchange clause. A policy word with no duration in it ("Extended Warranty Plan") is a name.
     */
    private val policyCut = Regex(
        """\b(?:\d+(?:[.,]\d+)?\s*(?:years?|yrs?|months?|mos?|days?|weeks?|wks?)|within\s+\d+|no\s+returns?|exchange\s+only)\b""",
        RegexOption.IGNORE_CASE,
    )
    /** Words that only ever label a total, a payment, a policy or a column, never a product. */
    private val labelWords = setOf(
        "total", "totals", "subtotal", "sub", "grand", "net", "amount", "due", "balance", "paid",
        "change", "cash", "card", "visa", "mastercard", "amex", "debit", "credit", "tender", "tendered",
        "tax", "vat", "gst", "hst", "pst", "sum", "qty", "quantity", "price", "unit", "each", "rate",
        "item", "items", "description", "product", "goods", "article", "discount", "saving", "savings",
        "points", "tip", "rounding", "round", "off", "warranty", "return", "returns", "refund",
        "exchange", "guarantee", "within", "day", "days", "week", "weeks", "year", "years", "month",
        "months", "thank", "you", "receipt", "invoice", "date", "time", "cashier", "customer", "copy",
        "to", "pay", "payment", "the", "of", "for", "and", "no", "number", "code", "sku", "uom", "ea", "pcs",
        "service", "charge", "surcharge", "shipping", "fee", "delivery",
    )

    /** Fixes spaced thousands OCR noise like "8, 500" -> "8,500" or "1 234.56" -> "1234.56". */
    private val commaSpacedGrouping = Regex("""(?<=\d),\s+(?=\d{3}(?!\d))""")
    private val dotSpacedGrouping = Regex("""(?<=\d)\.\s+(?=\d{3}(?!\d))""")
    /** A space between digit groups is a thousands separator only where the groups read as one. */
    private val spacedGroupCandidate =
        Regex("""(?<![\d.,])(\d{1,3})[ \u00A0](\d{3})(?!\d)([.,]\d{1,2}(?!\d))?""")
    private val currencyBeforeNumber = Regex("""(?i)(?:Rs\.?|PKR|INR|USD|EUR|GBP|[€£₹¥₩₨$])\s*$""")

    /** A unit word right after a number means the number is a count ("3 ITEMS"), not a price. */
    private val unitAfterNumber =
        Regex("""^\s*(?:items?|pcs|pc|pieces?|units?|nos?|qty|x)\b""", RegexOption.IGNORE_CASE)

    /** OCR letters inside a price token ("5OO", "1l0"); a token is repaired only when a digit ends it. */
    private val letterInNumberToken = Regex("""(?<![\p{L}\d])[\dOoIlSB][\dOoIlSB.,'’]*(?![\p{L}\d])""")

    private fun repairDigitLetters(line: String): String =
        letterInNumberToken.replace(line) { match ->
            val token = match.value
            val leadingLetters = token.takeWhile { !it.isDigit() }
            // A price may lose its first zero to an "O" ("O500"), but only then; a product code
            // such as "SO24" keeps its letters.
            val repairedStart = token.first().isDigit() ||
                (leadingLetters.length <= 2 && leadingLetters.all { it == 'O' || it == 'o' })
            if (token.length < 3 || !repairedStart || token.none(Char::isDigit)) {
                token
            } else {
                token.map { c ->
                    when (c) {
                        'O', 'o' -> '0'
                        'I', 'l' -> '1'
                        'S' -> '5'
                        'B' -> '8'
                        else -> c
                    }
                }.joinToString("")
            }
        }

    /** Numeric money token optionally followed by "/-" (common in PKR/INR receipts). */
    private val numberToken = Regex("""\d[\d.,'’]*(?:/-)?\d|\d+(?:/-)""")

    /** Trailing gap-separated bare integer for receipts omitting ".00" (e.g., "Router   8,500"). */
    private val trailingBareAmount = Regex("""(?:\s{2,}|[.·•]{2,}|\t)\s*([0-9][0-9,]{1,9})(?:/-)?\s*$""")

    // --- dates -------------------------------------------------------------------

    private val isoDate = Regex("""(?:^|[^\d])(\d{4})[/.\-](\d{1,2})[/.\-](\d{1,2})(?!\d)""")
    private val numericDate = Regex("""(?:^|[^\d])(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4}|\d{2})(?!\d)""")

    /** "20261226": only read beside a date label, so a reference number is never a date. */
    private val compactDate = Regex("""(?<!\d)(\d{4})(\d{2})(\d{2})(?!\d)""")
    private val dateLabel = Regex(
        """(?i)\b(?:date|dated|dt|issued|bill date|invoice date|purchase date)\b""",
    )

    // Matches "26 December 2026", "26th Dec 2026", "26-Dec-2026"
    private val dayBeforeMonthName = Regex(
        """(?:^|[^\d])(\d{1,2})(?:st|nd|rd|th)?[\s.,\-/]+([A-Za-z]{3,10})\.?[\s.,\-/]+(\d{4}|\d{2})(?!\d)""",
        RegexOption.IGNORE_CASE,
    )

    // Matches "December 26, 2026", "Dec 26th 2026", "Dec. 4, 2026"
    private val monthNameBeforeDay = Regex(
        """(?:^|[^\d])([A-Za-z]{3,10})\.?[\s.,\-/]+(\d{1,2})(?:st|nd|rd|th)?[\s.,\-/]+(\d{4}|\d{2})(?!\d)""",
        RegexOption.IGNORE_CASE,
    )

    private val monthNames: Map<String, Int> = buildMap {
        listOf(
            1 to listOf("jan", "january", "janvier", "januar", "enero", "gennaio", "janeiro", "januari"),
            2 to listOf("feb", "february", "fevrier", "februar", "febrero", "febbraio", "fevereiro", "februari"),
            3 to listOf("mar", "march", "mars", "marz", "maerz", "marzo", "marco", "maart"),
            4 to listOf("apr", "april", "avril", "abril", "aprile"),
            5 to listOf("may", "mai", "mayo", "maggio", "maio", "mei"),
            6 to listOf("jun", "june", "juin", "juni", "junio", "giugno", "junho"),
            7 to listOf("jul", "july", "juillet", "juli", "julio", "luglio", "julho"),
            8 to listOf("aug", "august", "aout", "agosto", "augustus"),
            9 to listOf("sep", "sept", "september", "septembre", "septiembre", "settembre", "setembro"),
            10 to listOf("oct", "october", "octobre", "oktober", "octubre", "ottobre", "outubro"),
            11 to listOf("nov", "november", "novembre", "noviembre", "novembro"),
            12 to listOf("dec", "december", "decembre", "dezember", "diciembre", "dicembre", "dezembro"),
        ).forEach { (month, names) -> names.forEach { put(it, month) } }
    }

    // --- money & currencies ------------------------------------------------------

    private val currencyGlyphs = "R\$€£₹¥₩₽₺₪฿₱₦₴₸₫\$"

    private val currencyCodes = listOf(
        "USD", "EUR", "GBP", "INR", "JPY", "CNY", "KRW", "RUB", "CAD", "AUD", "NZD", "CHF",
        "SEK", "NOK", "DKK", "PLN", "CZK", "HUF", "RON", "TRY", "BRL", "MXN", "ARS", "CLP",
        "COP", "ZAR", "AED", "SAR", "QAR", "KWD", "SGD", "HKD", "TWD", "THB", "IDR", "MYR",
        "PHP", "VND", "ILS", "EGP", "NGN", "PKR", "LKR", "BDT", "UAH", "KZT",
    )

    private val currencyCodeRegex = Regex("""\b(?:${currencyCodes.joinToString("|")})\b""")
    private val currencyPrefixNearNumber = Regex(
        """(?i)(?:Rs\.?|PKR|INR|CHF|AED|SAR|QAR|KWD|LKR|BDT|NT\$|HK\$|SG\$|S\$|A\$|C\$|NZ\$|R\$|USD|EUR|GBP|JPY|KRW|[$€£₹¥₩₽₺₪฿₱₦₴₸₫])\s*(?=\d)""",
    )
    private val currencySuffixNearNumber = Regex(
        """(?i)(?<=\d)\s*(?:PKR|INR|CHF|AED|SAR|USD|EUR|GBP|JPY|KRW|[$€£₹¥₩₽₺₪฿₱₦₴₸₫])""",
    )

    // --- summaries ---------------------------------------------------------------

    private val grandTotalWords = listOf(
        "grand total", "net total", "net amount", "total due", "amount due", "balance due",
        "total amount", "total paid", "amount paid", "total to pay", "total payable",
        "montant total", "gesamtbetrag", "importe total", "valor total", "total a pagar", "total ttc",
    )
    private val totalWords = listOf("total", "totale", "gesamt", "importe", "montant", "totaal")
    private val totalWordsExact = wordRegexes(listOf("sum", "suma"))
    private val subtotalWords = listOf(
        "subtotal", "sub-total", "sub total", "subtotale", "zwischensumme", "sous-total",
    )
    private val taxWords = wordRegexes(listOf("tax", "taxes", "vat", "gst", "hst", "pst", "sales tax"))

    private val paymentWords = listOf(
        "change", "cash", "tendered", "payment", "card", "visa", "mastercard", "amex",
        "eftpos", "debit", "credit", "balance", "paid",
    )
    private val discountWords = listOf(
        "discount", "saving", "saved", "coupon", "promotion", "loyalty", "points", "deposit",
        "tip", "gratuity", "rounding", "round off",
    )

    /** Whole words only: "exchange" contains "change" and is a policy, not the cash section. */
    private val paymentWordExact = wordRegexes(paymentWords)
    private val discountWordExact = wordRegexes(discountWords)

    // --- lines that are never a product ------------------------------------------

    private val metaWords = wordRegexes(
        listOf(
            "receipt", "invoice", "duplicate", "thank", "welcome", "signature", "cashier",
            "terminal", "register", "server", "transaction", "approval", "auth", "manager",
            "survey", "feedback", "date", "phone", "tel", "fax",
        ),
    )
    private val metaPhrases = listOf("customer copy", "please keep", "for your records")

    /**
     * A document that is not a completed purchase. Quotations, orders and delivery notes are
     * stored the same way, but their extraction is flagged so a quote is never mistaken for
     * a receipt that was paid.
     */
    private val nonPurchaseDocuments = listOf(
        "proforma invoice" to "proforma invoice",
        "purchase order" to "purchase order",
        "quotation" to "quotation",
        "quote #" to "quotation",
        "estimate only" to "estimate",
        "delivery note" to "delivery note",
        "packing slip" to "packing slip",
        "order confirmation" to "order confirmation",
        "not an invoice" to "draft document",
    )

    private val policyWords = listOf(
        "return polic", "returns polic", "return within", "return period", "return window",
        "return by", "return deadline", "may be returned", "return or exchange", "exchange or return",
        "exchange", "refund", "warranty", "guarantee", "protection plan", "valid until",
        "no returns", "no return", "non-returnable", "non-refundable", "final sale",
        "terms and conditions", "privacy",
    )

    private val streetRegex = Regex(
        """^\s*\d+[a-z]?\s+.*\b(street|st\.?|avenue|ave\.?|road|rd\.?|boulevard|blvd\.?|drive|dr\.?|lane|ln\.?|way|court|ct\.?|place|pl\.?|suite|ste\.?|highway|hwy\.?|parkway|pkwy\.?|circle|terrace)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val postalRegex = Regex("""\b[A-Z]{2}\s+\d{5}(?:-\d{4})?\b""")
    private val urlRegex = Regex("""(?:https?://|www\.|[\w.]+@[\w.]+\.[a-z]{2,})""", RegexOption.IGNORE_CASE)
    private val phoneRegex = Regex("""\b(?:tel|phone|fax|call)\b[^\n]{0,20}\d""", RegexOption.IGNORE_CASE)
    private val storeNumberRegex =
        Regex("""\bstore\s*(?:#|no\.?|number|id)\s*[A-Za-z0-9-]+""", RegexOption.IGNORE_CASE)

    private val stateCodes = setOf(
        "AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "FL", "GA", "HI", "ID", "IL", "IN",
        "IA", "KS", "KY", "LA", "ME", "MD", "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV",
        "NH", "NJ", "NM", "NY", "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN",
        "TX", "UT", "VT", "VA", "WA", "WV", "WI", "WY", "DC",
        "ON", "QC", "BC", "AB", "MB", "SK", "NS", "NB", "NL", "PE",
    )

    // --- references --------------------------------------------------------------

    private val referenceLabel = Regex(
        """\b(?:receipt|invoice|order|trans(?:action)?|txn|bill|ref(?:erence)?)\s*(?:#|no\.?|number|id)\s*[:#]?\s*([A-Za-z0-9][A-Za-z0-9\-]{3,})""",
        RegexOption.IGNORE_CASE,
    )

    private val serialLabel = Regex(
        """\b(?:serial|s/n|sn|imei)\s*(?:#|no\.?|number)?\s*[:#]?\s*([A-Za-z0-9][A-Za-z0-9\-]{3,})""",
        RegexOption.IGNORE_CASE,
    )

    /** A model number printed on a product's own line, so it stays with that product. */
    private val modelLabel = Regex(
        """\bmodel\s*(?:#|no\.?|number)?\s*[:#]?\s*([A-Za-z0-9][A-Za-z0-9\-/]{2,})""",
        RegexOption.IGNORE_CASE,
    )

    // --- merchant & products -----------------------------------------------------

    private val merchantLabel =
        Regex("""^\s*(?:merchant|store name|seller|vendor|shop)\s*[:\-]\s*(\S.*)$""", RegexOption.IGNORE_CASE)

    private val productHeadings = setOf(
        "item", "items", "product", "products", "description", "goods", "article",
        "articles", "particulars", "item name", "item description", "product name",
        "product description", "product info", "item details", "product details",
    )

    private val productLabel = Regex(
        """^\s*(?:item|product|description|goods|article|particulars)(?:\s*(?:name|description|details|info))?\s*[:.\-–]\s*(\S.*)$""",
        RegexOption.IGNORE_CASE,
    )

    private val rowLabels = productHeadings + setOf("qty", "quantity", "price", "each", "unit", "uom")

    private val tableColumnWords = wordRegexes(
        listOf("qty", "quantity", "price", "amount", "rate", "unit", "total", "code", "sku", "discount", "tax", "uom"),
    )

    private val merchantRejectWords = wordRegexes(
        listOf(
            "receipt", "invoice", "tax", "vat", "gst", "hst", "pst", "abn", "acn", "tel",
            "phone", "fax", "duplicate", "terminal", "thank", "signature", "customer",
        ),
    )
    private val merchantRejectSubstrings = listOf("@", "www", "http", "****", "....")

    private val merchantSloganPhrases = listOf(
        "thank you", "follow us", "visit us", "come again", "see you", "welcome to",
        "tell us", "rate us", "receipt enclosed", "please keep",
    )

    private val weakMerchantWords = wordRegexes(
        listOf(
            "total", "subtotal", "change", "card", "visa", "mastercard", "amex", "eftpos",
            "order", "server", "cashier", "date", "time", "amount", "balance", "qty",
            "item", "items", "price", "discount", "saving", "gift",
        ),
    )

    private val businessWords = listOf(
        "ltd", "limited", "inc", "llc", "gmbh", "corp", "company", "co.", "srl", "pty",
        " bv", " ag", "s.a", "sdn", "bhd",
    )

    private val retailWords = listOf(
        "store", "shop", "market", "cafe", "café", "coffee", "restaurant", "pharmacy",
        "boutique", "electronics", "outfitters", "supermarket", "bakery", "deli", "wine",
        "spirits", "gallery", "studio", "salon", "hardware", "supply", "grocer", "outlet",
        "appliance", "depot", "warehouse", "emporium", "mart", "traders",
    )

    // --- policies (digits + written number words) -------------------------------

    private val countTokenPattern =
        """(\d{1,3}(?:[.,]\d{1,2})?|twenty[\s\-]?one|twenty[\s\-]?eight|forty[\s\-]?five|zero|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|sixteen|seventeen|eighteen|nineteen|twenty|thirty|forty|fifty|sixty|ninety|a|an|single|couple)"""

    private val returnDaysRegex = Regex(
        """(?:returns?(?:\s+or\s+exchanges?)?|refunds?)(?:\s+(?:policy|window|period|deadline|terms))?[^a-z0-9]{0,20}(?:within|for|up\s+to|period)?[^a-z0-9]{0,12}$countTokenPattern\s*(day|days|d|week|weeks|wk|wks)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val dayReturnRegex = Regex(
        """\b$countTokenPattern[\s\-]+(day|days|week|weeks)[\s\-]+(?:returns?|refunds?|return\s+or\s+exchange)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val exchangeDaysRegex = Regex(
        """(?:exchanges?(?:\s+or\s+returns?)?|swap|replacement)(?:\s+(?:policy|window|period|deadline|terms))?[^a-z0-9]{0,20}(?:within|for|up\s+to|only\s+within|period)?[^a-z0-9]{0,12}$countTokenPattern\s*(day|days|d|week|weeks|wk|wks)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val dayExchangeRegex = Regex(
        """\b$countTokenPattern[\s\-]+(day|days|week|weeks)[\s\-]+exchanges?\b""",
        RegexOption.IGNORE_CASE,
    )

    private val warrantyYearsRegex = Regex(
        """(?:warranty|guarantee|coverage|covered)(?:\s+(?:policy|period|term|terms))?[^a-z0-9]{0,24}(?:for|valid\s+for|up\s+to|period)?[^a-z0-9]{0,12}$countTokenPattern\s*(?:year|years|yr|yrs)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val yearWarrantyRegex = Regex(
        """\b$countTokenPattern[\s\-]+(?:year|years|yr|yrs)[\s\-]+(?:limited\s+|manufacturer\s+|extended\s+)?(?:warranty|guarantee)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val warrantyMonthsRegex = Regex(
        """(?:warranty|guarantee|coverage|covered)(?:\s+(?:policy|period|term|terms))?[^a-z0-9]{0,24}(?:for|valid\s+for|up\s+to|period)?[^a-z0-9]{0,12}$countTokenPattern\s*(?:month|months|mo|mos)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val monthWarrantyRegex = Regex(
        """\b$countTokenPattern[\s\-]+(?:month|months|mo|mos)[\s\-]+(?:limited\s+|manufacturer\s+|extended\s+)?(?:warranty|guarantee)\b""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * A duration anywhere in a clause, without the policy word beside it: "Charger 6 months" and
     * "Laptop 2 years" in a split clause still say what they mean, and the clause's own policy
     * word has already told us which kind of duration it is.
     */
    private val anyYears = Regex(
        """$countTokenPattern\s*(?:year|years|yr|yrs)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val anyMonths = Regex(
        """$countTokenPattern\s*(?:month|months|mo|mos)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val anyDays = Regex(
        """$countTokenPattern\s*(day|days|d|week|weeks|wk|wks)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(text: String, defaultCurrency: String): Suggestion {
        // Keep spaced raw lines for gap-aware trailing integer detection before collapsing spaces.
        val rawLines = text.lines()
            .map { line ->
                repairDigitLetters(line)
                    .replace('\u00A0', ' ')
                    .replace('–', '-')
                    .replace('—', '-')
                    .replace('•', ' ')
                    .trim()
            }
            .filter { it.isNotEmpty() }
        if (rawLines.isEmpty()) return Suggestion()

        val lines = rawLines.map { whitespace.replace(it, " ") }
        // Item rows read the line with its column gaps, so "Headphones   1   199.00" keeps its
        // quantity apart from its price; the rest of the receipt reads single-spaced text.
        val columnLines = rawLines.map { collapseKeepingColumns(it) }
        val currency = guessCurrency(text, defaultCurrency)
        val fractionDigits = MoneyUtil.fractionDigits(currency)
        val dates = resolvedDates(lines, currency)
        val purchaseDate = guessDate(dates)
        val merchant = guessMerchant(lines)
        val attachedLines = mutableSetOf<Int>()
        val rawItems = guessItems(rawLines, columnLines, dates, purchaseDate, fractionDigits, attachedLines)
        // Clauses written on or under a product are that product's; only the rest describe the receipt.
        val policy = parsePolicies(lines, dates, purchaseDate, attachedLines, rawItems)
        val items = itemsWithPolicies(rawItems, policy, purchaseDate)

        val rawSubtotal = guessSubtotal(lines, fractionDigits)
        val rawTax = guessTax(lines, fractionDigits)
        val rawTotal = guessTotal(rawLines, lines, fractionDigits)
        val reconciled = checkTotal(
            reconcile(rawSubtotal, rawTax, rawTotal, fractionDigits),
            itemSum = items.takeIf { list -> list.isNotEmpty() && list.all { it.totalMinor != null } }
                ?.sumOf { it.totalMinor ?: 0L },
            fractionDigits = fractionDigits,
        )

        val product = guessProduct(lines, items)
        // Field-level validation: never force a mismatch to agree, but say plainly where the
        // receipt's own numbers disagree so the review screen can ask for a check.
        val itemSumAll = items.takeIf { list -> list.isNotEmpty() && list.all { it.totalMinor != null } }
            ?.sumOf { it.totalMinor ?: 0L }
        val warnings = buildList {
            items.forEach { item ->
                val qty = item.quantity
                val unit = item.unitPriceMinor
                val total = item.totalMinor
                if (qty != null && qty > 1 && unit != null && total != null &&
                    kotlin.math.abs(qty * unit - total) > qty
                ) {
                    add("${item.name}: $qty × the unit price does not add up to its line total — please check the quantity and price")
                }
                val source = item.sourceLine.orEmpty()
                if (unit == null && moneyOn(source, fractionDigits = fractionDigits).size > 1 &&
                    !hasExplicitUnitMarker(source)
                ) {
                    add("${item.name}: multiple amounts appear on the product line; confirm which amount is the final line total")
                }
            }
            val subtotal = reconciled.subtotalMinor
            val tax = reconciled.taxMinor
            val total = reconciled.totalMinor
            if (subtotal != null && tax != null && total != null &&
                kotlin.math.abs(subtotal + tax - total) > 1L
            ) {
                add("Subtotal plus tax does not match the receipt total — please check the printed amounts")
            }
            if (itemSumAll != null && subtotal != null && kotlin.math.abs(itemSumAll - subtotal) > 1L) {
                add("The item lines add up to ${formatMinor(itemSumAll, fractionDigits)} but the subtotal reads ${formatMinor(subtotal, fractionDigits)} — please check")
            } else if (itemSumAll != null && total != null && total != itemSumAll && subtotal == null && tax == null) {
                add("The item prices add up to ${formatMinor(itemSumAll, fractionDigits)} but the total reads ${formatMinor(total, fractionDigits)} — please check")
            }
        }
        val classification = OfflineClassifier.classifyReceipt(
            productTitle = product,
            itemNames = items.map { it.name },
            merchantName = merchant,
        )

        // A quotation or an order is not a receipt: say so rather than file it as one.
        val document = nonPurchaseDocuments
            .firstOrNull { (phrase, _) -> lines.any { it.lowercase(Locale.ROOT).contains(phrase) } }
            ?.second
        val documentWarnings = document?.let {
            listOf("This looks like a $it, not a completed purchase — check before saving")
        } ?: emptyList()

        return Suggestion(
            merchant = merchant,
            product = product,
            orderNumber = guessReference(lines),
            serialNumber = guessSerial(lines),
            date = purchaseDate,
            totalMinor = reconciled.totalMinor,
            subtotalMinor = reconciled.subtotalMinor,
            taxMinor = reconciled.taxMinor,
            repaired = reconciled.repairs,
            warnings = warnings + documentWarnings,
            currencyCode = currency,
            returnBy = policy.returnBy,
            warrantyEnd = policy.warrantyEnd,
            items = items,
            exchangeBy = policy.exchangeBy,
            noReturns = policy.noReturns,
            exchangeOnly = policy.exchangeOnly,
            policySummary = policy.summary,
            categoryName = classification.category.takeIf { it != "Other" || classification.confidence >= 0.5f },
            subcategory = classification.subcategory,
        )
    }

    // --- lines -------------------------------------------------------------------

    private fun normaliseWord(raw: String): String =
        diacritics.replace(Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD), "")

    /** Single spaces become one; a column gap (two or more spaces, as OCR prints between cells) stays. */
    private fun collapseKeepingColumns(raw: String): String =
        wideGap.split(raw.trim())
            .map { whitespace.replace(it, " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("  ")

    private fun wordRegexes(words: List<String>): List<Regex> =
        words.map { Regex("\\b${Regex.escape(it)}\\b", RegexOption.IGNORE_CASE) }

    private fun containsAnyWord(text: String, words: List<Regex>): Boolean =
        words.any { it.containsMatchIn(text) }

    private fun containsAny(text: String, words: List<String>): Boolean =
        words.any { text.contains(it) }

    // --- dates -------------------------------------------------------------------

    private data class DateMatch(
        val range: IntRange,
        val dayFirst: LocalDate? = null,
        val monthFirst: LocalDate? = null,
        val fixed: LocalDate? = null,
    )

    private data class DatedLine(val index: Int, val line: String, val date: LocalDate)

    private fun dateMatchesOn(line: String): List<DateMatch> {
        val matches = mutableListOf<DateMatch>()

        isoDate.findAll(line).forEach { match ->
            val date = localDate(
                year = match.groupValues[1].toIntOrNull(),
                month = match.groupValues[2].toIntOrNull(),
                day = match.groupValues[3].toIntOrNull(),
            )
            if (date != null) matches += DateMatch(range = match.range, fixed = date)
        }

        numericDate.findAll(line).forEach { match ->
            val first = match.groupValues[1].toIntOrNull()
            val second = match.groupValues[2].toIntOrNull()
            val year = expandYear(match.groupValues[3].toIntOrNull())
            if (first == null || second == null || year == null) return@forEach
            val dayFirst = localDate(year, month = second, day = first)
            val monthFirst = localDate(year, month = first, day = second)
            if (dayFirst == null && monthFirst == null) return@forEach
            matches += DateMatch(range = match.range, dayFirst = dayFirst, monthFirst = monthFirst)
        }

        dayBeforeMonthName.findAll(line).forEach { match ->
            val date = localDate(
                year = expandYear(match.groupValues[3].toIntOrNull()),
                month = monthIndex(match.groupValues[2]),
                day = match.groupValues[1].toIntOrNull(),
            )
            if (date != null) matches += DateMatch(range = match.range, fixed = date)
        }

        monthNameBeforeDay.findAll(line).forEach { match ->
            val date = localDate(
                year = expandYear(match.groupValues[3].toIntOrNull()),
                month = monthIndex(match.groupValues[1]),
                day = match.groupValues[2].toIntOrNull(),
            )
            if (date != null) matches += DateMatch(range = match.range, fixed = date)
        }

        if (dateLabel.containsMatchIn(line)) {
            compactDate.findAll(line).forEach { match ->
                val date = localDate(
                    year = match.groupValues[1].toIntOrNull(),
                    month = match.groupValues[2].toIntOrNull(),
                    day = match.groupValues[3].toIntOrNull(),
                )
                if (date != null) matches += DateMatch(range = match.range, fixed = date)
            }
        }

        return matches
    }

    private fun resolvedDates(lines: List<String>, currency: String): List<DatedLine> {
        val matches = lines.flatMapIndexed { index, line ->
            dateMatchesOn(line).map { match -> index to match }
        }
        if (matches.isEmpty()) return emptyList()

        val dayFirstOnly = matches.count { it.second.dayFirst != null && it.second.monthFirst == null }
        val monthFirstOnly = matches.count { it.second.monthFirst != null && it.second.dayFirst == null }
        val monthFirst = when {
            monthFirstOnly > dayFirstOnly -> true
            dayFirstOnly > monthFirstOnly -> false
            else -> currency.uppercase(Locale.ROOT) in OfflineDictionaries.monthFirstCurrencies
        }

        return matches.mapNotNull { (index, match) ->
            val date = match.fixed ?: if (monthFirst) match.monthFirst else match.dayFirst
            if (date == null) null else DatedLine(index, lines[index], date)
        }.sortedBy { it.index }
    }

    private fun guessDate(dates: List<DatedLine>): LocalDate? =
        (dates.firstOrNull { !isOtherKindOfDate(it.line) } ?: dates.firstOrNull())?.date

    private fun isOtherKindOfDate(line: String): Boolean =
        isReturnLine(line) || isExchangeLine(line) || isWarrantyLine(line) || containsAny(
            line.lowercase(Locale.ROOT),
            listOf("expir", "valid until", "best before", "use by", "deliver", "due", "offer", "renew"),
        )

    private fun localDate(year: Int?, month: Int?, day: Int?): LocalDate? {
        if (year == null || month == null || day == null) return null
        if (year !in 1990..2100 || month !in 1..12 || day !in 1..31) return null
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    private fun expandYear(year: Int?): Int? = when {
        year == null -> null
        year >= 100 -> year.takeIf { it in 1990..2100 }
        year >= 70 -> 1900 + year
        else -> 2000 + year
    }

    private fun monthIndex(raw: String): Int? {
        val word = normaliseWord(raw)
        return monthNames[word] ?: monthNames[word.take(3)]
    }

    // --- money -------------------------------------------------------------------

    private data class ParsedAmount(val minor: Long, val fraction: Boolean)

    private data class MoneyToken(val range: IntRange, val minor: Long)

    private fun normalizeNumericSeparators(line: String): String {
        var normalized = commaSpacedGrouping.replace(line, ",")
        normalized = dotSpacedGrouping.replace(normalized, ".")
        return spacedGroupCandidate.replace(normalized) { match ->
            val (left, right, decimal) = match.destructured
            val beforeCurrency = currencyBeforeNumber.containsMatchIn(normalized.substring(0, match.range.first))
            if (left.length in 2..3 || decimal.isNotEmpty() || beforeCurrency) left + right + decimal else match.value
        }
    }

    /**
     * Reads money amounts on a line, respecting [fractionDigits] so zero-decimal currencies
     * (JPY, KRW, VND) never multiply by 100 and spaced OCR groupings ("8, 500") stay accurate.
     */
    private fun moneyOn(
        line: String,
        fractionDigits: Int = 2,
        bare: Boolean = false,
        rawLine: String? = null,
    ): List<MoneyToken> {
        val text = normalizeNumericSeparators(line)
        val dateRanges = dateMatchesOn(text).map { it.range }
        val currencyRanges = buildList {
            currencyPrefixNearNumber.findAll(text).forEach { add(it.range) }
            currencySuffixNearNumber.findAll(text).forEach { add(it.range) }
        }

        val scale = 10.0.pow(fractionDigits).toLong()
        val maxMinor = 10_000_000L * scale

        val results = numberToken.findAll(text).mapNotNull { match ->
            if (dateRanges.any { range -> range.first <= match.range.first && match.range.last <= range.last }) {
                return@mapNotNull null
            }

            val before = text.getOrNull(match.range.first - 1)
            if (before == '#' || before == '-') return@mapNotNull null
            val prefixChunk = text.substring(maxOf(0, match.range.first - 8), match.range.first)
            if (Regex("""(?i)\bqty\s*[:.]?\s*$""").containsMatchIn(prefixChunk)) return@mapNotNull null

            val after = text.getOrNull(match.range.last + 1)
            // "1.5 years" is a warranty length, never a price.
            val durationTail = text.substring(match.range.last + 1, minOf(text.length, match.range.last + 12))
            if (durationWord.containsMatchIn(durationTail)) return@mapNotNull null
            // "3 ITEMS" is a count, not a price: a number followed by a unit word is not money.
            if (summaryRank(text) == 0) {
                val following = text.substring(match.range.last + 1, minOf(text.length, match.range.last + 10))
                if (unitAfterNumber.containsMatchIn(following)) return@mapNotNull null
            }
            val glyphNear = (before != null && currencyGlyphs.contains(before)) ||
                (after != null && currencyGlyphs.contains(after)) ||
                currencyRanges.any { cr ->
                    match.range.first in cr.first..(cr.last + 2) ||
                        match.range.last in (cr.first - 2)..cr.last
                }

            val amount = parseMoney(match.value, fractionDigits, scale, maxMinor) ?: return@mapNotNull null
            if (!amount.fraction && !glyphNear && !bare) return@mapNotNull null
            MoneyToken(match.range, amount.minor)
        }.toMutableList()

        // If no decimal/currency-tagged token found, recover trailing gap-separated whole-number price
        // (e.g., "Samsung Monitor     8,500" or "USB Hub ........ 3200") on item/summary lines.
        if (results.isEmpty() && !bare && rawLine != null) {
            val rawNormalized = normalizeNumericSeparators(rawLine)
            trailingBareAmount.find(rawNormalized)?.let { match ->
                val rawNum = match.groupValues[1]
                val digitsOnly = rawNum.filter(Char::isDigit)
                val asInt = digitsOnly.toLongOrNull()
                val looksLikeYear = !rawNum.contains(',') && digitsOnly.length == 4 && asInt in 1990L..2035L
                if (!looksLikeYear) {
                    val idxInCollapsed = text.lastIndexOf(rawNum)
                    val parsed = parseMoney(rawNum, fractionDigits, scale, maxMinor)
                    if (parsed != null && idxInCollapsed >= 0) {
                        results += MoneyToken(idxInCollapsed until (idxInCollapsed + rawNum.length), parsed.minor)
                    }
                }
            }
        }

        return results
    }

    private fun parseMoney(
        raw: String,
        fractionDigits: Int,
        scale: Long,
        maxMinor: Long,
    ): ParsedAmount? {
        val cleanedRaw = raw.removeSuffix("/-")
        val token = cleanedRaw.trim { it == '.' || it == ',' || it == '\'' || it == '’' }
        if (token.isEmpty()) return null

        val lastSeparator = token.indexOfLast { it == '.' || it == ',' }
        val fraction = if (lastSeparator >= 0) token.substring(lastSeparator + 1) else ""
        val isFraction = fractionDigits > 0 &&
            lastSeparator > 0 &&
            fraction.length in 1..2 &&
            fraction.all(Char::isDigit) &&
            token.substring(0, lastSeparator).any(Char::isDigit)

        val wholePart = if (isFraction) token.substring(0, lastSeparator) else token
        val whole = wholePart.filter(Char::isDigit).toLongOrNull() ?: return null
        val cents = if (isFraction && fractionDigits > 0) {
            fraction.padEnd(fractionDigits, '0').take(fractionDigits).toLongOrNull() ?: 0L
        } else {
            0L
        }
        val minor = whole * scale + cents

        return minor.takeIf { it in 1..maxMinor }?.let { ParsedAmount(it, isFraction) }
    }

    private val rupeeWord = Regex("""(?<![A-Za-z])Rs\.?(?![A-Za-z])""", RegexOption.IGNORE_CASE)

    /**
     * Reads the currency the receipt itself names. Markers with their own letters ("CA$", "NT$")
     * are exact; a bare "$" is the default's dollar when that currency uses one, otherwise USD; a
     * bare "Rs" or "₨" is the default's rupee when it is a rupee, otherwise PKR.
     */
    private fun guessCurrency(text: String, defaultCurrency: String): String {
        currencyCodeRegex.find(text)?.value?.let { return it }
        OfflineDictionaries.currencyMarkers
            .filter { (marker, _) -> marker.any(Char::isLetter) && marker != "Rs" && marker != "Rs." }
            .firstOrNull { (marker, _) -> text.contains(marker) }
            ?.let { return it.second }
        if (text.contains('₨') || rupeeWord.containsMatchIn(text)) {
            return if (defaultCurrency in OfflineDictionaries.rupeeCurrencies) defaultCurrency else "PKR"
        }
        if (text.contains('$')) {
            return if (defaultCurrency in OfflineDictionaries.dollarCurrencies) defaultCurrency else "USD"
        }
        OfflineDictionaries.currencyMarkers
            .firstOrNull { (marker, _) -> !marker.any(Char::isLetter) && text.contains(marker) }
            ?.let { return it.second }
        return defaultCurrency
    }

    // --- summaries ---------------------------------------------------------------

    private fun summaryRank(line: String): Int {
        // A product name can legitimately contain a financial word (for example,
        // "Total Wireless Headphones"). Only treat the line as a summary when the
        // amount-bearing text has no product name; a bare "TOTAL 216.00" remains a summary.
        if (moneyOn(line).isNotEmpty()) {
            val candidateName = itemName(line)
            if (candidateName.count(Char::isLetter) >= 2 && !isLabelName(candidateName)) return 0
        }
        val lower = line.lowercase(Locale.ROOT)
        if (subtotalWords.any { lower.contains(it) }) return 1
        if (grandTotalWords.any { lower.contains(it) }) return 3
        if (containsAnyWord(lower, totalWordsExact)) return 2
        if (totalWords.any { lower.contains(it) }) {
            return if (containsAnyWord(lower, taxWords)) 1 else 2
        }
        if (containsAnyWord(lower, taxWords)) return 1
        if (containsAnyWord(lower, paymentWordExact)) return 1
        if (containsAnyWord(lower, discountWordExact)) return 1
        return 0
    }

    private fun guessTotal(rawLines: List<String>, lines: List<String>, fractionDigits: Int): Long? {
        val ranked = lines.mapNotNull { line ->
            val rank = summaryRank(line)
            if (rank < 2) return@mapNotNull null
            val amount = moneyOn(line, fractionDigits = fractionDigits, bare = true).maxByOrNull { it.minor }
                ?: return@mapNotNull null
            rank to amount.minor
        }
        if (ranked.isEmpty()) {
            return lines.indices.flatMap { i ->
                moneyOn(lines[i], fractionDigits = fractionDigits, bare = false, rawLine = rawLines[i])
            }.maxOfOrNull { it.minor }
        }
        val best = ranked.maxOf { it.first }
        return ranked.filter { it.first == best }.maxOf { it.second }
    }

    private fun guessSubtotal(lines: List<String>, fractionDigits: Int): Long? =
        guessComponent(lines, fractionDigits) { lower -> subtotalWords.any { lower.contains(it) } }

    private fun guessTax(lines: List<String>, fractionDigits: Int): Long? =
        guessComponent(lines, fractionDigits) { lower ->
            containsAnyWord(lower, taxWords) && grandTotalWords.none { lower.contains(it) }
        }

    private fun guessComponent(
        lines: List<String>,
        fractionDigits: Int,
        predicate: (String) -> Boolean,
    ): Long? =
        lines.mapNotNull { line ->
            if (!predicate(line.lowercase(Locale.ROOT))) return@mapNotNull null
            moneyOn(line, fractionDigits = fractionDigits, bare = true).maxByOrNull { it.minor }?.minor
        }.maxOrNull()

    private data class Reconciled(
        val subtotalMinor: Long?,
        val taxMinor: Long?,
        val totalMinor: Long?,
        val repairs: List<String>,
    )

    /**
     * Checks `subtotal + tax == total` and safely repairs single unambiguous decimal OCR
     * `0 <-> 8` misreads when both subtotal and positive tax exist, without ever corrupting
     * whole-number prices (such as turning `4,800` into `4,000`).
     */
    private fun reconcile(
        subtotal: Long?,
        tax: Long?,
        total: Long?,
        fractionDigits: Int,
    ): Reconciled {
        if (subtotal == null || tax == null || total == null || tax <= 0L || subtotal <= 0L) {
            return Reconciled(subtotal, tax, total, emptyList())
        }
        if (total == subtotal + tax) return Reconciled(subtotal, tax, total, emptyList())
        if (fractionDigits == 0) return Reconciled(subtotal, tax, total, emptyList())

        val scale = 10.0.pow(fractionDigits).toLong()
        // Never mutate round-integer prices like 4,800.00 / 8,500.00 if all three are already round.
        if (total % scale == 0L && subtotal % scale == 0L && tax % scale == 0L) {
            return Reconciled(subtotal, tax, total, emptyList())
        }

        val candidates = mutableListOf<Pair<Reconciled, Int>>()
        for ((totalValue, totalSwaps) in safeDecimalVariants(total, fractionDigits)) {
            for ((subtotalValue, subtotalSwaps) in safeDecimalVariants(subtotal, fractionDigits)) {
                for ((taxValue, taxSwaps) in safeDecimalVariants(tax, fractionDigits)) {
                    if (totalValue != subtotalValue + taxValue) continue
                    val swaps = totalSwaps + subtotalSwaps + taxSwaps
                    if (swaps == 0) continue
                    val repairs = buildList {
                        if (totalValue != total) add("Total read as ${formatMinor(totalValue, fractionDigits)}")
                        if (subtotalValue != subtotal) add("Subtotal read as ${formatMinor(subtotalValue, fractionDigits)}")
                        if (taxValue != tax) add("Tax read as ${formatMinor(taxValue, fractionDigits)}")
                    }
                    candidates += Reconciled(subtotalValue, taxValue, totalValue, repairs) to swaps
                }
            }
        }
        if (candidates.isEmpty()) return Reconciled(subtotal, tax, total, emptyList())

        val fewestSwaps = candidates.minOf { it.second }
        val best = candidates.filter { it.second == fewestSwaps }.distinctBy { it.first }
        if (best.size != 1) return Reconciled(subtotal, tax, total, emptyList())
        return best.single().first
    }

    /** Only flips `0 <-> 8` in low-order digits (never leading magnitude digits). */
    private fun safeDecimalVariants(value: Long, fractionDigits: Int): List<Pair<Long, Int>> {
        val digits = value.toString()
        val minProtectedIndex = maxOf(1, digits.length - fractionDigits - 1)
        val positions = digits.indices.filter { idx ->
            idx >= minProtectedIndex && (digits[idx] == '0' || digits[idx] == '8')
        }
        val variants = mutableListOf(value to 0)
        positions.forEach { position -> variants += flipped(digits, listOf(position)) to 1 }
        return variants.distinctBy { it.first }
    }

    private fun flipped(digits: String, positions: List<Int>): Long {
        val characters = digits.toCharArray()
        positions.forEach { position ->
            characters[position] = if (characters[position] == '0') '8' else '0'
        }
        return String(characters).toLong()
    }

    private fun formatMinor(minor: Long, fractionDigits: Int): String {
        if (fractionDigits == 0) return minor.toString()
        val scale = 10.0.pow(fractionDigits).toLong()
        val whole = minor / scale
        val cents = (minor % scale).toString().padStart(fractionDigits, '0')
        return "$whole.$cents"
    }

    /**
     * Checks the total against what the receipt itself adds up to. A total contradicted by
     * subtotal + tax, or by the items, is re-read only when one digit-level misread explains
     * the difference exactly; otherwise it is left as printed.
     */
    private fun checkTotal(
        reconciled: Reconciled,
        itemSum: Long?,
        fractionDigits: Int,
    ): Reconciled {
        val total = reconciled.totalMinor
        if (total == null) {
            if (itemSum == null || itemSum <= 0L) return reconciled
            return reconciled.copy(
                totalMinor = itemSum,
                repairs = reconciled.repairs + "Total taken from the items (${
                    formatMinor(itemSum, fractionDigits)
                })",
            )
        }
        if (itemSum == null || itemSum <= 0L || total == itemSum) return reconciled
        // The subtotal and the tax already agreed with the total: leave the reading alone.
        if (reconciled.subtotalMinor != null || reconciled.taxMinor != null) return reconciled
        val repaired = matchToSum(total, itemSum, fractionDigits) ?: return reconciled
        return reconciled.copy(
            totalMinor = repaired,
            repairs = reconciled.repairs + "Total read as ${formatMinor(repaired, fractionDigits)}",
        )
    }

    /** The single digit-level misread of [total] that makes it [target], or null. */
    private fun matchToSum(total: Long, target: Long, fractionDigits: Int): Long? {
        if (target <= 0L) return null
        // One digit too many at the front ("850" read as "1850") or at the end ("500" as "5,000").
        val digits = total.toString()
        if (digits.length > 1 && digits.drop(1).toLongOrNull() == target) return target
        if (digits.length > 1 && total % 10L == 0L && total / 10L == target) return target
        // 0 <-> 8 in the low-order digits.
        if (safeDecimalVariants(total, fractionDigits).any { it.first == target }) return target
        return null
    }

    // --- policies (numeric & written words, return + exchange + warranty) --------

    private enum class PolicyKind { WARRANTY, RETURN, EXCHANGE }

    /** One policy clause of the receipt, with the line it was written on. */
    private data class PolicyStatement(
        val index: Int,
        val kind: PolicyKind,
        val months: Int? = null,
        val days: Int? = null,
        val date: LocalDate? = null,
        /** The clause as printed ("Laptop 2 years"), so a named clause reaches only its product. */
        val text: String = "",
    )

    private val genericPolicyContextWords = setOf(
        "from", "of", "the", "purchase", "delivery", "invoice", "date", "valid", "starting",
        "start", "ends", "end", "expire", "expires", "effective", "after", "manufacturer",
        "retailer", "seller", "store", "brand", "official", "limited", "extended", "parts",
        "labour", "labor", "coverage", "covered", "warranty", "guarantee", "return", "returns",
        "refund", "exchange", "exchanges", "policy", "period", "window", "deadline", "within",
        "days", "day", "weeks", "week", "months", "month", "years", "year", "yr", "yrs",
        "mo", "mos", "for", "up", "to", "only", "no", "and", "or", "all", "items", "products",
        "final", "sale", "non", "refundable", "returnable", "accepted", "allowed",
    )

    private data class PolicyResult(
        val returnBy: LocalDate? = null,
        val exchangeBy: LocalDate? = null,
        val warrantyEnd: LocalDate? = null,
        val noReturns: Boolean = false,
        val exchangeOnly: Boolean = false,
        val summary: String? = null,
        val statements: List<PolicyStatement> = emptyList(),
    )

    private fun parsePolicies(
        lines: List<String>,
        dates: List<DatedLine>,
        purchase: LocalDate?,
        attachedLines: Set<Int>,
        items: List<Item>,
    ): PolicyResult {
        val receiptPolicyLines = lines.withIndex()
            .filter { (index, _) -> index !in attachedLines }
            .map { it.value }
            .filterNot { hasNamedPolicySubject(it, items) }
        val noReturns = receiptPolicyLines.any { line ->
            OfflineDictionaries.noReturnPhrases.any { line.lowercase(Locale.ROOT).contains(it) }
        }
        val exchangeOnly = receiptPolicyLines.any { line ->
            OfflineDictionaries.exchangeOnlyPhrases.any { line.lowercase(Locale.ROOT).contains(it) }
        }

        val statements = mutableListOf<PolicyStatement>()
        lines.forEachIndexed { index, line ->
            // A clause already given to the product above it is that product's, not the receipt's.
            if (index in attachedLines) return@forEachIndexed
            if (!isPolicyLine(line)) return@forEachIndexed
            val lineDate = dates.firstOrNull { it.index == index }?.date
            // One printed line can carry several products' clauses ("Laptop 2 years, Charger
            // 6 months"): split it into clauses so each duration stays with its own product.
            // A clause after a comma may drop the policy word ("Charger 6 months"); it inherits
            // the line's kind when it carries that kind's duration.
            val segments = line.split(';', '•', '·')
                .flatMap { part -> part.split(',') }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            segments.forEach { segment ->
                // The clause's own policy word, or the line's when the clause names its product.
                val warrantyMonths = warrantyMonthsOn(segment)
                val returnDays = returnDaysOn(segment)
                val exchangeDays = exchangeDaysOn(segment)
                val kinds = mutableSetOf<PolicyKind>()
                if (isReturnLine(segment) || (isReturnLine(line) && returnDays != null)) {
                    kinds += PolicyKind.RETURN
                }
                if (isExchangeLine(segment) || (isExchangeLine(line) && exchangeDays != null)) {
                    kinds += PolicyKind.EXCHANGE
                }
                if (isWarrantyLine(segment) || (isWarrantyLine(line) && warrantyMonths != null)) {
                    kinds += PolicyKind.WARRANTY
                }
                kinds.forEach { kind ->
                    statements += PolicyStatement(
                        index = index,
                        kind = kind,
                        months = if (kind == PolicyKind.WARRANTY) warrantyMonths else null,
                        days = when (kind) {
                            PolicyKind.RETURN -> returnDays
                            PolicyKind.EXCHANGE -> exchangeDays
                            PolicyKind.WARRANTY -> null
                        },
                        date = lineDate,
                        text = segment,
                    )
                }
            }
        }
        val meaningful = statements.filter { it.date != null || it.days != null || it.months != null }

        // One statement settles the whole receipt; several belong to the products they were written for.
        fun receiptWide(kind: PolicyKind): PolicyStatement? {
            val matching = meaningful
                .filter { it.kind == kind && !hasNamedPolicySubject(it.text, items) }
                .map { it to resolveDate(it, purchase) }
            if (matching.isEmpty() || matching.any { (_, date) -> date == null }) return null
            val resolvedDates = matching.map { it.second }.distinct()
            return matching.first().first.takeIf { resolvedDates.size == 1 }
        }

        val warrantyStatement = receiptWide(PolicyKind.WARRANTY)
        val returnStatement = meaningful.firstOrNull {
            it.kind == PolicyKind.RETURN && !hasNamedPolicySubject(it.text, items)
        }?.takeIf { !noReturns && receiptWide(PolicyKind.RETURN) != null }
        val exchangeStatement = receiptWide(PolicyKind.EXCHANGE)

        val summaryParts = buildList {
            if (noReturns) add("Final sale / No returns")
            else returnStatement?.let { statement ->
                val days = statement.days
                add(if (days != null) "$days-day return" else "Return by its printed date")
            }
            if (exchangeOnly) add("Exchange only")
            else exchangeStatement?.let { statement ->
                val days = statement.days
                if (days != null && days != returnStatement?.days) add("$days-day exchange")
            }
            warrantyStatement?.let { statement ->
                val months = statement.months
                add(
                    when {
                        months == null -> "Warranty by its printed date"
                        months % 12 == 0 -> "${months / 12}-year warranty"
                        else -> "$months-month warranty"
                    },
                )
            }
        }

        return PolicyResult(
            returnBy = if (noReturns) null else resolveDate(returnStatement, purchase),
            exchangeBy = resolveDate(exchangeStatement, purchase),
            warrantyEnd = resolveDate(warrantyStatement, purchase),
            noReturns = noReturns,
            exchangeOnly = exchangeOnly,
            summary = summaryParts.joinToString(" • ").ifBlank { null },
            statements = meaningful,
        )
    }

    private fun resolveDate(statement: PolicyStatement?, purchase: LocalDate?): LocalDate? {
        if (statement == null) return null
        statement.date?.let { return it }
        if (purchase == null) return null
        statement.days?.let { return purchase.plusDays(it.toLong()) }
        statement.months?.let { return purchase.plusMonths(it.toLong()) }
        return null
    }

    /**
     * Gives each product its own policy. A clause beside or under a product belongs to it; a block
     * of clauses at the foot (or head) of the receipt belongs to the products one by one when there
     * is one clause per product, and to all of them only when the receipt states it once.
     */
    private fun itemsWithPolicies(
        items: List<Item>,
        policy: PolicyResult,
        purchaseDate: LocalDate?,
    ): List<Item> {
        if (items.isEmpty() || policy.statements.isEmpty()) return items
        val lines = items.mapNotNull { it.lineIndex }
        val firstLine = lines.minOrNull() ?: return items
        val lastLine = lines.maxOrNull() ?: return items
        val block = policy.statements
            .filter { it.index < firstLine || it.index > lastLine }
            .filterNot { hasNamedPolicySubject(it.text, items) }
        // A clause that names its product ("Warranty: Laptop 2 years, Charger 6 months") belongs
        // to that product alone, wherever on the receipt it was printed.
        var result = items.map { item ->
            policy.statements.fold(item) { current, statement ->
                val date = resolveDate(statement, purchaseDate)
                if (date != null && mentionsItem(statement.text, current)) {
                    current.withPolicy(statement.kind, date, statement)
                } else {
                    current
                }
            }
        }
        if (block.isEmpty()) return result

        PolicyKind.values().forEach { kind ->
            val clauses = block
                .filter { it.kind == kind }
                .map { it to resolveDate(it, purchaseDate) }
                .filter { (_, date) -> date != null }
            result = when {
                clauses.isEmpty() -> result
                clauses.size == 1 -> clauses.first().let { (statement, date) ->
                    result.map { item -> item.withPolicy(kind, date!!, statement) }
                }
                clauses.size == result.size -> result.mapIndexed { index, item ->
                    val (statement, date) = clauses[index]
                    item.withPolicy(kind, date!!, statement)
                }
                else -> result
            }
        }
        return result
    }

    /**
     * A policy can be product-specific even if its wording only names a short form of the product
     * ("Laptop" for "Apple MacBook Laptop"). Match a product name when every meaningful word in
     * the clause is present; separately, detect any non-policy subject so an unmatched named clause
     * is never mistaken for a shared receipt policy and spread across all products.
     */
    private fun hasNamedPolicySubject(clause: String, items: List<Item>): Boolean {
        if (items.any { mentionsItem(clause, it) }) return true
        val words = normaliseWord(clause).split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it.any(Char::isLetter) }
        // A written count ("seven", "two") is a duration, never the clause's subject.
        return words.any {
            it !in labelWords && it !in genericPolicyContextWords && it !in OfflineDictionaries.numberWords
        }
    }

    private fun mentionsItem(clause: String, item: Item): Boolean {
        if (clause.isBlank()) return false
        val clauseWords = normaliseWord(clause).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
        val nameWords = normaliseWord(item.name).split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in labelWords }
        if (nameWords.isEmpty()) return false
        return nameWords.all { it in clauseWords }
    }

    /** Fills in one kind of policy without overwriting what the product's own line already said. */
    private fun Item.withPolicy(kind: PolicyKind, date: LocalDate, statement: PolicyStatement): Item =
        when (kind) {
            PolicyKind.WARRANTY -> if (warrantyEnd == null) {
                copy(warrantyEnd = date, warrantyMonths = statement.months ?: warrantyMonths)
            } else {
                this
            }
            PolicyKind.RETURN -> if (returnBy == null) {
                copy(returnBy = date, returnDays = statement.days ?: returnDays)
            } else {
                this
            }
            PolicyKind.EXCHANGE -> if (exchangeBy == null) {
                copy(exchangeBy = date, exchangeDays = statement.days ?: exchangeDays)
            } else {
                this
            }
        }

    /** Warranty length of a clause, read with or without its policy word beside the count. */
    private fun warrantyMonthsOn(text: String): Int? =
        extractWarrantyMonths(text) ?: segmentMonths(text)

    private fun returnDaysOn(text: String): Int? = extractReturnDays(text) ?: segmentDays(text)

    private fun exchangeDaysOn(text: String): Int? = extractExchangeDays(text) ?: segmentDays(text)

    /** A duration in months stated anywhere in a clause: "2 years" is 24, "6 months" is 6. */
    private fun segmentMonths(text: String): Int? {
        anyYears.find(text)?.let { match ->
            val years = parseCountValue(match.groupValues[1])
            if (years != null && years > 0.0 && years <= 25.0) return (years * 12).roundToInt()
        }
        anyMonths.find(text)?.let { match ->
            val months = parseCountValue(match.groupValues[1])
            if (months != null && months > 0.0 && months <= 120.0) return months.roundToInt()
        }
        return null
    }

    /** A duration in days stated anywhere in a clause: "14 days" is 14, "two weeks" is 14. */
    private fun segmentDays(text: String): Int? {
        val match = anyDays.find(text) ?: return null
        val count = parseCountWord(match.groupValues[1]) ?: return null
        val unit = match.groupValues[2].lowercase(Locale.ROOT)
        val days = if (unit.startsWith("w")) count * 7 else count
        return days.takeIf { it in 1..365 }
    }

    private fun extractReturnDays(line: String): Int? {
        val m1 = returnDaysRegex.find(line)
        val m2 = dayReturnRegex.find(line)
        val match = m1 ?: m2 ?: return null
        val count = parseCountWord(match.groupValues[1]) ?: return null
        val unit = match.groupValues[2].lowercase(Locale.ROOT)
        val days = if (unit.startsWith("w")) count * 7 else count
        return days.takeIf { it in 1..365 }
    }

    private fun extractExchangeDays(line: String): Int? {
        val m1 = exchangeDaysRegex.find(line)
        val m2 = dayExchangeRegex.find(line)
        val match = m1 ?: m2 ?: return null
        val count = parseCountWord(match.groupValues[1]) ?: return null
        val unit = match.groupValues[2].lowercase(Locale.ROOT)
        val days = if (unit.startsWith("w")) count * 7 else count
        return days.takeIf { it in 1..365 }
    }

    /** Warranty length in whole months: "1.5 years" is 18, "6 months" is 6. */
    private fun extractWarrantyMonths(line: String): Int? {
        val yearMatch = warrantyYearsRegex.find(line) ?: yearWarrantyRegex.find(line)
        if (yearMatch != null) {
            val years = parseCountValue(yearMatch.groupValues[1])
            if (years != null && years > 0.0 && years <= 25.0) return (years * 12).roundToInt()
        }
        val monthMatch = warrantyMonthsRegex.find(line) ?: monthWarrantyRegex.find(line)
        if (monthMatch != null) {
            val months = parseCountValue(monthMatch.groupValues[1])
            if (months != null && months > 0.0 && months <= 120.0) return months.roundToInt()
        }
        return null
    }

    private fun parseCountWord(raw: String): Int? {
        raw.trim().toIntOrNull()?.let { return it }
        val normalized = raw.trim().lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")
        return OfflineDictionaries.numberWords[normalized]
            ?: OfflineDictionaries.numberWords[normalized.replace(" ", "-")]
    }

    /** A duration count, whole or fractional ("18", "1.5", "1,5", "seven"), as written. */
    private fun parseCountValue(raw: String): Double? {
        val trimmed = raw.trim()
        trimmed.replace(',', '.').toDoubleOrNull()?.let { return it }
        val normalized = trimmed.lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")
        val word = OfflineDictionaries.numberWords[normalized]
            ?: OfflineDictionaries.numberWords[normalized.replace(" ", "-")]
        return word?.toDouble()
    }

    private fun isReturnLine(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return lower.contains("return") || lower.contains("refund")
    }

    private fun isExchangeLine(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return lower.contains("exchange")
    }

    private fun isWarrantyLine(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return lower.contains("warrant") || lower.contains("guarantee")
    }

    private fun isPolicyLine(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return containsAny(lower, policyWords) || containsAny(lower, metaPhrases)
    }

    // --- references --------------------------------------------------------------

    private fun guessReference(lines: List<String>): String? {
        lines.forEach { line ->
            val value = referenceLabel.find(line)?.groupValues?.get(1) ?: return@forEach
            if (isUsableReference(value)) return value.trim('-', '/', ':')
        }
        return null
    }

    private fun guessSerial(lines: List<String>): String? {
        lines.forEach { line ->
            val value = serialLabel.find(line)?.groupValues?.get(1) ?: return@forEach
            if (isUsableReference(value)) return value.trim('-', '/', ':')
        }
        return null
    }

    private fun isUsableReference(value: String): Boolean {
        val reference = value.trim('-', '/', ':')
        if (reference.length !in 4..24) return false
        if (reference.none(Char::isDigit)) return false
        if (reference.count(Char::isLetter) > reference.length / 2 + 1) return false
        return true
    }

    private fun isReferenceLine(line: String): Boolean {
        val reference = referenceLabel.find(line)?.groupValues?.get(1)
        if (reference != null && isUsableReference(reference)) return true
        val serial = serialLabel.find(line)?.groupValues?.get(1)
        return serial != null && isUsableReference(serial)
    }

    // --- lines that are never a product ------------------------------------------

    private fun isStateLine(line: String): Boolean {
        val words = line.split(' ').filter { it.isNotBlank() }
        if (words.size !in 2..5) return false
        val last = words.last().trim(',', '.')
        if (last.length != 2 || last != last.uppercase(Locale.ROOT)) return false
        return last in stateCodes
    }

    private fun isMetaLine(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        if (storeNumberRegex.containsMatchIn(line)) return true
        if (phoneRegex.containsMatchIn(line)) return true
        if (urlRegex.containsMatchIn(line)) return true
        if (streetRegex.containsMatchIn(line)) return true
        if (postalRegex.containsMatchIn(line)) return true
        if (isStateLine(line)) return true
        if (dateMatchesOn(line).isNotEmpty()) return true
        if (isReferenceLine(line)) return true
        if (containsAnyWord(lower, metaWords)) return true
        return containsAny(lower, metaPhrases)
    }

    // --- merchant ----------------------------------------------------------------

    private fun guessMerchant(lines: List<String>): String? {
        lines.firstNotNullOfOrNull { line ->
            merchantLabel.find(line)?.groupValues?.get(1)
                ?.trim()
                ?.takeIf { it.count(Char::isLetter) >= 2 }
        }?.let { return it }

        val best = lines.take(MERCHANT_SEARCH_LINES)
            .mapIndexedNotNull { index, line -> merchantScore(index, line) }
            .maxByOrNull { it.second }
        if (best != null && best.second >= 1) return best.first

        return lines.firstOrNull { line ->
            looksLikeMerchant(line) && !containsAnyWord(line.lowercase(), weakMerchantWords)
        }?.let { name -> storeNumberRegex.replace(name, "").trim().ifBlank { name } }
    }

    private fun merchantScore(index: Int, line: String): Pair<String, Int>? {
        if (!looksLikeMerchant(line)) return null
        val name = storeNumberRegex.replace(line, "").trim().ifBlank { line }
        val lower = name.lowercase()
        val letters = name.count(Char::isLetter)

        var score = when (index) {
            0 -> 8
            1 -> 5
            2 -> 3
            3 -> 2
            else -> if (index < MERCHANT_SEARCH_LINES) 1 else 0
        }
        if (letters >= 3 && name == name.uppercase()) score += 4
        if (name.length in 6..34) score += 2
        if (businessWords.any { lower.contains(it) }) score += 4
        if (retailWords.any { lower.contains(it) }) score += 2
        if (containsAnyWord(lower, weakMerchantWords)) score -= 8
        if (name.any(Char::isDigit)) score -= 4
        if (name.length > 44) score -= 4
        if (name.endsWith(".") || name.endsWith(":") || name.endsWith(",")) score -= 2
        return name to score
    }

    private fun looksLikeMerchant(line: String): Boolean {
        if (line.length !in 3..60) return false
        if (line.count(Char::isLetter) < 3) return false
        val lower = line.lowercase(Locale.ROOT)
        if (containsAnyWord(lower, merchantRejectWords)) return false
        if (merchantRejectSubstrings.any { lower.contains(it) }) return false
        if (merchantSloganPhrases.any { lower.contains(it) }) return false
        if (dateMatchesOn(line).isNotEmpty()) return false
        if (streetRegex.containsMatchIn(line)) return false
        if (postalRegex.containsMatchIn(line)) return false
        if (isStateLine(line)) return false
        if (storeNumberRegex.containsMatchIn(line) && line.count(Char::isLetter) < 6) return false
        return true
    }

    // --- products & items (with per-item warranty, return & classification) --------

    private fun guessProduct(lines: List<String>, items: List<Item>): String? {
        lines.firstNotNullOfOrNull { line -> labelledProduct(line) }?.let { return it }
        lines.forEachIndexed { index, line ->
            if (isProductHeading(line)) {
                nextProductValue(lines, index)?.let { return it }
            }
        }
        return items.firstOrNull()?.name
    }

    private fun labelledProduct(line: String): String? {
        val value = productLabel.find(line)?.groupValues?.get(1) ?: return null
        val name = itemName(value)
        return name.takeIf { it.length in 2..60 && it.count(Char::isLetter) >= 2 && !isLabelName(it) }
    }

    private fun isProductHeading(line: String): Boolean {
        if (line.length > 30) return false
        if (moneyOn(line).isNotEmpty()) return false
        return whitespace.replace(line.trim(':', '.', '-', ' '), " ").lowercase(Locale.ROOT) in productHeadings
    }

    private fun nextProductValue(lines: List<String>, headingIndex: Int): String? {
        val limit = minOf(lines.size, headingIndex + 4)
        for (index in headingIndex + 1 until limit) {
            val line = lines[index]
            if (isProductHeading(line)) continue
            if (summaryRank(line) > 0) return null
            if (looksLikeTableHeader(line)) continue
            if (dateMatchesOn(line).isNotEmpty()) return null
            if (isMetaLine(line)) continue

            val name = itemName(line)
            if (name.length !in 2..60) continue
            if (name.count(Char::isLetter) < 2) continue
            if (isLabelName(name)) continue
            return name
        }
        return null
    }

    private fun looksLikeTableHeader(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return tableColumnWords.count { it.containsMatchIn(lower) } >= 2
    }

    private data class Row(val name: String, val quantity: Int?)

    /**
     * Reads the item table. A warranty, return or exchange written on or just after a product's
     * line belongs to that product alone, and every product is classified on its own name — the
     * shop's name never renames what was bought.
     */
    private fun guessItems(
        rawLines: List<String>,
        lines: List<String>,
        dates: List<DatedLine>,
        purchaseDate: LocalDate?,
        fractionDigits: Int,
        attachedLines: MutableSet<Int>,
    ): List<Item> {
        val items = mutableListOf<Item>()
        var pending: String? = null
        var pendingIndex = 0
        var pendingUnderHeading = false
        var headingSeen = false
        var inSummarySection = false
        var pendingQuantity: Int? = null
        val pendingPolicies = mutableListOf<Pair<String, LocalDate?>>()

        fun flushPendingPolicies() {
            if (items.isEmpty() || pendingPolicies.isEmpty()) return
            pendingPolicies.forEach { (policyLine, policyDate) ->
                attachPolicyLine(items, policyLine, policyDate, purchaseDate)
            }
            pendingPolicies.clear()
        }

        lines.forEachIndexed { index, line ->
            val rawLine = rawLines[index]

            if (summaryRank(line) > 0) {
                inSummarySection = true
                if (pending != null && pendingUnderHeading) {
                    addItem(items, pending.orEmpty(), null, null, null, pendingIndex, purchaseDate)
                    flushPendingPolicies()
                }
                pending = null
                pendingQuantity = null
                pendingPolicies.clear()
                pendingUnderHeading = false
                return@forEachIndexed
            }

            // A policy line is a product's own clause unless the line also prices a product.
            if (isPolicyLine(line) && !isProductRow(line, fractionDigits)) {
                val lineDate = dates.firstOrNull { it.index == index }?.date
                // Inside the item table the clause is the product's; above the table or below the
                // summary it is the receipt's, so it is left for the receipt-wide pass. A clause
                // under a product's name line is that product's even before its price arrives.
                val insideTable = !inSummarySection && (pending != null || items.isNotEmpty())
                if (insideTable && pending != null) {
                    // Between a product's name line and its price line: the clause is that
                    // pending product's, and the name must survive until the price arrives.
                    pendingPolicies += line to lineDate
                    attachedLines += index
                } else if (insideTable) {
                    attachPolicyLine(items, line, lineDate, purchaseDate)
                    attachedLines += index
                }
                if (!insideTable) pending = null
                return@forEachIndexed
            }

            // A quantity printed on its own line ("Qty: 2" under the name above it).
            standaloneQuantity(line)?.let { qty ->
                when {
                    pending != null -> pendingQuantity = qty
                    items.isNotEmpty() && items.last().quantity == null ->
                        items[items.lastIndex] = items.last().copy(quantity = qty)
                    else -> pendingQuantity = qty
                }
                return@forEachIndexed
            }

            // A line that prices a product is a product line even when it also prints a model or
            // a serial number: "Samsung TV S/N 12345 899.00" is what was bought.
            if (isMetaLine(line) && moneyOn(line, fractionDigits = fractionDigits, rawLine = rawLine).isEmpty()) {
                pending = null
                return@forEachIndexed
            }

            if (isProductHeading(line)) {
                headingSeen = true
                pending = null
                return@forEachIndexed
            }

            if (looksLikeTableHeader(line)) {
                headingSeen = true
                return@forEachIndexed
            }

            labelledProduct(line)?.let { label ->
                val prices = moneyOn(line, fractionDigits = fractionDigits, rawLine = rawLine)
                val row = rowName(line, prices, fractionDigits, rawLine)
                // A count printed after a labelled name is that product's, not part of its name.
                val (name, suffixCount) = splitTrailingCount(label)
                val qty = row.quantity ?: suffixCount ?: quantityOn(line) ?: pendingQuantity
                val amounts = lineAmounts(prices, qty, line)
                // The line names its own product, so clauses written under an earlier name that
                // never reached a price belong to nobody and are dropped rather than reassigned.
                pendingPolicies.clear()
                if (addItem(
                        items = items,
                        name = name,
                        quantity = qty,
                        totalMinor = amounts.second,
                        inlineLine = line,
                        lineIndex = index,
                        purchaseDate = purchaseDate,
                        unitPriceMinor = amounts.first,
                    )
                ) {
                    pendingQuantity = null
                    // A clause written on the product's own line belongs to that product alone.
                    if (isPolicyLine(line)) attachedLines += index
                    pending = null
                    return@forEachIndexed
                }
            }

            val prices = moneyOn(line, fractionDigits = fractionDigits, rawLine = rawLine)
            if (prices.isEmpty()) {
                if (looksLikeProductName(line, fractionDigits)) {
                    pending = itemName(line, fractionDigits)
                    pendingIndex = index
                    pendingUnderHeading = headingSeen
                }
                return@forEachIndexed
            }

            val row = rowName(line, prices, fractionDigits, rawLine)
            val fromPending = row.name.isBlank() && pending != null
            val name = row.name.ifBlank { pending.orEmpty() }
            val itemLineIndex = if (fromPending) pendingIndex else index
            val qty = row.quantity ?: quantityOn(line) ?: pendingQuantity
            val amounts = lineAmounts(prices, qty, line)
            pending = null
            pendingUnderHeading = false
            pendingQuantity = null
            if (name.isBlank()) return@forEachIndexed
            if (addItem(
                    items = items,
                    name = name,
                    quantity = qty,
                    totalMinor = amounts.second,
                    inlineLine = line,
                    lineIndex = itemLineIndex,
                    purchaseDate = purchaseDate,
                    unitPriceMinor = amounts.first,
                    sourceEvidence = if (fromPending) {
                        listOf(rawLines[itemLineIndex], rawLine).distinct().joinToString(" | ")
                    } else {
                        rawLine
                    },
                ) && fromPending
            ) {
                // Clauses printed between the name and its price are this product's alone.
                flushPendingPolicies()
            } else if (!fromPending) {
                pendingPolicies.clear()
            }
        }

        if (pending != null && pendingUnderHeading) {
            addItem(items, pending.orEmpty(), null, null, null, pendingIndex, purchaseDate)
            flushPendingPolicies()
        }
        return items
    }

    private fun attachPolicyLine(
        items: MutableList<Item>,
        line: String,
        lineDate: LocalDate?,
        purchaseDate: LocalDate?,
    ) {
        val last = items.last()
        // A clause under a product may name it instead of restating the policy word: "Laptop 2 years".
        val wMonths = if (isWarrantyLine(line)) warrantyMonthsOn(line) else null
        val wDate = lineDate?.takeIf { isWarrantyLine(line) }
            ?: wMonths?.let { months -> purchaseDate?.plusMonths(months.toLong()) }
        // Each window is read only from a clause that is about it: "Exchange within 30 days" is
        // never also the return window.
        val rDays = if (isReturnLine(line)) returnDaysOn(line) else null
        val rDate = lineDate?.takeIf { isReturnLine(line) }
            ?: rDays?.let { days -> purchaseDate?.plusDays(days.toLong()) }
        val xDays = if (isExchangeLine(line)) exchangeDaysOn(line) else null
        val xDate = lineDate?.takeIf { isExchangeLine(line) }
            ?: xDays?.let { days -> purchaseDate?.plusDays(days.toLong()) }
        // A clause already attached to the product is never overwritten by a later generic one.
        items[items.lastIndex] = last.copy(
            warrantyMonths = last.warrantyMonths ?: wMonths,
            warrantyEnd = last.warrantyEnd ?: wDate,
            returnDays = last.returnDays ?: rDays,
            returnBy = last.returnBy ?: rDate,
            exchangeDays = last.exchangeDays ?: xDays,
            exchangeBy = last.exchangeBy ?: xDate,
        )
    }

    private fun addItem(
        items: MutableList<Item>,
        name: String,
        quantity: Int?,
        totalMinor: Long?,
        inlineLine: String?,
        lineIndex: Int,
        purchaseDate: LocalDate?,
        unitPriceMinor: Long? = null,
        sourceEvidence: String? = null,
    ): Boolean {
        val clean = cleanInlinePolicyTail(name).trim()
        if (clean.length !in 2..60) return false
        if (isLabelName(clean)) return false
        if (clean.count(Char::isLetter) < 2) return false

        val wMonths = inlineLine?.let { extractWarrantyMonths(it) }
        val wEnd = wMonths?.takeIf { inlineLine != null && isWarrantyLine(inlineLine) }
            ?.let { months -> purchaseDate?.plusMonths(months.toLong()) }
        val rDays = inlineLine?.let { extractReturnDays(it) }
        val rBy = rDays?.takeIf { inlineLine != null && isReturnLine(inlineLine) }
            ?.let { days -> purchaseDate?.plusDays(days.toLong()) }
        val xDays = inlineLine?.let { extractExchangeDays(it) }
        val xBy = xDays?.takeIf { inlineLine != null && isExchangeLine(inlineLine) }
            ?.let { days -> purchaseDate?.plusDays(days.toLong()) }

        // A model or serial number printed on the product's own line belongs to that product,
        // and is kept out of its name.
        val model = inlineLine?.let { modelLabel.find(it)?.groupValues?.get(1) }
        val serial = inlineLine?.let { serialLabel.find(it)?.groupValues?.get(1) }
        val productName = stripIdentityLabels(clean, model, serial).ifBlank { clean }
        val classification = OfflineClassifier.classifyProduct(productName)
        items += Item(
            name = productName,
            quantity = quantity,
            totalMinor = totalMinor,
            unitPriceMinor = unitPriceMinor,
            warrantyMonths = wMonths,
            warrantyEnd = wEnd,
            returnDays = rDays,
            returnBy = rBy,
            exchangeDays = xDays,
            exchangeBy = xBy,
            categoryName = classification.category.takeIf { it != "Other" || classification.confidence >= 0.5f },
            subcategory = classification.subcategory,
            brand = classification.matchedBrand,
            modelNumber = model,
            serialNumber = serial,
            lineIndex = lineIndex,
            sourceLine = (sourceEvidence ?: inlineLine)?.trim()?.takeIf { it.isNotEmpty() },
        )
        return true
    }

    /** Removes a printed "Model: X" or "S/N Y" from a product's name, keeping it as its own field. */
    private fun stripIdentityLabels(name: String, model: String?, serial: String?): String {
        var text = name
        model?.let { value ->
            text = text.replace(
                Regex("""(?i)\bmodel\s*(?:#|no\.?|number)?\s*[:#]?\s*${Regex.escape(value)}\b"""),
                " ",
            )
        }
        serial?.let { value ->
            text = text.replace(
                Regex("""(?i)\b(?:serial|s/n|sn|imei)\s*(?:#|no\.?|number)?\s*[:#]?\s*${Regex.escape(value)}\b"""),
                " ",
            )
        }
        return whitespace.replace(text, " ").trim()
    }

    private fun cleanInlinePolicyTail(name: String): String =
        name.replace(
            Regex("""\s*[\(\[]?\b\d{1,2}[\s\-]*(?:yr|yrs|year|years|mo|mos|month|months)\s*(?:warranty|wty|guarantee)?[\)\]]?\s*$""", RegexOption.IGNORE_CASE),
            "",
        )

    private fun rowName(line: String, prices: List<MoneyToken>, fractionDigits: Int, rawLine: String? = null): Row {
        // Prices are located in the normalised text, so the name is cut from that same text.
        val text = normalizeNumericSeparators(line)
        val firstStart = prices.firstOrNull()?.range?.first ?: text.length
        val safeEnd = firstStart.coerceIn(0, text.length)
        var head = productPart(trimGlyphs(text.substring(0, safeEnd)))
        var quantity: Int? = null
        // A quantity marker is read before any label is stripped, so "Qty 1" is a count, not a name.
        quantityPrefix.find(head)?.let { match ->
            quantity = match.groupValues[1].toIntOrNull()
            head = head.removeRange(match.range)
        }
        quantityLabel.find(head)?.let { match ->
            quantity = quantity ?: match.groupValues[1].toIntOrNull()
            head = head.removeRange(match.range)
        }
        head = stripRowLabels(head.trim())
        if (quantity == null) {
            // "2   Coffee Mug   12.00": a count set off by a column gap, or "2 Coffee Mug" whose
            // price multiplies out to the two prices on the line.
            leadingCount.find(head)?.let { match ->
                val count = match.groupValues[1].toIntOrNull()
                val columnBreak = rawLine != null && leadingGappedCount.containsMatchIn(rawLine)
                if (count != null && count in 1..20 && (columnBreak || multipliesOut(count, prices))) {
                    quantity = count
                    head = head.removeRange(match.range)
                }
            }
        }
        if (quantity == null) {
            // "Headphones   1   199.00": a bare count is a quantity only when the receipt printed it
            // in its own column gap, so "iPad 2" keeps its model number.
            trailingQuantity.find(head)?.let { match ->
                val count = match.groupValues[1].toIntOrNull()
                // "Apple iPad 2   499.00": the word before the count already carries a digit, so
                // the bare number is part of the model name, not a quantity column — even though
                // the price column gap makes it look gapped.
                val previousWord = head.removeRange(match.range).trim()
                    .substringAfterLast(' ', "").trim()
                val modelLike = previousWord.any(Char::isDigit) && previousWord.any(Char::isLetter)
                val gapped = rawLine != null && gappedCount.findAll(rawLine).any { it.groupValues[1].toIntOrNull() == count }
                if (count != null && count in 1..20 && gapped && !modelLike) {
                    quantity = count
                    head = head.removeRange(match.range)
                }
            }
        }
        if (quantity == null) {
            // An explicit count after the name: "Mug ×2", "Mug x 2", "Mug 2 pcs".
            val (withoutCount, suffixCount) = splitTrailingCount(head)
            if (suffixCount != null) {
                quantity = suffixCount
                head = withoutCount
            }
        }
        return Row(itemName(head, fractionDigits), quantity)
    }

    /**
     * Splits an explicit count printed after a name ("Mug ×2", "Mug x 2", "Mug 2 pcs", "Mug 2 @").
     * The spaced forms cannot be a model suffix, so "iPad 2" and "Phone X2" keep their names.
     */
    private fun splitTrailingCount(text: String): Pair<String, Int?> {
        val match = Regex("""(\d{1,3})\s*@\s*$""").find(text)
            ?: Regex("""\s×\s*(\d{1,3})\s*$""").find(text)
            ?: Regex("""\s[xX]\s+(\d{1,3})\s*$""").find(text)
            ?: Regex("""(\d{1,3})\s*(?:pcs|pieces|units|items)\s*$""", RegexOption.IGNORE_CASE)
                .find(text)
            ?: return text to null
        val count = match.groupValues[1].toIntOrNull()
        if (count == null || count !in 1..999) return text to null
        return text.removeRange(match.range) to count
    }

    private fun trimGlyphs(text: String): String {
        val strippedSuffix = text.replace(
            Regex("""(?i)\s*(?:Rs\.?|PKR|INR|CHF|AED|SAR|USD|EUR|GBP|JPY|KRW)\s*$"""),
            "",
        )
        return strippedSuffix.trimEnd { it.isWhitespace() || currencyGlyphs.contains(it) || it == ':' || it == '#' }
            .trim()
    }

    /**
     * A per-unit amount is accepted only when the receipt labels it or the count and line total
     * independently confirm it. Two unlabelled amounts may be a before/after-discount pair, so the
     * last printed amount is the line total unless quantity arithmetic supports the unit mapping.
     */
    private fun hasExplicitUnitMarker(line: String): Boolean =
        Regex("""(?i)(@|per\s+(?:unit|item|piece|each)|\beach\b|/\s*ea\b)""")
            .containsMatchIn(line) || Regex("""^\s*\d{1,3}\s*[xX×*]\s+\S""").containsMatchIn(line)

    private fun lineAmounts(prices: List<MoneyToken>, quantity: Int?, line: String): Pair<Long?, Long?> {
        if (prices.isEmpty()) return null to null
        if (prices.size >= 2) {
            val arithmeticSupportsUnit = quantity != null && multipliesOut(quantity, prices)
            return if (hasExplicitUnitMarker(line) || arithmeticSupportsUnit) {
                prices.first().minor to prices.last().minor
            } else {
                null to prices.last().minor
            }
        }
        val price = prices.single().minor
        // "2 @ 500.00", "500.00 each", and the POS prefix "2 x Coffee Mug 500.00" all print a
        // price per unit, so the line total is the count times that price.
        val explicitUnit = hasExplicitUnitMarker(line)
        return if (explicitUnit && quantity != null && quantity > 1) {
            price to price * quantity
        } else if (explicitUnit) {
            // A per-unit price beside a count of one is still the line total.
            price to price
        } else {
            // One plain price is the line total; the unit price is derived when it is saved.
            null to price
        }
    }

    /** A quantity printed alone on its line ("Qty: 2", "2 pcs") with no product words or price. */
    private fun standaloneQuantity(line: String): Int? {
        // A line that carries a price is a priced product line, not a count of its own.
        if (moneyOn(line).isNotEmpty()) return null
        Regex("""^\s*(\d{1,3})\s*(?:pcs|pieces|units|items)\s*$""", RegexOption.IGNORE_CASE)
            .find(line)?.let { match ->
                return match.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 }
            }
        val match = quantityLabel.find(line) ?: return null
        val rest = line.removeRange(match.range)
        val words = normaliseWord(rest).split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() && !it.all(Char::isDigit) }
        if (words.any { it !in labelWords }) return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 }
    }

    private fun quantityOn(line: String): Int? {
        quantityLabel.find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        quantityPrefix.find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        // "Mug ×2", "Mug x 2": a count written after the name, before the price.
        Regex("""\s×\s*(\d{1,3})\b""").find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        return Regex("""\s[xX]\s+(\d{1,3})\b""").find(line)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun stripRowLabels(text: String): String {
        var rest = text.trim()
        while (rest.isNotEmpty()) {
            val first = rest.substringBefore(' ').trim(':', '.', '-')
            if (first.lowercase(Locale.ROOT) !in rowLabels) return rest
            rest = rest.removePrefix(rest.substringBefore(' ')).trim()
        }
        return rest
    }

    private fun looksLikeProductName(line: String, fractionDigits: Int): Boolean {
        if (line.length !in 2..60) return false
        if (line.count(Char::isLetter) < 2) return false
        if (isProductHeading(line) || looksLikeTableHeader(line)) return false
        if (isLabelName(itemName(line, fractionDigits))) return false
        if (moneyOn(line, fractionDigits = fractionDigits).isNotEmpty()) return false
        return true
    }

    /** The part of a line before any duration or return/exchange/warranty clause: "Sofa 1.5 years" is "Sofa". */
    private fun productPart(text: String): String {
        if (!(isPolicyLine(text) || isReturnLine(text) || isWarrantyLine(text) || isExchangeLine(text))) return text
        // The first clause that follows the name; a name that itself starts with a policy word is kept.
        val cut = policyCut.findAll(text).firstOrNull { it.range.first > 0 } ?: return text
        return text.substring(0, cut.range.first)
    }

    /** True for a name made only of label words ("Total", "Qty", "Warranty"): never a product. */
    private fun isLabelName(name: String): Boolean {
        val words = normaliseWord(name).split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        return words.isEmpty() || words.all { it in labelWords }
    }

    /** A line that prices a product, even when the same line also carries its warranty or return. */
    private fun isProductRow(line: String, fractionDigits: Int): Boolean {
        if (moneyOn(line, fractionDigits = fractionDigits).isEmpty()) return false
        val name = itemName(line, fractionDigits)
        return name.count(Char::isLetter) >= 2 && !isLabelName(name)
    }

    /** True when [count] units at the first price make the last one, to within rounding. */
    private fun multipliesOut(count: Int, prices: List<MoneyToken>): Boolean {
        if (prices.size < 2) return false
        return kotlin.math.abs(count * prices.first().minor - prices.last().minor) <= count
    }

    private fun itemName(line: String, fractionDigits: Int = 2): String {
        var text = normalizeNumericSeparators(productPart(quantityPrefix.replace(line, "")))
        moneyOn(text, fractionDigits = fractionDigits).sortedByDescending { it.range.first }.forEach { token ->
            text = text.removeRange(token.range)
        }
        text = text.replace(
            Regex("""(?i)\s*(?:Rs\.?|PKR|INR|CHF|AED|SAR)\s*$"""),
            "",
        )
        return leaderDots.replace(text, " ")
            .let { whitespace.replace(it, " ") }
            .trim()
            .trim('.', ',', ':', ';', '-', '$', '€', '£', '₹', '¥', '*', '@', '|', '#')
            .trim()
    }
}
