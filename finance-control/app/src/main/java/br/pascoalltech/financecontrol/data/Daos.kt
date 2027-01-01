package br.pascoalltech.financecontrol.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import br.pascoalltech.financecontrol.domain.TipoLanc
import kotlinx.coroutines.flow.Flow

@Dao
interface LancamentoDao {
    @Query("SELECT * FROM lancamentos ORDER BY data DESC, id DESC")
    fun observar(): Flow<List<Lancamento>>

    @Query("SELECT * FROM lancamentos ORDER BY data DESC, id DESC")
    suspend fun todos(): List<Lancamento>

    @Query("SELECT * FROM lancamentos WHERE id = :id")
    suspend fun porId(id: Long): Lancamento?

    @Insert
    suspend fun inserir(l: Lancamento): Long

    @Insert
    suspend fun inserirTodos(l: List<Lancamento>)

    @Update
    suspend fun atualizar(l: Lancamento)

    @Delete
    suspend fun apagar(l: Lancamento)

    @Query("DELETE FROM lancamentos WHERE grupo = :grupo AND data >= :aPartirDe")
    suspend fun apagarGrupoAPartirDe(grupo: String, aPartirDe: Long)

    @Query("SELECT COUNT(*) FROM lancamentos WHERE tipo = :tipo AND valor = :valor AND data = :data AND descricao = :descricao AND id != :ignorar")
    suspend fun contarIguais(tipo: TipoLanc, valor: Long, data: Long, descricao: String, ignorar: Long): Int

    @Query("UPDATE lancamentos SET categoria = :novo WHERE categoria = :antigo AND tipo = :tipo")
    suspend fun renomearCategoria(antigo: String, novo: String, tipo: TipoLanc)

    @Query("DELETE FROM lancamentos WHERE demo = 1")
    suspend fun apagarDemo()

    @Query("SELECT COUNT(*) FROM lancamentos WHERE demo = 1")
    suspend fun contarDemo(): Int

    @Query("SELECT COUNT(*) FROM lancamentos")
    suspend fun contar(): Int

    @Query("DELETE FROM lancamentos")
    suspend fun limpar()
}

@Dao
interface CategoriaDao {
    @Query("SELECT * FROM categorias ORDER BY personalizada, nome")
    fun observar(): Flow<List<Categoria>>

    @Query("SELECT * FROM categorias")
    suspend fun todas(): List<Categoria>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserir(c: Categoria): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserirTodas(c: List<Categoria>)

    @Update
    suspend fun atualizar(c: Categoria)

    @Delete
    suspend fun apagar(c: Categoria)

    @Query("DELETE FROM categorias")
    suspend fun limpar()
}

@Dao
interface OrcamentoDao {
    @Query("SELECT * FROM orcamentos")
    fun observar(): Flow<List<Orcamento>>

    @Query("SELECT * FROM orcamentos")
    suspend fun todos(): List<Orcamento>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun salvar(o: Orcamento)

    @Query("DELETE FROM orcamentos WHERE mes = :mes")
    suspend fun apagar(mes: Int)

    @Query("DELETE FROM orcamentos")
    suspend fun limpar()
}

@Dao
interface InvestimentoDao {
    @Query("SELECT * FROM investimentos ORDER BY nome")
    fun observar(): Flow<List<Investimento>>

    @Query("SELECT * FROM investimentos")
    suspend fun todos(): List<Investimento>

    @Query("SELECT * FROM investimentos WHERE id = :id")
    suspend fun porId(id: Long): Investimento?

    @Insert
    suspend fun inserir(i: Investimento): Long

    @Update
    suspend fun atualizar(i: Investimento)

    @Query("DELETE FROM investimentos WHERE id = :id")
    suspend fun apagar(id: Long)

    @Query("DELETE FROM investimentos WHERE demo = 1")
    suspend fun apagarDemo()

    @Query("DELETE FROM investimentos")
    suspend fun limpar()

    @Query("SELECT * FROM aportes ORDER BY data DESC, id DESC")
    fun observarAportes(): Flow<List<Aporte>>

    @Query("SELECT * FROM aportes")
    suspend fun todosAportes(): List<Aporte>

    @Insert
    suspend fun inserirAporte(a: Aporte): Long

    @Delete
    suspend fun apagarAporte(a: Aporte)

    @Query("DELETE FROM aportes WHERE investimentoId = :id")
    suspend fun apagarAportesDe(id: Long)

    @Query("DELETE FROM aportes WHERE demo = 1")
    suspend fun apagarAportesDemo()

    @Query("DELETE FROM aportes")
    suspend fun limparAportes()

    @Query("SELECT * FROM historico_invest ORDER BY data")
    fun observarHistorico(): Flow<List<HistoricoInvest>>

    @Query("SELECT * FROM historico_invest")
    suspend fun todoHistorico(): List<HistoricoInvest>

    @Insert
    suspend fun inserirHistorico(h: HistoricoInvest): Long

    @Query("DELETE FROM historico_invest WHERE investimentoId = :id")
    suspend fun apagarHistoricoDe(id: Long)

    @Query("DELETE FROM historico_invest WHERE demo = 1")
    suspend fun apagarHistoricoDemo()

    @Query("DELETE FROM historico_invest")
    suspend fun limparHistorico()
}

@Dao
interface MetaDao {
    @Query("SELECT * FROM metas ORDER BY prazo IS NULL, prazo, nome")
    fun observar(): Flow<List<Meta>>

    @Query("SELECT * FROM metas")
    suspend fun todas(): List<Meta>

    @Query("SELECT * FROM metas WHERE id = :id")
    suspend fun porId(id: Long): Meta?

    @Insert
    suspend fun inserir(m: Meta): Long

    @Update
    suspend fun atualizar(m: Meta)

    @Query("DELETE FROM metas WHERE id = :id")
    suspend fun apagar(id: Long)

    @Query("DELETE FROM metas WHERE demo = 1")
    suspend fun apagarDemo()

    @Query("DELETE FROM metas")
    suspend fun limpar()
}
