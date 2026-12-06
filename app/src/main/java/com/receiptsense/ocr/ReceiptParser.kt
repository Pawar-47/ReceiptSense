package com.receiptsense.ocr

import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale

/**
 * Turns OCR text into *suggestions*. Every field is optional and the review screen shows
 * them as editable proposals; nothing here ever overwrites something the person typed.
 *
 * A receipt is a document with a structure, and this parser reads that structure instead
 * of matching fixed field names: a line is a date, an amount, a store number, an address,
 * a policy sentence, a summary line or a product, and which one it is comes from its
 * shape and its neighbours. That is why "Store #108" is not a product and "Austin TX" is
 * not an item, and why "Item", "Product", "Description" and "Goods" all name a product.
 */
object ReceiptParser {

    /** One purchased line of an itemised receipt. */
    data class Item(
        val name: String,
        val quantity: Int? = null,
        val totalMinor: Long? = null,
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
        val currencyCode: String? = null,
        val returnBy: LocalDate? = null,
        val warrantyEnd: LocalDate? = null,
        val items: List<Item> = emptyList(),
    )

    /** A single purchase is never worth more than a million in its own currency. */
    private const val MAX_AMOUNT_MINOR = 100_000_000L
    private const val MAX_ITEMS = 30
    private const val MERCHANT_SEARCH_LINES = 14

    /** Currencies whose everyday writing puts the month first; everything else is day-first. */
    private val monthFirstCurrencies = setOf("USD")

    // --- text --------------------------------------------------------------------

    private val diacritics = Regex("\\p{M}+")
    private val whitespace = Regex("\\s+")
    private val leaderDots = Regex("""[.·•]{2,}|[-_=]{3,}""")
    private val quantityPrefix = Regex("""^\s*(\d{1,3})\s*[xX×*]\s+""")
    private val quantityLabel = Regex("""\bqty\s*[:.]?\s*(\d{1,3})\b""", RegexOption.IGNORE_CASE)
    private val trailingQuantity = Regex("""(?:^|\s)(\d{1,4})\s*$""")

    /** A space between digit groups is a thousands separator: "1 234,56" is one number. */
    private val digitGrouping = Regex("""(?<=\d)[ \u00A0](?=\d{3}(?!\d))""")

    /** Anything that could be a number: an amount, a quantity, a store number or a year. */
    private val numberToken = Regex("""\d[\d.,'’]*\d|\d""")

    // --- dates -------------------------------------------------------------------

    private val isoDate = Regex("""(?:^|[^\d])(\d{4})[/.\-](\d{1,2})[/.\-](\d{1,2})(?!\d)""")
    private val numericDate = Regex("""(?:^|[^\d])(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4}|\d{2})(?!\d)""")

    // The day and the year must be separated by something: "MAY 2026" is a month and a
    // year, not the twentieth of May.
    private val dayBeforeMonthName =
        Regex("""(?:^|[^\d])(\d{1,2})[\s.,\-/]+([A-Za-z]{3,10})\.?[\s.,\-/]+(\d{4}|\d{2})(?!\d)""")
    private val monthNameBeforeDay =
        Regex("""(?:^|[^\d])([A-Za-z]{3,10})\.?[\s.,\-/]+(\d{1,2})[\s.,\-/]+(\d{4}|\d{2})(?!\d)""")

    /** Month names in the Latin-script languages the on-device model can actually read. */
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

    // --- money -------------------------------------------------------------------

    /** A glyph in front of or behind a number means that the number is money. */
    private val currencyGlyphs = "R\$€£₹¥₩₽₺₪฿₱₦₴₸₫\$"

    private val currencyCodes = listOf(
        "USD", "EUR", "GBP", "INR", "JPY", "CNY", "KRW", "RUB", "CAD", "AUD", "NZD", "CHF",
        "SEK", "NOK", "DKK", "PLN", "CZK", "HUF", "RON", "TRY", "BRL", "MXN", "ARS", "CLP",
        "COP", "ZAR", "AED", "SAR", "QAR", "KWD", "SGD", "HKD", "TWD", "THB", "IDR", "MYR",
        "PHP", "VND", "ILS", "EGP", "NGN", "PKR", "LKR", "BDT", "UAH", "KZT",
    )

