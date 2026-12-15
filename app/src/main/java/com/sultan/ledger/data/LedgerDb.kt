package com.sultan.ledger.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {
    @Query(
        """
        SELECT c.id AS id, c.name AS name, c.phone AS phone,
               COALESCE(SUM(CASE WHEN t.isDebt = 1 THEN t.amount ELSE -t.amount END), 0) AS balance,
               MAX(t.date) AS lastActivity
        FROM customers c
        LEFT JOIN transactions t ON t.customerId = c.id
        GROUP BY c.id
        ORDER BY c.name COLLATE NOCASE
        """
    )
    fun observeSummaries(): Flow<List<CustomerSummary>>

    @Query("SELECT * FROM customers WHERE id = :id")
    fun observeCustomer(id: Long): Flow<Customer?>

    @Query("SELECT * FROM transactions WHERE customerId = :id ORDER BY date DESC, id DESC")
    fun observeTxns(id: Long): Flow<List<LedgerTxn>>

    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun observeAllTxns(): Flow<List<LedgerTxn>>

    @Query("SELECT * FROM customers")
    suspend fun allCustomers(): List<Customer>

    @Query("SELECT * FROM transactions")
    suspend fun allTxns(): List<LedgerTxn>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomers(list: List<Customer>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTxns(list: List<LedgerTxn>)

    @Query("DELETE FROM customers")
    suspend fun clearCustomers()

    @Query("UPDATE customers SET name = :name, phone = :phone WHERE id = :id")
    suspend fun updateCustomerInfo(id: Long, name: String, phone: String)

    @Insert
    suspend fun insertCustomer(customer: Customer): Long

    @Insert
    suspend fun insertTxn(txn: LedgerTxn): Long

    @Delete
    suspend fun deleteTxn(txn: LedgerTxn)

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteCustomer(id: Long)
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN dueDate INTEGER")
    }
}

@Database(entities = [Customer::class, LedgerTxn::class], version = 2, exportSchema = false)
abstract class LedgerDb : RoomDatabase() {
    abstract fun dao(): LedgerDao

    companion object {
        @Volatile
        private var instance: LedgerDb? = null

        fun get(context: Context): LedgerDb {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LedgerDb::class.java,
                    "ledger.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
        }
    }
}
