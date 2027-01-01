package br.pascoalltech.financecontrol.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Lancamento::class, Categoria::class, Orcamento::class, Investimento::class, Aporte::class, HistoricoInvest::class, Meta::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun lancamentos(): LancamentoDao
    abstract fun categorias(): CategoriaDao
    abstract fun orcamentos(): OrcamentoDao
    abstract fun investimentos(): InvestimentoDao
    abstract fun metas(): MetaDao

    companion object {
        fun criar(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "finance-control.db").build()
    }
}
