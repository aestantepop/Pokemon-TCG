package com.gastos.nubank

import java.util.Locale

/** Reads the text of a Nubank notification and works out whether it is spending. */
object NubankParser {

    enum class Kind { GASTO, ESTORNO, IGNORADO }

    data class Result(val amountCents: Long, val kind: Kind, val description: String)

    // "R$ 1.234,56", "R$12,00", "R$ 5,90" (also with a non-breaking space)
    private val amountRegex = Regex("""R\$[\s ]*(\d{1,3}(?:\.\d{3})*|\d+),(\d{2})""")

    private val refundWords = listOf("estorno", "estornad", "reembolso", "cancelad", "devolvid", "devolução")

    private val ignoreWords = listOf(
        "recebeu", "recebida", "recebido", "recusad", "negad", "não aprovad", "nao aprovad",
        "fatura", "limite", "rendeu", "rendimento", "depósito", "deposito", "cashback",
        "agendad", "guardou", "caixinha", "resgat", "boleto gerado", "vence", "vencimento",
    )

    private val spendWords = listOf(
        "compra", "enviou", "enviada", "enviado", "pagamento", "pagou", "débito", "debito",
        "saque", "transferência", "transferencia", "pix",
    )

    private val merchantPatterns = listOf(
        Regex("""\bem\s+(.+?)(?:\s+(?:para|no|com)\s+(?:o\s+)?cart[aã]o.*|\s+às\s+.*|\s+foi\s+.*|[.!]\s*$|$)""", RegexOption.IGNORE_CASE),
        Regex("""\bpara\s+(.+?)(?:\s+às\s+.*|\s+foi\s+.*|[.!]\s*$|$)""", RegexOption.IGNORE_CASE),
    )

    fun parse(title: String?, text: String?): Result? {
        val full = listOfNotNull(title, text).joinToString(" — ").trim()
        if (full.isEmpty()) return null
        val match = amountRegex.find(full) ?: return null
        val cents = match.groupValues[1].replace(".", "").toLong() * 100 +
            match.groupValues[2].toLong()
        if (cents <= 0) return null

        val low = full.lowercase(Locale("pt", "BR"))
        val kind = when {
            refundWords.any { low.contains(it) } -> Kind.ESTORNO
            ignoreWords.any { low.contains(it) } -> Kind.IGNORADO
            spendWords.any { low.contains(it) } -> Kind.GASTO
            else -> Kind.IGNORADO
        }
        return Result(cents, kind, describe(text ?: "", title))
    }

    private fun describe(text: String, title: String?): String {
        // Look only at the part after the amount, so "Compra de R$ 10,00 APROVADA em X" gives "X".
        val afterAmount = amountRegex.find(text)?.let { text.substring(it.range.last + 1) } ?: text
        for (p in merchantPatterns) {
            val name = p.find(afterAmount)?.groupValues?.get(1)?.trim()?.trimEnd('.', ',')
            if (!name.isNullOrBlank() && name.length <= 60) return name
        }
        return title?.takeIf { it.isNotBlank() } ?: text.take(60)
    }
}
