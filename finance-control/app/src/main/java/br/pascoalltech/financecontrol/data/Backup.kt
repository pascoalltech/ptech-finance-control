package br.pascoalltech.financecontrol.data

import br.pascoalltech.financecontrol.domain.PeriodoTaxa
import br.pascoalltech.financecontrol.domain.Recorrencia
import br.pascoalltech.financecontrol.domain.StatusLanc
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.domain.TipoRendimento
import org.json.JSONArray
import org.json.JSONObject

data class BackupData(
    val lancamentos: List<Lancamento>,
    val categorias: List<Categoria>,
    val orcamentos: List<Orcamento>,
    val investimentos: List<Investimento>,
    val aportes: List<Aporte>,
    val historico: List<HistoricoInvest>,
    val metas: List<Meta>,
    val config: Config?,
)

/** Cópia de segurança em JSON (sem PIN). */
object BackupJson {
    private fun <T> arr(l: List<T>, f: (T) -> JSONObject) = JSONArray().also { a -> l.forEach { a.put(f(it)) } }
    private fun <T> list(a: JSONArray?, f: (JSONObject) -> T): List<T> =
        if (a == null) emptyList() else List(a.length()) { f(a.getJSONObject(it)) }
    private fun JSONObject.optLongOrNull(k: String): Long? = if (has(k) && !isNull(k)) getLong(k) else null

    fun exportar(b: BackupData): String {
        val o = JSONObject()
        o.put("app", "Ptech Finance Control")
        o.put("versao", 1)
        o.put("lancamentos", arr(b.lancamentos) {
            JSONObject().put("id", it.id).put("tipo", it.tipo.name).put("descricao", it.descricao).put("valor", it.valor).put("data", it.data)
                .put("categoria", it.categoria).put("formaPagamento", it.formaPagamento).put("observacao", it.observacao).put("status", it.status.name)
                .put("recorrencia", it.recorrencia.name).put("grupo", it.grupo ?: JSONObject.NULL).put("parcela", it.parcela).put("totalParcelas", it.totalParcelas)
                .put("demo", it.demo).put("criadoEm", it.criadoEm)
        })
        o.put("categorias", arr(b.categorias) {
            JSONObject().put("id", it.id).put("nome", it.nome).put("tipo", it.tipo.name).put("limite", it.limite).put("personalizada", it.personalizada)
        })
        o.put("orcamentos", arr(b.orcamentos) { JSONObject().put("mes", it.mes).put("valor", it.valor) })
        o.put("investimentos", arr(b.investimentos) {
            JSONObject().put("id", it.id).put("nome", it.nome).put("tipo", it.tipo).put("instituicao", it.instituicao).put("dataInicial", it.dataInicial)
                .put("taxa", it.taxa).put("periodoTaxa", it.periodoTaxa.name).put("rendimento", it.rendimento.name).put("liquidez", it.liquidez)
                .put("ir", it.ir).put("aporteMensal", it.aporteMensal).put("valorAtual", it.valorAtual ?: JSONObject.NULL)
                .put("valorAtualData", it.valorAtualData ?: JSONObject.NULL).put("demo", it.demo).put("criadoEm", it.criadoEm)
        })
        o.put("aportes", arr(b.aportes) {
            JSONObject().put("id", it.id).put("investimentoId", it.investimentoId).put("valor", it.valor).put("data", it.data).put("debitaSaldo", it.debitaSaldo).put("demo", it.demo)
        })
        o.put("historico", arr(b.historico) {
            JSONObject().put("id", it.id).put("investimentoId", it.investimentoId).put("data", it.data).put("valor", it.valor).put("demo", it.demo)
        })
        o.put("metas", arr(b.metas) {
            JSONObject().put("id", it.id).put("nome", it.nome).put("alvo", it.alvo).put("acumulado", it.acumulado).put("prazo", it.prazo ?: JSONObject.NULL)
                .put("criadaEm", it.criadaEm).put("demo", it.demo)
        })
        b.config?.let { c ->
            o.put("config", JSONObject().put("saldoInicial", c.saldoInicial).put("reserva", c.reserva).put("modoEconomia", c.modoEconomia)
                .put("metaEconomia", c.metaEconomia).put("limiteSemanal", c.limiteSemanal).put("limiteDiario", c.limiteDiario).put("tema", c.tema)
                .put("bloqueioMin", c.bloqueioMin).put("notifOrcamento", c.notifOrcamento).put("notifVencimentos", c.notifVencimentos)
                .put("notifMetas", c.notifMetas).put("notifFechamento", c.notifFechamento).put("notifDiario", c.notifDiario).put("notifSemanal", c.notifSemanal)
                .put("ferramentas", FerramentasJson.escrever(c)))
        }
        return o.toString(1)
    }

