package com.example.core

enum class AppLanguage(val code: String, val displayName: String, val isRtl: Boolean = false) {
    ENGLISH("en", "English"),
    FRENCH("fr", "Français"),
    SPANISH("es", "Español"),
    ARABIC("ar", "العربية", isRtl = true),
    JAPANESE("ja", "日本語"),
    SWAHILI("sw", "Kiswahili");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class LocalizedLabels(
    val navCommand: String,
    val navPayments: String,
    val navTranslator: String,
    val navSecurity: String,
    val offlineBanner: String,
    val onlineLabel: String,
    val offlineLabel: String,
    val syncNow: String,
    val roomsAndResidences: String,
    val checkInAction: String,
    val checkOutAction: String,
    val collectPayment: String,
    val translatorTitle: String,
    val securityTitle: String,
    val founderCredit: String
)

object LocalizationCatalog {
    fun labelsFor(lang: AppLanguage): LocalizedLabels = when (lang) {
        AppLanguage.ENGLISH -> LocalizedLabels(
            navCommand = "Units",
            navPayments = "Payments",
            navTranslator = "Translator",
            navSecurity = "Security",
            offlineBanner = "Offline Mode — Mutations are encrypted locally & queued for sync",
            onlineLabel = "Online",
            offlineLabel = "Offline",
            syncNow = "Sync Queue",
            roomsAndResidences = "Hotel Rooms & Residences",
            checkInAction = "Check-In",
            checkOutAction = "Check-Out",
            collectPayment = "Collect",
            translatorTitle = "AI Guest Translator",
            securityTitle = "2FA & Founder Core",
            founderCredit = "Founded & Engineered by EDWARD TSEMI ONIWO"
        )
        AppLanguage.FRENCH -> LocalizedLabels(
            navCommand = "Unités",
            navPayments = "Paiements",
            navTranslator = "Traducteur",
            navSecurity = "Sécurité",
            offlineBanner = "Mode hors ligne — Modifications chiffrées localement",
            onlineLabel = "En ligne",
            offlineLabel = "Hors ligne",
            syncNow = "Synchroniser",
            roomsAndResidences = "Chambres & Résidences",
            checkInAction = "Arrivée",
            checkOutAction = "Départ",
            collectPayment = "Encaisser",
            translatorTitle = "Traducteur IA Client",
            securityTitle = "Sécurité 2FA",
            founderCredit = "Fondé et conçu par EDWARD TSEMI ONIWO"
        )
        AppLanguage.SPANISH -> LocalizedLabels(
            navCommand = "Unidades",
            navPayments = "Pagos",
            navTranslator = "Traductor",
            navSecurity = "Seguridad",
            offlineBanner = "Modo sin conexión — Cambios cifrados y en cola",
            onlineLabel = "En línea",
            offlineLabel = "Sin red",
            syncNow = "Sincronizar",
            roomsAndResidences = "Habitaciones y Residencias",
            checkInAction = "Check-In",
            checkOutAction = "Check-Out",
            collectPayment = "Cobrar",
            translatorTitle = "Traductor IA",
            securityTitle = "Seguridad 2FA",
            founderCredit = "Fundado e ingenierizado por EDWARD TSEMI ONIWO"
        )
        AppLanguage.ARABIC -> LocalizedLabels(
            navCommand = "الوحدات",
            navPayments = "المدفوعات",
            navTranslator = "المترجم",
            navSecurity = "الأمان",
            offlineBanner = "وضع عدم الاتصال — يتم حفظ التغييرات محليًا للمزامنة",
            onlineLabel = "متصل",
            offlineLabel = "غير متصل",
            syncNow = "مزامنة",
            roomsAndResidences = "الغرف والوحدات السكنية",
            checkInAction = "تسجيل دخول",
            checkOutAction = "مغادرة",
            collectPayment = "تحصيل",
            translatorTitle = "مترجم الضيوف الذكي",
            securityTitle = "التحقق بخطوتين",
            founderCredit = "تأسيس وهندسة EDWARD TSEMI ONIWO"
        )
        AppLanguage.JAPANESE -> LocalizedLabels(
            navCommand = "客室・住居",
            navPayments = "決済ハブ",
            navTranslator = "AI翻訳",
            navSecurity = "2FA安全",
            offlineBanner = "オフラインモード — 変更は暗号化され同期待ちです",
            onlineLabel = "オンライン",
            offlineLabel = "オフライン",
            syncNow = "今すぐ同期",
            roomsAndResidences = "ホテル客室 & レジデンス",
            checkInAction = "チェックイン",
            checkOutAction = "チェックアウト",
            collectPayment = "決済",
            translatorTitle = "AI ゲスト翻訳",
            securityTitle = "2段階認証 & 設計",
            founderCredit = "創設者・主席エンジニア: EDWARD TSEMI ONIWO"
        )
        AppLanguage.SWAHILI -> LocalizedLabels(
            navCommand = "Vyumba",
            navPayments = "Malipo",
            navTranslator = "Mtafsiri",
            navSecurity = "Usalama",
            offlineBanner = "Hali ya nje ya mtandao — Mabadiliko yamehifadhiwa",
            onlineLabel = "Mtandaoni",
            offlineLabel = "Nje ya Mtandao",
            syncNow = "Sawazisha",
            roomsAndResidences = "Vyumba vya Hoteli na Makazi",
            checkInAction = "Ingia",
            checkOutAction = "Ondoka",
            collectPayment = "Lipa",
            translatorTitle = "Mtafsiri wa AI",
            securityTitle = "Usalama wa 2FA",
            founderCredit = "Imeundwa na EDWARD TSEMI ONIWO"
        )
    }

    val offlineHospitalityPhrasebook: Map<String, Map<String, String>> = mapOf(
        "Welcome! Your digital room key is ready." to mapOf(
            "en" to "Welcome! Your digital room key is ready.",
            "fr" to "Bienvenue ! Votre clé numérique de chambre est prête.",
            "es" to "¡Bienvenido! Su llave digital de la habitación está lista.",
            "ar" to "مرحبًا! مفتاح غرفتك الرقمي جاهز الآن.",
            "ja" to "ようこそ！デジタルルームキーの準備が整いました。",
            "sw" to "Karibu! Ufunguo wako wa kidijitali wa chumba uko tayari."
        ),
        "Housekeeping has been dispatched to your residence." to mapOf(
            "en" to "Housekeeping has been dispatched to your residence.",
            "fr" to "Le service de ménage a été envoyé à votre résidence.",
            "es" to "El servicio de limpieza ha sido enviado a su residencia.",
            "ar" to "تم إرسال خدمة التدبير المنزلي إلى مقر إقامتك.",
            "ja" to "ハウスキーピングをお部屋へ手配いたしました。",
            "sw" to "Huduma ya usafi imetumwa kwenye makazi yako."
        ),
        "Your checkout and invoice settlement are complete. Safe travels!" to mapOf(
            "en" to "Your checkout and invoice settlement are complete. Safe travels!",
            "fr" to "Votre départ et le règlement sont terminés. Bon voyage !",
            "es" to "Su salida y factura han sido completadas. ¡Buen viaje!",
            "ar" to "اكتمل تسجيل المغادرة وتسوية الفاتورة. رحلة سعيدة!",
            "ja" to "チェックアウトとご精算が完了しました。良い旅を！",
            "sw" to "Kuondoka kwako na malipo yamekamilika. Safari njema!"
        )
    )
}
