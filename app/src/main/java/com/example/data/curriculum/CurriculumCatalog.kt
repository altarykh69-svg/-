package com.example.data.curriculum

import com.example.data.model.CefrLevel
import com.example.data.model.Exercise
import com.example.data.model.ExerciseType
import com.example.data.model.GrammarLesson
import com.example.data.model.Lesson
import com.example.data.model.ListeningTrack
import com.example.data.model.MatchPair
import com.example.data.model.StoryItem
import com.example.data.model.StoryLine
import com.example.data.model.UnitCourse
import com.example.data.model.VocabSeedItem
import kotlin.math.max
import kotlin.math.min

data class PronunciationResult(
    val scorePercent: Int,
    val expectedWords: List<String>,
    val matchedFlags: List<Boolean>,
    val spokenTranscript: String,
    val feedbackAr: String,
    val articulationTipAr: String,
)

object CurriculumCatalog {

    fun getUnitsForLanguage(languageCode: String): List<UnitCourse> {
        val bundle = LanguagesAndTasksData.bundles[languageCode] ?: LanguagesAndTasksData.bundles["en"]!!
        val p = bundle.phrases
        val levels = listOf(
            Triple(CefrLevel.A1, "القسم 1: الأساسيات الأولى", "التحيات والكلمات اليومية"),
            Triple(CefrLevel.A2, "القسم 2: الحياة اليومية", "التسوق والطلب في المقهى"),
            Triple(CefrLevel.B1, "القسم 3: السفر والتواصل", "المطار والقطار والاتجاهات"),
            Triple(CefrLevel.B2, "القسم 4: الطلاقة والمناقشة", "تراكيب متقدمة وتمييز المعاني"),
            Triple(CefrLevel.C1, "القسم 5: التميز والكتابة", "فهم النصوص وبناء الحوارات"),
            Triple(CefrLevel.C2, "القسم 6: الإتقان الكامل", "اختبار الكفاءة الشامل والشهادة"),
        )

        return levels.mapIndexed { idx, (cefr, sectionTitle, desc) ->
            val unitId = "${languageCode}_u${idx + 1}"
            val pA = p[idx % p.size]
            val pB = p[(idx + 1) % p.size]
            val pC = p[(idx + 2) % p.size]

            val lesson1 = Lesson(
                id = "${unitId}_l1",
                unitId = unitId,
                languageCode = languageCode,
                titleAr = "مفردات: ${pA.topicAr} و${pB.topicAr}",
                subtitleAr = "ترجمة، توصيل، واختيار الصور",
                level = cefr,
                xpReward = 25 + idx * 5,
                exercises = listOf(
                    Exercise(
                        id = "${unitId}_l1_e1",
                        type = ExerciseType.CHOOSE_TRANSLATION,
                        promptAr = "اختر الترجمة الصحيحة لكلمة: ${pA.term}",
                        targetText = pA.term,
                        phonetic = pA.phonetic,
                        options = (listOf(pA.translationAr) + pA.wrongChoicesAr).distinct().shuffled(),
                        correctAnswer = pA.translationAr,
                        explanationAr = "${pA.term} تعني «${pA.translationAr}». مثال: ${pA.sentenceTarget}",
                    ),
                    Exercise(
                        id = "${unitId}_l1_e2",
                        type = ExerciseType.TRANSLATE_WORD,
                        promptAr = "اختر أو اكتب معنى: ${pB.translationAr}",
                        targetText = pB.translationAr,
                        phonetic = pB.phonetic,
                        options = (listOf(pB.term) + pB.wrongChoicesTarget).distinct().shuffled(),
                        correctAnswer = pB.term,
                        acceptedAlternatives = listOf(pB.term.substringBefore(" ").trim()),
                        explanationAr = "الترجمة الصحيحة هي ${pB.term} وتُنطق ${pB.phonetic}.",
                    ),
                    Exercise(
                        id = "${unitId}_l1_e3",
                        type = ExerciseType.CHOOSE_IMAGE,
                        promptAr = "اختر الرمز المناسب لمعنى كلمة: ${pC.term}",
                        targetText = pC.term,
                        phonetic = pC.phonetic,
                        options = listOf(pC.iconHint, pA.iconHint, pB.iconHint, "🧭").distinct(),
                        correctAnswer = pC.iconHint,
                        explanationAr = "${pC.term} (${pC.translationAr}) يمثلها الرمز ${pC.iconHint}.",
                    ),
                    Exercise(
                        id = "${unitId}_l1_e4",
                        type = ExerciseType.MATCH_PAIRS,
                        promptAr = "وصّل كل كلمة بالمعنى الصحيح",
                        targetText = "توصيل المفردات",
                        pairs = listOf(
                            MatchPair(pA.term, pA.translationAr),
                            MatchPair(pB.term, pB.translationAr),
                            MatchPair(pC.term, pC.translationAr),
                        ),
                        correctAnswer = "MATCHED",
                        explanationAr = "أحسنت! حفظت ثلاث كلمات أساسية جديدة.",
                    ),
                    Exercise(
                        id = "${unitId}_l1_e5",
                        type = ExerciseType.SPEAK_PHRASE,
                        promptAr = "انطق الجملة التالية بالميكروفون:",
                        targetText = pA.sentenceTarget,
                        phonetic = pA.phonetic,
                        correctAnswer = pA.sentenceTarget,
                        explanationAr = "المعنى: ${pA.sentenceAr}",
                    ),
                ),
            )

            val lesson2 = Lesson(
                id = "${unitId}_l2",
                unitId = unitId,
                languageCode = languageCode,
                titleAr = "تراكيب واستماع: ${pB.topicAr}",
                subtitleAr = "إكمال الفراغات، الاستماع، وتصحيح الأخطاء",
                level = cefr,
                xpReward = 30 + idx * 5,
                exercises = listOf(
                    Exercise(
                        id = "${unitId}_l2_e1",
                        type = ExerciseType.FILL_BLANKS,
                        promptAr = "أكمل الفراغ بالكلمة الصحيحة",
                        targetText = pA.blankSentence,
                        options = (listOf(pA.blankAnswer) + pA.wrongChoicesTarget).distinct().shuffled(),
                        correctAnswer = pA.blankAnswer,
                        explanationAr = "الجملة الكاملة: ${pA.sentenceTarget} (${pA.sentenceAr}).",
                    ),
                    Exercise(
                        id = "${unitId}_l2_e2",
                        type = ExerciseType.LISTEN_AND_CHOOSE,
                        promptAr = "استمع جيدًا واختر المعنى الصحيح",
                        targetText = pB.sentenceTarget,
                        options = listOf(pB.sentenceAr, pA.sentenceAr, pC.sentenceAr).distinct().shuffled(),
                        correctAnswer = pB.sentenceAr,
                        explanationAr = "الجملة المنطوقة كانت: ${pB.sentenceTarget}",
                    ),
                    Exercise(
                        id = "${unitId}_l2_e3",
                        type = ExerciseType.ORDER_WORDS,
                        promptAr = "رتّب الكلمات لتكوين الجملة الصحيحة",
                        targetText = pC.sentenceAr,
                        options = pC.sentenceTarget.split(" ").filter { it.isNotBlank() }.shuffled(),
                        correctAnswer = pC.sentenceTarget,
                        explanationAr = "الترتيب السليم: ${pC.sentenceTarget}",
                    ),
                    Exercise(
                        id = "${unitId}_l2_e4",
                        type = ExerciseType.CORRECT_ERROR,
                        promptAr = "اختر التصحيح السليم للجملة الخاطئة: «${pA.errorSentence}»",
                        targetText = pA.errorSentence,
                        options = listOf(pA.correctedSentence, pA.errorSentence, pB.errorSentence).distinct().shuffled(),
                        correctAnswer = pA.correctedSentence,
                        explanationAr = pA.errorExplanationAr,
                    ),
                    Exercise(
                        id = "${unitId}_l2_e5",
                        type = ExerciseType.REPEAT_SENTENCE,
                        promptAr = "استمع للجملة ثم كرّر نطقها:",
                        targetText = pB.sentenceTarget,
                        correctAnswer = pB.sentenceTarget,
                        explanationAr = "تكرار الجمل يثبّت الإيقاع الصوتي للنطق السليم.",
                    ),
                ),
            )

            val lesson3 = Lesson(
                id = "${unitId}_l3",
                unitId = unitId,
                languageCode = languageCode,
                titleAr = "حوار وكتابة: ${bundle.storyTitleAr}",
                subtitleAr = "بناء المحادثات، الإملاء، وفهم النص",
                level = cefr,
                xpReward = 35 + idx * 5,
                exercises = listOf(
                    Exercise(
                        id = "${unitId}_l3_e1",
                        type = ExerciseType.DICTATION_WRITE,
                        promptAr = "استمع للجملة ثم اكتبها باللغة المستهدفة",
                        targetText = pA.sentenceTarget,
                        correctAnswer = pA.sentenceTarget,
                        acceptedAlternatives = listOf(pA.term),
                        explanationAr = "الكتابة الصحيحة: ${pA.sentenceTarget}",
                    ),
                    Exercise(
                        id = "${unitId}_l3_e2",
                        type = ExerciseType.CONFUSABLE_WORDS,
                        promptAr = "ميّز الكلمة الصحيحة التي تعني «${pA.translationAr}»",
                        targetText = "${pA.confusablePair.first} / ${pA.confusablePair.second}",
                        options = listOf(pA.confusablePair.first, pA.confusablePair.second),
                        correctAnswer = pA.confusablePair.first,
                        explanationAr = "انتبه: ${pA.confusablePair.first} تعني ${pA.translationAr}، بينما ${pA.confusablePair.second} كلمة مختلفة في المعنى أو الرسم.",
                    ),
                    Exercise(
                        id = "${unitId}_l3_e3",
                        type = ExerciseType.COMPLETE_DIALOGUE,
                        promptAr = "أكمل الحوار: ${bundle.dialogueSpeakerA}: «${bundle.dialoguePromptTarget}»",
                        targetText = bundle.dialoguePromptTarget,
                        options = listOf(bundle.dialogueReplyTarget, pA.sentenceTarget, pB.sentenceTarget).distinct().shuffled(),
                        correctAnswer = bundle.dialogueReplyTarget,
                        explanationAr = "الرد المناسب: ${bundle.dialogueReplyTarget} (${bundle.dialogueReplyAr}).",
                    ),
                    Exercise(
                        id = "${unitId}_l3_e4",
                        type = ExerciseType.READ_COMPREHENSION,
                        promptAr = "اقرأ النص وأجب: ما معنى جملة ${bundle.dialogueSpeakerB}؟",
                        readingPassage = "${bundle.dialogueSpeakerA}: ${bundle.dialoguePromptTarget}\n${bundle.dialogueSpeakerB}: ${bundle.dialogueReplyTarget}",
                        targetText = bundle.dialogueReplyTarget,
                        options = listOf(bundle.dialogueReplyAr, pA.sentenceAr, pC.sentenceAr).distinct().shuffled(),
                        correctAnswer = bundle.dialogueReplyAr,
                        explanationAr = "ترجمة الرد هي: ${bundle.dialogueReplyAr}.",
                    ),
                    Exercise(
                        id = "${unitId}_l3_e5",
                        type = ExerciseType.WRITE_SENTENCE,
                        promptAr = "اكتب جملة قصيرة باستخدام كلمة «${pB.term}» أو اكتب: ${pB.sentenceTarget}",
                        targetText = pB.sentenceTarget,
                        correctAnswer = pB.sentenceTarget,
                        acceptedAlternatives = listOf(pB.term, pB.term.substringBefore(" ")),
                        explanationAr = "نموذج مقترح: ${pB.sentenceTarget} (${pB.sentenceAr}).",
                    ),
                ),
            )

            val unitTest = Lesson(
                id = "${unitId}_test",
                unitId = unitId,
                languageCode = languageCode,
                titleAr = "اختبار الوحدة (${cefr.code})",
                subtitleAr = "اجتز الاختبار لفتح الوحدة التالية",
                level = cefr,
                xpReward = 50 + idx * 10,
                isUnitTest = true,
                exercises = listOf(
                    Exercise(
                        id = "${unitId}_t_e1",
                        type = ExerciseType.TRANSLATE_SENTENCE,
                        promptAr = "ترجم الجملة التالية: ${pA.sentenceTarget}",
                        targetText = pA.sentenceTarget,
                        options = listOf(pA.sentenceAr, pB.sentenceAr, pC.sentenceAr).distinct().shuffled(),
                        correctAnswer = pA.sentenceAr,
                        explanationAr = "الترجمة الصحيحة: ${pA.sentenceAr}.",
                    ),
                    Exercise(
                        id = "${unitId}_t_e2",
                        type = ExerciseType.CHOOSE_APPROPRIATE_WORD,
                        promptAr = "اختر الكلمة الأنسب للسياق: ${pC.blankSentence}",
                        targetText = pC.blankSentence,
                        options = (listOf(pC.blankAnswer) + pC.wrongChoicesTarget).distinct().shuffled(),
                        correctAnswer = pC.blankAnswer,
                        explanationAr = "الكلمة المناسبة هي ${pC.blankAnswer}.",
                    ),
                    Exercise(
                        id = "${unitId}_t_e3",
                        type = ExerciseType.GRAMMAR_TEST,
                        promptAr = "اختبار القواعد: أي جملة صحيحة نحويًا؟",
                        targetText = bundle.grammarTitleAr,
                        options = listOf(pB.correctedSentence, pB.errorSentence, pC.errorSentence).distinct().shuffled(),
                        correctAnswer = pB.correctedSentence,
                        explanationAr = pB.errorExplanationAr,
                    ),
                    Exercise(
                        id = "${unitId}_t_e4",
                        type = ExerciseType.BUILD_CONVERSATION,
                        promptAr = "ابنِ المحادثة: ماذا يرد ${bundle.dialogueSpeakerB} عند سؤاله عن الاتجاه؟",
                        targetText = bundle.dialoguePromptTarget,
                        options = listOf(bundle.dialogueReplyTarget, pC.sentenceTarget, pA.sentenceTarget).distinct().shuffled(),
                        correctAnswer = bundle.dialogueReplyTarget,
                        explanationAr = "الرد السليم هو: ${bundle.dialogueReplyTarget}",
                    ),
                    Exercise(
                        id = "${unitId}_t_e5",
                        type = ExerciseType.TRANSLATE_DIALOGUE,
                        promptAr = "اختر الترجمة الدقيقة لهذا الحوار القصير",
                        targetText = bundle.dialogueReplyTarget,
                        options = listOf(bundle.dialogueReplyAr, pB.sentenceAr, pA.sentenceAr).distinct().shuffled(),
                        correctAnswer = bundle.dialogueReplyAr,
                        explanationAr = "معنى الحوار: ${bundle.dialogueReplyAr}",
                    ),
                ),
            )

            UnitCourse(
                id = unitId,
                languageCode = languageCode,
                sectionNameAr = sectionTitle,
                titleAr = "${cefr.titleAr} (${cefr.code})",
                descriptionAr = desc,
                level = cefr,
                unitOrder = idx + 1,
                lessons = listOf(lesson1, lesson2, lesson3, unitTest),
            )
        }
    }

