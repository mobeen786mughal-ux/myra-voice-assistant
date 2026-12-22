package com.myra.assistant.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.myra.assistant.R
import com.myra.assistant.ai.MultiAiBrain
import com.myra.assistant.data.AiProvider
import com.myra.assistant.data.ChatLogEntity
import com.myra.assistant.data.MyraDatabase
import com.myra.assistant.data.MyraPreferences
import com.myra.assistant.voice.MyraSpeaker
import io.github.sceneview.ModelRenderer
import io.github.sceneview.node.ModelNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

class FloatingMyraService : Service() {

    companion object {
        var instance: FloatingMyraService? = null
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: MyraPreferences
    private lateinit var speaker: MyraSpeaker
    private val brain = MultiAiBrain()

    private var overlayRoot: View? = null
    private var statusBadge: TextView? = null
    private var commandView: TypewriterTextView? = null
    private var responseView: TypewriterTextView? = null
    private var modelNode: ModelNode? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var awaitingCommand = false
    private var isDestroyed = false

    private var initialX = 0
    private var initialY = 0
    private var touchX = 0f
    private var touchY = 0f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = MyraPreferences(this)
        startForegroundBanner()

        speaker = MyraSpeaker(
            context = this,
            onStartSpeaking = {
                playAnimIndex(2)
                setState("speaking", "Bol rahi hoon...")
            },
            onDoneSpeaking = {
                playAnimIndex(0)
                setState("idle", "Wake word: ${prefs.wakeWord}")
            }
        ).apply {
            setVoiceSettings(prefs.speechRate, prefs.speechPitch)
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        buildOverlay()
        startWakeWordLoop()
    }

    private fun startForegroundBanner() {
        val channelId = "myra_wake_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                channelId,
                "Myra Wake & Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }

        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Myra Active")
            .setContentText("Say \"${prefs.wakeWord}\" to activate")
            .setSmallIcon(R.mipmap.ic_launcher)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(202, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(202, notif)
        }
    }

    private fun playAnimIndex(index: Int) {
        mainHandler.post {
            val node = modelNode ?: return@post
            if (node.animationCount > 0) {
                val safeIndex = index.coerceIn(0, node.animationCount - 1)
                node.playAnimation(safeIndex, loop = true)
            }
        }
    }

    private fun buildOverlay() {
        val accent = runCatching { Color.parseColor(prefs.accentColorHex) }
            .getOrElse { Color.parseColor("#00F5D4") }
        val alphaByte = (prefs.panelOpacity * 255).toInt().coerceIn(80, 255)
        val bgColor = Color.argb(alphaByte, 10, 15, 31)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(bgColor)
        }

        val sizePx = (300 * prefs.overlayScale).toInt().coerceIn(180, 560)
        val modelContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        }

