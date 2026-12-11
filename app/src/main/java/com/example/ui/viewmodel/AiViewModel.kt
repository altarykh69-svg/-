package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.PronunciationResult
import com.example.data.curriculum.RoleplayScenario
import com.example.data.model.CefrLevel
import com.example.data.model.ConversationSession
import com.example.data.remote.AiTutorRepository
import com.example.data.remote.GeneratedQuizPayload
import com.example.data.remote.RoleplayEvaluationReport
import com.example.data.remote.VoiceTurnFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AiQuizState {
    data object Idle : AiQuizState
    data object Loading : AiQuizState
    data class Ready(val payload: GeneratedQuizPayload) : AiQuizState
    data class Error(val message: String) : AiQuizState
}

data class TutorChatMessage(
    val role: String,
    val text: String,
    val translationAr: String = "",
    val correctionNoteAr: String = "",
    val fluencyScore: Int? = null,
)

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data object Loading : AiChatUiState
    data class Streaming(val partialText: String) : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

data class RoleplayUiState(
    val scenario: RoleplayScenario? = null,
    val messages: List<TutorChatMessage> = emptyList(),
    val completedObjectiveIndices: Set<Int> = emptySet(),
    val suggestedReplies: List<String> = emptyList(),
    val isBusy: Boolean = false,
    val isEvaluating: Boolean = false,
    val sceneFinished: Boolean = false,
    val report: RoleplayEvaluationReport? = null,
    val errorMessage: String? = null,
)

