package com.example.myfinance.util

import com.example.myfinance.data.Expense
import java.util.Locale

/**
 * General-purpose structural SMS transaction parser.
 *
 * Instead of maintaining per-message blacklists, every SMS goes through a 6-stage pipeline:
 *  1. Channel/sender validation (TRAI DLT `-P` promotional headers, personal phone numbers).
 *  2. Non-transactional intent filter (verification codes, failed/declined, future/scheduled
 *     tense, loans, marketing/T&C signals, EMI/mandate notices, credit-card bill repayments).
 *  3. Financial context check (must reference a currency or payment instrument).
 *  4. Verb-bound amount extraction (only accepts amounts grammatically bound to a completed
 *     transaction verb; rejects balances, limits, dues, minimum spend, max cashback, etc.).
 *  5. Directional EXPENSE vs INCOME classification (clause-level, handling outgoing transfers
 *     that also state the recipient was credited).
 *  6. Multi-stage merchant/store extraction with gateway-prefix stripping, VPA prettification,
 *     standalone multi-line fallback, and smart Title Case.
 */
object SmsTransactionParser {

    private data class BoundAmount(
        val amount: Double,
        val verbType: String, // "EXPENSE" or "INCOME"
        val verbStart: Int,
        val amountStart: Int,
        val amountEnd: Int
    )

    // ── Stage 1: Sender / Channel signals ──────────────────────────────────────────

    // Indian TRAI DLT promotional header suffix (e.g. JX-AXISMR-P, JM-SBICRD-P)
    private val promotionalSenderRegex = Regex("""(?i)-[p]$""")

    // Pure personal mobile numbers (optional +country code + 10-12 digits)
    private val personalPhoneSenderRegex = Regex("""^\+?\d{10,13}$""")

    // ── Stage 2: General non-transactional intent signals ──────────────────────────

    private val otpOrSecurityRegex = Regex(
        """(?i)\b(otp|one[\s-]?time[\s-]?password|verification\s+code|security\s+code|passcode|do\s+not\s+share|never\s+share|secret\s+code|cvv|mpin|login\s+code)\b"""
    )

    private val failedOrReversedBeforeCompleteRegex = Regex(
        """(?i)\b(is\s+declined|was\s+declined|been\s+declined|has\s+failed|was\s+failed|is\s+failed|txns?\s+failed|transaction\s+failed|payment\s+failed|transfer\s+failed|unsuccessful|not\s+successful|could\s+not\s+be\s+processed|cannot\s+be\s+processed|was\s+rejected|is\s+rejected)\b"""
    )

    // Grammatical future/scheduled/conditional tense attached to a transaction verb
    private val futureTenseVerbRegex = Regex(
        """(?i)\b(?:will|shall|would|may|might|could|going\s+to|scheduled\s+to|due\s+to|to)\s+(?:be\s+|get\s+|auto[\s-]?)?(?:debited|charged|deducted|auto[\s-]?debited|credited|collected|billed)\b"""
    )

    // Non-cashflow notices: pre-debit reminders, bill statements, mandate setup, EMI postings
    private val nonCashflowNoticeRegex = Regex(
        """(?i)\b(pre[\s-]?debit|payment\s+due|is\s+due\s+on|due\s+date|statement\s+(?:is\s+ready|generated|for)|e[\s-]?statement|total\s+(?:amt\.?|amount)\s+due|min(?:imum)?\s+(?:amt\.?|amount)\s+due|mandate\s+(?:created|registered|modified|paused|revoked|executed|cancelled|canceled|updated)|autopay\s+(?:mandate\s+)?(?:created|registered|modified|paused|revoked|cancelled|canceled|updated)|emi\s+(?:for\s+your|has\s+been\s+posted|is\s+posted|posted|converted|booking|confirmation|reminder|due|schedule|plan|dashboard)|(?:last|next|first|\d+(?:st|nd|rd|th))\s+emi\b|converted\s+(?:to|into)\s+emi|standing\s+instruction\s+(?:created|registered|modified|cancelled|revoked)|auto[\s-]?debit\s+(?:reminder|alert|notification|scheduled))\b"""
    )

    // Credit-card bill repayments / card-payment acknowledgements (avoids double-counting card swipes)
    private val creditCardBillRepaymentRegex = Regex(
        """(?i)\b(?:thank\s+you\s+for\s+(?:your\s+|the\s+)?payment|payment\s+(?:of\s+[^.,;]{0,25}?\s+)?(?:received|credited)\s+(?:towards|against|for)\s+(?:your\s+)?(?:[a-z]+\s+){0,3}(?:credit\s+)?card|towards\s+(?:your\s+)?(?:[a-z]+\s+){0,3}credit\s+card\s+(?:bill|dues?|payment|a/c|account|xx|ending)|credit\s+card\s+bill\s+payment\s+(?:received|successful|credited))\b"""
    )

    // Explicit user preference: never import or calculate any loan message
    private val loanKeywordRegex = Regex("""(?i)\bloans?\b""")