        val modelRenderer = ModelRenderer(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        val node = ModelNode(modelRenderer.engine)
        modelNode = node
        modelContainer.addView(modelRenderer)

        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                val inst = modelRenderer.modelLoader.createModelInstance(
                    assetFileLocation = "models/myra_model.glb"
                )
                mainHandler.post {
                    node.setModelInstance(inst)
                    playAnimIndex(0)
                }
            }
        }

        statusBadge = TextView(this).apply {
            text = "MYRA • ${prefs.wakeWord.uppercase()}"
            setTextColor(accent)
            textSize = 12f
            gravity = Gravity.CENTER
        }

        commandView = TypewriterTextView(this).apply {
            setTextColor(Color.parseColor("#90E0EF"))
            textSize = 13f
            maxWidth = (sizePx * 1.2f).toInt()
        }

        responseView = TypewriterTextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            maxWidth = (sizePx * 1.2f).toInt()
        }

        modelContainer.addView(statusBadge)
        root.addView(modelContainer)
        root.addView(commandView)
        root.addView(responseView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 180
        }

        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).toInt()
                    params.y = initialY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(overlayRoot, params)
                    true
                }
                else -> false
            }
        }

        overlayRoot = root
        windowManager.addView(root, params)
    }

    private fun setState(animTag: String, badgeText: String) {
        mainHandler.post {
            statusBadge?.text = "MYRA [$animTag] • $badgeText"
        }
    }

    private fun startWakeWordLoop() {
        if (isDestroyed || !SpeechRecognizer.isRecognitionAvailable(this)) return

        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        setState(
                            if (awaitingCommand) "listening" else "idle",
                            if (awaitingCommand) "Command bolain..." else "Wake word: ${prefs.wakeWord}"
                        )
                    }

                    override fun onBeginningOfSpeech() {
                        playAnimIndex(1)
                        setState("listening", "Sun rahi hoon...")
                    }

                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        playAnimIndex(1)
                        setState("thinking", "Soch rahi hoon...")
                    }

                    override fun onError(error: Int) {
                        if (!isDestroyed) {
                            mainHandler.postDelayed({ startWakeWordLoop() }, 700L)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val heard = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()

                        handleSpokenText(heard)
                        if (!isDestroyed) {
                            mainHandler.postDelayed({ startWakeWordLoop() }, 500L)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            }
            speechRecognizer?.startListening(intent)
        }
    }

    private fun handleSpokenText(spoken: String) {
        if (spoken.isBlank()) return
        val lower = spoken.lowercase(Locale.getDefault())
        val wake = prefs.wakeWord.lowercase(Locale.getDefault())

        if (!awaitingCommand && lower.contains(wake)) {
            awaitingCommand = true
            val afterWake = lower.substringAfter(wake).trim()
            if (afterWake.isNotBlank()) {
                awaitingCommand = false
                processUserCommand(afterWake)
            } else {
                playAnimIndex(1)
                setState("wake", "Ji, command bolain")
                commandView?.animateLineByLine("Wake: $spoken", 20L)
                speaker.speak("Ji, main sun rahi hoon.")
            }
            return
        }

        if (awaitingCommand) {
            awaitingCommand = false
            processUserCommand(spoken)
        }
    }

    private fun processUserCommand(command: String) {
        playAnimIndex(1)
        setState("thinking", "Processing...")
        commandView?.animateLineByLine("You: $command", 18L)

        serviceScope.launch {
            val provider = runCatching { AiProvider.valueOf(prefs.providerName) }
                .getOrElse { AiProvider.GROQ }
            val decision = brain.askMyra(
                provider = provider,
                model = prefs.modelName,
                apiKey = prefs.apiKey,
                userCommand = command,
                screenSummary = "Floating overlay active"
            )

            playAnimIndex(2)
            setState("action", decision.actionType)
            val actionResult = executeAction(decision.actionType, decision.actionTarget)

            val finalReply = if (actionResult.isBlank()) {
                decision.replyText
            } else {
                "${decision.replyText} ($actionResult)"
            }

            responseView?.animateLineByLine("Myra: $finalReply", 22L)
            speaker.speak(decision.replyText)

            MyraDatabase.get(this@FloatingMyraService).chatLogDao().insert(
                ChatLogEntity(
                    userCommand = command,
                    myraResponse = finalReply,
                    actionTaken = "${decision.actionType}:${decision.actionTarget}"
                )
            )
        }
    }

    private fun executeAction(action: String, target: String): String {
        return when (action) {
            "open_app" -> openLauncherApp(target)
            "home" -> {
                sendBroadcast(Intent("com.myra.assistant.ACTION_HOME"))
                "Home"
            }
            "back" -> {
                sendBroadcast(Intent("com.myra.assistant.ACTION_BACK"))
                "Back"
            }
            "scroll_down" -> {
                sendBroadcast(Intent("com.myra.assistant.ACTION_SCROLL_DOWN"))
                "Scrolled down"
            }
            "scroll_up" -> {
                sendBroadcast(Intent("com.myra.assistant.ACTION_SCROLL_UP"))
                "Scrolled up"
            }
            "click" -> {
                sendBroadcast(Intent("com.myra.assistant.ACTION_CLICK").putExtra("target", target))
                "Clicked $target"
            }
            "type" -> {
                sendBroadcast(Intent("com.myra.assistant.ACTION_TYPE").putExtra("text", target))
                "Typed $target"
            }
            else -> ""
        }
    }

    private fun openLauncherApp(name: String): String {
        val cleanName = name.lowercase(Locale.getDefault()).trim()
        if (cleanName.isBlank()) return ""
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val match = pm.queryIntentActivities(intent, 0).firstOrNull {
            it.loadLabel(pm).toString().lowercase(Locale.getDefault()).contains(cleanName)
        } ?: return "App '$name' not found"

        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return ""
        startActivity(launch)
        return "Opened ${match.loadLabel(pm)}"
    }

    override fun onDestroy() {
        isDestroyed = true
        instance = null
        commandView?.clearAnimation()
        responseView?.clearAnimation()
        speechRecognizer?.destroy()
        speaker.shutdown()
        serviceScope.cancel()
        overlayRoot?.let { windowManager.removeView(it) }
        super.onDestroy()
    }
}