    fun importar(texto: String): BackupData {
        val o = JSONObject(texto)
        require(o.has("lancamentos")) { "Arquivo não é um backup do Ptech Finance Control" }
        return BackupData(
            lancamentos = list(o.optJSONArray("lancamentos")) {
                Lancamento(
                    id = it.getLong("id"), tipo = TipoLanc.valueOf(it.getString("tipo")), descricao = it.getString("descricao"), valor = it.getLong("valor"),
                    data = it.getLong("data"), categoria = it.getString("categoria"), formaPagamento = it.optString("formaPagamento"),
                    observacao = it.optString("observacao"), status = StatusLanc.valueOf(it.getString("status")),
                    recorrencia = Recorrencia.valueOf(it.optString("recorrencia", "UNICA")), grupo = if (it.isNull("grupo")) null else it.optString("grupo"),
                    parcela = it.optInt("parcela"), totalParcelas = it.optInt("totalParcelas"), demo = it.optBoolean("demo"), criadoEm = it.optLong("criadoEm"),
                )
            },
            categorias = list(o.optJSONArray("categorias")) {
                Categoria(id = it.getLong("id"), nome = it.getString("nome"), tipo = TipoLanc.valueOf(it.getString("tipo")), limite = it.optLong("limite"), personalizada = it.optBoolean("personalizada"))
            },
            orcamentos = list(o.optJSONArray("orcamentos")) { Orcamento(it.getInt("mes"), it.getLong("valor")) },
            investimentos = list(o.optJSONArray("investimentos")) {
                Investimento(
                    id = it.getLong("id"), nome = it.getString("nome"), tipo = it.getString("tipo"), instituicao = it.optString("instituicao"),
                    dataInicial = it.getLong("dataInicial"), taxa = it.optDouble("taxa", 0.0), periodoTaxa = PeriodoTaxa.valueOf(it.optString("periodoTaxa", "ANO")),
                    rendimento = TipoRendimento.valueOf(it.optString("rendimento", "FIXO")), liquidez = it.optString("liquidez"), ir = it.optDouble("ir", 0.0),
                    aporteMensal = it.optLong("aporteMensal"), valorAtual = it.optLongOrNull("valorAtual"), valorAtualData = it.optLongOrNull("valorAtualData"),
                    demo = it.optBoolean("demo"), criadoEm = it.optLong("criadoEm"),
                )
            },
            aportes = list(o.optJSONArray("aportes")) {
                Aporte(id = it.getLong("id"), investimentoId = it.getLong("investimentoId"), valor = it.getLong("valor"), data = it.getLong("data"), debitaSaldo = it.optBoolean("debitaSaldo", true), demo = it.optBoolean("demo"))
            },
            historico = list(o.optJSONArray("historico")) {
                HistoricoInvest(id = it.getLong("id"), investimentoId = it.getLong("investimentoId"), data = it.getLong("data"), valor = it.getLong("valor"), demo = it.optBoolean("demo"))
            },
            metas = list(o.optJSONArray("metas")) {
                Meta(id = it.getLong("id"), nome = it.getString("nome"), alvo = it.getLong("alvo"), acumulado = it.getLong("acumulado"), prazo = it.optLongOrNull("prazo"), criadaEm = it.getLong("criadaEm"), demo = it.optBoolean("demo"))
            },
            config = o.optJSONObject("config")?.let {
                Config(
                    saldoInicial = it.optLong("saldoInicial"), reserva = it.optLong("reserva"), modoEconomia = it.optBoolean("modoEconomia"),
                    metaEconomia = it.optLong("metaEconomia"), limiteSemanal = it.optLong("limiteSemanal"), limiteDiario = it.optLong("limiteDiario"),
                    tema = it.optString("tema", "escuro"), bloqueioMin = it.optInt("bloqueioMin", 1), notifOrcamento = it.optBoolean("notifOrcamento", true),
                    notifVencimentos = it.optBoolean("notifVencimentos", true), notifMetas = it.optBoolean("notifMetas", true),
                    notifFechamento = it.optBoolean("notifFechamento", true), notifDiario = it.optBoolean("notifDiario"), notifSemanal = it.optBoolean("notifSemanal"),
                    boasVindas = true,
                ).let { c -> it.optJSONObject("ferramentas")?.let { f -> FerramentasJson.ler(c, f) } ?: c }
            },
        )
    }
}