    fun getVocabSeeds(languageCode: String): List<VocabSeedItem> {
        val bundle = LanguagesAndTasksData.bundles[languageCode] ?: LanguagesAndTasksData.bundles["en"]!!
        return bundle.phrases.mapIndexed { idx, p ->
            val level = CefrLevel.entries[idx % CefrLevel.entries.size]
            VocabSeedItem(
                id = "${languageCode}_v_${idx + 1}",
                languageCode = languageCode,
                term = p.term,
                translationAr = p.translationAr,
                phonetic = p.phonetic,
                exampleSentence = p.sentenceTarget,
                exampleTranslationAr = p.sentenceAr,
                topicAr = p.topicAr,
                difficulty = level,
            )
        }
    }

    fun getGrammarLessons(languageCode: String): List<GrammarLesson> {
        val bundle = LanguagesAndTasksData.bundles[languageCode] ?: LanguagesAndTasksData.bundles["en"]!!
        val p = bundle.phrases
        val categories = listOf(
            "الأزمنة وتكوين الجمل" to CefrLevel.A1,
            "الضمائر والأفعال" to CefrLevel.A2,
            "الصفات والظروف" to CefrLevel.B1,
            "حروف الجر وأدوات الربط" to CefrLevel.B2,
            "النفي والسؤال" to CefrLevel.C1,
            "القواعد المتقدمة والأسلوب" to CefrLevel.C2,
        )
        return categories.mapIndexed { idx, (cat, level) ->
            val phrase = p[idx % p.size]
            GrammarLesson(
                id = "${languageCode}_g_${idx + 1}",
                languageCode = languageCode,
                titleAr = if (idx == 0) bundle.grammarTitleAr else "$cat — ${bundle.language.nameAr}",
                categoryAr = cat,
                level = level,
                explanationAr = "${bundle.grammarExplanationAr}\n\nالتركيز في هذا الدرس على: $cat من خلال مثال تطبيقي: ${phrase.errorExplanationAr}",
                examples = bundle.grammarExamples + listOf(phrase.correctedSentence to phrase.sentenceAr),
                quiz = listOf(
                    Exercise(
                        id = "${languageCode}_g_${idx + 1}_q1",
                        type = ExerciseType.GRAMMAR_TEST,
                        promptAr = "اختر الصيغة النحوية الصحيحة:",
                        targetText = phrase.errorSentence,
                        options = listOf(phrase.correctedSentence, phrase.errorSentence).shuffled(),
                        correctAnswer = phrase.correctedSentence,
                        explanationAr = phrase.errorExplanationAr,
                    ),
                    Exercise(
                        id = "${languageCode}_g_${idx + 1}_q2",
                        type = ExerciseType.FILL_BLANKS,
                        promptAr = "أكمل الجملة لتطبيق قاعدة $cat:",
                        targetText = phrase.blankSentence,
                        options = (listOf(phrase.blankAnswer) + phrase.wrongChoicesTarget).distinct().shuffled(),
                        correctAnswer = phrase.blankAnswer,
                        explanationAr = "الإجابة الصحيحة هي ${phrase.blankAnswer}: ${phrase.sentenceTarget}.",
                    ),
                ),
            )
        }
    }

