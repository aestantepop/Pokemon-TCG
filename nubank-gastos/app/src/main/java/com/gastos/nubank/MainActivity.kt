package com.gastos.nubank

import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : Activity() {

    private val br = Locale("pt", "BR")
    private val money = NumberFormat.getCurrencyInstance(br)
    private val dayFmt = SimpleDateFormat("dd/MM", br)
    private val itemFmt = SimpleDateFormat("dd/MM HH:mm", br)

    private lateinit var list: ListView
    private lateinit var header: View
    private val adapter = GastoAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        list = findViewById(R.id.list)
        header = layoutInflater.inflate(R.layout.header, list, false)
        list.addHeaderView(header, null, false)
        list.adapter = adapter

        header.findViewById<View>(R.id.btnPermission).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<View>(R.id.btnAdd).setOnClickListener { addManual() }
        findViewById<View>(R.id.btnSettings).setOnClickListener { openSettings() }

        list.setOnItemClickListener { _, _, pos, _ ->
            val g = adapter.getItem(pos - list.headerViewsCount)
            Store.toggleCounted(this, g.id)
            refresh()
        }
        list.setOnItemLongClickListener { _, _, pos, _ ->
            val g = adapter.getItem(pos - list.headerViewsCount)
            AlertDialog.Builder(this)
                .setTitle(g.description)
                .setMessage("${money.format(g.amountCents / 100.0)} • ${itemFmt.format(Date(g.time))}\n\n${g.raw}")
                .setPositiveButton("Fechar", null)
                .setNegativeButton("Apagar") { _, _ ->
                    Store.delete(this, g.id)
                    refresh()
                }
                .show()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun hasAccess(): Boolean {
        val nm = getSystemService(NotificationManager::class.java)
        return nm.isNotificationListenerAccessGranted(ComponentName(this, NubankListener::class.java))
    }

    /** Start of the current spending period (from the chosen start day, at midnight). */
    private fun periodStart(): Long {
        val startDay = Prefs.startDay(this)
        val c = Calendar.getInstance()
        if (c.get(Calendar.DAY_OF_MONTH) < startDay) c.add(Calendar.MONTH, -1)
        c.set(Calendar.DAY_OF_MONTH, startDay)
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    private fun todayStart(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun refresh() {
        val access = hasAccess()
        header.findViewById<View>(R.id.permissionBox).visibility = if (access) View.GONE else View.VISIBLE

        val start = periodStart()
        val today = todayStart()
        val items = Store.all(this).filter { it.time >= start }.sortedByDescending { it.time }
        adapter.items = items
        adapter.notifyDataSetChanged()

        val monthCents = items.sumOf { it.signedCents }
        val todayCents = items.filter { it.time >= today }.sumOf { it.signedCents }

        header.findViewById<TextView>(R.id.period).text =
            "Gasto de ${dayFmt.format(Date(start))} até hoje"
        header.findViewById<TextView>(R.id.total).text = money.format(monthCents / 100.0)
        header.findViewById<TextView>(R.id.today).text = "Hoje: ${money.format(todayCents / 100.0)}"

        val budget = Prefs.budgetCents(this)
        val bar = header.findViewById<ProgressBar>(R.id.budgetBar)
        val budgetText = header.findViewById<TextView>(R.id.budgetText)
        if (budget > 0) {
            bar.visibility = View.VISIBLE
            budgetText.visibility = View.VISIBLE
            bar.max = 1000
            bar.progress = ((monthCents.coerceAtLeast(0) * 1000) / budget).coerceAtMost(1000).toInt()
            val left = budget - monthCents
            budgetText.text = if (left >= 0)
                "Restam ${money.format(left / 100.0)} de ${money.format(budget / 100.0)}"
            else
                "Passou ${money.format(-left / 100.0)} do limite de ${money.format(budget / 100.0)}"
            budgetText.setTextColor(if (left >= 0) getColor(R.color.muted) else getColor(R.color.danger))
        } else {
            bar.visibility = View.GONE
            budgetText.visibility = View.GONE
        }

        header.findViewById<TextView>(R.id.empty).visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        header.findViewById<TextView>(R.id.empty).text = if (access)
            "Nenhum gasto neste período ainda. Assim que o Nubank mandar uma notificação de compra ou Pix, ela aparece aqui."
        else
            "Libere o acesso às notificações para começar."
    }

    private fun parseMoney(s: String): Long? {
        val clean = s.trim().replace("R$", "").replace(" ", "").replace(".", "").replace(",", ".")
        val v = clean.toDoubleOrNull() ?: return null
        return Math.round(v * 100)
    }

    private fun addManual() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val value = EditText(this).apply {
            hint = "Valor (ex.: 25,90)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789,.")
        }
        val desc = EditText(this).apply {
            hint = "Descrição (ex.: Feira)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        box.addView(value); box.addView(desc)
        AlertDialog.Builder(this)
            .setTitle("Adicionar gasto")
            .setView(box)
            .setPositiveButton("Adicionar") { _, _ ->
                val cents = parseMoney(value.text.toString())
                if (cents != null && cents > 0) {
                    Store.add(
                        this,
                        Gasto(
                            id = UUID.randomUUID().toString(),
                            time = System.currentTimeMillis(),
                            amountCents = cents,
                            kind = NubankParser.Kind.GASTO,
                            description = desc.text.toString().ifBlank { "Gasto manual" },
                            raw = "Adicionado à mão",
                            counted = true,
                        ),
                    )
                    refresh()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun openSettings() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        fun label(t: String) = TextView(this).apply { text = t; setPadding(0, dp(12), 0, 0) }
        val budget = EditText(this).apply {
            hint = "Sem limite"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789,.")
            val b = Prefs.budgetCents(this@MainActivity)
            if (b > 0) setText(String.format(br, "%.2f", b / 100.0))
        }
        val day = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(Prefs.startDay(this@MainActivity).toString())
        }
        box.addView(label("Limite de gastos por mês (R$)"))
        box.addView(budget)
        box.addView(label("O mês começa no dia (1–28). Use o dia em que a fatura fecha se quiser contar por fatura."))
        box.addView(day)
        AlertDialog.Builder(this)
            .setTitle("Ajustes")
            .setView(box)
            .setPositiveButton("Salvar") { _, _ ->
                Prefs.setBudgetCents(this, parseMoney(budget.text.toString()) ?: 0)
                day.text.toString().toIntOrNull()?.let { Prefs.setStartDay(this, it) }
                refresh()
            }
            .setNegativeButton("Cancelar", null)
            .setNeutralButton("Acesso às notificações") { _, _ ->
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            .show()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private inner class GastoAdapter : BaseAdapter() {
        var items: List<Gasto> = emptyList()
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val v = convertView ?: layoutInflater.inflate(R.layout.item_gasto, parent, false)
            val g = items[position]
            v.findViewById<TextView>(R.id.desc).text = g.description
            val sub = when {
                !g.counted -> "${itemFmt.format(Date(g.time))} • não contado (toque para contar)"
                g.kind == NubankParser.Kind.ESTORNO -> "${itemFmt.format(Date(g.time))} • estorno"
                else -> itemFmt.format(Date(g.time))
            }
            v.findViewById<TextView>(R.id.sub).text = sub
            val amount = v.findViewById<TextView>(R.id.amount)
            val value = money.format(g.amountCents / 100.0)
            amount.text = if (g.kind == NubankParser.Kind.ESTORNO) "+ $value" else "− $value"
            amount.setTextColor(
                when {
                    !g.counted -> getColor(R.color.muted)
                    g.kind == NubankParser.Kind.ESTORNO -> getColor(R.color.positive)
                    else -> getColor(R.color.text)
                }
            )
            v.alpha = if (g.counted) 1f else 0.5f
            return v
        }
    }
}
