package com.example.data.remote

import android.util.Log
import com.example.data.model.CefrLevel
import com.example.data.model.Exercise
import com.example.data.model.ExerciseType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiTutorRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

data class GeneratedQuizPayload(
    val topicTitle: String,
    val explanationAr: String,
    val exercises: List<Exercise>,
)

data class VoiceTurnFeedback(
    val replyTargetLanguage: String,
    val translationAr: String,
    val correctionNoteAr: String,
    val fluencyScore: Int,
)

data class VoiceAudioTurnFeedback(
    val audible: Boolean,
    val userTranscript: String,
    val replyTargetLanguage: String,
    val translationAr: String,
    val correctionNoteAr: String,
    val fluencyScore: Int,
)

data class RoleplayOpening(
    val partnerLine: String,
    val translationAr: String,
    val suggestedReplies: List<String>,
)

data class RoleplayTurnResult(
    val audible: Boolean,
    val userTranscript: String,
    val partnerReply: String,
    val translationAr: String,
    val correctionNoteAr: String,
    val completedObjectiveIndices: List<Int>,
    val suggestedReplies: List<String>,
    val scenarioNaturallyFinished: Boolean,
)

data class RoleplayPhraseTakeaway(
    val phraseTarget: String,
    val meaningAr: String,
)

data class RoleplayEvaluationReport(
    val overallScore: Int,
    val vocabularyScore: Int,
    val grammarScore: Int,
    val fluencyScore: Int,
    val summaryAr: String,
    val strengthsAr: List<String>,
    val improvementsAr: List<String>,
    val keyPhrases: List<RoleplayPhraseTakeaway>,
)

