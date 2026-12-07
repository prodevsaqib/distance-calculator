package com.saqib.distancetracker

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast

/** International digits for WhatsApp, or null if the number has no country code. */
fun cleanNumber(text: String): String? {
    val digits = text.filter { it in '0'..'9' }.removePrefix("00")
    return digits.takeIf { it.length in 8..15 && !it.startsWith("0") }
}

/** Saved WhatsApp numbers and the latest trip message. */
class MessageStore(context: Context) {
    private val prefs = context.getSharedPreferences("messages", Context.MODE_PRIVATE)

    var numbers: List<String>
        get() = prefs.getString("numbers", "")!!.split(",").filter { it.isNotEmpty() }
        set(value) = prefs.edit().putString("numbers", value.joinToString(",")).apply()

    var latest: String
        get() = prefs.getString("latest", "")!!
        set(value) = prefs.edit().putString("latest", value).apply()
}

class MessagesActivity : Activity() {
    private lateinit var store: MessageStore
    private lateinit var list: ViewGroup

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_messages)
        store = MessageStore(this)
        list = findViewById(R.id.numbers)
        findViewById<View>(R.id.back).setOnClickListener { finish() }
        findViewById<View>(R.id.add).setOnClickListener { add() }
        findViewById<View>(R.id.test).setOnClickListener {
            store.latest = getString(R.string.test_message)
            render()
        }
    }

    override fun onStart() {
        super.onStart()
        render()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        render()
    }

    private fun add() {
        val field = findViewById<EditText>(R.id.number)
        val number = cleanNumber(field.text.toString())
        if (number == null) {
            Toast.makeText(this, R.string.bad_number, Toast.LENGTH_LONG).show()
            return
        }
        store.numbers = (store.numbers + number).distinct()
        field.setText("")
        render()
    }

    private fun render() {
        val message = store.latest
        findViewById<TextView>(R.id.message).text = message.ifEmpty { getString(R.string.no_message) }
        list.removeAllViews()
        for (number in store.numbers) {
            val row = layoutInflater.inflate(R.layout.number_row, list, false)
            row.findViewById<TextView>(R.id.row_number).text = getString(R.string.plus_number, number)
            val send = row.findViewById<View>(R.id.row_send)
            send.isEnabled = message.isNotEmpty()
            send.setOnClickListener { open(number, message) }
            row.findViewById<View>(R.id.row_remove).setOnClickListener {
                store.numbers -= number
                render()
            }
            list.addView(row)
        }
    }

    private fun open(number: String, message: String) {
        val uri = Uri.parse("https://wa.me/$number").buildUpon().appendQueryParameter("text", message).build()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_whatsapp, Toast.LENGTH_LONG).show()
        }
    }
}