    fun getListeningTracks(languageCode: String): List<ListeningTrack> {
        val bundle = LanguagesAndTasksData.bundles[languageCode] ?: LanguagesAndTasksData.bundles["en"]!!
        val p = bundle.phrases
        return listOf(
            ListeningTrack(
                id = "${languageCode}_ls_1",
                languageCode = languageCode,
                categoryAr = "كلمات منفردة",
                level = CefrLevel.A1,
                titleAr = "استمع للمفردة الأساسية",
                spokenText = p[0].term,
                translationAr = p[0].translationAr,
                newWords = listOf(p[0].term to p[0].translationAr),
                question = Exercise(
                    id = "${languageCode}_ls_1_q",
                    type = ExerciseType.LISTEN_AND_CHOOSE,
                    promptAr = "ما معنى الكلمة التي سمعتها؟",
                    targetText = p[0].term,
                    options = (listOf(p[0].translationAr) + p[0].wrongChoicesAr).distinct().shuffled(),
                    correctAnswer = p[0].translationAr,
                    explanationAr = "سمعت كلمة ${p[0].term} ومعناها ${p[0].translationAr}.",
                ),
            ),
            ListeningTrack(
                id = "${languageCode}_ls_2",
                languageCode = languageCode,
                categoryAr = "جمل قصيرة",
                level = CefrLevel.A2,
                titleAr = "جملة في المقهى",
                spokenText = p[0].sentenceTarget,
                translationAr = p[0].sentenceAr,
                newWords = listOf(p[0].term to p[0].translationAr, p[4].term to p[4].translationAr),
                question = Exercise(
                    id = "${languageCode}_ls_2_q",
                    type = ExerciseType.LISTEN_AND_CHOOSE,
                    promptAr = "اختر معنى الجملة التي سمعتها:",
                    targetText = p[0].sentenceTarget,
                    options = listOf(p[0].sentenceAr, p[1].sentenceAr, p[2].sentenceAr).distinct().shuffled(),
                    correctAnswer = p[0].sentenceAr,
                    explanationAr = "النص المسموع: ${p[0].sentenceTarget}",
                ),
            ),
            ListeningTrack(
                id = "${languageCode}_ls_3",
                languageCode = languageCode,
                categoryAr = "حوار يومي",
                level = CefrLevel.B1,
                titleAr = "السؤال عن الطريق",
                spokenText = "${bundle.dialoguePromptTarget} ${bundle.dialogueReplyTarget}",
                translationAr = bundle.dialogueReplyAr,
                newWords = listOf(p[2].term to p[2].translationAr, p[5].term to p[5].translationAr),
                question = Exercise(
                    id = "${languageCode}_ls_3_q",
                    type = ExerciseType.LISTEN_AND_CHOOSE,
                    promptAr = "ماذا كان توجيه الشخص في الحوار؟",
                    targetText = bundle.dialogueReplyTarget,
                    options = listOf(bundle.dialogueReplyAr, p[1].sentenceAr, p[3].sentenceAr).distinct().shuffled(),
                    correctAnswer = bundle.dialogueReplyAr,
                    explanationAr = "الرد الكامل: ${bundle.dialogueReplyTarget}",
                ),
            ),
            ListeningTrack(
                id = "${languageCode}_ls_4",
                languageCode = languageCode,
                categoryAr = "قصة صوتية",
                level = CefrLevel.B2,
                titleAr = bundle.storyTitleAr,
                spokenText = bundle.storyLines.joinToString(". ") { it.second },
                translationAr = bundle.storyLines.joinToString(" ") { it.third },
                newWords = p.take(3).map { it.term to it.translationAr },
                question = Exercise(
                    id = "${languageCode}_ls_4_q",
                    type = ExerciseType.READ_COMPREHENSION,
                    promptAr = "ما موضوع القصة الصوتية؟",
                    targetText = bundle.storyTitleTarget,
                    options = listOf(bundle.storyTitleAr, "التسوق في السوق الليلي", "زيارة طبيب الأسنان").shuffled(),
                    correctAnswer = bundle.storyTitleAr,
                    explanationAr = "القصة بعنوان: ${bundle.storyTitleAr}.",
                ),
            ),
        )
    }