class AiViewModel(
    private val aiRepo: AiTutorRepository = AiTutorRepository(),
) : ViewModel() {

    private val _tutorMessages = MutableStateFlow<List<TutorChatMessage>>(
        listOf(
            TutorChatMessage(
                role = "model",
                text = "مرحبًا! أنا نور، مساعدك الذكي لتعلّم اللغات. اسألني عن أي قاعدة نحوية، اطلب تصحيح جملة، أو اطلب شرح الفرق بين كلمتين!"
            )
        )
    )
    val tutorMessages: StateFlow<List<TutorChatMessage>> = _tutorMessages.asStateFlow()

    private val _tutorChatState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val tutorChatState: StateFlow<AiChatUiState> = _tutorChatState.asStateFlow()

    private val _quizState = MutableStateFlow<AiQuizState>(AiQuizState.Idle)
    val quizState: StateFlow<AiQuizState> = _quizState.asStateFlow()

    private val _voiceMessages = MutableStateFlow<List<TutorChatMessage>>(emptyList())
    val voiceMessages: StateFlow<List<TutorChatMessage>> = _voiceMessages.asStateFlow()

    private val _voiceState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val voiceState: StateFlow<AiChatUiState> = _voiceState.asStateFlow()

    private val _pronunciationResult = MutableStateFlow<PronunciationResult?>(null)
    val pronunciationResult: StateFlow<PronunciationResult?> = _pronunciationResult.asStateFlow()

    private val _aiPronunciationTip = MutableStateFlow<String?>(null)
    val aiPronunciationTip: StateFlow<String?> = _aiPronunciationTip.asStateFlow()

    private val _pronunciationBusy = MutableStateFlow(false)
    val pronunciationBusy: StateFlow<Boolean> = _pronunciationBusy.asStateFlow()

    private val _roleplayState = MutableStateFlow(RoleplayUiState())
    val roleplayState: StateFlow<RoleplayUiState> = _roleplayState.asStateFlow()

    fun sendTutorMessage(
        userText: String,
        targetLanguageNameAr: String,
        nativeLanguageNameAr: String,
        cefrLevel: String,
        recentMistakes: List<String>,
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _tutorChatState.value is AiChatUiState.Loading) return

        val historySnapshot = _tutorMessages.value.map { it.role to it.text }
        _tutorMessages.value = _tutorMessages.value + TutorChatMessage("user", trimmed)
        _tutorChatState.value = AiChatUiState.Loading

        viewModelScope.launch {
            try {
                var latestText = ""
                aiRepo.streamTutorReply(
                    history = historySnapshot,
                    userMessage = trimmed,
                    targetLanguageNameAr = targetLanguageNameAr,
                    nativeLanguageNameAr = nativeLanguageNameAr,
                    cefrLevel = cefrLevel,
                    recentMistakes = recentMistakes,
                ).collect { accumulated ->
                    latestText = accumulated
                    _tutorChatState.value = AiChatUiState.Streaming(accumulated)
                }
                if (latestText.isNotBlank()) {
                    _tutorMessages.value = _tutorMessages.value + TutorChatMessage("model", latestText)
                    _tutorChatState.value = AiChatUiState.Idle
                } else {
                    _tutorChatState.value = AiChatUiState.Error("لم يُرجع الذكاء الاصطناعي نصًا، حاول مجددًا.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AiViewModel", "Tutor chat timed out", e)
                _tutorChatState.value = AiChatUiState.Error("انتهت مهلة الاتصال بالذكاء الاصطناعي. حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "Tutor chat failed", e)
                _tutorChatState.value = AiChatUiState.Error(e.localizedMessage ?: "تعذر الاتصال بالمساعد الذكي.")
            }
        }
    }

    fun generateCustomQuiz(
        targetLanguageName: String,
        cefrLevel: CefrLevel,
        focusTopic: String,
        recentMistakes: List<String>,
    ) {
        _quizState.value = AiQuizState.Loading
        viewModelScope.launch {
            try {
                val payload = aiRepo.generateCustomQuiz(targetLanguageName, cefrLevel, focusTopic, recentMistakes)
                _quizState.value = AiQuizState.Ready(payload)
            } catch (e: TimeoutCancellationException) {
                Log.e("AiViewModel", "Quiz gen timed out", e)
                _quizState.value = AiQuizState.Error("استغرق توليد الاختبار وقتًا طويلًا، حاول مجددًا.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "Quiz gen failed", e)
                _quizState.value = AiQuizState.Error(e.localizedMessage ?: "تعذر إنشاء التمرين المخصص.")
            }
        }
    }

    fun resetQuiz() {
        _quizState.value = AiQuizState.Idle
    }

    fun loadSavedVoiceSession(session: ConversationSession) {
        _voiceMessages.value = session.messages.map { map ->
            TutorChatMessage(
                role = map["role"] ?: "user",
                text = map["text"] ?: "",
                translationAr = map["translationAr"] ?: "",
                correctionNoteAr = map["correctionNoteAr"] ?: "",
                fluencyScore = map["fluencyScore"]?.toIntOrNull(),
            )
        }
    }

    fun clearVoiceConversation() {
        _voiceMessages.value = emptyList()
        _voiceState.value = AiChatUiState.Idle
    }

    fun sendVoiceConversationTurn(
        targetLanguageName: String,
        persona: String,
        topic: String,
        cefrLevel: String,
        userSpeech: String,
        onReplyReady: (VoiceTurnFeedback, List<Map<String, String>>) -> Unit,
    ) {
        val trimmed = userSpeech.trim()
        if (trimmed.isEmpty()) return

        val currentHistory = _voiceMessages.value.map {
            mapOf("role" to it.role, "text" to it.text)
        }
        _voiceMessages.value = _voiceMessages.value + TutorChatMessage("user", trimmed)
        _voiceState.value = AiChatUiState.Loading

        viewModelScope.launch {
            try {
                val feedback = aiRepo.generateVoiceConversationTurn(
                    targetLanguageName = targetLanguageName,
                    persona = persona,
                    topic = topic,
                    cefrLevel = cefrLevel,
                    history = currentHistory,
                    userUtterance = trimmed,
                )
                val updated = _voiceMessages.value + TutorChatMessage(
                    role = "model",
                    text = feedback.replyTargetLanguage,
                    translationAr = feedback.translationAr,
                    correctionNoteAr = feedback.correctionNoteAr,
                    fluencyScore = feedback.fluencyScore,
                )
                _voiceMessages.value = updated
                _voiceState.value = AiChatUiState.Idle

                val serializableMsgs = updated.map { msg ->
                    mapOf(
                        "role" to msg.role,
                        "text" to msg.text,
                        "translationAr" to msg.translationAr,
                        "correctionNoteAr" to msg.correctionNoteAr,
                        "fluencyScore" to (msg.fluencyScore?.toString() ?: ""),
                    )
                }
                onReplyReady(feedback, serializableMsgs)
            } catch (e: TimeoutCancellationException) {
                Log.e("AiViewModel", "Voice turn timed out", e)
                _voiceState.value = AiChatUiState.Error("انتهت مهلة الرد الصوتي، حاول التحدث مجددًا.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "Voice turn failed", e)
                _voiceState.value = AiChatUiState.Error(e.localizedMessage ?: "تعذر تحليل المحادثة الصوتية.")
            }
        }
    }

    fun evaluateSpeaking(
        targetLanguageName: String,
        expectedText: String,
        spokenTranscript: String,
        confidence: Float,
        onEvaluated: (Int) -> Unit = {},
    ) {
        val result = CurriculumCatalog.evaluatePronunciation(expectedText, spokenTranscript, confidence)
        _pronunciationResult.value = result
        onEvaluated(result.scorePercent)

        _pronunciationBusy.value = true
        _aiPronunciationTip.value = null
        viewModelScope.launch {
            try {
                val tip = aiRepo.analyzePronunciationWithAi(
                    targetLanguageName = targetLanguageName,
                    expectedText = expectedText,
                    spokenTranscript = spokenTranscript,
                    deterministicScore = result.scorePercent,
                )
                _aiPronunciationTip.value = tip
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("AiViewModel", "AI pronunciation coaching unavailable: ${e.message}")
                _aiPronunciationTip.value = result.articulationTipAr
            } finally {
                _pronunciationBusy.value = false
            }
        }
    }

    fun sendVoiceConversationAudio(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguageName: String,
        persona: String,
        topic: String,
        cefrLevel: String,
        onReplyReady: (VoiceTurnFeedback, List<Map<String, String>>) -> Unit,
    ) {
        if (audioBytes.size < 1200) {
            _voiceState.value = AiChatUiState.Error("التسجيل قصير جدًا، اضغط وتحدث بجملة واضحة ثم أوقف التسجيل.")
            return
        }
        val currentHistory = _voiceMessages.value.map { mapOf("role" to it.role, "text" to it.text) }
        _voiceState.value = AiChatUiState.Loading

        viewModelScope.launch {
            try {
                val res = aiRepo.generateVoiceConversationFromAudio(
                    audioBytes = audioBytes,
                    mimeType = mimeType,
                    targetLanguageName = targetLanguageName,
                    persona = persona,
                    topic = topic,
                    cefrLevel = cefrLevel,
                    history = currentHistory,
                )
                if (!res.audible || res.userTranscript.isBlank()) {
                    _voiceState.value = AiChatUiState.Error("لم يُلتقط كلام واضح في التسجيل، حاول التحدث ببطء وبصوت أوضح أو اكتب رسالتك أدناه.")
                    return@launch
                }
                val updated = _voiceMessages.value +
                    TutorChatMessage("user", res.userTranscript) +
                    TutorChatMessage(
                        role = "model",
                        text = res.replyTargetLanguage,
                        translationAr = res.translationAr,
                        correctionNoteAr = res.correctionNoteAr,
                        fluencyScore = res.fluencyScore,
                    )
                _voiceMessages.value = updated
                _voiceState.value = AiChatUiState.Idle

                val feedback = VoiceTurnFeedback(
                    replyTargetLanguage = res.replyTargetLanguage,
                    translationAr = res.translationAr,
                    correctionNoteAr = res.correctionNoteAr,
                    fluencyScore = res.fluencyScore,
                )
                val serializableMsgs = updated.map { msg ->
                    mapOf(
                        "role" to msg.role,
                        "text" to msg.text,
                        "translationAr" to msg.translationAr,
                        "correctionNoteAr" to msg.correctionNoteAr,
                        "fluencyScore" to (msg.fluencyScore?.toString() ?: ""),
                    )
                }
                onReplyReady(feedback, serializableMsgs)
            } catch (e: TimeoutCancellationException) {
                Log.e("AiViewModel", "Voice audio turn timed out", e)
                _voiceState.value = AiChatUiState.Error("انتهت مهلة تحليل التسجيل الصوتي، حاول مجددًا.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "Voice audio turn failed", e)
                _voiceState.value = AiChatUiState.Error(e.localizedMessage ?: "تعذر تحليل الصوت بالذكاء الاصطناعي.")
            }
        }
    }

    fun evaluateSpeakingAudio(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguageName: String,
        expectedText: String,
        onEvaluated: (Int) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (audioBytes.size < 1200) {
            onError("التسجيل قصير جدًا، اضغط للتسجيل وتحدث بالجملة ثم أوقف التسجيل.")
            return
        }
        _pronunciationBusy.value = true
        _aiPronunciationTip.value = null
        viewModelScope.launch {
            try {
                val transcript = aiRepo.transcribeSpeechAudio(
                    audioBytes = audioBytes,
                    mimeType = mimeType,
                    targetLanguageName = targetLanguageName,
                    expectedHint = expectedText,
                )
                val result = CurriculumCatalog.evaluatePronunciation(expectedText, transcript, 0.92f)
                _pronunciationResult.value = result
                onEvaluated(result.scorePercent)

                val tip = try {
                    aiRepo.analyzePronunciationWithAi(
                        targetLanguageName = targetLanguageName,
                        expectedText = expectedText,
                        spokenTranscript = transcript,
                        deterministicScore = result.scorePercent,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    result.articulationTipAr
                }
                _aiPronunciationTip.value = tip
            } catch (e: TimeoutCancellationException) {
                onError("انتهت مهلة تحليل النطق، حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "Audio pronunciation eval failed", e)
                onError(e.localizedMessage ?: "لم يُلتقط كلام واضح، حاول التحدث بصوت أوضح.")
            } finally {
                _pronunciationBusy.value = false
            }
        }
    }

    fun transcribeAudioForExercise(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguageName: String,
        expectedText: String,
        onTranscript: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (audioBytes.size < 1200) {
            onError("التسجيل قصير جدًا، اضغط وتحدث ثم اضغط إيقاف.")
            return
        }
        viewModelScope.launch {
            try {
                val transcript = aiRepo.transcribeSpeechAudio(
                    audioBytes = audioBytes,
                    mimeType = mimeType,
                    targetLanguageName = targetLanguageName,
                    expectedHint = expectedText,
                )
                onTranscript(transcript)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "تعذر تحليل الصوت، حاول التحدث بوضوح أو اكتب الإجابة.")
            }
        }
    }

    fun startRoleplay(
        scenario: RoleplayScenario,
        targetLanguageName: String,
        cefrLevel: String,
        onPartnerLineReady: (String) -> Unit,
    ) {
        _roleplayState.value = RoleplayUiState(
            scenario = scenario,
            isBusy = true,
        )
        viewModelScope.launch {
            try {
                val opening = aiRepo.startRoleplayScenario(
                    targetLanguageName = targetLanguageName,
                    scenarioTitleAr = scenario.titleAr,
                    partnerRoleEn = scenario.partnerRoleEn,
                    cefrLevel = cefrLevel,
                    objectivesAr = scenario.objectives.map { it.titleAr },
                )
                _roleplayState.value = _roleplayState.value.copy(
                    messages = listOf(
                        TutorChatMessage(
                            role = "model",
                            text = opening.partnerLine,
                            translationAr = opening.translationAr,
                        )
                    ),
                    suggestedReplies = opening.suggestedReplies,
                    isBusy = false,
                    errorMessage = null,
                )
                onPartnerLineReady(opening.partnerLine)
            } catch (e: TimeoutCancellationException) {
                _roleplayState.value = _roleplayState.value.copy(
                    isBusy = false,
                    errorMessage = "انتهت مهلة بدء المحاكاة، حاول مرة أخرى.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "startRoleplay failed", e)
                _roleplayState.value = _roleplayState.value.copy(
                    isBusy = false,
                    errorMessage = e.localizedMessage ?: "تعذر بدء الموقف التفاعلي.",
                )
            }
        }
    }

    fun sendRoleplayText(
        userText: String,
        targetLanguageName: String,
        cefrLevel: String,
        onTurnComplete: (partnerLine: String, newlyCompletedObjectives: Int) -> Unit,
    ) {
        val state = _roleplayState.value
        val scenario = state.scenario ?: return
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || state.isBusy || state.isEvaluating) return

        val historyBefore = state.messages.map { mapOf("role" to it.role, "text" to it.text) }
        val prevDone = state.completedObjectiveIndices
        _roleplayState.value = state.copy(
            messages = state.messages + TutorChatMessage("user", trimmed),
            isBusy = true,
            errorMessage = null,
        )

        viewModelScope.launch {
            try {
                val res = aiRepo.sendRoleplayTextTurn(
                    targetLanguageName = targetLanguageName,
                    scenarioTitleAr = scenario.titleAr,
                    partnerRoleEn = scenario.partnerRoleEn,
                    cefrLevel = cefrLevel,
                    objectivesAr = scenario.objectives.map { it.titleAr },
                    alreadyCompletedIndices = prevDone,
                    history = historyBefore,
                    userMessage = trimmed,
                )
                val mergedDone = (prevDone + res.completedObjectiveIndices)
                    .filter { it in scenario.objectives.indices }
                    .toSet()
                val newCount = (mergedDone - prevDone).size
                val allDone = mergedDone.size >= scenario.objectives.size
                _roleplayState.value = _roleplayState.value.copy(
                    messages = _roleplayState.value.messages + TutorChatMessage(
                        role = "model",
                        text = res.partnerReply,
                        translationAr = res.translationAr,
                        correctionNoteAr = res.correctionNoteAr,
                    ),
                    completedObjectiveIndices = mergedDone,
                    suggestedReplies = res.suggestedReplies,
                    sceneFinished = allDone || res.scenarioNaturallyFinished,
                    isBusy = false,
                    errorMessage = null,
                )
                onTurnComplete(res.partnerReply, newCount)
            } catch (e: TimeoutCancellationException) {
                _roleplayState.value = _roleplayState.value.copy(
                    isBusy = false,
                    errorMessage = "انتهت مهلة الرد، حاول الإرسال مجددًا.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "sendRoleplayText failed", e)
                _roleplayState.value = _roleplayState.value.copy(
                    isBusy = false,
                    errorMessage = e.localizedMessage ?: "تعذر إرسال ردك.",
                )
            }
        }
    }

    fun sendRoleplayAudio(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguageName: String,
        cefrLevel: String,
        onTurnComplete: (partnerLine: String, newlyCompletedObjectives: Int) -> Unit,
    ) {
        val state = _roleplayState.value
        val scenario = state.scenario ?: return
        if (state.isBusy || state.isEvaluating) return
        if (audioBytes.size < 1200) {
            _roleplayState.value = state.copy(errorMessage = "التسجيل قصير جدًا، اضغط وتحدث بجملة واضحة ثم اضغط إيقاف.")
            return
        }

        val historyBefore = state.messages.map { mapOf("role" to it.role, "text" to it.text) }
        val prevDone = state.completedObjectiveIndices
        _roleplayState.value = state.copy(isBusy = true, errorMessage = null)

        viewModelScope.launch {
            try {
                val res = aiRepo.sendRoleplayAudioTurn(
                    audioBytes = audioBytes,
                    mimeType = mimeType,
                    targetLanguageName = targetLanguageName,
                    scenarioTitleAr = scenario.titleAr,
                    partnerRoleEn = scenario.partnerRoleEn,
                    cefrLevel = cefrLevel,
                    objectivesAr = scenario.objectives.map { it.titleAr },
                    alreadyCompletedIndices = prevDone,
                    history = historyBefore,
                )
                if (!res.audible || res.userTranscript.isBlank()) {
                    _roleplayState.value = _roleplayState.value.copy(
                        isBusy = false,
                        errorMessage = "لم يُلتقط كلام واضح في التسجيل، تحدّث بصوت أوضح أو استخدم التلميحات أو الكتابة.",
                    )
                    return@launch
                }
                val mergedDone = (prevDone + res.completedObjectiveIndices)
                    .filter { it in scenario.objectives.indices }
                    .toSet()
                val newCount = (mergedDone - prevDone).size
                val allDone = mergedDone.size >= scenario.objectives.size
                _roleplayState.value = _roleplayState.value.copy(
                    messages = _roleplayState.value.messages +
                        TutorChatMessage("user", res.userTranscript) +
                        TutorChatMessage(
                            role = "model",
                            text = res.partnerReply,
                            translationAr = res.translationAr,
                            correctionNoteAr = res.correctionNoteAr,
                        ),
                    completedObjectiveIndices = mergedDone,
                    suggestedReplies = res.suggestedReplies,
                    sceneFinished = allDone || res.scenarioNaturallyFinished,
                    isBusy = false,
                    errorMessage = null,
                )
                onTurnComplete(res.partnerReply, newCount)
            } catch (e: TimeoutCancellationException) {
                _roleplayState.value = _roleplayState.value.copy(
                    isBusy = false,
                    errorMessage = "انتهت مهلة تحليل الصوت، حاول التحدث مجددًا.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "sendRoleplayAudio failed", e)
                _roleplayState.value = _roleplayState.value.copy(
                    isBusy = false,
                    errorMessage = e.localizedMessage ?: "تعذر تحليل الصوت في المحاكاة.",
                )
            }
        }
    }

    fun finishAndEvaluateRoleplay(
        targetLanguageName: String,
        cefrLevel: String,
        onEvaluated: (RoleplayScenario, RoleplayEvaluationReport) -> Unit,
    ) {
        val state = _roleplayState.value
        val scenario = state.scenario ?: return
        if (state.isEvaluating) return
        _roleplayState.value = state.copy(isEvaluating = true, errorMessage = null)

        val history = state.messages.map { mapOf("role" to it.role, "text" to it.text) }
        viewModelScope.launch {
            try {
                val report = aiRepo.evaluateRoleplayPerformance(
                    targetLanguageName = targetLanguageName,
                    scenarioTitleAr = scenario.titleAr,
                    cefrLevel = cefrLevel,
                    objectivesCompletedCount = state.completedObjectiveIndices.size,
                    totalObjectivesCount = scenario.objectives.size,
                    history = history,
                )
                _roleplayState.value = _roleplayState.value.copy(
                    isEvaluating = false,
                    report = report,
                    errorMessage = null,
                )
                onEvaluated(scenario, report)
            } catch (e: TimeoutCancellationException) {
                _roleplayState.value = _roleplayState.value.copy(
                    isEvaluating = false,
                    errorMessage = "انتهت مهلة تقييم الأداء، حاول مجددًا.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiViewModel", "finishAndEvaluateRoleplay failed", e)
                _roleplayState.value = _roleplayState.value.copy(
                    isEvaluating = false,
                    errorMessage = e.localizedMessage ?: "تعذر إنشاء تقرير الأداء.",
                )
            }
        }
    }

    fun exitRoleplay() {
        _roleplayState.value = RoleplayUiState()
    }
}
