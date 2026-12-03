package com.gastos.nubank

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Gasto(
    val id: String,
    val time: Long,
    val amountCents: Long,
    val kind: NubankParser.Kind,
    val description: String,
    val raw: String,
    val counted: Boolean,
) {
    /** What this entry adds to the total: spending is positive, refunds negative, ignored zero. */
    val signedCents: Long
        get() = when {
            !counted -> 0
            kind == NubankParser.Kind.ESTORNO -> -amountCents
            else -> amountCents
        }

    fun toJson() = JSONObject()
        .put("id", id).put("time", time).put("amount", amountCents)
        .put("kind", kind.name).put("desc", description).put("raw", raw).put("counted", counted)

    companion object {
        fun fromJson(o: JSONObject) = Gasto(
            id = o.getString("id"),
            time = o.getLong("time"),
            amountCents = o.getLong("amount"),
            kind = NubankParser.Kind.valueOf(o.getString("kind")),
            description = o.optString("desc"),
            raw = o.optString("raw"),
            counted = o.optBoolean("counted", true),
        )
    }
}

/** Keeps every captured entry in a JSON file in the app's private storage. */
object Store {
    private const val FILE = "gastos.json"
    private val lock = Any()

    private fun file(ctx: Context) = File(ctx.filesDir, FILE)

    fun all(ctx: Context): List<Gasto> = synchronized(lock) {
        val f = file(ctx)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { Gasto.fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun save(ctx: Context, list: List<Gasto>) {
        val arr = JSONArray()
        list.sortedByDescending { it.time }.forEach { arr.put(it.toJson()) }
        val tmp = File(ctx.filesDir, "$FILE.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file(ctx))
    }

    /** Returns false when an entry with that id was already stored. */
    fun add(ctx: Context, g: Gasto): Boolean = synchronized(lock) {
        val list = all(ctx)
        if (list.any { it.id == g.id }) return false
        save(ctx, list + g)
        true
    }

    fun toggleCounted(ctx: Context, id: String) = synchronized(lock) {
        save(ctx, all(ctx).map { if (it.id == id) it.copy(counted = !it.counted) else it })
    }

    fun delete(ctx: Context, id: String) = synchronized(lock) {
        save(ctx, all(ctx).filterNot { it.id == id })
    }
}

object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    /** Day of the month the spending period starts (1 = calendar month; e.g. 5 = from the 5th). */
    fun startDay(ctx: Context) = sp(ctx).getInt("startDay", 1)
    fun setStartDay(ctx: Context, d: Int) = sp(ctx).edit().putInt("startDay", d.coerceIn(1, 28)).apply()

    /** Monthly budget in cents; 0 = none. */
    fun budgetCents(ctx: Context) = sp(ctx).getLong("budget", 0)
    fun setBudgetCents(ctx: Context, c: Long) = sp(ctx).edit().putLong("budget", c.coerceAtLeast(0)).apply()
}