    // Universal marketing / promotional indicators (not tied to any single bank or brand)
    private val marketingSignalRegex = Regex(
        """(?i)(?:t\s*&\s*c\b|\bterms\s*(?:&|and)\s*conditions\b|\bterms\s+apply\b|\bpre[\s-]?approved\b|\bapply\s+now\b|\bknow\s+more\b|\blearn\s+more\b|\bclick\s+here\b|\bshop\s+now\b|\bbuy\s+now\b|\bbook\s+now\b|\bavail\s+now\b|\border\s+now\b|\bupgrade\s+now\b|\bactivate\s+now\b|\bhurry\b|\blimited\s+(?:period|time)\s+offer\b|\boffer\s+valid\b|\bvalid\s+(?:till|until|upto|up\s+to)\b|\bexciting\s+offers?\b|\bcongratulations\b|\bup\s+to\s+(?:rs\.?|inr|₹|\$|\d+%)|\bflat\s+\d+(?:\.\d+)?%?\s*(?:off|cashback|discount)\b|\b(?:earn|get|win|unlock|enjoy)\s+(?:up\s+to\s+|flat\s+|extra\s+)?\d+(?:\.\d+)?%?\*?\s*(?:extra\s+)?(?:cashback|rewards?|points?|off|discount)\b|\b(?:min\.?|max\.?)\s*(?:trxn|txn|transaction|spend|order|cashback|discount)\b|\buse\s+code\b|\bpromo\s*code\b|\bcoupon\s*code\b|\bvoucher\b|\beligible\s+for\b)"""
    )

    // ── Stage 3: Financial context check ───────────────────────────────────────────

    private val currencySymbolRegex = Regex("""(?i)(?:rs\.?|inr|₹|\$|€|£|usd|eur|gbp)""")

    private val instrumentKeywordRegex = Regex(
        """(?i)\b(a/c|ac|acct|account|card|ending|xx+\d|\*\d{3,}|upi|vpa|imps|neft|rtgs|atm|pos|wallet|bank|debit|credit|gpay|phonepe|paytm|bhim|mandate|autopay)\b"""
    )

    // ── Stage 4: Verb-bound amount extraction ──────────────────────────────────────

    private const val CURR = """(?:Rs\.?|INR|₹|\$|€|£|USD|EUR|GBP)"""
    private const val NUM = """(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)"""

    // Pattern A: Verb before amount — e.g. "debited for Rs 521.00", "Sent Rs.500", "debited by 250.0"
    private val debitVerbBeforeAmountRegex = Regex(
        """(?i)\b(debited|spent|paid|sent|withdrawn|transferred|trf|purchased|purchase\s+of|deducted|charged|used\s+for|txn\s+of|transaction\s+of|payment\s+of|debit\s+of|dr\.?)\b(?:[^.;\n]{0,42}?)(?:$CURR\s*$NUM|\b$NUM\s*(?:INR|Rs\.?|USD)\b|\b(?:by|for|of)\s+$NUM\b)"""
    )

    // Pattern B: Amount before verb — e.g. "Rs 500.00 debited", "INR 1,299.00 spent", "USD 45.00 charged"
    private val amountBeforeDebitVerbRegex = Regex(
        """(?i)(?:$CURR\s*$NUM|\b$NUM\s*(?:INR|Rs\.?|USD)\b)(?:[^.;\n]{0,28}?)\b(?:is|was|has\s+been|have\s+been|got)?\s*(debited|spent|paid|sent|withdrawn|transferred|deducted|charged|dr\.?)\b"""
    )

    // Pattern C: Credit verb before amount — e.g. "credited with Rs.2000", "Received Rs.500", "Refund of ₹250", "Reversal of Rs.500"
    private val creditVerbBeforeAmountRegex = Regex(
        """(?i)\b(credited(?:\s+back)?|deposited|received|refunded|refund\s+of|refund\s+processed|reversal\s+of|reversed|cashback\s+of|salary\s+of|credit\s+of|cr\.?)\b(?:[^.;\n]{0,42}?)(?:$CURR\s*$NUM|\b$NUM\s*(?:INR|Rs\.?|USD)\b|\b(?:by|with|of|for)\s+$NUM\b)"""
    )

    // Pattern D: Amount before credit verb — e.g. "Rs 50000.00 credited to your account", "Rs.1200 reversed"
    private val amountBeforeCreditVerbRegex = Regex(
        """(?i)(?:$CURR\s*$NUM|\b$NUM\s*(?:INR|Rs\.?|USD)\b)(?:[^.;\n]{0,28}?)\b(?:is|was|has\s+been|have\s+been|got)?\s*(credited(?:\s+back)?|deposited|received|refunded|reversed|cr\.?)\b"""
    )

    // Context immediately before an amount that marks it as a non-transaction figure (balance, limit, due, etc.)
    private val nonTransactionAmountPrefixRegex = Regex(
        """(?i)(?:avl\.?|avbl\.?|available|clr\.?|clear|closing|current|curr\.?|total|net|min(?:imum)?|max(?:imum)?|credit|card|daily|monthly|spend|sanctioned|approved|eligible|offer|reward|loyalty|outstanding|outst\.?|unbilled|billed|stmt\.?|statement)\s*(?:bal\.?|balance|lmt\.?|limit|due|amt\.?|amount|trxn\.?|txn\.?|spend|order|cashback|discount|points?|worth|of)?\s*[:\-]?\s*$"""
    )

    private val balancePrefixRegex = Regex("""(?i)(?:\bbal\.?|\bbalance|\blmt\.?|\blimit|\bworth|\bup\s*to|\bmin\.?\s*due|\bamt\.?\s*due|\bamount\s+due|\boutstanding|\bmax\.?|\bmin\.?)\s*[:\-]?\s*$""")

    // Context immediately after an amount that marks it as promotional/threshold rather than an actual spend
    private val nonTransactionAmountSuffixRegex = Regex(
        """(?i)^\s*(?:or\s+more|onwards|and\s+above|limit\b|bal\.?\b|balance\b|due\b|off\b|discount\b|cashback\b|voucher\b|points?\b|reward)"""
    )