    fun getStories(languageCode: String): List<StoryItem> {
        val bundle = LanguagesAndTasksData.bundles[languageCode] ?: LanguagesAndTasksData.bundles["en"]!!
        val p = bundle.phrases
        return listOf(
            StoryItem(
                id = "${languageCode}_story_1",
                languageCode = languageCode,
                titleAr = bundle.storyTitleAr,
                titleTarget = bundle.storyTitleTarget,
                level = CefrLevel.A1,
                lines = bundle.storyLines.map { StoryLine(it.first, it.second, it.third) },
                keyVocab = p.take(4).map { it.term to it.translationAr },
                questions = listOf(
                    Exercise(
                        id = "${languageCode}_st1_q1",
                        type = ExerciseType.READ_COMPREHENSION,
                        promptAr = "ما الموضوع الرئيسي للقصة؟",
                        targetText = bundle.storyTitleTarget,
                        options = listOf(bundle.storyTitleAr, "رحلة بحرية طويلة", "مسابقة رياضية").shuffled(),
                        correctAnswer = bundle.storyTitleAr,
                        explanationAr = "تدور أحداث القصة حول: ${bundle.storyTitleAr}.",
                    ),
                    Exercise(
                        id = "${languageCode}_st1_q2",
                        type = ExerciseType.CHOOSE_TRANSLATION,
                        promptAr = "اختر ترجمة العبارة: ${bundle.storyLines.last().second}",
                        targetText = bundle.storyLines.last().second,
                        options = listOf(
                            bundle.storyLines.last().third,
                            bundle.storyLines.first().third,
                            p[1].sentenceAr,
                        ).distinct().shuffled(),
                        correctAnswer = bundle.storyLines.last().third,
                        explanationAr = "العبارة الأخيرة تعني: ${bundle.storyLines.last().third}.",
                    ),
                ),
            ),
            StoryItem(
                id = "${languageCode}_story_2",
                languageCode = languageCode,
                titleAr = "في المكتبة والمدينة",
                titleTarget = "${p[1].term} & ${p[2].term}",
                level = CefrLevel.B1,
                lines = listOf(
                    StoryLine(bundle.dialogueSpeakerA, p[1].sentenceTarget, p[1].sentenceAr),
                    StoryLine(bundle.dialogueSpeakerB, bundle.dialoguePromptTarget, "عفوًا، أين المكان المطلوب؟"),
                    StoryLine(bundle.dialogueSpeakerA, bundle.dialogueReplyTarget, bundle.dialogueReplyAr),
                    StoryLine(bundle.dialogueSpeakerB, p[3].sentenceTarget, p[3].sentenceAr),
                ),
                keyVocab = p.drop(1).take(4).map { it.term to it.translationAr },
                questions = listOf(
                    Exercise(
                        id = "${languageCode}_st2_q1",
                        type = ExerciseType.READ_COMPREHENSION,
                        promptAr = "كيف وصف المتحدث الاتجاه؟",
                        targetText = bundle.dialogueReplyTarget,
                        options = listOf(bundle.dialogueReplyAr, p[0].sentenceAr, p[4].sentenceAr).distinct().shuffled(),
                        correctAnswer = bundle.dialogueReplyAr,
                        explanationAr = "الإجابة المذكورة في القصة: ${bundle.dialogueReplyAr}.",
                    ),
                ),
            ),
        )
    }

