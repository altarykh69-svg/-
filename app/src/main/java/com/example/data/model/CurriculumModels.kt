package com.example.data.model

enum class CefrLevel(val code: String, val titleAr: String, val titleEn: String, val order: Int) {
    A1("A1", "مبتدئ", "Beginner", 1),
    A2("A2", "ابتدائي", "Elementary", 2),
    B1("B1", "متوسط", "Intermediate", 3),
    B2("B2", "فوق المتوسط", "Upper Intermediate", 4),
    C1("C1", "متقدم", "Advanced", 5),
    C2("C2", "إتقان", "Mastery", 6);

    companion object {
        fun fromCode(raw: String): CefrLevel =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: A1
    }
}

data class SupportedLanguage(
    val code: String,
    val nameAr: String,
    val nativeName: String,
    val flagEmoji: String,
    val ttsLocaleTag: String,
    val isRtl: Boolean = false,
    val sampleGreeting: String,
)

enum class ExerciseType(val labelAr: String) {
    CHOOSE_TRANSLATION("اختر الترجمة الصحيحة"),
    TRANSLATE_WORD("ترجمة الكلمة"),
    TRANSLATE_SENTENCE("ترجمة الجملة"),
    ORDER_WORDS("رتّب الكلمات لتكوين جملة"),
    FILL_BLANKS("أكمل الفراغ"),
    CHOOSE_APPROPRIATE_WORD("اختر الكلمة المناسبة"),
    MATCH_PAIRS("وصّل الكلمات بمعانيها"),
    LISTEN_AND_CHOOSE("استمع واختر الإجابة"),
    DICTATION_WRITE("اكتب ما تسمعه"),
    SPEAK_PHRASE("تحدّث بالميكروفون"),
    REPEAT_SENTENCE("كرّر الجملة بعد سماعها"),
    CORRECT_ERROR("صحّح الخطأ اللغوي"),
    CHOOSE_IMAGE("اختر الرمز المناسب للكلمة"),
    READ_COMPREHENSION("اقرأ النص وأجب"),
    BUILD_CONVERSATION("ابنِ المحادثة"),
    CONFUSABLE_WORDS("ميّز بين الكلمات المتشابهة"),
    GRAMMAR_TEST("اختبار القواعد"),
    TRANSLATE_DIALOGUE("ترجم الحوار القصير"),
    WRITE_SENTENCE("اكتب جملة باللغة المستهدفة"),
    COMPLETE_DIALOGUE("أكمل الحوار"),
}

data class MatchPair(
    val left: String,
    val right: String,
)

data class Exercise(
    val id: String,
    val type: ExerciseType,
    val promptAr: String,
    val targetText: String,
    val phonetic: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String,
    val acceptedAlternatives: List<String> = emptyList(),
    val pairs: List<MatchPair> = emptyList(),
    val iconHints: List<String> = emptyList(),
    val readingPassage: String = "",
    val explanationAr: String,
    val grammarTipAr: String = "",
)

data class Lesson(
    val id: String,
    val unitId: String,
    val languageCode: String,
    val titleAr: String,
    val subtitleAr: String,
    val level: CefrLevel,
    val xpReward: Int = 25,
    val isUnitTest: Boolean = false,
    val exercises: List<Exercise>,
)

data class UnitCourse(
    val id: String,
    val languageCode: String,
    val sectionNameAr: String,
    val titleAr: String,
    val descriptionAr: String,
    val level: CefrLevel,
    val unitOrder: Int,
    val lessons: List<Lesson>,
)

data class VocabSeedItem(
    val id: String,
    val languageCode: String,
    val term: String,
    val translationAr: String,
    val phonetic: String,
    val exampleSentence: String,
    val exampleTranslationAr: String,
    val topicAr: String,
    val difficulty: CefrLevel,
)

data class GrammarLesson(
    val id: String,
    val languageCode: String,
    val titleAr: String,
    val categoryAr: String,
    val level: CefrLevel,
    val explanationAr: String,
    val examples: List<Pair<String, String>>,
    val quiz: List<Exercise>,
)

data class StoryItem(
    val id: String,
    val languageCode: String,
    val titleAr: String,
    val titleTarget: String,
    val level: CefrLevel,
    val lines: List<StoryLine>,
    val keyVocab: List<Pair<String, String>>,
    val questions: List<Exercise>,
)

data class StoryLine(
    val speaker: String,
    val targetText: String,
    val translationAr: String,
)

data class ListeningTrack(
    val id: String,
    val languageCode: String,
    val categoryAr: String,
    val level: CefrLevel,
    val titleAr: String,
    val spokenText: String,
    val translationAr: String,
    val newWords: List<Pair<String, String>>,
    val question: Exercise,
)

data class DailyTaskDefinition(
    val id: String,
    val titleAr: String,
    val descriptionAr: String,
    val target: Int,
    val xpReward: Int,
    val isWeekly: Boolean = false,
)

data class AchievementDefinition(
    val id: String,
    val titleAr: String,
    val descriptionAr: String,
    val xpReward: Int,
    val badgeIcon: String,
)

enum class GameKind(val id: String, val titleAr: String, val subtitleAr: String, val xpReward: Int) {
    WORD_CHALLENGE("word_challenge", "تحدي الكلمات", "اختر الترجمة الأسرع", 20),
    SENTENCE_ORDER("sentence_order", "ترتيب الجمل", "كوّن جملة سليمة", 25),
    MEMORY_MATCH("memory_match", "لعبة الذاكرة", "طابق البطاقات المتقابلة", 30),
    GUESS_WORD("guess_word", "تخمين الكلمة", "اكشف الحروف المخفية", 25),
    TRANSLATION_RACE("translation_race", "سباق الترجمة", "أجب قبل انتهاء الوقت", 30),
    PICK_ICON("pick_icon", "اختيار الرمز الصحيح", "اربط الكلمة بالصورة", 20),
    LISTENING_CHALLENGE("listening_challenge", "تحدي الاستماع", "استمع وحدد المعنى", 25),
    SPEED_BLITZ("speed_blitz", "تحدي السرعة", "10 أسئلة سريعة", 35),
    FILL_SENTENCE("fill_sentence", "إكمال الجمل", "اختر الكلمة المفقودة", 20),
    PAIR_MATCH("pair_match", "مطابقة الكلمات", "وصل الأزواج الصحيحة", 25),
}
