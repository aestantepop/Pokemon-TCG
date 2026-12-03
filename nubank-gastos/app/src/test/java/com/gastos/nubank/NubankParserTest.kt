package com.gastos.nubank

import com.gastos.nubank.NubankParser.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NubankParserTest {

    private fun p(title: String?, text: String) = NubankParser.parse(title, text)!!

    @Test fun compraCredito() {
        val r = p("Compra aprovada", "Compra de R$ 25,90 APROVADA em PADARIA DO ZE para o cartão com final 1234.")
        assertEquals(2590L, r.amountCents)
        assertEquals(Kind.GASTO, r.kind)
        assertEquals("PADARIA DO ZE", r.description)
    }

    @Test fun compraComMilhar() {
        val r = p(null, "Compra de R$ 1.234,56 APROVADA em MAGAZINE X.")
        assertEquals(123456L, r.amountCents)
        assertEquals(Kind.GASTO, r.kind)
        assertEquals("MAGAZINE X", r.description)
    }

    @Test fun compraDebito() {
        val r = p("Compra no débito aprovada", "Compra de R\$ 12,00 no débito aprovada em IFOOD.")
        assertEquals(1200L, r.amountCents)
        assertEquals(Kind.GASTO, r.kind)
        assertEquals("IFOOD", r.description)
    }

    @Test fun pixEnviado() {
        val r = p("Transferência enviada", "Você enviou uma transferência de R$ 50,00 para Maria Souza.")
        assertEquals(5000L, r.amountCents)
        assertEquals(Kind.GASTO, r.kind)
        assertEquals("Maria Souza", r.description)
    }

    @Test fun pixRecebidoIgnorado() {
        assertEquals(Kind.IGNORADO, p("Transferência recebida", "Você recebeu uma transferência de R$ 80,00 de João.").kind)
    }

    @Test fun recusadaIgnorada() {
        assertEquals(Kind.IGNORADO, p("Compra recusada", "Compra de R$ 99,00 recusada em LOJA Y.").kind)
    }

    @Test fun faturaIgnorada() {
        assertEquals(Kind.IGNORADO, p("Fatura fechada", "Sua fatura fechou com o valor de R$ 1.500,00.").kind)
        assertEquals(Kind.IGNORADO, p("Pagamento recebido", "Recebemos o pagamento de R$ 300,00 da sua fatura.").kind)
    }

    @Test fun estorno() {
        val r = p("Estorno", "O estorno de R$ 30,00 da compra em LOJA Z foi feito.")
        assertEquals(Kind.ESTORNO, r.kind)
        assertEquals(3000L, r.amountCents)
    }

    @Test fun semValor() {
        assertNull(NubankParser.parse("Nubank", "Seu cartão chegou!"))
    }
}
