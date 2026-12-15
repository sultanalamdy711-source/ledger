package com.sultan.ledger

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.sultan.ledger.data.Customer
import com.sultan.ledger.data.CustomerSummary
import com.sultan.ledger.data.DueInfo
import com.sultan.ledger.data.computeDue
import com.sultan.ledger.data.startOfToday
import com.sultan.ledger.data.LedgerDb
import com.sultan.ledger.data.LedgerTxn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class LedgerViewModel(app: Application) : AndroidViewModel(app) {
    private val db = LedgerDb.get(app)
    private val dao = db.dao()
    private val prefs = app.getSharedPreferences("settings", 0)

    val summaries: StateFlow<List<CustomerSummary>> = dao.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTxns: StateFlow<List<LedgerTxn>> = dao.observeAllTxns()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // customerId -> due information (oldest unpaid due date, overdue amount)
    val dueInfo: StateFlow<Map<Long, DueInfo>> = allTxns
        .map { list ->
            val today = startOfToday()
            list.groupBy { it.customerId }.mapValues { entry -> computeDue(entry.value, today) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _shopName = MutableStateFlow(prefs.getString("shop", "") ?: "")
    val shopName: StateFlow<String> = _shopName

    private val _notifyEnabled = MutableStateFlow(prefs.getBoolean("notify", false))
    val notifyEnabled: StateFlow<Boolean> = _notifyEnabled

    init {
        if (_notifyEnabled.value) {
            DueScheduler.schedule(app, false)
        }
    }

    fun saveShopName(name: String) {
        val n = name.trim()
        prefs.edit().putString("shop", n).apply()
        _shopName.value = n
    }

    fun setNotify(enabled: Boolean) {
        prefs.edit().putBoolean("notify", enabled).apply()
        _notifyEnabled.value = enabled
        if (enabled) {
            DueScheduler.schedule(getApplication(), true)
        } else {
            DueScheduler.cancel(getApplication())
        }
    }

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

    fun updateCustomer(id: Long, name: String, phone: String) {
        viewModelScope.launch { dao.updateCustomerInfo(id, name.trim(), phone.trim()) }
    }

    fun addTxn(
        customerId: Long,
        amount: Long,
        isDebt: Boolean,
        note: String,
        date: Long,
        dueDate: Long?,
        onSaved: (LedgerTxn) -> Unit = {}
    ) {
        viewModelScope.launch {
            val txn = LedgerTxn(
                customerId = customerId,
                amount = amount,
                isDebt = isDebt,
                note = note.trim(),
                date = date,
                dueDate = if (isDebt) dueDate else null
            )
            val id = dao.insertTxn(txn)
            onSaved(txn.copy(id = id))
        }
    }

    fun deleteTxn(txn: LedgerTxn) {
        viewModelScope.launch { dao.deleteTxn(txn) }
    }

    fun deleteCustomer(id: Long) {
        viewModelScope.launch { dao.deleteCustomer(id) }
    }

    // Backup / restore ---------------------------------------------------

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val customers = JSONArray()
        for (c in dao.allCustomers()) {
            val o = JSONObject()
            o.put("id", c.id)
            o.put("name", c.name)
            o.put("phone", c.phone)
            o.put("createdAt", c.createdAt)
            customers.put(o)
        }
        val txns = JSONArray()
        for (t in dao.allTxns()) {
            val o = JSONObject()
            o.put("id", t.id)
            o.put("customerId", t.customerId)
            o.put("amount", t.amount)
            o.put("isDebt", t.isDebt)
            o.put("note", t.note)
            o.put("date", t.date)
            val due = t.dueDate
            if (due != null) {
                o.put("dueDate", due)
            }
            txns.put(o)
        }
        val root = JSONObject()
        root.put("app", "ledger")
        root.put("version", 1)
        root.put("customers", customers)
        root.put("txns", txns)
        root.toString()
    }

    // Replaces all current data. Returns false if the file is not a valid backup.
    suspend fun importJson(text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(text)
            if (root.optString("app") != "ledger") return@withContext false
            val cs = root.getJSONArray("customers")
            val ts = root.getJSONArray("txns")

            val customers = ArrayList<Customer>()
            for (i in 0 until cs.length()) {
                val o = cs.getJSONObject(i)
                customers.add(
                    Customer(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        phone = o.optString("phone", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            val txns = ArrayList<LedgerTxn>()
            for (i in 0 until ts.length()) {
                val o = ts.getJSONObject(i)
                txns.add(
                    LedgerTxn(
                        id = o.getLong("id"),
                        customerId = o.getLong("customerId"),
                        amount = o.getLong("amount"),
                        isDebt = o.getBoolean("isDebt"),
                        note = o.optString("note", ""),
                        date = o.getLong("date"),
                        dueDate = if (o.has("dueDate") && !o.isNull("dueDate")) o.getLong("dueDate") else null
                    )
                )
            }

            db.withTransaction {
                dao.clearCustomers()
                dao.upsertCustomers(customers)
                dao.upsertTxns(txns)
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
