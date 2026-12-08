package com.example.surroundings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors

data class LangOption(
    val label: String,
    val speechLocale: String,
    val translateCode: String
)

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private val audioPermissionCode = 101

    private lateinit var spinnerSourceLang: Spinner
    private lateinit var spinnerTargetLang: Spinner
    private lateinit var btnListenToggle: Button
    private lateinit var btnSpeakToggle: Button
    private lateinit var tvStatus: TextView
    private lateinit var tvTranslatedSubtitle: TextView
    private lateinit var tvOriginalSpeech: TextView

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var isListening = false
    private var earphoneSpeakEnabled = false
    private var latestTranslatedText = ""

    private val mainHandler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()

    private val sourceLanguages = listOf(
        LangOption("Tamil", "ta-IN", "ta"),
        LangOption("Hindi", "hi-IN", "hi"),
        LangOption("English", "en-IN", "en"),
        LangOption("Telugu", "te-IN", "te"),
        LangOption("Kannada", "kn-IN", "kn"),
        LangOption("Malayalam", "ml-IN", "ml"),
        LangOption("Marathi", "mr-IN", "mr"),
        LangOption("Bengali", "bn-IN", "bn"),
        LangOption("Gujarati", "gu-IN", "gu"),
        LangOption("Punjabi", "pa-IN", "pa")
    )

    private val targetLanguages = listOf(
        LangOption("Hindi", "hi-IN", "hi"),
        LangOption("English", "en-IN", "en"),
        LangOption("Tamil", "ta-IN", "ta"),
        LangOption("Telugu", "te-IN", "te"),
        LangOption("Kannada", "kn-IN", "kn"),
        LangOption("Malayalam", "ml-IN", "ml")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        spinnerSourceLang = findViewById(R.id.spinnerSourceLang)
        spinnerTargetLang = findViewById(R.id.spinnerTargetLang)
        btnListenToggle = findViewById(R.id.btnListenToggle)
        btnSpeakToggle = findViewById(R.id.btnSpeakToggle)
        tvStatus = findViewById(R.id.tvStatus)
        tvTranslatedSubtitle = findViewById(R.id.tvTranslatedSubtitle)
        tvOriginalSpeech = findViewById(R.id.tvOriginalSpeech)

        tts = TextToSpeech(this, this)
        setupSpinners()
        setupButtons()
        updateSpeakButtonUi()
        ensureMicPermission()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyTtsLanguage()
        }
    }

    private fun setupSpinners() {
        val sourceAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            sourceLanguages.map { it.label }
        )
        spinnerSourceLang.adapter = sourceAdapter

        val targetAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            targetLanguages.map { it.label }
        )
        spinnerTargetLang.adapter = targetAdapter

        spinnerTargetLang.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                applyTtsLanguage()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun applyTtsLanguage() {
        if (!ttsReady) return
        val selectedTarget = targetLanguages[spinnerTargetLang.selectedItemPosition]
        val locale = Locale.forLanguageTag(selectedTarget.speechLocale)
        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale("en", "IN")
        }
    }

    private fun setupButtons() {
        btnListenToggle.setOnClickListener {
            if (isListening) {
                stopListening()
            } else {
                if (hasMicPermission()) {
                    startListening()
                } else {
                    ensureMicPermission()
                }
            }
        }

        btnSpeakToggle.setOnClickListener {
            toggleEarphoneSpeak()
        }
    }

    private fun toggleEarphoneSpeak() {
        earphoneSpeakEnabled = !earphoneSpeakEnabled
        updateSpeakButtonUi()

        if (earphoneSpeakEnabled && latestTranslatedText.isNotBlank()) {
            speakInEarphone(latestTranslatedText)
        } else if (!earphoneSpeakEnabled) {
            tts?.stop()
        }
    }

    private fun updateSpeakButtonUi() {
        btnSpeakToggle.text = if (earphoneSpeakEnabled) {
            "Earphone Speak: ON"
        } else {
            "Earphone Speak: OFF"
        }
    }

    private fun speakInEarphone(text: String) {
        if (!ttsReady || text.isBlank()) return
        applyTtsLanguage()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "subtitle_utt")
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                toggleEarphoneSpeak()
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureMicPermission() {
        if (!hasMicPermission()) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECORD_AUDIO),
                audioPermissionCode
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == audioPermissionCode) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                tvStatus.text = "Status: Mic permission granted. Tap Start Listening."
            } else {
                tvStatus.text = "Status: Mic permission needed to hear surroundings."
            }
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            tvStatus.text = "Status: Speech recognition not available on this device."
            return
        }

        isListening = true
        btnListenToggle.text = "Stop Listening"
        tvStatus.text = "Status: Listening to surroundings..."
        restartRecognizerCycle()
    }

    private fun stopListening() {
        isListening = false
        btnListenToggle.text = "Start Listening"
        tvStatus.text = "Status: Stopped"
        mainHandler.removeCallbacksAndMessages(null)
        speechRecognizer?.stopListening()
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    private fun restartRecognizerCycle() {
        if (!isListening) return

        speechRecognizer?.destroy()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer = recognizer

        val sourceLang = sourceLanguages[spinnerSourceLang.selectedItemPosition]
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, sourceLang.speechLocale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // Thoda pause allow karte hain taki sentence complete aaye
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                1400L
            )
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (isListening) {
                    tvStatus.text = "Status: Listening (${sourceLang.label})..."
                }
            }

            override fun onBeginningOfSpeech() {
                if (isListening) {
                    tvStatus.text = "Status: Hearing speech..."
                }
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                if (isListening) {
                    tvStatus.text = "Status: Processing sentence..."
                }
            }

            override fun onError(error: Int) {
                if (!isListening) return
                mainHandler.postDelayed({
                    if (isListening) restartRecognizerCycle()
                }, 400L)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spokenText = matches?.firstOrNull()?.trim().orEmpty()
                if (spokenText.isNotEmpty()) {
                    tvOriginalSpeech.text = "Heard: $spokenText"
                    translateAndShow(spokenText)
                }
                if (isListening) {
                    mainHandler.postDelayed({
                        if (isListening) restartRecognizerCycle()
                    }, 250L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partialMatches =
                    partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partialText = partialMatches?.firstOrNull()?.trim().orEmpty()
                if (partialText.isNotEmpty() && isListening) {
                    tvOriginalSpeech.text = "Hearing: $partialText..."
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        recognizer.startListening(intent)
    }

    private fun translateAndShow(text: String) {
        val sourceCode = sourceLanguages[spinnerSourceLang.selectedItemPosition].translateCode
        val targetCode = targetLanguages[spinnerTargetLang.selectedItemPosition].translateCode

        if (sourceCode == targetCode) {
            mainHandler.post {
                latestTranslatedText = text
                tvTranslatedSubtitle.text = text
                if (earphoneSpeakEnabled) {
                    speakInEarphone(text)
                }
            }
            return
        }

        bgExecutor.execute {
            val translated = fetchTranslation(text, sourceCode, targetCode) ?: text
            mainHandler.post {
                latestTranslatedText = translated
                tvTranslatedSubtitle.text = translated
                if (earphoneSpeakEnabled) {
                    speakInEarphone(translated)
                }
            }
        }
    }

    private fun fetchTranslation(text: String, sourceCode: String, targetCode: String): String? {
        return try {
            val encodedText = URLEncoder.encode(text, "UTF-8")
            val urlStr =
                "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sourceCode&tl=$targetCode&dt=t&q=$encodedText"
            val connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val rawResponse = connection.inputStream.bufferedReader().use { it.readText() }
                val rootArray = JSONArray(rawResponse)
                val sentencesArray = rootArray.getJSONArray(0)
                val sb = StringBuilder()
                for (i in 0 until sentencesArray.length()) {
                    val part = sentencesArray.optJSONArray(i)
                    if (part != null && part.length() > 0 && !part.isNull(0)) {
                        sb.append(part.getString(0))
                    }
                }
                sb.toString().trim().ifEmpty { null }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopListening()
        tts?.stop()
        tts?.shutdown()
        bgExecutor.shutdown()
    }
}