    fun getPlacementQuestions(languageCode: String): List<Exercise> {
        val bundle = LanguagesAndTasksData.bundles[languageCode] ?: LanguagesAndTasksData.bundles["en"]!!
        val p = bundle.phrases
        return listOf(
            Exercise(
                id = "pl_1",
                type = ExerciseType.CHOOSE_TRANSLATION,
                promptAr = "1. المفردات (A1): ما معنى «${p[0].term}»؟",
                targetText = p[0].term,
                options = (listOf(p[0].translationAr) + p[0].wrongChoicesAr).distinct().shuffled(),
                correctAnswer = p[0].translationAr,
                explanationAr = "${p[0].term} = ${p[0].translationAr}",
            ),
            Exercise(
                id = "pl_2",
                type = ExerciseType.TRANSLATE_WORD,
                promptAr = "2. ترجمة كلمة (A2): اختر ترجمة «${p[2].translationAr}»",
                targetText = p[2].translationAr,
                options = (listOf(p[2].term) + p[2].wrongChoicesTarget).distinct().shuffled(),
                correctAnswer = p[2].term,
                explanationAr = "${p[2].translationAr} = ${p[2].term}",
            ),
            Exercise(
                id = "pl_3",
                type = ExerciseType.LISTEN_AND_CHOOSE,
                promptAr = "3. الاستماع (B1): استمع للجملة واختر معناها",
                targetText = p[1].sentenceTarget,
                options = listOf(p[1].sentenceAr, p[0].sentenceAr, p[3].sentenceAr).distinct().shuffled(),
                correctAnswer = p[1].sentenceAr,
                explanationAr = "الجملة: ${p[1].sentenceTarget}",
            ),
            Exercise(
                id = "pl_4",
                type = ExerciseType.GRAMMAR_TEST,
                promptAr = "4. القواعد (B2): أي الجملتين صحيحة لغويًا؟",
                targetText = p[0].errorSentence,
                options = listOf(p[0].correctedSentence, p[0].errorSentence).shuffled(),
                correctAnswer = p[0].correctedSentence,
                explanationAr = p[0].errorExplanationAr,
            ),
            Exercise(
                id = "pl_5",
                type = ExerciseType.READ_COMPREHENSION,
                promptAr = "5. فهم المقروء (C1): ما خلاصة الرد؟",
                readingPassage = "${bundle.dialogueSpeakerA}: ${bundle.dialoguePromptTarget}\n${bundle.dialogueSpeakerB}: ${bundle.dialogueReplyTarget}",
                targetText = bundle.dialogueReplyTarget,
                options = listOf(bundle.dialogueReplyAr, p[4].sentenceAr, p[5].sentenceAr).distinct().shuffled(),
                correctAnswer = bundle.dialogueReplyAr,
                explanationAr = bundle.dialogueReplyAr,
            ),
            Exercise(
                id = "pl_6",
                type = ExerciseType.WRITE_SENTENCE,
                promptAr = "6. الكتابة (C2): اكتب «${p[3].sentenceAr}» أو كلمة «${p[3].term}»",
                targetText = p[3].sentenceTarget,
                correctAnswer = p[3].sentenceTarget,
                acceptedAlternatives = listOf(p[3].term, p[3].term.substringBefore(" ")),
                explanationAr = "الجملة النموذجية: ${p[3].sentenceTarget}",
            ),
            Exercise(
                id = "pl_7",
                type = ExerciseType.SPEAK_PHRASE,
                promptAr = "7. المحادثة (اختياري عند توفر الميكروفون): انطق «${p[4].sentenceTarget}»",
                targetText = p[4].sentenceTarget,
                correctAnswer = p[4].sentenceTarget,
                explanationAr = "النطق السليم يعزز تقييم الطلاقة.",
            ),
        )
    }