    /** Printed in upper case on receipts, so only upper case is read: no "try it" is TRY. */
    private val currencyCodeRegex = Regex("""\b(?:${currencyCodes.joinToString("|")})\b""")

    /** Longest first, so "R$" reads as Brazil instead of as a plain dollar. */
    private val currencyGlyphList = listOf(
        "R$" to "BRL", "$" to "USD", "€" to "EUR", "£" to "GBP", "₹" to "INR", "¥" to "JPY",
        "₩" to "KRW", "₽" to "RUB", "₺" to "TRY", "₪" to "ILS", "฿" to "THB", "₱" to "PHP",
        "₦" to "NGN", "₴" to "UAH", "₸" to "KZT", "₫" to "VND",
    )

    // --- summaries ---------------------------------------------------------------

    private val grandTotalWords = listOf(
        "grand total", "total due", "amount due", "balance due", "total amount", "total paid",
        "amount paid", "total to pay", "total payable", "montant total", "gesamtbetrag",
        "importe total", "valor total", "total a pagar", "total ttc",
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

    // --- lines that are never a product ------------------------------------------

    private val metaWords = wordRegexes(
        listOf(
            "receipt", "invoice", "duplicate", "thank", "welcome", "signature", "cashier",
            "terminal", "register", "server", "transaction", "approval", "auth", "manager",
            "survey", "feedback", "date", "phone", "tel", "fax",
        ),
    )
    private val metaPhrases = listOf("customer copy", "please keep", "for your records")

    private val policyWords = listOf(
        "return polic", "returns polic", "return within", "return period", "return by",
        "return deadline", "may be returned", "exchange", "refund", "warranty", "guarantee",
        "protection plan", "valid until", "no returns", "terms and conditions", "privacy",
    )

    /** "108 Market Avenue": a street address, never a merchant or a product. */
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

    /** "Receipt #90412", "Invoice No: 42", "Order 1029": the reference a retailer prints. */
    private val referenceLabel = Regex(
        """\b(?:receipt|invoice|order|trans(?:action)?|txn|bill|ref(?:erence)?)\s*(?:#|no\.?|number|id)\s*[:#]?\s*([A-Za-z0-9][A-Za-z0-9\-]{3,})""",
        RegexOption.IGNORE_CASE,
    )

    /** Only a printed serial number is a serial number; it is never guessed. */
    private val serialLabel = Regex(
        """\b(?:serial|s/n|sn|imei)\s*(?:#|no\.?|number)?\s*[:#]?\s*([A-Za-z0-9][A-Za-z0-9\-]{3,})""",
        RegexOption.IGNORE_CASE,
    )

    // --- merchant ----------------------------------------------------------------

    private val merchantLabel =
        Regex("""^\s*(?:merchant|store name|seller|vendor|shop)\s*[:\-]\s*(\S.*)$""", RegexOption.IGNORE_CASE)

    /**
     * Headings that introduce a product. A receipt says "Item", "Product", "Description",
     * "Goods" or "Article": the heading is the label, never the product itself.
     */
    private val productHeadings = setOf(
        "item", "items", "product", "products", "description", "goods", "article",
        "articles", "particulars", "item name", "item description", "product name",
        "product description", "product info", "item details", "product details",
    )

    /** A labelled product on one line: "Item: Headphones", "Product — USB-C cable". */
    private val productLabel = Regex(
        """^\s*(?:item|product|description|goods|article|particulars)(?:\s*(?:name|description|details|info))?\s*[:.\-–]\s*(\S.*)$""",
        RegexOption.IGNORE_CASE,
    )

    /** Labels that may open a table row and are not part of the product name. */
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

    /**
     * Lines that are a greeting or a request, never a shop: a receipt often prints them as
     * large as the store name, so they are removed before the name is scored.
     */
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
        "appliance", "depot", "warehouse", "emporium",
    )

    // --- policies ----------------------------------------------------------------

