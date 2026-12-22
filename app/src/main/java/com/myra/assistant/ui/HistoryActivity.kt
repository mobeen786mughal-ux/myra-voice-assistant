package com.myra.assistant.ui

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.myra.assistant.data.MyraDatabase
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val logText = TextView(this).apply {
            textSize = 14f
            setPadding(24, 24, 24, 24)
        }

        val clearBtn = Button(this).apply {
            text = "Clear Stored History"
            setOnClickListener {
                lifecycleScope.launch {
                    MyraDatabase.get(this@HistoryActivity).chatLogDao().clearAll()
                    logText.text = "No history stored."
                }
            }
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 64, 32, 32)
            addView(clearBtn)
            addView(ScrollView(this@HistoryActivity).apply { addView(logText) })
        }
        setContentView(container)

        lifecycleScope.launch {
            val items = MyraDatabase.get(this@HistoryActivity).chatLogDao().getAll()
            if (items.isEmpty()) {
                logText.text = "No stored commands or responses yet."
            } else {
                val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
                logText.text = items.joinToString("\n\n----------------\n\n") { row ->
                    val time = fmt.format(Date(row.timestampMs))
                    "[$time]\nYou: ${row.userCommand}\nMyra: ${row.myraResponse}\nAction: ${row.actionTaken}"
                }
            }
        }
    }
}