class AiTutorRepository {

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "topicTitle" to Schema.string(description = "Arabic title of the customized practice set"),
            "explanationAr" to Schema.string(description = "Concise Arabic grammar and vocabulary advice"),
            "exercises" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "promptAr" to Schema.string(description = "Question prompt in Arabic"),
                        "targetText" to Schema.string(description = "Word or sentence in the target language"),
                        "options" to Schema.array(items = Schema.string(), description = "3 or 4 distinct answer choices"),
                        "correctAnswer" to Schema.string(description = "Exact string matching one of options"),
                        "explanationAr" to Schema.string(description = "Why the answer is correct in Arabic"),
                    )
                ),
                description = "List of 4 interactive exercises tailored to the user's CEFR level"
            )
        )
    )

    private val voiceTurnSchema = Schema.obj(
        properties = mapOf(
            "replyTargetLanguage" to Schema.string(description = "Natural conversational reply in the target language"),
            "translationAr" to Schema.string(description = "Clear Arabic translation of the reply"),
            "correctionNoteAr" to Schema.string(description = "Gentle Arabic correction of user's sentence or praise if correct"),
            "fluencyScore" to Schema.integer(description = "Score from 0 to 100 evaluating grammar and naturalness"),
        )
    )

    private val audioTranscribeSchema = Schema.obj(
        properties = mapOf(
            "audible" to Schema.boolean(description = "True if any spoken syllables or human speech are heard, false only if completely silent"),
            "transcript" to Schema.string(description = "Best verbatim transcription of the spoken words in the target language"),
        )
    )

    private val voiceAudioTurnSchema = Schema.obj(
        properties = mapOf(
            "audible" to Schema.boolean(description = "True if any spoken syllables or human speech are heard, false only if completely silent"),
            "userTranscript" to Schema.string(description = "Best verbatim transcription of what the learner said"),
            "replyTargetLanguage" to Schema.string(description = "Natural conversational reply in the target language"),
            "translationAr" to Schema.string(description = "Clear Arabic translation of the reply"),
            "correctionNoteAr" to Schema.string(description = "Gentle Arabic correction of user's sentence or praise if correct"),
            "fluencyScore" to Schema.integer(description = "Score from 0 to 100 evaluating grammar and naturalness"),
        )
    )

    private fun createTextModel(modelName: String, level: ThinkingLevel, systemText: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemText) },
        )

    private val tutorSystemPrompt =
        "You are Noor, a warm, expert multilingual AI language teacher in the AI Language Learning app. " +
            "Explain grammar clearly in Arabic (the learner's native language unless asked otherwise), " +
            "correct mistakes gently with clear reasons, compare similar words, give practical real-life examples, " +
            "and tailor tips to the learner's CEFR level and weak areas."

    private val primaryTutorModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, tutorSystemPrompt)
    }

    private val fallbackTutorModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, tutorSystemPrompt)
    }

    private fun quizConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = quizSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryQuizModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = quizConfig(ThinkingLevel.LOW))
    }

    private val fallbackQuizModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = quizConfig(ThinkingLevel.MINIMAL))
    }

    private fun voiceConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = voiceTurnSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryVoiceModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = voiceConfig(ThinkingLevel.LOW))
    }

    private val fallbackVoiceModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = voiceConfig(ThinkingLevel.MINIMAL))
    }

    private fun audioTranscribeConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = audioTranscribeSchema
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAudioTranscribeModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = audioTranscribeConfig(ThinkingLevel.MINIMAL))
    }

    private val fallbackAudioTranscribeModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = audioTranscribeConfig(ThinkingLevel.LOW))
    }

    private fun voiceAudioConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = voiceAudioTurnSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryVoiceAudioModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = voiceAudioConfig(ThinkingLevel.MINIMAL))
    }

    private val fallbackVoiceAudioModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = voiceAudioConfig(ThinkingLevel.LOW))
    }

    private val roleplayOpeningSchema = Schema.obj(
        properties = mapOf(
            "partnerLine" to Schema.string(description = "Natural opening greeting/question in character in the target language"),
            "translationAr" to Schema.string(description = "Clear Arabic translation of the partner line"),
            "suggestedReplies" to Schema.array(
                items = Schema.string(),
                description = "2 short helpful response ideas in the target language suited to the learner level"
            ),
        )
    )

    private fun roleplayOpeningConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = roleplayOpeningSchema
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryRoleplayOpeningModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = roleplayOpeningConfig(ThinkingLevel.MINIMAL))
    }

    private val fallbackRoleplayOpeningModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = roleplayOpeningConfig(ThinkingLevel.LOW))
    }

    private val roleplayTurnSchema = Schema.obj(
        properties = mapOf(
            "audible" to Schema.boolean(description = "True if spoken speech was heard (or text turn); false only if audio contains zero human speech"),
            "userTranscript" to Schema.string(description = "Verbatim transcript of what the learner said in the target language"),
            "partnerReply" to Schema.string(description = "Natural in-character response in the target language (1-3 short sentences)"),
            "translationAr" to Schema.string(description = "Clear Arabic translation of partnerReply"),
            "correctionNoteAr" to Schema.string(description = "Brief constructive Arabic grammar/vocabulary/politeness feedback or praise"),
            "completedObjectiveIndices" to Schema.array(
                items = Schema.integer(),
                description = "0-based indices of all mission objectives fulfilled so far in the conversation (e.g. [0, 1])"
            ),
            "suggestedReplies" to Schema.array(
                items = Schema.string(),
                description = "2 natural follow-up response suggestions in the target language for the learner"
            ),
            "scenarioNaturallyFinished" to Schema.boolean(description = "True when all objectives or natural farewell are completed"),
        )
    )

    private fun roleplayTurnConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = roleplayTurnSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryRoleplayTurnModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = roleplayTurnConfig(ThinkingLevel.MINIMAL))
    }

    private val fallbackRoleplayTurnModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = roleplayTurnConfig(ThinkingLevel.LOW))
    }

    private val roleplayReportSchema = Schema.obj(
        properties = mapOf(
            "overallScore" to Schema.integer(description = "Overall performance score 0-100"),
            "vocabularyScore" to Schema.integer(description = "Vocabulary appropriateness score 0-100"),
            "grammarScore" to Schema.integer(description = "Grammar accuracy score 0-100"),
            "fluencyScore" to Schema.integer(description = "Conversational fluency and politeness score 0-100"),
            "summaryAr" to Schema.string(description = "Encouraging 2-3 sentence overall evaluation in Arabic"),
            "strengthsAr" to Schema.array(items = Schema.string(), description = "2-3 specific strengths in Arabic"),
            "improvementsAr" to Schema.array(items = Schema.string(), description = "1-3 actionable Arabic tips to sound more natural"),
            "keyPhrases" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "phraseTarget" to Schema.string(description = "Useful phrase in target language from/for this scenario"),
                        "meaningAr" to Schema.string(description = "Arabic meaning"),
                    )
                ),
                description = "3 useful real-life phrases for this scenario"
            ),
        )
    )

    private fun roleplayReportConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = roleplayReportSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryRoleplayReportModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = roleplayReportConfig(ThinkingLevel.LOW))
    }

    private val fallbackRoleplayReportModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = roleplayReportConfig(ThinkingLevel.MINIMAL))
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    fun streamTutorReply(
        history: List<Pair<String, String>>,
        userMessage: String,
        targetLanguageNameAr: String,
        nativeLanguageNameAr: String,
        cefrLevel: String,
        recentMistakes: List<String>,
    ): Flow<String> = flow {
        val contextHeader = buildString {
            append("المتعلم لغته الأم: $nativeLanguageNameAr، ويتعلم حاليًا: $targetLanguageNameAr بالمستوى $cefrLevel. ")
            if (recentMistakes.isNotEmpty()) {
                append("نقاط ضعفه الأخيرة: ${recentMistakes.take(5).joinToString(" | ")}. ")
            }
            append("أجب بدقة ووضوح وبأمثلة عملية.")
        }
        val chatHistory: List<Content> = buildList {
            add(content("user") { text(contextHeader) })
            add(content("model") { text("فهمت السياق تمامًا وسأشرح بوضوح وبأسلوب مشجع.") })
            history.takeLast(12).forEach { (role, text) ->
                add(content(if (role == "user") "user" else "model") { text(text) })
            }
        }

        val accumulated = StringBuilder()
        runWithFallback(primaryTutorModel, fallbackTutorModel) { model ->
            accumulated.clear()
            val chat = model.startChat(history = chatHistory)
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
        }
    }

    suspend fun generateCustomQuiz(
        targetLanguageName: String,
        cefrLevel: CefrLevel,
        focusTopic: String,
        recentMistakes: List<String>,
    ): GeneratedQuizPayload {
        val prompt = buildString {
            append("Create 4 engaging interactive language exercises for an Arabic speaker learning $targetLanguageName at CEFR level ${cefrLevel.code}. ")
            append("Focus topic: $focusTopic. ")
            if (recentMistakes.isNotEmpty()) {
                append("Address these recurring learner mistakes: ${recentMistakes.take(4).joinToString("; ")}. ")
            }
            append("Ensure every correctAnswer matches one of the options verbatim, and write prompts and explanations in clear Arabic.")
        }

        val jsonString = runWithFallback(primaryQuizModel, fallbackQuizModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("أرجع نموذج الذكاء الاصطناعي استجابة فارغة.")
        }

        val root = JSONObject(jsonString)
        val title = root.optString("topicTitle", "تمرين مخصص بالذكاء الاصطناعي")
        val explanation = root.optString("explanationAr", "")
        val exArray = root.getJSONArray("exercises")
        val exercises = (0 until exArray.length()).map { i ->
            val obj = exArray.getJSONObject(i)
            val optsArr = obj.getJSONArray("options")
            val opts = (0 until optsArr.length()).map { j -> optsArr.getString(j) }
            val correct = obj.getString("correctAnswer")
            Exercise(
                id = "ai_q_${System.currentTimeMillis()}_$i",
                type = ExerciseType.CHOOSE_TRANSLATION,
                promptAr = obj.getString("promptAr"),
                targetText = obj.optString("targetText", ""),
                options = if (correct in opts) opts else (opts + correct).distinct(),
                correctAnswer = correct,
                explanationAr = obj.optString("explanationAr", ""),
            )
        }
        return GeneratedQuizPayload(title, explanation, exercises)
    }

    suspend fun generateVoiceConversationTurn(
        targetLanguageName: String,
        persona: String,
        topic: String,
        cefrLevel: String,
        history: List<Map<String, String>>,
        userUtterance: String,
    ): VoiceTurnFeedback {
        val historySummary = history.takeLast(8).joinToString("\n") {
            "${it["role"] ?: "user"}: ${it["text"].orEmpty()}"
        }
        val prompt = """
            You are roleplaying in $targetLanguageName as "$persona" discussing "$topic" with a learner at CEFR level $cefrLevel (native language: Arabic).
            Conversation so far:
            $historySummary
            Learner just said: "$userUtterance"
            Respond naturally in $targetLanguageName (1-3 short sentences suitable for $cefrLevel), provide an Arabic translation, give brief constructive Arabic feedback/correction if there was any error (or praise if accurate), and score fluency 0-100.
        """.trimIndent()

        val jsonString = runWithFallback(primaryVoiceModel, fallbackVoiceModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("لم يرد المدرس الذكي، يرجى المحاولة مرة أخرى.")
        }

        val root = JSONObject(jsonString)
        return VoiceTurnFeedback(
            replyTargetLanguage = root.getString("replyTargetLanguage"),
            translationAr = root.optString("translationAr", ""),
            correctionNoteAr = root.optString("correctionNoteAr", ""),
            fluencyScore = root.optInt("fluencyScore", 80).coerceIn(0, 100),
        )
    }

    suspend fun analyzePronunciationWithAi(
        targetLanguageName: String,
        expectedText: String,
        spokenTranscript: String,
        deterministicScore: Int,
    ): String {
        val prompt = """
            قارن نطق المتعلم للغة $targetLanguageName:
            الجملة المطلوبة: "$expectedText"
            ما التقطه التعرف الصوتي: "$spokenTranscript"
            الدرجة الأولية: $deterministicScore%.
            قدّم في 3 نقاط قصيرة بالعربية نصيحة عملية لتحسين مخارج الحروف والتنغيم لهذه الجملة تحديدًا.
        """.trimIndent()

        return runWithFallback(primaryTutorModel, fallbackTutorModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().ifBlank { "استمر في التدريب والاستماع للنطق البطيء." }
        }
    }

    suspend fun transcribeSpeechAudio(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguageName: String,
        expectedHint: String = "",
    ): String {
        val hintClause = if (expectedHint.isNotBlank()) {
            "The learner is attempting to pronounce this $targetLanguageName phrase: \"$expectedHint\". "
        } else ""
        val promptContent = content {
            inlineData(audioBytes, mimeType)
            text(
                "You are a tolerant $targetLanguageName speech recognizer for language learners. $hintClause" +
                    "Listen carefully to the attached audio (the learner may have a beginner accent, quiet mic, or light background noise). " +
                    "Transcribe what the speaker actually pronounced as closely as possible in $targetLanguageName and set audible=true. " +
                    "Only set audible=false and transcript=\"\" if the clip contains zero human voice."
            )
        }
        val jsonString = runWithFallback(
            primary = primaryAudioTranscribeModel,
            fallback = fallbackAudioTranscribeModel,
            primaryTimeoutMs = 12_000L,
            fallbackTimeoutMs = 20_000L,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("تعذر تحليل الصوت، حاول التحدث مجددًا.")
        }
        val root = JSONObject(jsonString)
        val audible = root.optBoolean("audible", false)
        val transcript = root.optString("transcript", "").trim()
        if (transcript.isBlank() || !audible) {
            throw IllegalStateException("لم يُلتقط كلام واضح في التسجيل، حاول التحدث ببطء وبصوت أوضح ثم أوقف التسجيل.")
        }
        return transcript
    }

    suspend fun generateVoiceConversationFromAudio(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguageName: String,
        persona: String,
        topic: String,
        cefrLevel: String,
        history: List<Map<String, String>>,
    ): VoiceAudioTurnFeedback {
        val historySummary = history.takeLast(8).joinToString("\n") {
            "${it["role"] ?: "user"}: ${it["text"].orEmpty()}"
        }
        val promptContent = content {
            inlineData(audioBytes, mimeType)
            text(
                """
                Listen carefully to the learner's voice recording in $targetLanguageName (they may have a beginner accent, soft voice, or light noise).
                You are roleplaying in $targetLanguageName as "$persona" discussing "$topic" with a learner at CEFR level $cefrLevel (native language: Arabic).
                Conversation so far:
                $historySummary
                First transcribe what the learner said into userTranscript and set audible=true.
                Only set audible=false, userTranscript="", replyTargetLanguage="", translationAr="", correctionNoteAr="", fluencyScore=0 if there is completely no human speech in the clip.
                Otherwise respond naturally in $targetLanguageName (1-3 short sentences for $cefrLevel), provide Arabic translation, constructive Arabic correction/praise, and fluencyScore 0-100.
                """.trimIndent()
            )
        }
        val jsonString = runWithFallback(
            primary = primaryVoiceAudioModel,
            fallback = fallbackVoiceAudioModel,
            primaryTimeoutMs = 14_000L,
            fallbackTimeoutMs = 22_000L,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("تعذر تحليل التسجيل الصوتي، حاول التحدث مجددًا.")
        }
        val root = JSONObject(jsonString)
        return VoiceAudioTurnFeedback(
            audible = root.optBoolean("audible", false),
            userTranscript = root.optString("userTranscript", "").trim(),
            replyTargetLanguage = root.optString("replyTargetLanguage", ""),
            translationAr = root.optString("translationAr", ""),
            correctionNoteAr = root.optString("correctionNoteAr", ""),
            fluencyScore = root.optInt("fluencyScore", 80).coerceIn(0, 100),
        )
    }

    @OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)
    suspend fun synthesizeSpeechWav(
        text: String,
        localeTag: String,
    ): ByteArray? {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return null
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = SpeechConfig(
                voice = Voice("Kore"),
                languageCode = localeTag,
            )
        }
        val primaryTts = Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash-lite-tts",
            generationConfig = config,
        )
        val fallbackTts = Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash-tts",
            generationConfig = config,
        )
        val prompt = content { text(cleanText) }
        val response = runWithFallback(
            primary = primaryTts,
            fallback = fallbackTts,
            primaryTimeoutMs = 10_000L,
            fallbackTimeoutMs = 15_000L,
        ) { model ->
            model.generateContent(prompt)
        }
        val part = response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.firstOrNull()
        return part?.inlineData?.takeIf { it.isNotEmpty() }
    }

    suspend fun startRoleplayScenario(
        targetLanguageName: String,
        scenarioTitleAr: String,
        partnerRoleEn: String,
        cefrLevel: String,
        objectivesAr: List<String>,
    ): RoleplayOpening {
        val objList = objectivesAr.mapIndexed { idx, obj -> "$idx: $obj" }.joinToString("\n")
        val prompt = """
            Start a realistic real-life roleplay in $targetLanguageName.
            Scenario: "$scenarioTitleAr"
            Your role: "$partnerRoleEn"
            Learner CEFR level: $cefrLevel (native language: Arabic).
            Mission objectives for the learner:
            $objList
            Produce a welcoming, authentic opening line in $targetLanguageName (1-2 sentences) to start the scene, its Arabic translation, and 2 short suggested replies in $targetLanguageName the learner could say next.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryRoleplayOpeningModel,
            fallback = fallbackRoleplayOpeningModel,
            primaryTimeoutMs = 15_000L,
            fallbackTimeoutMs = 25_000L,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
            buffer.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("تعذر بدء مشهد المحاكاة، حاول مرة أخرى.")
        val root = JSONObject(jsonString)
        val repliesArr = root.optJSONArray("suggestedReplies")
        val replies = if (repliesArr != null) {
            (0 until repliesArr.length()).map { repliesArr.getString(it) }.filter { it.isNotBlank() }
        } else emptyList()
        return RoleplayOpening(
            partnerLine = root.getString("partnerLine"),
            translationAr = root.optString("translationAr", ""),
            suggestedReplies = replies.take(3),
        )
    }

    private fun parseRoleplayTurnJson(jsonString: String): RoleplayTurnResult {
        val root = JSONObject(jsonString)
        val completedArr = root.optJSONArray("completedObjectiveIndices")
        val completed = if (completedArr != null) {
            (0 until completedArr.length()).map { completedArr.getInt(it) }.distinct()
        } else emptyList()
        val repliesArr = root.optJSONArray("suggestedReplies")
        val replies = if (repliesArr != null) {
            (0 until repliesArr.length()).map { repliesArr.getString(it) }.filter { it.isNotBlank() }
        } else emptyList()
        return RoleplayTurnResult(
            audible = root.optBoolean("audible", true),
            userTranscript = root.optString("userTranscript", "").trim(),
            partnerReply = root.optString("partnerReply", ""),
            translationAr = root.optString("translationAr", ""),
            correctionNoteAr = root.optString("correctionNoteAr", ""),
            completedObjectiveIndices = completed,
            suggestedReplies = replies.take(3),
            scenarioNaturallyFinished = root.optBoolean("scenarioNaturallyFinished", false),
        )
    }

    suspend fun sendRoleplayTextTurn(
        targetLanguageName: String,
        scenarioTitleAr: String,
        partnerRoleEn: String,
        cefrLevel: String,
        objectivesAr: List<String>,
        alreadyCompletedIndices: Set<Int>,
        history: List<Map<String, String>>,
        userMessage: String,
    ): RoleplayTurnResult {
        val objList = objectivesAr.mapIndexed { idx, obj ->
            val mark = if (idx in alreadyCompletedIndices) "[ALREADY DONE]" else "[PENDING]"
            "$idx $mark: $obj"
        }.joinToString("\n")
        val historyText = history.takeLast(10).joinToString("\n") { "${it["role"]}: ${it["text"]}" }
        val prompt = """
            Continue this realistic roleplay in $targetLanguageName.
            Scenario: "$scenarioTitleAr" | Your role: "$partnerRoleEn" | Learner CEFR: $cefrLevel (native: Arabic).
            Objectives (keep any already done index in completedObjectiveIndices, and add any newly satisfied objective index):
            $objList
            Conversation so far:
            $historyText
            Learner just wrote/said: "$userMessage"
            Set audible=true, userTranscript="$userMessage", reply naturally in $targetLanguageName (1-3 sentences), give Arabic translation, give brief constructive Arabic feedback/correctionNoteAr, list all completed objective indices (0-based), give 2 helpful suggestedReplies in $targetLanguageName, and set scenarioNaturallyFinished=true only if all objectives are fulfilled and the scene naturally wraps up.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryRoleplayTurnModel,
            fallback = fallbackRoleplayTurnModel,
            primaryTimeoutMs = 15_000L,
            fallbackTimeoutMs = 25_000L,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
            buffer.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("لم يرد شريك المحاكاة، حاول مرة أخرى.")
        return parseRoleplayTurnJson(jsonString)
    }

    suspend fun sendRoleplayAudioTurn(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguageName: String,
        scenarioTitleAr: String,
        partnerRoleEn: String,
        cefrLevel: String,
        objectivesAr: List<String>,
        alreadyCompletedIndices: Set<Int>,
        history: List<Map<String, String>>,
    ): RoleplayTurnResult {
        val objList = objectivesAr.mapIndexed { idx, obj ->
            val mark = if (idx in alreadyCompletedIndices) "[ALREADY DONE]" else "[PENDING]"
            "$idx $mark: $obj"
        }.joinToString("\n")
        val historyText = history.takeLast(10).joinToString("\n") { "${it["role"]}: ${it["text"]}" }
        val promptContent = content {
            inlineData(audioBytes, mimeType)
            text(
                """
                Listen carefully to the learner's voice recording in $targetLanguageName (allow beginner accent or soft voice).
                Roleplay scenario: "$scenarioTitleAr" | Your role: "$partnerRoleEn" | Learner CEFR: $cefrLevel (native: Arabic).
                Objectives (preserve already done indices and add newly achieved ones):
                $objList
                Conversation so far:
                $historyText
                Transcribe what the learner said into userTranscript and set audible=true.
                Only set audible=false and userTranscript="" if there is zero human voice in the clip.
                Otherwise reply in character in $targetLanguageName (1-3 short sentences), provide Arabic translation, gentle Arabic correctionNoteAr, updated completedObjectiveIndices (0-based), 2 suggestedReplies in $targetLanguageName, and scenarioNaturallyFinished.
                """.trimIndent()
            )
        }
        val jsonString = runWithFallback(
            primary = primaryRoleplayTurnModel,
            fallback = fallbackRoleplayTurnModel,
            primaryTimeoutMs = 16_000L,
            fallbackTimeoutMs = 25_000L,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
            buffer.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("تعذر تحليل الصوت، حاول التحدث مجددًا.")
        return parseRoleplayTurnJson(jsonString)
    }

    suspend fun evaluateRoleplayPerformance(
        targetLanguageName: String,
        scenarioTitleAr: String,
        cefrLevel: String,
        objectivesCompletedCount: Int,
        totalObjectivesCount: Int,
        history: List<Map<String, String>>,
    ): RoleplayEvaluationReport {
        val transcriptText = history.joinToString("\n") { "${it["role"]}: ${it["text"]}" }
        val prompt = """
            Evaluate a language learner's completed roleplay conversation.
            Target language: $targetLanguageName | Native language: Arabic | CEFR level: $cefrLevel
            Scenario: "$scenarioTitleAr"
            Mission objectives achieved: $objectivesCompletedCount out of $totalObjectivesCount.
            Full conversation:
            $transcriptText
            Provide realistic scores (0-100) for overallScore, vocabularyScore, grammarScore, and fluencyScore, a warm encouraging summaryAr in Arabic, 2-3 strengthsAr, 1-3 improvementsAr, and 3 practical keyPhrases (phraseTarget + meaningAr) worth saving to their vocabulary notebook.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryRoleplayReportModel,
            fallback = fallbackRoleplayReportModel,
            primaryTimeoutMs = 25_000L,
            fallbackTimeoutMs = 35_000L,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
            buffer.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("تعذر توليد تقرير الأداء.")
        val root = JSONObject(jsonString)
        val strengthsArr = root.optJSONArray("strengthsAr")
        val improvementsArr = root.optJSONArray("improvementsAr")
        val phrasesArr = root.optJSONArray("keyPhrases")
        return RoleplayEvaluationReport(
            overallScore = root.optInt("overallScore", 80).coerceIn(0, 100),
            vocabularyScore = root.optInt("vocabularyScore", 80).coerceIn(0, 100),
            grammarScore = root.optInt("grammarScore", 78).coerceIn(0, 100),
            fluencyScore = root.optInt("fluencyScore", 82).coerceIn(0, 100),
            summaryAr = root.optString("summaryAr", "أداء رائع في المحاكاة الواقعية!"),
            strengthsAr = if (strengthsArr != null) (0 until strengthsArr.length()).map { strengthsArr.getString(it) } else emptyList(),
            improvementsAr = if (improvementsArr != null) (0 until improvementsArr.length()).map { improvementsArr.getString(it) } else emptyList(),
            keyPhrases = if (phrasesArr != null) {
                (0 until phrasesArr.length()).map { idx ->
                    val obj = phrasesArr.getJSONObject(idx)
                    RoleplayPhraseTakeaway(
                        phraseTarget = obj.optString("phraseTarget", ""),
                        meaningAr = obj.optString("meaningAr", ""),
                    )
                }.filter { it.phraseTarget.isNotBlank() }
            } else emptyList(),
        )
    }
}