    private val returnDays =
        Regex("""(?:return|exchange|refund)[^0-9]{0,24}?(\d{1,3})\s*(?:day|days|d)\b""", RegexOption.IGNORE_CASE)
    private val dayReturn =
        Regex("""\b(\d{1,3})[ -]day\s*(?:return|exchange|refund)\b""", RegexOption.IGNORE_CASE)
    private val warrantyYears =
        Regex("""(?:warranty|guarantee)[^0-9]{0,28}?(\d{1,2})\s*(?:year|years|yr|yrs)\b""", RegexOption.IGNORE_CASE)
    private val yearWarranty =
        Regex("""\b(\d{1,2})[ -](?:year|yr)s?\s*(?:warranty|guarantee|limited)\b""", RegexOption.IGNORE_CASE)
    private val warrantyMonths =
        Regex("""(?:warranty|guarantee)[^0-9]{0,28}?(\d{1,2})\s*(?:month|months|mo)\b""", RegexOption.IGNORE_CASE)
    private val monthWarranty =
        Regex("""\b(\d{1,2})[ -](?:month|mo)s?\s*(?:warranty|guarantee|limited)\b""", RegexOption.IGNORE_CASE)

    fun parse(text: String, defaultCurrency: String): Suggestion {
        val lines = normaliseLines(text)
        if (lines.isEmpty()) return Suggestion()

        val currency = guessCurrency(text, defaultCurrency)
        val dates = resolvedDates(lines, currency)
        val purchaseDate = guessDate(dates)
        val items = guessItems(lines)
        val reconciled = reconcile(guessSubtotal(lines), guessTax(lines), guessTotal(lines))

        return Suggestion(
            merchant = guessMerchant(lines),
            product = guessProduct(lines, items),
            orderNumber = guessReference(lines),
            serialNumber = guessSerial(lines),
            date = purchaseDate,
            totalMinor = reconciled.totalMinor,
            subtotalMinor = reconciled.subtotalMinor,
            taxMinor = reconciled.taxMinor,
            repaired = reconciled.repairs,
            currencyCode = currency,
            returnBy = guessReturnBy(lines, dates, purchaseDate),
            warrantyEnd = guessWarrantyEnd(lines, dates, purchaseDate),
            items = items,
        )
    }

    // --- lines -------------------------------------------------------------------

    private fun normaliseLines(text: String): List<String> =
        text.lines()
            .map { line ->
                line.replace('\u00A0', ' ')
                    .replace('–', '-')
                    .replace('—', '-')
                    .replace('•', ' ')
                    .let { whitespace.replace(it, " ") }
                    .trim()
            }
            .filter { it.isNotEmpty() }

