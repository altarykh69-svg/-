package com.example.data.curriculum

data class RoleplayObjective(
    val id: String,
    val titleAr: String,
)

data class RoleplayScenario(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val settingAr: String,
    val partnerRoleAr: String,
    val partnerRoleEn: String,
    val cefrLevel: String,
    val emoji: String,
    val xpReward: Int,
    val objectives: List<RoleplayObjective>,
)

object RoleplayCatalog {

    val scenarios: List<RoleplayScenario> = listOf(
        RoleplayScenario(
            id = "rp_cafe",
            titleAr = "طلب القهوة والطعام في المقهى",
            subtitleAr = "اطلب مشروبك، اسأل عن المكونات، واطلب الحساب بأسلوب مهذب.",
            settingAr = "أنت في مقهى مزدحم صباحًا وتطلب فطورك من النادل.",
            partnerRoleAr = "نادل المقهى",
            partnerRoleEn = "Friendly cafe barista and waiter",
            cefrLevel = "A1",
            emoji = "☕",
            xpReward = 35,
            objectives = listOf(
                RoleplayObjective("cafe_1", "ألقِ التحية واطلب مشروبًا أو وجبة"),
                RoleplayObjective("cafe_2", "اسأل عن السعر أو أحد المكونات"),
                RoleplayObjective("cafe_3", "اطلب الحساب واشكر النادل"),
            ),
        ),
        RoleplayScenario(
            id = "rp_hotel",
            titleAr = "تسجيل الوصول في الفندق",
            subtitleAr = "أكّد حجزك، استفسر عن الإفطار والإنترنت، واطلب غرفة هادئة.",
            settingAr = "وصلت للتو إلى فندق جديد وتقف أمام مكتب الاستقبال.",
            partnerRoleAr = "موظف استقبال الفندق",
            partnerRoleEn = "Helpful hotel front desk receptionist",
            cefrLevel = "A2",
            emoji = "🏨",
            xpReward = 40,
            objectives = listOf(
                RoleplayObjective("hotel_1", "اذكر اسمك لتأكيد الحجز"),
                RoleplayObjective("hotel_2", "اسأل عن موعد الإفطار أو كلمة سر الواي فاي"),
                RoleplayObjective("hotel_3", "اطلب غرفة هادئة أو إطلالة مناسبة"),
            ),
        ),
        RoleplayScenario(
            id = "rp_airport",
            titleAr = "إجراءات السفر في المطار",
            subtitleAr = "سلّم جواز سفرك وحقيبتك واختر المقعد وتأكد من بوابة الصعود.",
            settingAr = "أنت عند كاونتر تسجيل الأمتعة في مطار دولي قبل رحلتك.",
            partnerRoleAr = "موظف شركة الطيران",
            partnerRoleEn = "Airline check-in agent at an international airport",
            cefrLevel = "A2",
            emoji = "✈️",
            xpReward = 40,
            objectives = listOf(
                RoleplayObjective("air_1", "اذكر وجهتك وقدّم جواز سفرك"),
                RoleplayObjective("air_2", "أجب عن سؤال الحقيبة واختر مقعدًا"),
                RoleplayObjective("air_3", "اسأل عن رقم البوابة وموعد الإقلاع"),
            ),
        ),
        RoleplayScenario(
            id = "rp_doctor",
            titleAr = "زيارة العيادة والطبيب",
            subtitleAr = "اشرح أعراضك بوضوح، حدّد متى بدأت، وافهم طريقة أخذ الدواء.",
            settingAr = "أنت في عيادة الطبيب تشكو من تعب خفيف أو نزلة برد.",
            partnerRoleAr = "الطبيب",
            partnerRoleEn = "Caring general practitioner doctor",
            cefrLevel = "B1",
            emoji = "🩺",
            xpReward = 45,
            objectives = listOf(
                RoleplayObjective("doc_1", "صف عرضين تشعر بهما الآن"),
                RoleplayObjective("doc_2", "حدّد متى بدأت الأعراض"),
                RoleplayObjective("doc_3", "اسأل عن جرعة الدواء أو نصائح الراحة"),
            ),
        ),
        RoleplayScenario(
            id = "rp_shopping",
            titleAr = "التسوق واستبدال منتج",
            subtitleAr = "اطلب مقاسًا مناسبًا، استفسر عن الاستبدال أو الخصم، وأتمّ الدفع.",
            settingAr = "أنت في متجر ملابس تريد تجربة قطعة أو استبدال مقاس.",
            partnerRoleAr = "بائع المتجر",
            partnerRoleEn = "Attentive clothing store assistant",
            cefrLevel = "B1",
            emoji = "🛍️",
            xpReward = 45,
            objectives = listOf(
                RoleplayObjective("shop_1", "اطلب مقاسًا أو لونًا محددًا"),
                RoleplayObjective("shop_2", "اسأل عن السعر أو سياسة الاستبدال"),
                RoleplayObjective("shop_3", "قرّر الشراء أو الدفع بالبطاقة"),
            ),
        ),
        RoleplayScenario(
            id = "rp_directions",
            titleAr = "السؤال عن الطريق والمواصلات",
            subtitleAr = "اسأل أحد المارة عن أقرب محطة أو متحف وتأكد من الاتجاهات.",
            settingAr = "تزور مدينة جديدة لأول مرة وتبحث عن محطة القطار الرئيسية.",
            partnerRoleAr = "أحد سكان المدينة",
            partnerRoleEn = "Friendly local resident on the street",
            cefrLevel = "A2",
            emoji = "🗺️",
            xpReward = 35,
            objectives = listOf(
                RoleplayObjective("dir_1", "اسأل بأدب عن مكان المحطة أو المعلم"),
                RoleplayObjective("dir_2", "استفسر عن الوقت المستغرق مشيًا أو بالمواصلات"),
                RoleplayObjective("dir_3", "أعد التأكد من الاتجاه واشكر الشخص"),
            ),
        ),
        RoleplayScenario(
            id = "rp_interview",
            titleAr = "مقابلة عمل احترافية",
            subtitleAr = "قدّم نفسك وخبرتك، أبرز نقطة قوة، واطرح سؤالًا ذكيًا على المحاور.",
            settingAr = "أنت في مقابلة لوظيفة جديدة وتجيب عن أسئلة مدير التوظيف.",
            partnerRoleAr = "مدير التوظيف",
            partnerRoleEn = "Professional hiring manager conducting a job interview",
            cefrLevel = "B2",
            emoji = "💼",
            xpReward = 55,
            objectives = listOf(
                RoleplayObjective("job_1", "عرّف بنفسك وبخبرتك باختصار"),
                RoleplayObjective("job_2", "اذكر نقطة قوة أو إنجازًا عمليًا"),
                RoleplayObjective("job_3", "اطرح سؤالًا مهنيًا عن الوظيفة أو الفريق"),
            ),
        ),
    )

    fun createCustomScenario(
        titleAr: String,
        partnerRoleAr: String,
        cefrLevel: String,
    ): RoleplayScenario {
        val cleanTitle = titleAr.trim().ifBlank { "محادثة موقف يومي" }
        val cleanPartner = partnerRoleAr.trim().ifBlank { "شخص متعاون" }
        return RoleplayScenario(
            id = "rp_custom_${System.currentTimeMillis()}",
            titleAr = cleanTitle,
            subtitleAr = "موقف مخصص من تصميمك للتدريب العملي الواقعي.",
            settingAr = "محاكاة تفاعلية حية لموقف: $cleanTitle.",
            partnerRoleAr = cleanPartner,
            partnerRoleEn = "Roleplay partner ($cleanPartner) in scenario: $cleanTitle",
            cefrLevel = cefrLevel,
            emoji = "🎭",
            xpReward = 45,
            objectives = listOf(
                RoleplayObjective("cust_1", "ابدأ الحوار ووضّح هدفك من الموقف"),
                RoleplayObjective("cust_2", "اطرح سؤالًا أو تفاصيل إضافية"),
                RoleplayObjective("cust_3", "اختتم الموقف بشكل لبق ومناسب"),
            ),
        )
    }
}
