package com.myra.assistant.overlay

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView

class TypewriterTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatTextView(context, attrs) {

    private val handler = Handler(Looper.getMainLooper())
    private var runnable: Runnable? = null

    fun animateLineByLine(
        fullText: String,
        charDelayMs: Long = 22L,
        onComplete: (() -> Unit)? = null
    ) {
        runnable?.let { handler.removeCallbacks(it) }
        text = ""
        var index = 0

        val task = object : Runnable {
            override fun run() {
                if (index <= fullText.length) {
                    text = fullText.substring(0, index)
                    index++
                    handler.postDelayed(this, charDelayMs)
                } else {
                    onComplete?.invoke()
                }
            }
        }
        runnable = task
        handler.post(task)
    }

    fun clearAnimation() {
        runnable?.let { handler.removeCallbacks(it) }
    }
}