    private fun normaliseWord(raw: String): String =
        diacritics.replace(Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD), "")

    private fun wordRegexes(words: List<String>): List<Regex> =
        words.map { Regex("\\b${Regex.escape(it)}\\b", RegexOption.IGNORE_CASE) }

    private fun containsAnyWord(text: String, words: List<Regex>): Boolean =
        words.any { it.containsMatchIn(text) }

    private fun containsAny(text: String, words: List<String>): Boolean =
        words.any { text.contains(it) }

    // --- dates -------------------------------------------------------------------

    /**
     * One date found in one line. A numeric date is stored twice because "12/04/2026" is
     * December 4 in one convention and April 12 in the other; only the receipt can say.
     */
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

        return matches
    }

    private fun resolvedDates(lines: List<String>, currency: String): List<DatedLine> {
        val matches = lines.flatMapIndexed { index, line ->
            dateMatchesOn(line).map { match -> index to match }
        }
        if (matches.isEmpty()) return emptyList()

        // A date that only works one way round settles the convention for the whole receipt.
        val dayFirstOnly = matches.count { it.second.dayFirst != null && it.second.monthFirst == null }
        val monthFirstOnly = matches.count { it.second.monthFirst != null && it.second.dayFirst == null }
        val monthFirst = when {
            monthFirstOnly > dayFirstOnly -> true
            dayFirstOnly > monthFirstOnly -> false
            else -> currency.uppercase(Locale.ROOT) in monthFirstCurrencies
        }

        return matches.mapNotNull { (index, match) ->
            val date = match.fixed ?: if (monthFirst) match.monthFirst else match.dayFirst
            if (date == null) null else DatedLine(index, lines[index], date)
        }.sortedBy { it.index }
    }

    /**
     * The day of the purchase: the first date that is not a return-by, warranty or offer
     * date, because those describe another date than the one the receipt was issued on.
     */
    private fun guessDate(dates: List<DatedLine>): LocalDate? =
        (dates.firstOrNull { !isOtherKindOfDate(it.line) } ?: dates.firstOrNull())?.date

    private fun isOtherKindOfDate(line: String): Boolean =
        isReturnLine(line) || isWarrantyLine(line) || containsAny(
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

    private data class Money(val minor: Long, val fraction: Boolean)

    private data class MoneyToken(val range: IntRange, val minor: Long)

    /**
     * The amounts on a line. A number is money only when it carries a decimal fraction
     * ("299.00", "24,90") or sits next to a currency glyph ("$299", "42 €"), and on a
     * summary line a bare number counts too. That is what keeps "Store #108", a street
     * number, a ZIP code and "2 years" out of the prices.
     */
    private fun moneyOn(line: String, bare: Boolean = false): List<MoneyToken> {
        val text = digitGrouping.replace(line, "")
        val dateRanges = dateMatchesOn(text).map { it.range }

        return numberToken.findAll(text).mapNotNull { match ->
            if (dateRanges.any { range -> range.first <= match.range.first && match.range.last <= range.last }) {
                return@mapNotNull null
            }

            val before = text.getOrNull(match.range.first - 1)
            if (before == '#') return@mapNotNull null

            val after = text.getOrNull(match.range.last + 1)
            val glyphNear = (before != null && currencyGlyphs.contains(before)) ||
                (after != null && currencyGlyphs.contains(after))

            val amount = parseMoney(match.value) ?: return@mapNotNull null
            if (!amount.fraction && !glyphNear && !bare) return@mapNotNull null
            MoneyToken(match.range, amount.minor)
        }.toList()
    }

    private fun parseMoney(raw: String): Money? {
        val token = raw.trim { it == '.' || it == ',' || it == '\'' || it == '’' }
        if (token.isEmpty()) return null

        val lastSeparator = token.indexOfLast { it == '.' || it == ',' }
        val fraction = if (lastSeparator >= 0) token.substring(lastSeparator + 1) else ""
        val isFraction = lastSeparator > 0 &&
            fraction.length in 1..2 &&
            fraction.all(Char::isDigit) &&
            token.substring(0, lastSeparator).any(Char::isDigit)

        val wholePart = if (isFraction) token.substring(0, lastSeparator) else token
        val whole = wholePart.filter(Char::isDigit).toLongOrNull() ?: return null
        val cents = if (isFraction) fraction.padEnd(2, '0').take(2).toLongOrNull() ?: 0L else 0L
        val minor = whole * 100 + cents

        return minor.takeIf { it in 1..MAX_AMOUNT_MINOR }?.let { Money(it, isFraction) }
    }

    private fun guessCurrency(text: String, defaultCurrency: String): String {
        currencyCodeRegex.find(text)?.value?.let { return it }
        currencyGlyphList.firstOrNull { (glyph, _) -> text.contains(glyph) }?.let { return it.second }
        return defaultCurrency
    }

    // --- summaries ---------------------------------------------------------------

    /** 3 for "grand total", 2 for "total", 1 for a part of the bill, 0 for none. */
    private fun summaryRank(line: String): Int {
        val lower = line.lowercase(Locale.ROOT)
        if (subtotalWords.any { lower.contains(it) }) return 1
        if (grandTotalWords.any { lower.contains(it) }) return 3
        if (containsAnyWord(lower, totalWordsExact)) return 2
        if (totalWords.any { lower.contains(it) }) {
            // "VAT total" is the tax part of the bill, not the bill.
            return if (containsAnyWord(lower, taxWords)) 1 else 2
        }
        if (containsAnyWord(lower, taxWords)) return 1
        if (containsAny(lower, paymentWords)) return 1
        if (containsAny(lower, discountWords)) return 1
        return 0
    }

    private fun guessTotal(lines: List<String>): Long? {
        val ranked = lines.mapNotNull { line ->
            val rank = summaryRank(line)
            if (rank < 2) return@mapNotNull null
            val amount = moneyOn(line, bare = true).maxByOrNull { it.minor } ?: return@mapNotNull null
            rank to amount.minor
        }
        if (ranked.isEmpty()) {
            // No line names a total: the largest amount on the receipt is the best guess.
            return lines.flatMap { moneyOn(it) }.maxOfOrNull { it.minor }
        }
        val best = ranked.maxOf { it.first }
        return ranked.filter { it.first == best }.maxOf { it.second }
    }

    private fun guessSubtotal(lines: List<String>): Long? =
        guessComponent(lines) { lower -> subtotalWords.any { lower.contains(it) } }

    private fun guessTax(lines: List<String>): Long? =
        guessComponent(lines) { lower ->
            containsAnyWord(lower, taxWords) && grandTotalWords.none { lower.contains(it) }
        }

    private fun guessComponent(lines: List<String>, predicate: (String) -> Boolean): Long? =
        lines.mapNotNull { line ->
            if (!predicate(line.lowercase(Locale.ROOT))) return@mapNotNull null
            moneyOn(line, bare = true).maxByOrNull { it.minor }?.minor
        }.maxOrNull()

    private data class Reconciled(
        val subtotalMinor: Long?,
        val taxMinor: Long?,
        val totalMinor: Long?,
        val repairs: List<String>,
    )

    /**
     * A receipt adds up: subtotal plus tax is the total. When the OCR digits do not add up,
     * the only thing that can be wrong is a 0 read as an 8 or the other way round, so each
     * value is tried with one and then two of those digits flipped, and a single reading that
     * balances the receipt is used. When two readings both balance it, nothing is changed,
     * because a wrong guess would be worse than an honest question.
     */
    private fun reconcile(subtotal: Long?, tax: Long?, total: Long?): Reconciled {
        if (subtotal == null || tax == null || total == null) {
            return Reconciled(subtotal, tax, total, emptyList())
        }
        if (total == subtotal + tax) return Reconciled(subtotal, tax, total, emptyList())

        val candidates = mutableListOf<Pair<Reconciled, Int>>()
        for ((totalValue, totalSwaps) in variants(total)) {
            for ((subtotalValue, subtotalSwaps) in variants(subtotal)) {
                for ((taxValue, taxSwaps) in variants(tax)) {
                    if (totalValue != subtotalValue + taxValue) continue
                    val swaps = totalSwaps + subtotalSwaps + taxSwaps
                    if (swaps == 0) continue
                    val repairs = buildList {
                        if (totalValue != total) add("Total read as ${formatMinor(totalValue)}")
                        if (subtotalValue != subtotal) add("Subtotal read as ${formatMinor(subtotalValue)}")
                        if (taxValue != tax) add("Tax read as ${formatMinor(taxValue)}")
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

    /** The same number with one or two of its 0s and 8s flipped, and how many were flipped. */
    private fun variants(value: Long): List<Pair<Long, Int>> {
        val digits = value.toString()
        val positions = digits.indices.filter { digits[it] == '0' || digits[it] == '8' }
        val variants = mutableListOf(value to 0)

        positions.forEach { position -> variants += flipped(digits, listOf(position)) to 1 }
        for (first in positions.indices) {
            for (second in first + 1 until positions.size) {
                variants += flipped(digits, listOf(positions[first], positions[second])) to 2
            }
        }
        return variants.distinctBy { it.first }
    }

    private fun flipped(digits: String, positions: List<Int>): Long {
        val characters = digits.toCharArray()
        positions.forEach { position ->
            characters[position] = if (characters[position] == '0') '8' else '0'
        }
        return String(characters).toLong()
    }

    private fun formatMinor(minor: Long): String {
        val whole = minor / 100
        val cents = (minor % 100).toString().padStart(2, '0')
        return "$whole.$cents"
    }

    // --- policies ----------------------------------------------------------------

    private fun isReturnLine(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return lower.contains("return") || lower.contains("exchange") || lower.contains("refund")
    }

    private fun isWarrantyLine(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return lower.contains("warrant") || lower.contains("guarantee")
    }

    private fun isPolicyLine(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return containsAny(lower, policyWords) || containsAny(lower, metaPhrases)
    }

    private fun guessReturnBy(lines: List<String>, dates: List<DatedLine>, purchase: LocalDate?): LocalDate? {
        // An explicit return-by date beats a stated number of days.
        dates.firstOrNull { isReturnLine(it.line) }?.let { return it.date }
        if (purchase == null) return null

        lines.forEach { line ->
            val days = returnDays.find(line)?.groupValues?.get(1)?.toIntOrNull()
                ?: dayReturn.find(line)?.groupValues?.get(1)?.toIntOrNull()
                ?: return@forEach
            if (days in 1..365) return purchase.plusDays(days.toLong())
        }
        return null
    }

    private fun guessWarrantyEnd(lines: List<String>, dates: List<DatedLine>, purchase: LocalDate?): LocalDate? {
        dates.firstOrNull { isWarrantyLine(it.line) }?.let { return it.date }
        if (purchase == null) return null

        lines.forEach { line ->
            val years = warrantyYears.find(line)?.groupValues?.get(1)?.toIntOrNull()
                ?: yearWarranty.find(line)?.groupValues?.get(1)?.toIntOrNull()
                ?: return@forEach
            if (years in 1..25) return purchase.plusYears(years.toLong())
        }
        lines.forEach { line ->
            val months = warrantyMonths.find(line)?.groupValues?.get(1)?.toIntOrNull()
                ?: monthWarranty.find(line)?.groupValues?.get(1)?.toIntOrNull()
                ?: return@forEach
            if (months in 1..60) return purchase.plusMonths(months.toLong())
        }
        return null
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

        // Nothing scored, so the first line that still reads as a name is the store.
        return lines.firstOrNull { line ->
            looksLikeMerchant(line) && !containsAnyWord(line.lowercase(), weakMerchantWords)
        }?.let { name -> storeNumberRegex.replace(name, "").trim().ifBlank { name } }
    }

    /**
     * How much one line reads like the store. A receipt prints its name large and bold, which
     * the OCR returns as capitals, and it sits near the top: both are weighed, together with
     * the words a shop's name uses and the ones it never uses. The size the OCR reports is
     * not available, so capitals and length stand in for it rather than a fixed line.
     */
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

    // --- products ----------------------------------------------------------------

    /**
     * The product name: an explicit label ("Item: Headphones"), the name under a heading
     * ("Item" then "Headphones"), and otherwise the first name in the item table.
     */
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
        return name.takeIf { it.length in 2..60 && it.count(Char::isLetter) >= 2 }
    }

    /** "Item", "Product", "Description", "Goods": a heading, never the product itself. */
    private fun isProductHeading(line: String): Boolean {
        if (line.length > 30) return false
        if (moneyOn(line).isNotEmpty()) return false
        return line.trim(':','.','-',' ').lowercase(Locale.ROOT) in productHeadings
    }

    /**
     * The name under a heading: the first following line that describes something rather
     * than being another heading, a table header, a price or a date.
     */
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
            return name
        }
        return null
    }

    private fun looksLikeTableHeader(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        return tableColumnWords.count { it.containsMatchIn(lower) } >= 2
    }

    // --- items -------------------------------------------------------------------

    private data class Row(val name: String, val quantity: Int?)

    /**
     * The purchased products, and only those. A row is a name with a price, a name on the
     * line above its price ("Espresso Coffee Machine" then "Qty 1  299.00"), or a labelled
     * value ("Item: Headphones"). Addresses, store numbers, dates, summary lines and
     * policy sentences can never become an item.
     */
    private fun guessItems(lines: List<String>): List<Item> {
        val items = mutableListOf<Item>()
        val seen = mutableSetOf<String>()
        var pending: String? = null
        var pendingUnderHeading = false
        var headingSeen = false

        lines.forEach { line ->
            if (items.size >= MAX_ITEMS) return@forEach

            if (isMetaLine(line)) {
                pending = null
                return@forEach
            }

            if (isPolicyLine(line)) {
                pending = null
                return@forEach
            }

            if (summaryRank(line) > 0) {
                if (pending != null && pendingUnderHeading) {
                    addItem(items, seen, pending ?: "", null, null)
                }
                pending = null
                pendingUnderHeading = false
                return@forEach
            }

            if (isProductHeading(line)) {
                headingSeen = true
                pending = null
                return@forEach
            }

            if (looksLikeTableHeader(line)) {
                headingSeen = true
                return@forEach
            }

            labelledProduct(line)?.let { name ->
                val prices = moneyOn(line)
                if (addItem(items, seen, name, quantityOn(line), prices.lastOrNull()?.minor)) {
                    pending = null
                    return@forEach
                }
            }

            val prices = moneyOn(line)
            if (prices.isEmpty()) {
                if (looksLikeProductName(line)) {
                    pending = itemName(line)
                    pendingUnderHeading = headingSeen
                }
                return@forEach
            }

            val row = rowName(line)
            val name = row.name.ifBlank { pending.orEmpty() }
            pending = null
            pendingUnderHeading = false
            if (name.isBlank()) return@forEach
            addItem(items, seen, name, row.quantity ?: quantityOn(line), prices.last().minor)
        }

        if (pending != null && pendingUnderHeading) {
            addItem(items, seen, pending ?: "", null, null)
        }
        return items
    }

    private fun addItem(
        items: MutableList<Item>,
        seen: MutableSet<String>,
        name: String,
        quantity: Int?,
        totalMinor: Long?,
    ): Boolean {
        val clean = name.trim()
        if (clean.length !in 2..60) return false
        if (clean.count(Char::isLetter) < 2) return false
        if (!seen.add(clean.lowercase(Locale.ROOT))) return false
        items += Item(clean, quantity, totalMinor)
        return true
    }

    /** The name and quantity at the start of a row, before its price. */
    private fun rowName(line: String): Row {
        val prices = moneyOn(line)
        val firstStart = prices.firstOrNull()?.range?.first ?: line.length
        val head = stripRowLabels(trimGlyphs(line.substring(0, firstStart)))
        val quantityMatch = trailingQuantity.find(head)
        val quantity = quantityMatch?.groupValues?.get(1)?.toIntOrNull()
        val namePart = if (quantityMatch != null) head.removeRange(quantityMatch.range) else head
        return Row(itemName(namePart), quantity)
    }

    /** "Qty 1 $" → "Qty 1": the glyph belongs to the price, not to the name. */
    private fun trimGlyphs(text: String): String =
        text.trimEnd { it.isWhitespace() || currencyGlyphs.contains(it) || it == ':' || it == '#' }
            .trim()

    private fun quantityOn(line: String): Int? {
        quantityLabel.find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        return quantityPrefix.find(line)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun stripRowLabels(text: String): String {
        var rest = text.trim()
        while (rest.isNotEmpty()) {
            val first = rest.substringBefore(' ').trim(':','.','-')
            if (first.lowercase(Locale.ROOT) !in rowLabels) return rest
            rest = rest.removePrefix(rest.substringBefore(' ')).trim()
        }
        return rest
    }

    private fun looksLikeProductName(line: String): Boolean {
        if (line.length !in 2..60) return false
        if (line.count(Char::isLetter) < 2) return false
        if (isProductHeading(line) || looksLikeTableHeader(line)) return false
        if (moneyOn(line).isNotEmpty()) return false
        return true
    }

    /**
     * A name with its price taken out. Only money-shaped numbers are removed, so a model
     * number in a name ("WH-1000XM5") survives.
     */
    private fun itemName(line: String): String {
        var text = quantityPrefix.replace(line, "")
        moneyOn(text).sortedByDescending { it.range.first }.forEach { token ->
            text = text.removeRange(token.range)
        }
        return leaderDots.replace(text, " ")
            .let { whitespace.replace(it, " ") }
            .trim()
            .trim('.', ',', ':', ';', '-', '$', '€', '£', '₹', '¥', '*', '@', '|', '#')
            .trim()
    }
}
