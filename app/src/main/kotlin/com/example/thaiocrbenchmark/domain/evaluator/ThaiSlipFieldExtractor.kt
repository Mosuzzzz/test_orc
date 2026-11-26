package com.example.thaiocrbenchmark.domain.evaluator

import com.example.thaiocrbenchmark.domain.model.SlipFields

object ThaiSlipFieldExtractor {

    private val THAI_MONTHS = mapOf(
        "ม.ค." to 1, "มกราคม" to 1,
        "ก.พ." to 2, "กุมภาพันธ์" to 2,
        "มี.ค." to 3, "มีนาคม" to 3,
        "เม.ย." to 4, "เมษายน" to 4,
        "พ.ค." to 5, "พฤษภาคม" to 5,
        "มิ.ย." to 6, "มิถุนายน" to 6,
        "ก.ค." to 7, "กรกฎาคม" to 7,
        "ส.ค." to 8, "สิงหาคม" to 8,
        "ก.ย." to 9, "กันยายน" to 9,
        "ต.ค." to 10, "ตุลาคม" to 10,
        "พ.ย." to 11, "พฤศจิกายน" to 11,
        "ธ.ค." to 12, "ธันวาคม" to 12
    )

    fun extract(rawText: String): SlipFields {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val amountPair = extractAmount(rawText)
        val datePair = extractDate(rawText)
        val timePair = extractTime(rawText)
        val recipient = extractRecipient(lines, rawText)
        val sender = extractSender(lines, rawText)
        val bank = extractBank(rawText)
        val refNo = extractTransactionId(rawText)

        return SlipFields(
            amount = amountPair?.first,
            amountRaw = amountPair?.second,
            date = datePair?.first,
            dateRaw = datePair?.second,
            time = timePair?.first,
            timeRaw = timePair?.second,
            recipientName = recipient,
            senderName = sender,
            bankName = bank,
            transactionId = refNo
        )
    }

    private fun extractAmount(text: String): Pair<Double, String>? {
        // Look for keywords: "จำนวนเงิน", "Amount", or patterns like "1,500.00 บาท"
        val regexWithKeyword = Regex("""(?:จำนวนเงิน|จำนวน|Amount)[:\s]*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{2})?)""", RegexOption.IGNORE_CASE)
        regexWithKeyword.find(text)?.let { match ->
            val raw = match.groupValues[1]
            val parsed = raw.replace(",", "").toDoubleOrNull()
            if (parsed != null) return Pair(parsed, raw)
        }

        // Look for standalone amount pattern followed by "บาท" or "THB"
        val regexWithCurrency = Regex("""([0-9]{1,3}(?:,[0-9]{3})*\.[0-9]{2})\s*(?:บาท|THB|Baht)""", RegexOption.IGNORE_CASE)
        regexWithCurrency.find(text)?.let { match ->
            val raw = match.groupValues[1]
            val parsed = raw.replace(",", "").toDoubleOrNull()
            if (parsed != null) return Pair(parsed, raw)
        }

        // Fallback: search for decimal patterns with 2 decimals
        val genericPattern = Regex("""\b([0-9]{1,3}(?:,[0-9]{3})*\.[0-9]{2})\b""")
        val matches = genericPattern.findAll(text).toList()
        for (m in matches) {
            val numStr = m.groupValues[1]
            val num = numStr.replace(",", "").toDoubleOrNull()
            if (num != null && num > 0.0) {
                return Pair(num, numStr)
            }
        }
        return null
    }

    private fun extractDate(text: String): Pair<String, String>? {
        // Look for Thai Buddhist date: e.g. "25 พ.ย. 2567" or "25 พ.ย. 67"
        val thaiDateRegex = Regex("""(\d{1,2})\s+(ม\.ค\.|ก\.พ\.|มี\.ค\.|เม\.ย\.|พ\.ค\.|มิ\.ย\.|ก\.ค\.|ส\.ค\.|ก\.ย\.|ต\.ค\.|พ\.ย\.|ธ\.ค\.)\s+(\d{2,4})""")
        thaiDateRegex.find(text)?.let { match ->
            val raw = match.value
            val day = match.groupValues[1].toIntOrNull() ?: 1
            val monthStr = match.groupValues[2]
            val month = THAI_MONTHS[monthStr] ?: 1
            var year = match.groupValues[3].toIntOrNull() ?: 2567
            if (year < 100) year += 2500
            val christianYear = if (year > 2400) year - 543 else year
            val formatted = String.format("%04d-%02d-%02d", christianYear, month, day)
            return Pair(formatted, raw)
        }

        // Look for standard ISO date: YYYY-MM-DD
        val isoRegex = Regex("""\b(20\d{2})[-/.](0[1-9]|1[0-2])[-/.](0[1-9]|[12]\d|3[01])\b""")
        isoRegex.find(text)?.let { match ->
            val raw = match.value
            val y = match.groupValues[1]
            val m = match.groupValues[2]
            val d = match.groupValues[3]
            return Pair("$y-$m-$d", raw)
        }

        // Look for DD/MM/YYYY
        val dmyRegex = Regex("""\b(0[1-9]|[12]\d|3[01])[-/.](0[1-9]|1[0-2])[-/.](20\d{2}|25\d{2})\b""")
        dmyRegex.find(text)?.let { match ->
            val raw = match.value
            val d = match.groupValues[1]
            val m = match.groupValues[2]
            var y = match.groupValues[3].toInt()
            if (y > 2400) y -= 543
            return Pair(String.format("%04d-%s-%s", y, m, d), raw)
        }

        return null
    }