    // Explicit "not / no amount" negation right before a transaction verb
    private val negatedVerbPrefixRegex = Regex(
        """(?i)\b(?:not|never|no\s+amount|if\s+not|was\s+not|is\s+not|has\s+not\s+been|haven't|hasn't|isn't|wasn't|if)\s+(?:been\s+)?$"""
    )

    // Recipient-credit clauses that still mean the transaction is an EXPENSE (outflow)
    private val recipientCreditedRegex = Regex(
        """\b(?:debited|sent|paid|transferred|trf|withdrawn|deducted)\b.*\b(?:credited\s+to\s+(?!your\b|a/c\b|ac\b|account\b|acct\b|xx|x\*|\*)|[;\-]\s*[A-Za-z0-9@._&'\-\s]{2,50}\s+credited\b|recipient\s+(?:has\s+)?(?:received|credited)|receiver\s+(?:has\s+)?(?:received|credited)|beneficiary\s+(?:has\s+)?(?:received|credited))""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // Explicit credit entering the user's OWN account
    private val userAccountCreditRegex = Regex(
        """(?i)\b(?:credited\s+to\s+(?:your|a/c|ac|account|acct|xx|x\*|\*)|credited\s+back|credited\s+with|credited\s+into\s+(?:your|a/c|account)|has\s+been\s+credited|is\s+credited|was\s+credited|received\s+(?:in\s+your|from|rs\.?|inr|₹|\$)|you\s+(?:have\s+)?received|refund\s+(?:of|credited|received|processed|initiated)|reversal\s+of|has\s+been\s+reversed|was\s+reversed|cashback\s+(?:of|credited|received)|salary\s+(?:of|credited|received)|deposited\s+(?:in|into|to)\s+(?:your|a/c|account))\b"""
    )

    // ── Account, Reference & Payment Mode regexes ──────────────────────────────────

    private val accountRegex = Regex(
        """(?i)(?:a/c|acct?|account|card|wallet)\s*(?:no\.?|number|ending|with|in)?\s*[:\s\-]*([xX*]*\d{3,6})\b"""
    )

    private val refNumberRegex = Regex(
        """(?i)(?:upi\s*[:/\s\-]|ref\.?\s*(?:no\.?|id|#)?\s*[:/\s\-]|utr\s*[:/\s\-]|txn\s*(?:id|no\.?)?\s*[:/\s\-]|rrn\s*[:/\s\-])\s*(\d{9,18})\b"""
    )

    private val cashWordRegex = Regex("""(?i)\bcash\b""")
    private val atmCashWithdrawalRegex = Regex(
        """(?i)\b(atm\s*(?:cash\s*)?(?:wdl|withdrawal|withdrawn|dispens(?:e|ed))|cash\s+withdrawn|withdrawn\s+(?:at|from)\s+(?:an?\s+)?atm|cash\s+withdrawal|cwdr|nfs\s+wdl|self\s+withdrawal|withdrawn\s+from\s+[\w\s]{0,24}\batm)\b"""
    )

    fun isAtmCashWithdrawal(messageBody: String): Boolean {
        if (atmCashWithdrawalRegex.containsMatchIn(messageBody)) return true
        val lower = messageBody.lowercase(Locale.US)
        return wordMatch(lower, "atm", "cwdr") &&
            wordMatch(lower, "withdrawn", "withdrawal", "wdl", "cash", "dispensed")
    }

    // ── Stage 6: Multi-stage universal merchant/store extraction ───────────────────

    private const val MERCHANT_END =
        """(?=\s+(?:on|using|via|through|ref\.?|refno|rrn|upi|utr|imps|neft|rtgs|avl\.?|avbl\.?|avail\.?|available|bal\.?|balance|lmt\.?|limit|date|time|if\s+not|not\s+u|not\s+you|not\s+done|for\s+more|to\s+dispute|to\s+block|to\s+report|to\s+know|to\s+view|call|sms|dial|helpline|credited|debited|a/c|ac|acct|account|with\s+your|from\s+your)\b|\.(?:\s|$)|[,;()\[\]\n\r]|$)"""

    private const val MERCHANT_BODY = """(?:vpa\s+|upi[-/:]\s*)?([A-Za-z0-9@._&'/*\-\s]{2,55}?)"""

    private val expenseMerchantPatterns = listOf(
        // Stage 1: Explicit key-value labels (works across banks globally)
        Regex("""(?i)\b(?:merchant(?:\s+name)?|store(?:\s+name)?|payee|beneficiary|vendor|info|remarks?)\s*[:\-]\s*$MERCHANT_BODY$MERCHANT_END"""),
        // Stage 2: ICICI / semicolon recipient pattern: "; ZOMATO credited."
        Regex("""(?i)[;]\s*([A-Za-z0-9@._&'/*\-\s]{2,50}?)\s+credited\b"""),
        // Stage 3: Unambiguous payment/transfer verbs + destination
        Regex("""(?i)\b(?:trf\s+to|transfer(?:red)?\s+to|paid\s+to|sent\s+to|spent\s+at|debited\s+at|purchase[d]?\s+at|used\s+at|charged\s+at|towards|benefiting)\s+$MERCHANT_BODY$MERCHANT_END"""),
        // Stage 4: Card "on <DATE> on <STORE>" or "on <DATE> at <STORE>" format (ICICI/Axis/HDFC/Citi)
        Regex("""(?i)\bon\s+\d{1,2}[-/\s](?:\d{1,2}|[a-z]{3,9})[-/\s]\d{2,4}(?:\s+\d{1,2}:\d{2}(?::\d{2})?(?:\s*[ap]m)?)?\s+(?:on|at)\s+$MERCHANT_BODY$MERCHANT_END"""),
        // Stage 5: Generic "at <STORE>"
        Regex("""(?i)\bat\s+$MERCHANT_BODY$MERCHANT_END"""),
        // Stage 6: Generic "to <STORE>" (strictly filtered against boilerplate verbs)
        Regex("""(?i)\bto\s+$MERCHANT_BODY$MERCHANT_END"""),
        // Stage 7: Semicolon trailing name without "credited" (e.g. "debited ... on 20-Dec-26; DMART.")
        Regex("""(?i);\s*([A-Za-z][A-Za-z0-9@._&'/*\-\s]{2,45}?)(?=\.(?:\s|$)|[,;(\n\r]|$)""")
    )

    private val incomeMerchantPatterns = listOf(
        Regex("""(?i)\b(?:merchant(?:\s+name)?|sender|remitter|from\s+a/c|info|remarks?)\s*[:\-]\s*$MERCHANT_BODY$MERCHANT_END"""),
        Regex("""(?i)\b(?:received\s+from|credited\s+by|deposited\s+by|from)\s+$MERCHANT_BODY$MERCHANT_END"""),
        Regex("""(?i)\bby\s+$MERCHANT_BODY$MERCHANT_END"""),
        Regex("""(?i)\bfor\s+$MERCHANT_BODY$MERCHANT_END""")
    )

    // Gateway / channel prefixes commonly prepended by card networks & aggregators
    private val gatewayPrefixRegex = Regex(
        """(?i)^(?:razorpay|rzp|payu|paytm|billdesk|ccavenue|phonepe|gpay|googlepay|amazonpay|freecharge|mobikwik|instamojo|stripe|paypal|square|ind|in|pos|ecom|upi|imps|neft|rtgs|vpa|www)\s*[\*:/\-]\s*"""
    )

    // Leading numeric MCC / terminal / store IDs when followed by actual store letters (e.g. "6011 DMART" -> "DMART")
    private val leadingStoreCodeRegex = Regex("""^(?:\d{3,6}[\s\-]+)+(?=[A-Za-z])""")

    // Random QR / machine-generated VPA handles (e.g. "paytmqr28100505@paytm", "q12345678@ybl")
    private val machineVpaRegex = Regex("""(?i)^(?:paytmqr|bharatpe\.?\d|q\d{5,}|merchant\d{4,}|pos\d{4,}|gpay-\d|upi\d{6,})""")

    private val noiseMerchants = setOf(
        "your", "your account", "your a/c", "your ac", "a/c", "ac", "account", "acct",
        "upi", "upi user", "bank", "date", "time", "rs", "inr", "usd", "merchant",
        "customer", "user", "recipient", "receiver", "beneficiary", "wallet",
        "card", "credit card", "debit card", "onecard", "one credit card", "atm",
        "savings", "savings account", "current account", "hdfc", "hdfc bank",
        "icici", "icici bank", "sbi", "state bank", "state bank of india",
        "axis", "axis bank", "kotak", "kotak bank", "kotak mahindra bank",
        "federal", "federal bank", "canara", "canara bank", "indusind",
        "indusind bank", "pnb", "punjab national bank", "yes bank", "idfc",
        "idfc first", "idfc first bank", "bob", "bank of baroda", "union bank",
        "indian bank", "rbl", "rbl bank", "hsbc", "citi", "citibank", "amex",
        "scb", "standard chartered", "au bank", "bandhan bank", "boi",
        "india", "info", "details", "alert", "sms", "na", "null", "unknown", "autopay"
    )

    private val boilerplateMerchantStarts = listOf(
        "your ", "a/c ", "ac ", "acct ", "account ", "card ", "savings ", "current ",
        "rs ", "rs.", "inr ", "usd ", "eur ", "gbp ",
        "block ", "dispute ", "report ", "avoid ", "know ", "check ", "view ",
        "download ", "update ", "manage ", "verify ", "claim ", "enjoy ", "earn ",
        "get ", "see ", "opt ", "stop ", "change ", "set ", "reset ", "link ",
        "register ", "enable ", "disable ", "avail ", "track ", "raise ", "call ",
        "sms ", "forward ", "contact ", "reach ", "submit ", "help ", "keep ",
        "protect ", "secure ", "pay ", "read ", "click ", "visit ", "login ",
        "log in ", "if not", "not you", "not done", "dear ", "thank ", "thanks ",
        "avail ", "avl ", "avbl ", "bal ", "balance ", "total ", "min ", "max ",
        "upi ref", "ref no", "txn id", "utr "
    )

    private val preservedAcronyms = setOf(
        "UPI", "ATM", "KFC", "PVR", "INOX", "HPCL", "BPCL", "IOCL", "IRCTC",
        "BMTC", "BESCOM", "TNEB", "MSEDCL", "EMI", "LIC", "TV", "AC", "HP", "LG", "JIO",
        "MCD", "BHP", "TCS", "HCL", "IBM", "SMS", "POS", "IMPS", "NEFT", "RTGS"
    )

    // Lines that are clearly metadata rather than a standalone merchant name in multi-line bank SMS
    private val nonMerchantLineRegex = Regex(
        """(?i)(?:^\s*(?:dear|hi|hello|thank|thanks|alert|update|note|info|if\s+not|not\s+you|to\s+block|to\s+report|to\s+dispute|call|visit|click|http|www\.|avl|avbl|available|bal|balance|lmt|limit|curr|total|min|ref|utr|upi\s*[:#]|rrn|txn|transaction|spent|debited|credited|paid|sent|received|withdrawn|transferred|card\s+no|a/c|acct|account)\b|\b(?:bank\s+card|credit\s+card|debit\s+card|card\s+no\.?|card\s+ending|a/c\s*no\.?|acct\.?\s*no\.?|account\s+no\.?)\b|\d{1,2}[-/]\d{1,2}[-/]\d{2,4}|\d{1,2}:\d{2}|(?:rs\.?|inr|₹|\$)\s*\d|https?://|^[xX*\d\s\-/:.]+$)"""
    )

    // ── Public API ─────────────────────────────────────────────────────────────────

    fun isLoanMessage(text: String?): Boolean {
        return !text.isNullOrBlank() && loanKeywordRegex.containsMatchIn(text)
    }

    fun isIgnoredOrPromotional(messageBody: String, sender: String?): Boolean {
        if (messageBody.isBlank()) return true

        // Stage 1: Sender / channel check
        if (!sender.isNullOrBlank()) {
            val trimmedSender = sender.trim()
            if (promotionalSenderRegex.containsMatchIn(trimmedSender)) return true
            if (personalPhoneSenderRegex.matches(trimmedSender)) return true
        }

        // Stage 2: General non-transactional intent checks
        if (loanKeywordRegex.containsMatchIn(messageBody)) return true
        if (otpOrSecurityRegex.containsMatchIn(messageBody)) return true
        if (failedOrReversedBeforeCompleteRegex.containsMatchIn(messageBody)) return true
        if (nonCashflowNoticeRegex.containsMatchIn(messageBody)) return true
        if (creditCardBillRepaymentRegex.containsMatchIn(messageBody)) return true
        if (marketingSignalRegex.containsMatchIn(messageBody)) return true

        // Future/scheduled tense (ignore if there is NO past-tense completed verb in the message)
        if (futureTenseVerbRegex.containsMatchIn(messageBody)) {
            val withoutFuture = futureTenseVerbRegex.replace(messageBody, "")
            val hasCompletedVerb = Regex("""(?i)\b(debited|credited|spent|paid|sent|withdrawn|transferred|deducted|charged|received|deposited)\b""")
                .containsMatchIn(withoutFuture)
            if (!hasCompletedVerb) return true
        }

        return false
    }

    /**
     * Extracts a bank/UPI transaction reference number (9-18 digits) if present,
     * used to deduplicate duplicate alerts for the same transaction.
     */
    fun extractReferenceNumber(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return refNumberRegex.find(text)?.groupValues?.get(1)
    }

    fun isGenericMerchant(name: String?): Boolean {
        if (name.isNullOrBlank()) return true
        val lower = name.trim().lowercase()
        return lower == "unknown merchant" ||
            lower == "income source" ||
            lower == "salary credit" ||
            lower == "refund" ||
            lower == "cashback"
    }

    fun parse(messageBody: String, sender: String?, timestamp: Long): Expense? {
        if (messageBody.isBlank()) return null

        // Stages 1 & 2: Reject non-transactional messages structurally
        if (isIgnoredOrPromotional(messageBody, sender)) return null

        // Stage 3: Must have financial context (currency symbol or bank/payment instrument)
        val hasCurrency = currencySymbolRegex.containsMatchIn(messageBody)
        val hasInstrument = instrumentKeywordRegex.containsMatchIn(messageBody)
        if (!hasCurrency && !hasInstrument) return null

        // Stage 4: Extract ONLY a verb-bound transaction amount (never a balance/limit/due figure)
        val boundAmount = extractBoundAmount(messageBody) ?: return null
        if (boundAmount.amount <= 0.0) return null

        // Stage 5: Directional classification (EXPENSE vs INCOME vs TRANSFER for ATM cash withdrawals)
        val rawDirection = classifyDirection(messageBody, boundAmount)
        val isAtmWithdrawal = rawDirection == "EXPENSE" && isAtmCashWithdrawal(messageBody)
        val transactionType = if (isAtmWithdrawal) "TRANSFER" else rawDirection

        // Stage 6: Account, merchant, and payment mode
        val account = extractAccount(messageBody) ?: sender?.takeIf { it.isNotBlank() } ?: "Unknown Account"
        val extractedMerchant = extractMerchant(messageBody, rawDirection)
        val merchant = if (isAtmWithdrawal && isGenericMerchant(extractedMerchant)) {
            "ATM Cash Withdrawal"
        } else {
            extractedMerchant
        }
        val paymentMode = if (isAtmWithdrawal) "CASH" else detectPaymentMode(messageBody)

        return Expense(
            amount = boundAmount.amount,
            date = timestamp,
            account = account,
            merchantName = merchant,
            categoryId = null,
            smsRawContent = messageBody.trim(),
            paymentMode = paymentMode,
            transactionType = transactionType,
            smsSender = sender?.trim()?.takeIf { it.isNotBlank() }
        )
    }

    // ── Stage 4 Implementation: Verb-bound amount extraction ───────────────────────

    private fun extractBoundAmount(messageBody: String): BoundAmount? {
        val candidates = mutableListOf<BoundAmount>()

        collectCandidates(messageBody, debitVerbBeforeAmountRegex, "EXPENSE", verbGroup = 1, candidates)
        collectCandidates(messageBody, amountBeforeDebitVerbRegex, "EXPENSE", verbGroup = 3, candidates)
        collectCandidates(messageBody, creditVerbBeforeAmountRegex, "INCOME", verbGroup = 1, candidates)
        collectCandidates(messageBody, amountBeforeCreditVerbRegex, "INCOME", verbGroup = 3, candidates)

        if (candidates.isEmpty()) return null

        // Prefer the earliest valid verb-bound transaction event in the message.
        // If two patterns match the same amount span, prefer EXPENSE when the verb is debit-first.
        return candidates.minWithOrNull(
            compareBy<BoundAmount> { it.verbStart }
                .thenBy { it.amountStart }
                .thenBy { if (it.verbType == "EXPENSE") 0 else 1 }
        )
    }

    private fun collectCandidates(
        messageBody: String,
        regex: Regex,
        verbType: String,
        verbGroup: Int,
        out: MutableList<BoundAmount>
    ) {
        for (match in regex.findAll(messageBody)) {
            val verbRange = match.groups[verbGroup]?.range ?: continue

            // Reject negated / conditional verbs (e.g., "not debited", "if debited")
            val verbPrefix = messageBody.substring((verbRange.first - 24).coerceAtLeast(0), verbRange.first)
            if (negatedVerbPrefixRegex.containsMatchIn(verbPrefix)) continue

            // Find whichever numeric capture group matched
            val amountGroup = (1 until match.groups.size)
                .filter { it != verbGroup }
                .mapNotNull { match.groups[it] }
                .firstOrNull { it.value.isNotBlank() } ?: continue

            val amountValue = amountGroup.value.replace(",", "").toDoubleOrNull() ?: continue
            if (amountValue <= 0.0) continue

            // Reject amounts immediately preceded by balance/limit/due/offer keywords
            val amountPrefix = messageBody.substring((amountGroup.range.first - 32).coerceAtLeast(0), amountGroup.range.first)
            if (nonTransactionAmountPrefixRegex.containsMatchIn(amountPrefix) ||
                balancePrefixRegex.containsMatchIn(amountPrefix)
            ) {
                continue
            }

            // Reject amounts immediately followed by threshold/offer words (e.g., "25,000 or more")
            val amountSuffix = messageBody.substring(
                (amountGroup.range.last + 1).coerceAtMost(messageBody.length),
                (amountGroup.range.last + 20).coerceAtMost(messageBody.length)
            )
            if (nonTransactionAmountSuffixRegex.containsMatchIn(amountSuffix)) continue

            // Reject future-tense auxiliary right before verb (extra safety on multi-clause messages)
            if (Regex("""(?i)\b(?:will|shall|would|may|might|could)\s+(?:be\s+|get\s+)?$""").containsMatchIn(verbPrefix)) {
                continue
            }

            out.add(
                BoundAmount(
                    amount = amountValue,
                    verbType = verbType,
                    verbStart = verbRange.first,
                    amountStart = amountGroup.range.first,
                    amountEnd = amountGroup.range.last
                )
            )
        }
    }

    // ── Stage 5 Implementation: Direction classification ───────────────────────────

    private fun classifyDirection(messageBody: String, boundAmount: BoundAmount): String {
        // Outgoing transfers that also confirm the recipient was credited are ALWAYS EXPENSE
        if (recipientCreditedRegex.containsMatchIn(messageBody)) {
            return "EXPENSE"
        }

        // If the primary bound verb is EXPENSE, double-check that it isn't actually a user-account credit
        if (boundAmount.verbType == "EXPENSE") {
            return "EXPENSE"
        }

        // If bound verb is INCOME, make sure it actually credits the user's account (not a recipient)
        return if (userAccountCreditRegex.containsMatchIn(messageBody) ||
            !Regex("""(?i)\b(debited|sent|paid|spent|withdrawn|transferred|trf\s+to)\b""").containsMatchIn(messageBody)
        ) {
            "INCOME"
        } else {
            "EXPENSE"
        }
    }

    // ── Stage 6 Implementation: Account & universal store extraction ───────────────

    private fun extractAccount(messageBody: String): String? {
        val match = accountRegex.find(messageBody) ?: return null
        val raw = match.groupValues[1].trim()
        return if (raw.isNotBlank()) raw.uppercase(Locale.US) else null
    }

    private fun extractMerchant(messageBody: String, transactionType: String): String {
        val patterns = if (transactionType == "INCOME") incomeMerchantPatterns else expenseMerchantPatterns

        for (pattern in patterns) {
            for (match in pattern.findAll(messageBody)) {
                val formatted = cleanAndFormatMerchant(match.groupValues[1])
                if (formatted != null) return formatted
            }
        }

        // Stage 5 (multi-line fallback): standalone merchant/store line (Axis, HDFC, Kotak, Amex, etc.)
        if (transactionType == "EXPENSE") {
            val standalone = extractStandaloneMerchantLine(messageBody)
            if (standalone != null) return standalone
        }

        // Fallback: if a clean human-readable VPA appears anywhere in the message, prettify it
        val vpaCandidate = extractHumanReadableVpa(messageBody)
        if (vpaCandidate != null) return vpaCandidate

        return if (transactionType == "INCOME") {
            val lower = messageBody.lowercase(Locale.US)
            when {
                lower.contains("salary") -> "Salary Credit"
                lower.contains("refund") -> "Refund"
                lower.contains("cashback") -> "Cashback"
                else -> "Income Source"
            }
        } else {
            "Unknown Merchant"
        }
    }

    private fun extractStandaloneMerchantLine(messageBody: String): String? {
        val lines = messageBody.split(Regex("""[\r\n]+"""))
            .map { it.trim() }
            .filter { it.length in 3..45 }

        if (lines.size < 2) return null

        for (line in lines) {
            if (nonMerchantLineRegex.containsMatchIn(line)) continue
            if (!line.any { it.isLetter() }) continue
            val formatted = cleanAndFormatMerchant(line)
            if (formatted != null) return formatted
        }
        return null
    }

    private fun extractHumanReadableVpa(messageBody: String): String? {
        val vpaRegex = Regex("""(?i)\b([a-z0-9][a-z0-9._\-]{2,35})@(ok[a-z]+|ybl|ibl|axl|paytm|apl|upi|icici|hdfcbank|sbi|kotak|fbl|indus|airtel)\b""")
        for (match in vpaRegex.findAll(messageBody)) {
            val handle = match.groupValues[1]
            if (machineVpaRegex.containsMatchIn(match.value)) continue
            val digitRatio = handle.count { it.isDigit() }.toFloat() / handle.length.toFloat()
            if (digitRatio > 0.45f) continue
            val pretty = handle.replace(Regex("""[._\-]+"""), " ").trim()
            val formatted = cleanAndFormatMerchant(pretty)
            if (formatted != null) return formatted
        }
        return null
    }

    internal fun cleanAndFormatMerchant(raw: String): String? {
        var cleaned = raw.trim()
            .replace(Regex("""\s+"""), " ")
            .trimStart('-', ':', '.', ',', '/', ';', '*')
            .trimEnd('-', ':', '.', ',', '/', ';', '*')

        // Strip repeated aggregator/gateway prefixes (e.g. "RAZORPAY*SWIGGY" -> "SWIGGY", "UPI/ZOMATO" -> "ZOMATO")
        repeat(2) {
            val next = gatewayPrefixRegex.replace(cleaned, "").trim()
            if (next != cleaned) cleaned = next
        }

        // If candidate is a VPA (user@bank), prettify human-readable VPAs or reject QR hashes
        if (cleaned.contains("@")) {
            val vpaPrefix = cleaned.substringBefore("@")
            if (machineVpaRegex.containsMatchIn(cleaned)) return null
            val digitRatio = if (vpaPrefix.isNotEmpty()) vpaPrefix.count { it.isDigit() }.toFloat() / vpaPrefix.length.toFloat() else 1f
            if (digitRatio > 0.45f) return null
            cleaned = vpaPrefix.replace(Regex("""[._\-]+"""), " ").trim()
        }

        // Strip leading numeric MCC/store codes when followed by store letters (e.g. "6011 Dmart" -> "Dmart")
        cleaned = leadingStoreCodeRegex.replace(cleaned, "")

        // Replace remaining separator asterisks with spaces (e.g. "SWIGGY*FOOD" -> "SWIGGY FOOD")
        cleaned = cleaned.replace('*', ' ').replace(Regex("""\s+"""), " ").trim()

        // Strip trailing metadata words
        cleaned = cleaned.replace(Regex("""(?i)\s+(?:a/c|ac|acct|account|no\.?|ref\.?|upi|utr|via|on|for|from|ltd\.?|pvt\.?|inc\.?)$"""), "").trim()
        cleaned = cleaned.trimEnd('-', ':', '.', ',', '/', ';')

        if (!isValidMerchantCandidate(cleaned)) return null

        return smartTitleCase(cleaned)
    }

    private fun isValidMerchantCandidate(candidate: String): Boolean {
        if (candidate.isBlank() || candidate.length < 2) return false
        if (!candidate.any { it.isLetter() }) return false
        if (candidate.all { it.isDigit() || it == '.' || it == ',' || it == '-' || it == '/' }) return false

        val lower = candidate.lowercase(Locale.US)
        if (noiseMerchants.contains(lower)) return false
        if (boilerplateMerchantStarts.any { lower.startsWith(it) }) return false

        // Reject raw masked account numbers (e.g., "XX717", "XXXX2865")
        if (Regex("""^[xX*]+\d{2,6}$""").matches(candidate)) return false

        // Reject pure reference / transaction code strings
        if (Regex("""(?i)^(ref|utr|txn|upi|imps|neft|rtgs|rrn)[\s:/-]*\d+$""").matches(candidate)) return false

        // Reject URLs or SMS boilerplate fragments
        if (lower.contains("http://") ||
            lower.contains("https://") ||
            lower.contains("not done by you") ||
            lower.contains("if not you") ||
            lower.contains("call 1800") ||
            lower.contains("a/c ") ||
            lower.contains("acct ") ||
            lower.contains("t&c") ||
            lower.contains("avl bal") ||
            lower.contains("avl limit")
        ) {
            return false
        }

        return true
    }

    private fun smartTitleCase(input: String): String {
        // Preserve already mixed-case names (e.g. "OneCard", "McDonald's", "iTunes")
        val hasLower = input.any { it.isLowerCase() }
        val hasUpper = input.any { it.isUpperCase() }
        if (hasLower && hasUpper) return input

        return input.split(' ').joinToString(" ") { word ->
            val upper = word.uppercase(Locale.US)
            when {
                word.isEmpty() -> word
                preservedAcronyms.contains(upper) -> upper
                else -> word.lowercase(Locale.US).replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
                }
            }
        }
    }

    // ── Payment mode & category classification ─────────────────────────────────────

    fun detectPaymentMode(messageBody: String): String {
        val lower = messageBody.lowercase(Locale.US)
        return when {
            lower.contains("upi") || lower.contains("vpa") || lower.contains("gpay") ||
                lower.contains("google pay") || lower.contains("phonepe") ||
                lower.contains("paytm") || lower.contains("bhim") ||
                lower.contains("@ok") || lower.contains("@ybl") ||
                lower.contains("@ibl") || lower.contains("@axl") ||
                lower.contains("@paytm") -> "UPI"
            cashWordRegex.containsMatchIn(lower) ||
                lower.contains("atm withdrawal") ||
                lower.contains("withdrawn from atm") -> "CASH"
            lower.contains("card") || lower.contains("debit") || lower.contains("credit") ||
                lower.contains("visa") || lower.contains("mastercard") || lower.contains("pos") ||
                lower.contains("rupay") || lower.contains("amex") -> "CARD"
            else -> "CARD"
        }
    }

    fun autoCategorizeName(merchant: String, smsContent: String?, transactionType: String): String? {
        val lowerMerchant = merchant.lowercase(Locale.US)
        val lowerContent = (smsContent ?: "").lowercase(Locale.US)

        if (transactionType == "TRANSFER") {
            return if (isAtmCashWithdrawal(smsContent.orEmpty()) || lowerMerchant.contains("atm")) {
                "ATM Withdrawal"
            } else {
                "Transfer"
            }
        }

        if (transactionType == "INCOME") {
            return when {
                wordMatch(lowerMerchant, "salary") || wordMatch(lowerContent, "salary") -> "Salary"
                wordMatch(lowerMerchant, "refund", "reversal", "chargeback") ||
                    wordMatch(lowerContent, "refund", "refunded", "reversal", "reversed", "chargeback", "credited back") -> "Refund"
                wordMatch(lowerMerchant, "cashback") || wordMatch(lowerContent, "cashback") -> "Cashback"
                else -> "Income"
            }
        }

        // Match primarily against the extracted merchant name with WORD BOUNDARIES so words
        // inside bank/card names (like "Airtel Axis Bank Credit Card") or people's names
        // (like "Ravi" matching "vi") never cause false categories.
        return when {
            wordMatch(
                lowerMerchant,
                "uber", "lyft", "taxi", "ola", "rapido", "metro", "irctc", "redbus", "makemytrip",
                "goibibo", "indigo", "air india", "petrol", "fuel", "shell", "hpcl", "bpcl", "iocl", "fastag"
            ) || wordMatch(lowerContent, "petrol", "fuel", "atm withdrawal", "fastag") -> "Transport"

            wordMatch(
                lowerMerchant,
                "starbucks", "restaurant", "mcdonald", "mcdonalds", "swiggy", "zomato", "dominos",
                "kfc", "burger king", "subway", "cafe", "coffee", "chai", "bakery", "biryani",
                "pizza", "tea", "food", "dine", "hotel", "mess"
            ) -> "Food"

            wordMatch(
                lowerMerchant,
                "dmart", "bigbasket", "blinkit", "zepto", "instamart", "supermarket", "grocery",
                "groceries", "kirana", "reliance smart", "more supermarket", "amazon", "walmart",
                "target", "flipkart", "myntra", "ajio", "meesho", "nykaa", "zudio", "westside",
                "max fashion", "decathlon", "croma", "vijay sales", "ikea", "apple", "mall", "mart"
            ) -> "Shopping"

            wordMatch(
                lowerMerchant,
                "electric", "electricity", "bescom", "tneb", "msedcl", "tata power", "water bill",
                "gas bill", "broadband", "act fibernet", "airtel", "jio", "vodafone", "recharge",
                "billdesk", "utility", "insurance", "lic"
            ) || wordMatch(lowerContent, "electricity", "water bill", "gas bill", "broadband", "recharge") -> "Bills & Utilities"

            wordMatch(
                lowerMerchant,
                "netflix", "spotify", "hotstar", "disney", "prime video", "youtube", "bookmyshow",
                "pvr", "inox", "amc", "cinema", "movie", "theatre", "theater", "playstation", "steam"
            ) -> "Entertainment"

            wordMatch(
                lowerMerchant,
                "zerodha", "groww", "upstox", "kuvera", "angel one", "iccl", "cams", "kfintech",
                "mutual fund", "sip", "ppf", "nps", "etf", "nse", "bse", "smallcase", "indmoney",
                "coin", "fixed deposit", "sgb"
            ) || wordMatch(lowerContent, "mutual fund", "sip", "fixed deposit", "fd booked", "sovereign gold bond") -> "Investment"

            else -> null
        }
    }

    private fun wordMatch(text: String, vararg terms: String): Boolean {
        if (text.isBlank()) return false
        return terms.any { term ->
            Regex("""\b${Regex.escape(term)}\b""").containsMatchIn(text)
        }
    }

    fun defaultCategoryColor(categoryName: String): Int {
        return when (categoryName) {
            "Food" -> 0xFFEF5350.toInt()
            "Transport" -> 0xFF42A5F5.toInt()
            "Shopping" -> 0xFFAB47BC.toInt()
            "Bills & Utilities" -> 0xFFFFA726.toInt()
            "Entertainment" -> 0xFF26A69A.toInt()
            "Investment" -> 0xFF5C6BC0.toInt()
            "ATM Withdrawal", "Transfer" -> 0xFF546E7A.toInt()
            "Salary" -> 0xFF4CAF50.toInt()
            "Income", "Refund", "Cashback" -> 0xFF66BB6A.toInt()
            else -> 0xFF78909C.toInt()
        }
    }
}