    fun calculatePlacementLevel(correctCount: Int, totalCount: Int): CefrLevel {
        val ratio = if (totalCount == 0) 0f else correctCount.toFloat() / totalCount.toFloat()
        return when {
            ratio >= 0.90f -> CefrLevel.C2
            ratio >= 0.78f -> CefrLevel.C1
            ratio >= 0.62f -> CefrLevel.B2
            ratio >= 0.45f -> CefrLevel.B1
            ratio >= 0.28f -> CefrLevel.A2
            else -> CefrLevel.A1
        }
    }

    fun checkAnswer(exercise: Exercise, userInput: String): Boolean {
        val normInput = normalize(userInput)
        if (normInput.isBlank()) return false
        if (normInput == normalize(exercise.correctAnswer)) return true
        if (exercise.acceptedAlternatives.any { normalize(it) == normInput }) return true
        // For free sentence writing, check if key target term is present and length is reasonable
        if (exercise.type == ExerciseType.WRITE_SENTENCE) {
            val targetWords = normalize(exercise.correctAnswer).split(" ").filter { it.length >= 3 }
            val inputWords = normInput.split(" ").toSet()
            val hits = targetWords.count { it in inputWords }
            return hits >= max(1, targetWords.size / 2)
        }
        return false
    }

    fun evaluatePronunciation(
        expected: String,
        spoken: String,
        recognizerConfidence: Float,
    ): PronunciationResult {
        val expectedTokens = expected.split(Regex("\\s+"))
            .map { it.replace(Regex("[^\\p{L}\\p{N}]"), "") }
            .filter { it.isNotBlank() }
        val spokenTokens = spoken.split(Regex("\\s+"))
            .map { normalize(it) }
            .filter { it.isNotBlank() }

        if (expectedTokens.isEmpty()) {
            return PronunciationResult(0, emptyList(), emptyList(), spoken, "لا يوجد نص مستهدف", "")
        }

        val matchedFlags = expectedTokens.map { expWord ->
            val normExp = normalize(expWord)
            spokenTokens.any { sp -> levenshteinSimilarity(normExp, sp) >= 0.72 }
        }
        val wordMatchRatio = matchedFlags.count { it }.toFloat() / expectedTokens.size.toFloat()
        val fullSimilarity = levenshteinSimilarity(normalize(expected), normalize(spoken)).toFloat()
        val conf = recognizerConfidence.coerceIn(0.4f, 1.0f)
        val combined = ((wordMatchRatio * 0.55f + fullSimilarity * 0.35f + conf * 0.10f) * 100f)
            .toInt()
            .coerceIn(0, 100)

        val missedWords = expectedTokens.zip(matchedFlags).filter { !it.second }.map { it.first }
        val feedback = when {
            combined >= 85 -> "نطق ممتاز وواضح جدًا! إيقاعك طبيعي ومتقن."
            combined >= 65 -> "نطق جيد جدًا! ركّز على وضوح الكلمات المحددة باللون البرتقالي."
            else -> "بداية جيدة، استمع للنطق النموذجي ببطء وحاول تقليد مخارج الحروف."
        }
        val tip = if (missedWords.isEmpty()) {
            "حافظ على نفس الوضوح والتنغيم في الجمل الأطول."
        } else {
            "درّب مخارج الحروف في: ${missedWords.joinToString("، ")}."
        }
        return PronunciationResult(
            scorePercent = combined,
            expectedWords = expectedTokens,
            matchedFlags = matchedFlags,
            spokenTranscript = spoken,
            feedbackAr = feedback,
            articulationTipAr = tip,
        )
    }

    private fun normalize(input: String): String =
        input.lowercase()
            .replace(Regex("[\\p{Punct}،؟!؛«»]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun levenshteinSimilarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
            }
        }
        val maxLen = max(a.length, b.length).toDouble()
        return 1.0 - (dp[a.length][b.length] / maxLen)
    }
}
