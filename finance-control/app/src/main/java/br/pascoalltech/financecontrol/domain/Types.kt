package br.pascoalltech.financecontrol.domain

enum class TipoLanc { RECEITA, DESPESA }

enum class StatusLanc {
    REALIZADO, PENDENTE, PREVISTO;

    fun rotulo(tipo: TipoLanc): String = when (this) {
        REALIZADO -> if (tipo == TipoLanc.RECEITA) "Recebida" else "Pago"
        PENDENTE -> "Pendente"
        PREVISTO -> "Previsto"
    }
}

enum class Recorrencia(val rotulo: String) { UNICA("Única"), SEMANAL("Semanal"), MENSAL("Mensal") }

enum class PeriodoTaxa(val rotulo: String) { MES("ao mês"), ANO("ao ano") }

enum class TipoRendimento(val rotulo: String) { FIXO("Fixo"), VARIAVEL("Variável") }
