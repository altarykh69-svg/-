package com.example.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.media.SoundPool
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.remote.AiTutorRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class RecordedAudioResult(
    val bytes: ByteArray,
    val mimeType: String,
    val peakAmplitude: Int,
    val durationMs: Long,
) {
    val isTooShort: Boolean
        get() = durationMs < 250L || bytes.size < 1200

    val hasAudibleSignal: Boolean
        get() = peakAmplitude >= 25
}

class FeedbackHelper(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val soundExecutor = Executors.newSingleThreadExecutor()
    private val ttsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val aiTtsRepo by lazy { AiTutorRepository() }

    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null

    private var soundPool: SoundPool? = null
    private val loadedSoundIds = ConcurrentHashMap<Int, Boolean>()
    @Volatile
    private var soundCorrectId = 0
    @Volatile
    private var soundWrongId = 0
    @Volatile
    private var soundCelebrationId = 0
    @Volatile
    private var soundRewardId = 0
    @Volatile
    private var soundSelectId = 0

    private val playerLock = Any()
    private var activeMediaPlayer: MediaPlayer? = null
    private var activeTtsJob: Job? = null
    private val pendingTtsFallback = ConcurrentHashMap<String, Triple<String, String, Float>>()

    @Volatile
    var soundEffectsEnabled: Boolean = true

    // Primary PCM AudioRecord capture
    @Volatile
    private var pcmRecordingActive = false
    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    private var pcmSampleRate = 16000
    private val pcmLock = Any()
    private var pcmChunks: MutableList<ShortArray> = mutableListOf()
    private var totalPcmSamples = 0

    // Fallback MediaRecorder (only if AudioRecord fails on device)
    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null

    private var recordingStartTimeMs: Long = 0L
    @Volatile
    private var peakAmplitudeObserved: Int = 0

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private val _recordingLevel = MutableStateFlow(0f)
    val recordingLevel: StateFlow<Float> = _recordingLevel.asStateFlow()

    private val meterRunnable = object : Runnable {
        override fun run() {
            val rec = mediaRecorder
            if (_isRecording.value && rec != null) {
                val amp = runCatching { rec.maxAmplitude }.getOrDefault(0)
                if (amp > peakAmplitudeObserved) peakAmplitudeObserved = amp
                _recordingLevel.value = if (amp <= 0) 0f else sqrt((amp / 14000f).coerceIn(0f, 1f))
                val elapsedSec = ((System.currentTimeMillis() - recordingStartTimeMs) / 1000L).toInt()
                _recordingSeconds.value = elapsedSec
                mainHandler.postDelayed(this, 100L)
            }
        }
    }

    private val correctPcm by lazy {
        synthesizeNotes(
            notes = listOf(587.33 to 105, 880.0 to 195), // D5 -> A5 bright ascending chime
            volume = 0.72f,
            harmonicWeight = 0.28f,
        )
    }

    private val wrongPcm by lazy {
        synthesizeNotes(
            notes = listOf(311.13 to 135, 233.08 to 210), // Eb4 -> Bb3 warm descending tone
            volume = 0.65f,
            harmonicWeight = 0.15f,
        )
    }

    private val celebrationPcm by lazy {
        synthesizeNotes(
            notes = listOf(
                523.25 to 100,  // C5
                659.25 to 100,  // E5
                783.99 to 115,  // G5
                1046.50 to 290, // C6
            ),
            volume = 0.75f,
            harmonicWeight = 0.30f,
        )
    }

    private val rewardPcm by lazy {
        synthesizeNotes(
            notes = listOf(
                783.99 to 85,   // G5
                987.77 to 85,   // B5
                1174.66 to 200, // D6
            ),
            volume = 0.70f,
            harmonicWeight = 0.25f,
        )
    }

    private val selectPcm by lazy {
        synthesizeNotes(
            notes = listOf(740.0 to 50),
            volume = 0.38f,
            harmonicWeight = 0.12f,
        )
    }

    init {
        initSoundPoolAsync()
        tts = TextToSpeech(appContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                runCatching {
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId != null) pendingTtsFallback.remove(utteranceId)
                            _isSpeaking.value = false
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            triggerFallbackForUtterance(utteranceId)
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            Log.w("FeedbackHelper", "TTS utterance errorCode=$errorCode")
                            triggerFallbackForUtterance(utteranceId)
                        }
                    })
                }
            } else {
                Log.w("FeedbackHelper", "TextToSpeech init returned status=$status; will use AI TTS fallback")
            }
        }
    }

    private fun triggerFallbackForUtterance(utteranceId: String?) {
        _isSpeaking.value = false
        val pending = if (utteranceId != null) pendingTtsFallback.remove(utteranceId) else null
        if (pending != null) {
            speakWithGeminiTts(pending.first, pending.second, pending.third)
        }
    }

    private fun initSoundPoolAsync() {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build()
            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    loadedSoundIds[sampleId] = true
                }
            }
            soundPool = pool

            soundExecutor.execute {
                runCatching {
                    soundCorrectId = pool.load(writeSfxWav("sfx_correct.wav", correctPcm).absolutePath, 1)
                    soundWrongId = pool.load(writeSfxWav("sfx_wrong.wav", wrongPcm).absolutePath, 1)
                    soundCelebrationId = pool.load(writeSfxWav("sfx_celebration.wav", celebrationPcm).absolutePath, 1)
                    soundRewardId = pool.load(writeSfxWav("sfx_reward.wav", rewardPcm).absolutePath, 1)
                    soundSelectId = pool.load(writeSfxWav("sfx_select.wav", selectPcm).absolutePath, 1)
                }.onFailure {
                    Log.w("FeedbackHelper", "SoundPool preload warning: ${it.message}")
                }
            }
        }
    }

    private fun writeSfxWav(name: String, samples: ShortArray): File {
        val file = File(appContext.cacheDir, name)
        val wavBytes = encodeNormalizedWav(listOf(samples), samples.size, 22050, peakAmplitude = 32000)
        file.writeBytes(wavBytes)
        return file
    }

    fun playCorrect() {
        if (soundEffectsEnabled) playEffect(soundCorrectId) { correctPcm }
    }

    fun playWrong() {
        if (soundEffectsEnabled) playEffect(soundWrongId) { wrongPcm }
    }

    fun playCelebration() {
        if (soundEffectsEnabled) playEffect(soundCelebrationId) { celebrationPcm }
    }

    fun playReward() {
        if (soundEffectsEnabled) playEffect(soundRewardId) { rewardPcm }
    }

    fun playSelect() {
        if (soundEffectsEnabled) playEffect(soundSelectId) { selectPcm }
    }

    private fun playEffect(soundId: Int, fallbackSamples: () -> ShortArray) {
        if (!soundEffectsEnabled) return
        val pool = soundPool
        if (pool != null && soundId != 0 && loadedSoundIds[soundId] == true) {
            val streamId = runCatching { pool.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f) }.getOrDefault(0)
            if (streamId != 0) return
        }
        runCatching {
            soundExecutor.execute {
                playPcmStreamBlocking(fallbackSamples())
            }
        }
    }

    private fun playPcmStreamBlocking(samples: ShortArray) {
        if (samples.isEmpty()) return
        val sampleRate = 22050
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)
            val dataBytes = samples.size * 2
            val bufferBytes = maxOf(minBuf * 2, dataBytes)
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.play()
            track.write(samples, 0, samples.size)
            val waitMs = ((samples.size * 1000L) / sampleRate) + 320L
            Thread.sleep(waitMs)
        } catch (e: Throwable) {
            Log.d("FeedbackHelper", "AudioTrack stream effect skipped: ${e.message}")
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    private fun synthesizeNotes(
        notes: List<Pair<Double, Int>>,
        volume: Float,
        harmonicWeight: Float,
    ): ShortArray {
        val sampleRate = 22050
        val totalSamples = notes.sumOf { (_, ms) -> (sampleRate * ms) / 1000 }
        val output = ShortArray(totalSamples)
        var cursor = 0
        for ((freqHz, durationMs) in notes) {
            val count = (sampleRate * durationMs) / 1000
            val attackSamples = (sampleRate * 8) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val attackEnv = if (i < attackSamples && attackSamples > 0) {
                    i.toDouble() / attackSamples
                } else {
                    1.0
                }
                val decayEnv = exp(-3.8 * i.toDouble() / count.coerceAtLeast(1))
                val env = attackEnv * decayEnv
                val fundamental = sin(2.0 * PI * freqHz * t)
                val overtone = sin(2.0 * PI * freqHz * 2.0 * t) * harmonicWeight
                val mixed = ((fundamental + overtone) / (1.0 + harmonicWeight)) * env * volume
                output[cursor++] = (mixed * 32767.0).roundToInt().coerceIn(-32767, 32767).toShort()
            }
        }
        return output
    }

    fun speak(text: String, localeTag: String = "en-US", speed: Float = 1.0f) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        stopActivePlayerOnly()

        val engine = tts
        val locale = Locale.forLanguageTag(localeTag)
        val langResult = if (ttsReady && engine != null) {
            runCatching { engine.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        } else {
            TextToSpeech.LANG_NOT_SUPPORTED
        }

        val hasExactOrBaseLanguage = ttsReady && engine != null &&
            langResult != TextToSpeech.LANG_MISSING_DATA &&
            langResult != TextToSpeech.LANG_NOT_SUPPORTED

        if (hasExactOrBaseLanguage) {
            val utteranceId = "utt_${System.currentTimeMillis()}"
            pendingTtsFallback.clear()
            pendingTtsFallback[utteranceId] = Triple(cleanText, localeTag, speed)
            engine.setSpeechRate(speed.coerceIn(0.5f, 1.8f))
            _isSpeaking.value = true
            val status = runCatching {
                engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            }.getOrDefault(TextToSpeech.ERROR)
            if (status == TextToSpeech.SUCCESS) {
                return
            }
            pendingTtsFallback.remove(utteranceId)
            _isSpeaking.value = false
        }

        // Fallback to Gemini AI TTS when on-device TTS is unavailable or lacks this language voice
        speakWithGeminiTts(cleanText, localeTag, speed)
    }

    private fun speakWithGeminiTts(text: String, localeTag: String, speed: Float) {
        activeTtsJob?.cancel()
        activeTtsJob = ttsScope.launch {
            _isSpeaking.value = true
            try {
                val cacheKey = "${localeTag}_${text.hashCode().toUInt()}"
                val cachedFile = File(appContext.cacheDir, "tts_$cacheKey.wav")
                val wavFile = if (cachedFile.exists() && cachedFile.length() > 100L) {
                    cachedFile
                } else {
                    val wavBytes = aiTtsRepo.synthesizeSpeechWav(text, localeTag)
                    if (wavBytes != null && wavBytes.size > 44) {
                        cachedFile.writeBytes(wavBytes)
                        cachedFile
                    } else {
                        null
                    }
                }
                if (wavFile != null) {
                    playWavFileWithMediaPlayer(wavFile, speed)
                } else {
                    // Last-resort offline fallback to US English device TTS if available
                    val engine = tts
                    if (ttsReady && engine != null) {
                        val usRes = runCatching { engine.setLanguage(Locale.US) }.getOrDefault(-2)
                        if (usRes >= 0) {
                            engine.setSpeechRate(speed.coerceIn(0.5f, 1.8f))
                            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "utt_us_${System.currentTimeMillis()}")
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("FeedbackHelper", "Gemini TTS fallback unavailable: ${e.message}")
            } finally {
                _isSpeaking.value = false
            }
        }
    }

    private fun playWavFileWithMediaPlayer(file: File, speed: Float) {
        stopActivePlayerOnly()
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                val clampedSpeed = speed.coerceIn(0.6f, 1.5f)
                if (clampedSpeed != 1.0f) {
                    runCatching {
                        playbackParams = PlaybackParams().setSpeed(clampedSpeed)
                    }
                }
                setOnCompletionListener { mp ->
                    synchronized(playerLock) {
                        runCatching { mp.release() }
                        if (activeMediaPlayer === mp) activeMediaPlayer = null
                    }
                    _isSpeaking.value = false
                }
                start()
            }
            synchronized(playerLock) {
                activeMediaPlayer = player
            }
        } catch (e: Exception) {
            Log.w("FeedbackHelper", "MediaPlayer WAV fallback to AudioTrack: ${e.message}")
            playWavBytesViaAudioTrack(file.readBytes(), speed)
        }
    }

    private fun playWavBytesViaAudioTrack(wavBytes: ByteArray, speed: Float) {
        if (wavBytes.size <= 44) return
        val sampleRate = ByteBuffer.wrap(wavBytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
            .takeIf { it in 8000..48000 } ?: 24000
        val effectiveRate = (sampleRate * speed.coerceIn(0.6f, 1.5f)).roundToInt().coerceIn(8000, 48000)
        val pcmBytes = wavBytes.copyOfRange(44, wavBytes.size)
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                effectiveRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(effectiveRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf * 2)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.play()
            track.write(pcmBytes, 0, pcmBytes.size)
            val waitMs = ((pcmBytes.size.toLong() * 1000L) / (effectiveRate * 2L)) + 300L
            Thread.sleep(waitMs)
        } catch (e: Throwable) {
            Log.w("FeedbackHelper", "AudioTrack TTS playback skipped: ${e.message}")
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
            _isSpeaking.value = false
        }
    }

    private fun stopActivePlayerOnly() {
        synchronized(playerLock) {
            runCatching { activeMediaPlayer?.stop() }
            runCatching { activeMediaPlayer?.release() }
            activeMediaPlayer = null
        }
    }

    fun stopSpeaking() {
        activeTtsJob?.cancel()
        pendingTtsFallback.clear()
        stopActivePlayerOnly()
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun vibrateError() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(110L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(110L)
                }
            }
        } catch (e: Exception) {
            Log.w("FeedbackHelper", "Vibration unavailable: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun startAudioRecording(onError: (String) -> Unit): Boolean {
        cancelAudioRecording()

        val sampleRatesToTry = intArrayOf(16000, 44100, 8000)
        val sourcesToTry = intArrayOf(
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.DEFAULT,
        )

        var initializedRecorder: AudioRecord? = null
        var chosenRate = 16000
        var chosenBufferShorts = 2048

        for (source in sourcesToTry) {
            if (initializedRecorder != null) break
            for (rate in sampleRatesToTry) {
                val minBytes = AudioRecord.getMinBufferSize(
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                if (minBytes <= 0) continue
                val bufferBytes = (minBytes * 2).coerceAtLeast(rate / 5 * 2)
                val candidate = runCatching {
                    AudioRecord(
                        source,
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferBytes,
                    )
                }.getOrNull()
                if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                    initializedRecorder = candidate
                    chosenRate = rate
                    chosenBufferShorts = (bufferBytes / 2).coerceAtLeast(1024)
                    break
                } else {
                    runCatching { candidate?.release() }
                }
            }
        }

        if (initializedRecorder != null) {
            return try {
                synchronized(pcmLock) {
                    pcmChunks = mutableListOf()
                    totalPcmSamples = 0
                }
                pcmSampleRate = chosenRate
                peakAmplitudeObserved = 0
                recordingStartTimeMs = System.currentTimeMillis()
                _recordingSeconds.value = 0
                _recordingLevel.value = 0f
                audioRecord = initializedRecorder
                pcmRecordingActive = true
                _isRecording.value = true

                initializedRecorder.startRecording()
                val maxSamples = chosenRate * 45 // Cap at 45s to keep payload compact

                recordingThread = Thread({
                    val readBuf = ShortArray(chosenBufferShorts)
                    while (pcmRecordingActive) {
                        val readCount = initializedRecorder.read(readBuf, 0, readBuf.size)
                        if (readCount > 0) {
                            var chunkPeak = 0
                            for (i in 0 until readCount) {
                                val a = abs(readBuf[i].toInt())
                                if (a > chunkPeak) chunkPeak = a
                            }
                            if (chunkPeak > peakAmplitudeObserved) {
                                peakAmplitudeObserved = chunkPeak
                            }
                            // Visual meter reacts cleanly to real voice while staying 0 on true silence
                            val normalizedLevel = if (chunkPeak < 20) 0f
                            else sqrt((chunkPeak / 12000f).coerceIn(0f, 1f))
                            _recordingLevel.value = normalizedLevel
                            _recordingSeconds.value =
                                ((System.currentTimeMillis() - recordingStartTimeMs) / 1000L).toInt()

                            val copy = readBuf.copyOf(readCount)
                            synchronized(pcmLock) {
                                if (totalPcmSamples < maxSamples) {
                                    pcmChunks.add(copy)
                                    totalPcmSamples += readCount
                                } else {
                                    pcmRecordingActive = false
                                }
                            }
                        }
                    }
                }, "PcmVoiceRecorder").apply { start() }

                true
            } catch (e: Exception) {
                Log.e("FeedbackHelper", "AudioRecord start failed, trying MediaRecorder fallback", e)
                cancelAudioRecording()
                startMediaRecorderFallback(onError)
            }
        }

        return startMediaRecorderFallback(onError)
    }

    private fun startMediaRecorderFallback(onError: (String) -> Unit): Boolean {
        return try {
            val outFile = File(appContext.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(64000)
                setAudioChannels(1)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            currentRecordingFile = outFile
            recordingStartTimeMs = System.currentTimeMillis()
            peakAmplitudeObserved = 0
            _recordingSeconds.value = 0
            _recordingLevel.value = 0f
            _isRecording.value = true
            mainHandler.post(meterRunnable)
            true
        } catch (e: Exception) {
            Log.e("FeedbackHelper", "Failed to start MediaRecorder fallback", e)
            cancelAudioRecording()
            onError("تعذر تشغيل الميكروفون للتسجيل. تأكد من منح الصلاحية أو عدم استخدام تطبيق آخر للميكروفون.")
            false
        }
    }

    fun stopAudioRecording(): RecordedAudioResult? {
        val duration = (System.currentTimeMillis() - recordingStartTimeMs).coerceAtLeast(0L)

        // Handle PCM AudioRecord path
        if (audioRecord != null || recordingThread != null) {
            pcmRecordingActive = false
            runCatching { audioRecord?.stop() }
            runCatching { recordingThread?.join(700L) }
            runCatching { audioRecord?.release() }
            audioRecord = null
            recordingThread = null

            val chunks: List<ShortArray>
            val sampleCount: Int
            synchronized(pcmLock) {
                chunks = pcmChunks.toList()
                sampleCount = totalPcmSamples
                pcmChunks.clear()
                totalPcmSamples = 0
            }

            val peak = peakAmplitudeObserved
            val rate = pcmSampleRate
            _isRecording.value = false
            _recordingLevel.value = 0f
            _recordingSeconds.value = 0

            if (sampleCount <= 0) return null

            val wavBytes = encodeNormalizedWav(chunks, sampleCount, rate, peak)
            val computedDuration = (sampleCount * 1000L) / rate.coerceAtLeast(1)
            return RecordedAudioResult(
                bytes = wavBytes,
                mimeType = "audio/wav",
                peakAmplitude = peak,
                durationMs = maxOf(duration, computedDuration),
            )
        }

        // Handle MediaRecorder fallback path
        mainHandler.removeCallbacks(meterRunnable)
        val recorder = mediaRecorder
        val file = currentRecordingFile
        val peak = peakAmplitudeObserved

        mediaRecorder = null
        currentRecordingFile = null
        _isRecording.value = false
        _recordingLevel.value = 0f
        _recordingSeconds.value = 0

        if (recorder != null) {
            runCatching { recorder.stop() }.onFailure {
                Log.w("FeedbackHelper", "MediaRecorder stop warning: ${it.message}")
            }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }

        if (file == null || !file.exists()) return null
        val bytes = runCatching { file.readBytes() }.getOrElse { ByteArray(0) }
        runCatching { file.delete() }
        if (bytes.isEmpty()) return null
        return RecordedAudioResult(
            bytes = bytes,
            mimeType = "audio/mp4",
            peakAmplitude = peak,
            durationMs = duration,
        )
    }

    private fun encodeNormalizedWav(
        chunks: List<ShortArray>,
        totalSamples: Int,
        sampleRate: Int,
        peakAmplitude: Int,
    ): ByteArray {
        val gain = if (peakAmplitude in 25 until 18000) {
            min(16f, 22000f / peakAmplitude.toFloat())
        } else {
            1f
        }

        val pcmDataSize = totalSamples * 2
        val out = ByteArrayOutputStream(44 + pcmDataSize)

        // Standard 44-byte RIFF PCM WAV header (16-bit Mono)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcmDataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM fmt chunk size
            putShort(1.toShort()) // PCM format
            putShort(1.toShort()) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // ByteRate = SampleRate * Channels * BitsPerSample/8
            putShort(2.toShort()) // BlockAlign
            putShort(16.toShort()) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataSize)
        }.array()
        out.write(header)

        val chunkBuffer = ByteArray(4096)
        var idx = 0
        for (chunk in chunks) {
            for (sample in chunk) {
                val scaled = if (gain > 1.05f) {
                    (sample * gain).roundToInt().coerceIn(-32767, 32767).toShort()
                } else {
                    sample
                }
                chunkBuffer[idx++] = (scaled.toInt() and 0xFF).toByte()
                chunkBuffer[idx++] = ((scaled.toInt() shr 8) and 0xFF).toByte()
                if (idx == chunkBuffer.size) {
                    out.write(chunkBuffer, 0, idx)
                    idx = 0
                }
            }
        }
        if (idx > 0) {
            out.write(chunkBuffer, 0, idx)
        }
        return out.toByteArray()
    }

    fun cancelAudioRecording() {
        pcmRecordingActive = false
        runCatching { audioRecord?.stop() }
        runCatching { recordingThread?.join(300L) }
        runCatching { audioRecord?.release() }
        audioRecord = null
        recordingThread = null
        synchronized(pcmLock) {
            pcmChunks.clear()
            totalPcmSamples = 0
        }

        mainHandler.removeCallbacks(meterRunnable)
        val recorder = mediaRecorder
        val file = currentRecordingFile
        mediaRecorder = null
        currentRecordingFile = null
        _isRecording.value = false
        _recordingLevel.value = 0f
        _recordingSeconds.value = 0
        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }
        runCatching { file?.delete() }
    }

    fun startListening(
        localeTag: String,
        onPartial: (String) -> Unit = {},
        onResult: (transcript: String, confidence: Float) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError("التعرف المباشر غير متوفر دون إنترنت، استخدم الكتابة أو اتصل بالإنترنت للتحليل الذكي.")
            return
        }
        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "تعذر التقاط الصوت من الميكروفون"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "يرجى منح صلاحية الميكروفون"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "تأكد من الاتصال بالإنترنت للتعرف على الصوت"
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "لم يتم التقاط كلمات واضحة، تحدث بصوت أوضح أو استخدم التسجيل الذكي"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "انتهى وقت الاستماع دون التقاط كلام، حاول مجددًا"
                        SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
                            "انقطع الاتصال بخدمة التعرف الصوتي على الجهاز، اتصل بالإنترنت لاستخدام التحليل الذكي"
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "حزمة هذه اللغة غير مثبتة للتعرف دون إنترنت"
                        else -> "تعذر تحليل الصوت حاليًا، حاول مجددًا أو استخدم الكتابة"
                    }
                    onError(message)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                    val transcript = matches?.firstOrNull().orEmpty()
                    val conf = scores?.firstOrNull()?.takeIf { it >= 0f } ?: 0.85f
                    if (transcript.isBlank()) {
                        onError("لم يُلتقط نص واضح، حاول مرة أخرى.")
                    } else {
                        onResult(transcript, conf)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!partial.isNullOrBlank()) onPartial(partial)
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            onError(e.localizedMessage ?: "تعذر بدء الميكروفون")
        }
    }

    fun stopListening() {
        _isListening.value = false
        speechRecognizer?.stopListening()
    }

    fun release() {
        cancelAudioRecording()
        stopSpeaking()
        runCatching { ttsScope.cancel() }
        runCatching { soundPool?.release() }
        soundPool = null
        runCatching { soundExecutor.shutdownNow() }
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        runCatching { speechRecognizer?.destroy() }
        tts = null
        speechRecognizer = null
    }
}
