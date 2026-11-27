package com.yang.jizhang.engine

import android.content.Context
import android.content.SharedPreferences
import java.text.Normalizer
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

internal object WalletNotificationDiagnostics {
    data class Event(val time: Long, val billHint: Boolean, val amount: Boolean, val direction: Boolean, val recovered: Boolean)

    private const val HISTORY = "history"
    private val currencyAmount = Regex("""(?:¥\s*[0-9]+(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?\s*元)""")

    fun record(context: Context, time: Long, text: String, recovered: Boolean) {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC)
        val amount = currencyAmount.containsMatchIn(normalized)
        val direction = normalized.contains("支出") || normalized.contains("收入")
        val billHint = BillParser.mightBeBill(BillParser.VIVO_WALLET_PACKAGE, "", normalized)
        val row = "$time,$billHint,$amount,$direction,$recovered"
        val storage = prefs(context)
        val previous = storage.getString(HISTORY, "").orEmpty().lineSequence().filter(String::isNotBlank)
        val entries = (sequenceOf(row) + previous).distinctBy { it.substringBeforeLast(',') }.take(20)
        storage.edit().putString(HISTORY, entries.joinToString("\n")).apply()
    }

    fun observe(context: Context) = callbackFlow {
        val storage = prefs(context)
        fun publish() {
            val events = storage.getString(HISTORY, "").orEmpty().lineSequence().mapNotNull { row ->
                val fields = row.split(',')
                val time = fields.firstOrNull()?.toLongOrNull()
                if (fields.size != 5 || time == null) null
                else Event(time, fields[1].toBoolean(), fields[2].toBoolean(), fields[3].toBoolean(), fields[4].toBoolean())
            }.toList()
            trySend(events)
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == HISTORY) publish()
        }
        storage.registerOnSharedPreferenceChangeListener(listener)
        publish()
        awaitClose { storage.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun prefs(context: Context) = context.getSharedPreferences("wallet_observations", Context.MODE_PRIVATE)
}
