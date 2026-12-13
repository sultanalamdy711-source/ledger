package com.sultan.ledger

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sultan.ledger.data.Customer
import com.sultan.ledger.data.CustomerSummary
import com.sultan.ledger.data.LedgerDb
import com.sultan.ledger.data.LedgerTxn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LedgerViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = LedgerDb.get(app).dao()
    private val prefs = app.getSharedPreferences("settings", 0)

    val summaries: StateFlow<List<CustomerSummary>> = dao.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currency = MutableStateFlow(prefs.getString("currency", "ر.ي") ?: "ر.ي")
    val currency: StateFlow<String> = _currency

    private val _countryCode = MutableStateFlow(prefs.getString("country", "967") ?: "967")
    val countryCode: StateFlow<String> = _countryCode

    fun saveSettings(currency: String, countryCode: String) {
        val c = currency.trim().ifEmpty { "ر.ي" }
        val cc = countryCode.filter { it.isDigit() }
        prefs.edit().putString("currency", c).putString("country", cc).apply()
        _currency.value = c
        _countryCode.value = cc
    }

    fun customer(id: Long): Flow<Customer?> = dao.observeCustomer(id)

    fun txns(id: Long): Flow<List<LedgerTxn>> = dao.observeTxns(id)

    fun addCustomer(name: String, phone: String, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = dao.insertCustomer(Customer(name = name.trim(), phone = phone.trim()))
            onDone(id)
        }
    }

    fun addTxn(customerId: Long, amount: Long, isDebt: Boolean, note: String) {
        viewModelScope.launch {
            dao.insertTxn(
                LedgerTxn(
                    customerId = customerId,
                    amount = amount,
                    isDebt = isDebt,
                    note = note.trim()
                )
            )
        }
    }

    fun deleteTxn(txn: LedgerTxn) {
        viewModelScope.launch { dao.deleteTxn(txn) }
    }

    fun deleteCustomer(id: Long) {
        viewModelScope.launch { dao.deleteCustomer(id) }
    }
}
