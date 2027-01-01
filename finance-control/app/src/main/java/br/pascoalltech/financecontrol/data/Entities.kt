package br.pascoalltech.financecontrol.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import br.pascoalltech.financecontrol.domain.PeriodoTaxa
import br.pascoalltech.financecontrol.domain.Recorrencia
import br.pascoalltech.financecontrol.domain.StatusLanc
import br.pascoalltech.financecontrol.domain.TipoLanc
import br.pascoalltech.financecontrol.domain.TipoRendimento
import java.time.LocalDate

/** Receita ou despesa. Datas em epochDay; valores em centavos. */
@Entity(tableName = "lancamentos", indices = [Index("data"), Index("grupo")])
data class Lancamento(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tipo: TipoLanc,
    val descricao: String,
    val valor: Long,
    val data: Long,
    val categoria: String,
    val formaPagamento: String = "",
    val observacao: String = "",
    val status: StatusLanc,
    val recorrencia: Recorrencia = Recorrencia.UNICA,
    val grupo: String? = null,
    val parcela: Int = 0,
    val totalParcelas: Int = 0,
    val demo: Boolean = false,
    val criadoEm: Long = System.currentTimeMillis(),
) {
    val dia: LocalDate get() = LocalDate.ofEpochDay(data)
    val realizado: Boolean get() = status == StatusLanc.REALIZADO
}

@Entity(tableName = "categorias", indices = [Index(value = ["nome", "tipo"], unique = true)])
data class Categoria(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    val tipo: TipoLanc,
    /** Limite mensal em centavos (0 = sem limite). */
    val limite: Long = 0,
    val personalizada: Boolean = false,
)

/** Orçamento mensal. mes = ano*100+mês; mes = 0 guarda o orçamento padrão. */
@Entity(tableName = "orcamentos")
data class Orcamento(
    @PrimaryKey val mes: Int,
    val valor: Long,
)

@Entity(tableName = "investimentos")
data class Investimento(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    val tipo: String,
    val instituicao: String = "",
    val dataInicial: Long,
    val taxa: Double = 0.0,
    val periodoTaxa: PeriodoTaxa = PeriodoTaxa.ANO,
    val rendimento: TipoRendimento = TipoRendimento.FIXO,
    val liquidez: String = "",
    val ir: Double = 0.0,
    val aporteMensal: Long = 0,
    val valorAtual: Long? = null,
    val valorAtualData: Long? = null,
    val demo: Boolean = false,
    val criadoEm: Long = System.currentTimeMillis(),
)

/** Aporte (valor > 0) ou resgate (valor < 0). */
@Entity(tableName = "aportes", indices = [Index("investimentoId")])
data class Aporte(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val investimentoId: Long,
    val valor: Long,
    val data: Long,
    /** Se true, o aporte sai do saldo disponível (e o resgate volta para ele). */
    val debitaSaldo: Boolean = true,
    val demo: Boolean = false,
)

/** Histórico de valores informados de um investimento. */
@Entity(tableName = "historico_invest", indices = [Index("investimentoId")])
data class HistoricoInvest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val investimentoId: Long,
    val data: Long,
    val valor: Long,
    val demo: Boolean = false,
)

@Entity(tableName = "metas")
data class Meta(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    val alvo: Long,
    val acumulado: Long,
    val prazo: Long? = null,
    val criadaEm: Long,
    val demo: Boolean = false,
)
