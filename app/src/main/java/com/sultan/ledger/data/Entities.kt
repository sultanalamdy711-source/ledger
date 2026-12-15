package com.sultan.ledger.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("customerId")]
)
data class LedgerTxn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val amount: Long,        // always positive
    val isDebt: Boolean,     // true = debt (customer owes), false = payment
    val note: String = "",
    val date: Long = System.currentTimeMillis(),
    val dueDate: Long? = null   // optional, for debts only
)

data class CustomerSummary(
    val id: Long,
    val name: String,
    val phone: String,
    val balance: Long,       // > 0: customer owes us, < 0: we owe the customer
    val lastActivity: Long?
)
