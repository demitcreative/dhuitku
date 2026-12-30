package com.bos.demit.dhuitku

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

data class Transaction(
    val id: String,
    val type: String, // "IN" or "OUT"
    val amount: Long,
    val category: String,
    val note: String,
    val date: String
)

class MainActivity : AppCompatActivity() {

    private lateinit var tvSaldo: TextView
    private lateinit var tvPemasukan: TextView
    private lateinit var tvPengeluaran: TextView
    private lateinit var tvRatioPercent: TextView
    private lateinit var pbRatio: ProgressBar
    private lateinit var tvRatioDesc: TextView
    private lateinit var tvTopCat1: TextView
    private lateinit var tvTopCat2: TextView
    private lateinit var tvTopCat3: TextView
    private lateinit var tvFilterLabel: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var containerTransactions: LinearLayout
    private lateinit var btnFilterAll: TextView
    private lateinit var btnFilterOut: TextView

    private val transactions = mutableListOf<Transaction>()
    private var currentFilter = "ALL"
    private val prefsName = "dhuitku_prefs"
    private val keyData = "transactions_json"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvSaldo = findViewById(R.id.tvSaldo)
        tvPemasukan = findViewById(R.id.tvPemasukan)
        tvPengeluaran = findViewById(R.id.tvPengeluaran)
        tvRatioPercent = findViewById(R.id.tvRatioPercent)
        pbRatio = findViewById(R.id.pbRatio)
        tvRatioDesc = findViewById(R.id.tvRatioDesc)
        tvTopCat1 = findViewById(R.id.tvTopCat1)
        tvTopCat2 = findViewById(R.id.tvTopCat2)
        tvTopCat3 = findViewById(R.id.tvTopCat3)
        tvFilterLabel = findViewById(R.id.tvFilterLabel)
        tvEmpty = findViewById(R.id.tvEmpty)
        containerTransactions = findViewById(R.id.containerTransactions)
        btnFilterAll = findViewById(R.id.btnFilterAll)
        btnFilterOut = findViewById(R.id.btnFilterOut)

        findViewById<View>(R.id.btnAdd).setOnClickListener { showAddDialog("OUT") }
        findViewById<View>(R.id.btnQuickIn).setOnClickListener { showAddDialog("IN") }
        findViewById<View>(R.id.btnQuickOut).setOnClickListener { showAddDialog("OUT") }

        btnFilterAll.setOnClickListener {
            currentFilter = "ALL"
            tvFilterLabel.text = "Semua"
            btnFilterAll.setTextColor(ContextCompat.getColor(this, R.color.accent_blue))
            btnFilterOut.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            renderUI()
        }

        btnFilterOut.setOnClickListener {
            currentFilter = "OUT"
            tvFilterLabel.text = "Pengeluaran"
            btnFilterOut.setTextColor(ContextCompat.getColor(this, R.color.accent_blue))
            btnFilterAll.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            renderUI()
        }