    private fun extractTime(text: String): Pair<String, String>? {
        val timeRegex = Regex("""\b([01]?[0-9]|2[0-3]):([0-5][0-9])(?::([0-5][0-9]))?\b""")
        timeRegex.find(text)?.let { match ->
            val raw = match.value
            val h = match.groupValues[1].padStart(2, '0')
            val m = match.groupValues[2].padStart(2, '0')
            return Pair("$h:$m", raw)
        }
        return null
    }

    private val STOP_KEYWORDS = listOf(
        "ไปยัง", "จาก", "จำนวนเงิน", "จำนวน", "ค่าธรรมเนียม", "พร้อมเพย์", "ธนาคาร", "ธ.",
        "เลขที่", "รหัสอ้างอิง", "หมายเลข", "to", "from", "amount", "fee", "ref", "วันที่", "เวลา"
    )

    private fun extractRecipient(lines: List<String>, fullText: String): String? {
        // Check for indicators like "ไปยัง", "To", "ผู้รับ"
        val recipientKeywords = listOf("ไปยัง", "to", "ผู้รับโอน", "ผู้รับเงิน", "ผู้รับ")
        for (i in lines.indices) {
            val line = lines[i]
            for (kw in recipientKeywords) {
                if (line.contains(kw, ignoreCase = true)) {
                    val remaining = line.substringAfter(kw, "").trim()
                    val cleanRemaining = truncateAtStopKeywords(remaining, kw)
                    if (cleanRemaining.isNotBlank()) {
                        return cleanRemaining
                    }
                    if (i + 1 < lines.size) {
                        val nextCandidate = truncateAtStopKeywords(lines[i + 1], kw)
                        if (nextCandidate.isNotBlank()) {
                            return nextCandidate
                        }
                    }
                }
            }
        }

        // Search for title prefixes: นาย, น.ส., นาง, บจก., บริษัท
        val namePattern = Regex("""\b(นาย|น\.ส\.|นาง|บจก\.|บริษัท)\s+([ก-๙a-zA-Z]+(?:\s+[ก-๙a-zA-Z]+)?)""")
        val allMatches = namePattern.findAll(fullText).map { it.value.trim() }.toList()
        return if (allMatches.size >= 2) {
            allMatches[1]
        } else allMatches.firstOrNull()
    }

    private fun extractSender(lines: List<String>, fullText: String): String? {
        val senderKeywords = listOf("จาก", "from", "ผู้โอน")
        for (i in lines.indices) {
            val line = lines[i]
            for (kw in senderKeywords) {
                if (line.contains(kw, ignoreCase = true)) {
                    val remaining = line.substringAfter(kw, "").trim()
                    val cleanRemaining = truncateAtStopKeywords(remaining, kw)
                    if (cleanRemaining.isNotBlank()) {
                        return cleanRemaining
                    }
                    if (i + 1 < lines.size) {
                        val nextCandidate = truncateAtStopKeywords(lines[i + 1], kw)
                        if (nextCandidate.isNotBlank()) {
                            return nextCandidate
                        }
                    }
                }
            }
        }
        val namePattern = Regex("""\b(นาย|น\.ส\.|นาง|บจก\.|บริษัท)\s+([ก-๙a-zA-Z]+(?:\s+[ก-๙a-zA-Z]+)?)""")
        return namePattern.find(fullText)?.value?.trim()
    }

    private fun truncateAtStopKeywords(raw: String, currentKw: String): String {
        var result = cleanNameCandidate(raw)
        for (stop in STOP_KEYWORDS) {
            if (!stop.equals(currentKw, ignoreCase = true)) {
                val idx = result.indexOf(stop, ignoreCase = true)
                if (idx != -1) {
                    result = result.substring(0, idx).trim()
                }
            }
        }
        // Further clean name regex if it contains a Thai prefix like นาย / น.ส. / บจก.
        val nameRegex = Regex("""(นาย|น\.ส\.|นาง|บจก\.|บริษัท)\s+[ก-๙a-zA-Z]+(?:\s+[ก-๙a-zA-Z]+)?""")
        nameRegex.find(result)?.let {
            return it.value.trim()
        }
        return cleanNameCandidate(result)
    }

    private fun extractBank(text: String): String? {
        val banks = listOf(
            "ธนาคารกสิกรไทย" to "กสิกรไทย",
            "ธนาคารไทยพาณิชย์" to "ไทยพาณิชย์",
            "ธนาคารกรุงไทย" to "กรุงไทย",
            "ธนาคารกรุงเทพ" to "กรุงเทพ",
            "ธนาคารทหารไทยธนชาต" to "ttb",
            "ธนาคารกรุงศรีอยุธยา" to "กรุงศรี",
            "ธนาคารออมสิน" to "ออมสิน"
        )
        for ((official, short) in banks) {
            if (text.contains(official) || text.contains(short)) {
                return official
            }
        }
        return null
    }

    private fun extractTransactionId(text: String): String? {
        val patterns = listOf(
            Regex("""(?:เลขที่รายการ|รหัสอ้างอิง|หมายเลขอ้างอิง|Ref|Ref No\.)[:\s]*([a-zA-Z0-9]{10,30})""", RegexOption.IGNORE_CASE),
            Regex("""\b(0\d{17})\b"""),
            Regex("""\b(KTB\d{16})\b"""),
            Regex("""\b(202\d{15})\b""")
        )
        for (p in patterns) {
            p.find(text)?.let {
                return it.groupValues.lastOrNull { g -> g.isNotBlank() }
            }
        }
        return null
    }

    private fun cleanNameCandidate(raw: String): String {
        return raw.replace(Regex("""^[(\[:\s]+"""), "")
            .replace(Regex("""[)\]\s]+$"""), "")
            .trim()
    }
}