        loadData()
        renderUI()
    }

    private fun formatRupiah(amount: Long): String {
        val localeID = Locale("in", "ID")
        val formatter = NumberFormat.getCurrencyInstance(localeID)
        formatter.maximumFractionDigits = 0
        return formatter.format(amount).replace("Rp", "Rp ")
    }

    private fun loadData() {
        val prefs = getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val raw = prefs.getString(keyData, "[]") ?: "[]"
        transactions.clear()
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            transactions.add(
                Transaction(
                    id = obj.getString("id"),
                    type = obj.getString("type"),
                    amount = obj.getLong("amount"),
                    category = obj.getString("category"),
                    note = obj.getString("note"),
                    date = obj.getString("date")
                )
            )
        }
    }

    private fun saveData() {
        val arr = JSONArray()
        for (t in transactions) {
            val obj = JSONObject().apply {
                put("id", t.id)
                put("type", t.type)
                put("amount", t.amount)
                put("category", t.category)
                put("note", t.note)
                put("date", t.date)
            }
            arr.put(obj)
        }
        getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            .edit()
            .putString(keyData, arr.toString())
            .apply()
    }

    private fun renderUI() {
        var totalIn = 0L
        var totalOut = 0L
        val catTotals = mutableMapOf<String, Long>()

        for (t in transactions) {
            if (t.type == "IN") {
                totalIn += t.amount
            } else {
                totalOut += t.amount
                catTotals[t.category] = (catTotals[t.category] ?: 0L) + t.amount
            }
        }

        tvPemasukan.text = formatRupiah(totalIn)
        tvPengeluaran.text = formatRupiah(totalOut)
        tvSaldo.text = formatRupiah(totalIn - totalOut)

        if (totalIn > 0L) {
            val pct = ((totalOut * 100) / totalIn).toInt().coerceIn(0, 100)
            tvRatioPercent.text = "$pct%"
            pbRatio.progress = pct
            tvRatioDesc.text = if (pct <= 70) "Kondisi aman" else "Mulai boros"
        } else {
            tvRatioPercent.text = "0%"
            pbRatio.progress = 0
            tvRatioDesc.text = "Belum ada pemasukan"
        }

        val sortedCats = catTotals.entries.sortedByDescending { it.value }.take(3)
        tvTopCat1.text = sortedCats.getOrNull(0)?.let { "1. ${it.key} (${formatRupiah(it.value)})" } ?: "Belum ada data"
        tvTopCat2.text = sortedCats.getOrNull(1)?.let { "2. ${it.key} (${formatRupiah(it.value)})" } ?: ""
        tvTopCat3.text = sortedCats.getOrNull(2)?.let { "3. ${it.key} (${formatRupiah(it.value)})" } ?: ""

        containerTransactions.removeAllViews()
        val filtered = if (currentFilter == "OUT") {
            transactions.filter { it.type == "OUT" }
        } else {
            transactions
        }

        tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE

        val inflater = LayoutInflater.from(this)
        for (t in filtered.reversed()) {
            val view = inflater.inflate(R.layout.item_transaction, containerTransactions, false)
            val tvIcon = view.findViewById<TextView>(R.id.tvItemIcon)
            val tvNote = view.findViewById<TextView>(R.id.tvItemNote)
            val tvMeta = view.findViewById<TextView>(R.id.tvItemMeta)
            val tvAmount = view.findViewById<TextView>(R.id.tvItemAmount)

            tvNote.text = t.note.ifBlank { t.category }
            tvMeta.text = "${t.category} •${t.date}"
            val isIn = t.type == "IN"

            tvIcon.text = if (isIn) "↑" else "↓"
            tvIcon.setBackgroundResource(if (isIn) R.drawable.bg_pill_in else R.drawable.bg_pill_out)
            tvIcon.setTextColor(ContextCompat.getColor(this, if (isIn) R.color.income_green else R.color.expense_red))

            val prefix = if (isIn) "+ " else "- "
            tvAmount.text = prefix + formatRupiah(t.amount)
            tvAmount.setTextColor(ContextCompat.getColor(this, if (isIn) R.color.income_green else R.color.expense_red))

            view.setOnLongClickListener {
                AlertDialog.Builder(this)
                    .setTitle("Hapus Transaksi?")
                    .setMessage("Hapus \"${tvNote.text}\" (${tvAmount.text})?")
                    .setPositiveButton("Hapus") { _, _ ->
                        transactions.removeAll { it.id == t.id }
                        saveData()
                        renderUI()
                    }
                    .setNegativeButton("Batal", null)
                    .show()
                true
            }

            containerTransactions.addView(view)
        }
    }

    private fun showAddDialog(defaultType: String) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 16)
        }

        val rgType = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val rbOut = RadioButton(this).apply { text = "Pengeluaran"; isChecked = defaultType == "OUT" }
        val rbIn = RadioButton(this).apply { text = "Pemasukan"; isChecked = defaultType == "IN" }
        rgType.addView(rbOut)
        rgType.addView(rbIn)

        val etAmount = EditText(this).apply {
            hint = "Nominal (contoh: 25000)"
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        val etCategory = EditText(this).apply {
            hint = "Kategori (contoh: Makan, Gaji, Kopi)"
        }

        val etNote = EditText(this).apply {
            hint = "Catatan singkat (opsional)"
        }

        layout.addView(rgType)
        layout.addView(etAmount)
        layout.addView(etCategory)
        layout.addView(etNote)

        AlertDialog.Builder(this)
            .setTitle("Tambah Transaksi")
            .setView(layout)
            .setPositiveButton("Simpan") { _, _ ->
                val amount = etAmount.text.toString().toLongOrNull() ?: 0L
                if (amount <= 0L) {
                    Toast.makeText(this, "Nominal harus lebih dari 0", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val type = if (rbIn.isChecked) "IN" else "OUT"
                val category = etCategory.text.toString().trim().ifEmpty {
                    if (type == "IN") "Pemasukan" else "Umum"
                }
                val note = etNote.text.toString().trim()
                val dateStr = SimpleDateFormat("dd MMM yyyy", Locale("in", "ID")).format(Date())

                transactions.add(
                    Transaction(
                        id = UUID.randomUUID().toString(),
                        type = type,
                        amount = amount,
                        category = category,
                        note = note,
                        date = dateStr
                    )
                )
                saveData()
                renderUI()
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
