package com.makmirza.addon.data

data class SurahInfo(
    val number: Int,
    val nameAr: String,
    val nameEn: String,
    val ayahCount: Int,
    val startPage: Int
)

data class QiraahRiwayah(
    val id: String,
    val qiraahAr: String,
    val riwayahAr: String,
    val labelEn: String
) {
    fun display(isArabic: Boolean): String = if (isArabic) riwayahAr else labelEn
}

object QuranCatalog {
    const val TOTAL_PAGES = 604

    val QIRAAT_LIST: List<QiraahRiwayah> = listOf(
        // 1. Asim (Default: Hafs 'an Asim)
        QiraahRiwayah("hafs_asim", "عاصم الكوفي", "حفص عن عاصم", "Hafs 'an Asim (Default)"),
        QiraahRiwayah("shubah_asim", "عاصم الكوفي", "شعبة عن عاصم", "Shu'bah 'an Asim"),
        // 2. Nafi'
        QiraahRiwayah("qalun_nafi", "نافع المدني", "قالون عن نافع", "Qalun 'an Nafi'"),
        QiraahRiwayah("warsh_nafi", "نافع المدني", "ورش عن نافع", "Warsh 'an Nafi'"),
        // 3. Ibn Kathir
        QiraahRiwayah("bazzi_ibnkathir", "ابن كثير المكي", "البزي عن ابن كثير", "Al-Bazzi 'an Ibn Kathir"),
        QiraahRiwayah("qunbul_ibnkathir", "ابن كثير المكي", "قنبل عن ابن كثير", "Qunbul 'an Ibn Kathir"),
        // 4. Abu Amr
        QiraahRiwayah("duri_abuamr", "أبو عمرو البصري", "الدوري عن أبي عمرو", "Ad-Duri 'an Abi Amr"),
        QiraahRiwayah("susi_abuamr", "أبو عمرو البصري", "السوسي عن أبي عمرو", "As-Susi 'an Abi Amr"),
        // 5. Ibn Amir
        QiraahRiwayah("hisham_ibnamir", "ابن عامر الشامي", "هشام عن ابن عامر", "Hisham 'an Ibn Amir"),
        QiraahRiwayah("ibndhakwan_ibnamir", "ابن عامر الشامي", "ابن ذكوان عن ابن عامر", "Ibn Dhakwan 'an Ibn Amir"),
        // 6. Hamzah
        QiraahRiwayah("khalaf_hamzah", "حمزة الكوفي", "خلف عن حمزة", "Khalaf 'an Hamzah"),
        QiraahRiwayah("khallad_hamzah", "حمزة الكوفي", "خلاد عن حمزة", "Khallad 'an Hamzah"),
        // 7. Al-Kisa'i
        QiraahRiwayah("abuharith_kisai", "الكسائي الكوفي", "أبو الحارث عن الكسائي", "Abu al-Harith 'an al-Kisa'i"),
        QiraahRiwayah("duri_kisai", "الكسائي الكوفي", "الدوري عن الكسائي", "Ad-Duri 'an al-Kisa'i"),
        // 8. Abu Ja'far
        QiraahRiwayah("ibnwardan_abujafar", "أبو جعفر المدني", "ابن وردان عن أبي جعفر", "Ibn Wardan 'an Abi Ja'far"),
        QiraahRiwayah("ibnjammaz_abujafar", "أبو جعفر المدني", "ابن جماز عن أبي جعفر", "Ibn Jammaz 'an Abi Ja'far"),
        // 9. Ya'qub
        QiraahRiwayah("ruways_yaqub", "يعقوب الحضرمي", "رويس عن يعقوب", "Ruways 'an Ya'qub"),
        QiraahRiwayah("rawh_yaqub", "يعقوب الحضرمي", "روح عن يعقوب", "Rawh 'an Ya'qub"),
        // 10. Khalaf al-Ashir
        QiraahRiwayah("ishaq_khalaf10", "خلف العاشر", "إسحاق عن خلف العاشر", "Ishaq 'an Khalaf al-Ashir"),
        QiraahRiwayah("idris_khalaf10", "خلف العاشر", "إدريس عن خلف العاشر", "Idris 'an Khalaf al-Ashir")
    )

    fun qiraahById(id: String): QiraahRiwayah =
        QIRAAT_LIST.firstOrNull { it.id == id } ?: QIRAAT_LIST.first()

    val SURAHS: List<SurahInfo> = listOf(
        SurahInfo(1, "الفاتحة", "Al-Fatihah", 7, 1),
        SurahInfo(2, "البقرة", "Al-Baqarah", 286, 2),
        SurahInfo(3, "آل عمران", "Aal-E-Imran", 200, 50),
        SurahInfo(4, "النساء", "An-Nisa", 176, 77),
        SurahInfo(5, "المائدة", "Al-Ma'idah", 120, 106),
        SurahInfo(6, "الأنعام", "Al-An'am", 165, 128),
        SurahInfo(7, "الأعراف", "Al-A'raf", 206, 151),
        SurahInfo(8, "الأنفال", "Al-Anfal", 75, 177),
        SurahInfo(9, "التوبة", "At-Tawbah", 129, 187),
        SurahInfo(10, "يونس", "Yunus", 109, 208),
        SurahInfo(11, "هود", "Hud", 123, 221),
        SurahInfo(12, "يوسف", "Yusuf", 111, 235),
        SurahInfo(13, "الرعد", "Ar-Ra'd", 43, 249),
        SurahInfo(14, "إبراهيم", "Ibrahim", 52, 255),
        SurahInfo(15, "الحجر", "Al-Hijr", 99, 262),
        SurahInfo(16, "النحل", "An-Nahl", 128, 267),
        SurahInfo(17, "الإسراء", "Al-Isra", 111, 282),
        SurahInfo(18, "الكهف", "Al-Kahf", 110, 293),
        SurahInfo(19, "مريم", "Maryam", 98, 305),
        SurahInfo(20, "طه", "Ta-Ha", 135, 312),
        SurahInfo(21, "الأنبياء", "Al-Anbiya", 112, 322),
        SurahInfo(22, "الحج", "Al-Hajj", 78, 332),
        SurahInfo(23, "المؤمنون", "Al-Mu'minun", 118, 342),
        SurahInfo(24, "النور", "An-Nur", 64, 350),
        SurahInfo(25, "الفرقان", "Al-Furqan", 77, 359),
        SurahInfo(26, "الشعراء", "Ash-Shu'ara", 227, 367),
        SurahInfo(27, "النمل", "An-Naml", 93, 377),
        SurahInfo(28, "القصص", "Al-Qasas", 88, 385),
        SurahInfo(29, "العنكبوت", "Al-Ankabut", 69, 396),
        SurahInfo(30, "الروم", "Ar-Rum", 60, 404),
        SurahInfo(31, "لقمان", "Luqman", 34, 411),
        SurahInfo(32, "السجدة", "As-Sajdah", 30, 415),
        SurahInfo(33, "الأحزاب", "Al-Ahzab", 73, 418),
        SurahInfo(34, "سبأ", "Saba", 54, 428),
        SurahInfo(35, "فاطر", "Fatir", 45, 434),
        SurahInfo(36, "يس", "Ya-Sin", 83, 440),
        SurahInfo(37, "الصافات", "As-Saffat", 182, 446),
        SurahInfo(38, "ص", "Sad", 88, 453),
        SurahInfo(39, "الزمر", "Az-Zumar", 75, 458),
        SurahInfo(40, "غافر", "Ghafir", 85, 467),
        SurahInfo(41, "فصلت", "Fussilat", 54, 477),
        SurahInfo(42, "الشورى", "Ash-Shura", 53, 483),
        SurahInfo(43, "الزخرف", "Az-Zukhruf", 89, 489),
        SurahInfo(44, "الدخان", "Ad-Dukhan", 59, 496),
        SurahInfo(45, "الجاثية", "Al-Jathiyah", 37, 499),
        SurahInfo(46, "الأحقاف", "Al-Ahqaf", 35, 502),
        SurahInfo(47, "محمد", "Muhammad", 38, 507),
        SurahInfo(48, "الفتح", "Al-Fath", 29, 511),
        SurahInfo(49, "الحجرات", "Al-Hujurat", 18, 515),
        SurahInfo(50, "ق", "Qaf", 45, 518),
        SurahInfo(51, "الذاريات", "Adh-Dhariyat", 60, 520),
        SurahInfo(52, "الطور", "At-Tur", 49, 523),
        SurahInfo(53, "النجم", "An-Najm", 62, 526),
        SurahInfo(54, "القمر", "Al-Qamar", 55, 528),
        SurahInfo(55, "الرحمن", "Ar-Rahman", 78, 531),
        SurahInfo(56, "الواقعة", "Al-Waqi'ah", 96, 534),
        SurahInfo(57, "الحديد", "Al-Hadid", 29, 537),
        SurahInfo(58, "المجادلة", "Al-Mujadila", 22, 542),
        SurahInfo(59, "الحشر", "Al-Hashr", 24, 545),
        SurahInfo(60, "الممتحنة", "Al-Mumtahanah", 13, 549),
        SurahInfo(61, "الصف", "As-Saff", 14, 551),
        SurahInfo(62, "الجمعة", "Al-Jumu'ah", 11, 553),
        SurahInfo(63, "المنافقون", "Al-Munafiqun", 11, 554),
        SurahInfo(64, "التغابن", "At-Taghabun", 18, 556),
        SurahInfo(65, "الطلاق", "At-Talaq", 12, 558),
        SurahInfo(66, "التحريم", "At-Tahrim", 12, 560),
        SurahInfo(67, "الملك", "Al-Mulk", 30, 562),
        SurahInfo(68, "القلم", "Al-Qalam", 52, 564),
        SurahInfo(69, "الحاقة", "Al-Haqqah", 52, 566),
        SurahInfo(70, "المعارج", "Al-Ma'arij", 44, 568),
        SurahInfo(71, "نوح", "Nuh", 28, 570),
        SurahInfo(72, "الجن", "Al-Jinn", 28, 572),
        SurahInfo(73, "المزمل", "Al-Muzzammil", 20, 574),
        SurahInfo(74, "المدثر", "Al-Muddaththir", 56, 575),
        SurahInfo(75, "القيامة", "Al-Qiyamah", 40, 577),
        SurahInfo(76, "الإنسان", "Al-Insan", 31, 578),
        SurahInfo(77, "المرسلات", "Al-Mursalat", 50, 580),
        SurahInfo(78, "النبأ", "An-Naba", 40, 582),
        SurahInfo(79, "النازعات", "An-Nazi'at", 46, 583),
        SurahInfo(80, "عبس", "Abasa", 42, 585),
        SurahInfo(81, "التكوير", "At-Takwir", 29, 586),
        SurahInfo(82, "الانفطار", "Al-Infitar", 19, 587),
        SurahInfo(83, "المطففين", "Al-Mutaffifin", 36, 587),
        SurahInfo(84, "الانشقاق", "Al-Inshiqaq", 25, 589),
        SurahInfo(85, "البروج", "Al-Buruj", 22, 590),
        SurahInfo(86, "الطارق", "At-Tariq", 17, 591),
        SurahInfo(87, "الأعلى", "Al-A'la", 19, 591),
        SurahInfo(88, "الغاشية", "Al-Ghashiyah", 26, 592),
        SurahInfo(89, "الفجر", "Al-Fajr", 30, 593),
        SurahInfo(90, "البلد", "Al-Balad", 20, 594),
        SurahInfo(91, "الشمس", "Ash-Shams", 15, 595),
        SurahInfo(92, "الليل", "Al-Layl", 21, 595),
        SurahInfo(93, "الضحى", "Ad-Duha", 11, 596),
        SurahInfo(94, "الشرح", "Ash-Sharh", 8, 596),
        SurahInfo(95, "التين", "At-Tin", 8, 597),
        SurahInfo(96, "العلق", "Al-Alaq", 19, 597),
        SurahInfo(97, "القدر", "Al-Qadr", 5, 598),
        SurahInfo(98, "البينة", "Al-Bayyinah", 8, 598),
        SurahInfo(99, "الزلزلة", "Az-Zalzalah", 8, 599),
        SurahInfo(100, "العاديات", "Al-Adiyat", 11, 599),
        SurahInfo(101, "القارعة", "Al-Qari'ah", 11, 600),
        SurahInfo(102, "التكاثر", "At-Takathur", 8, 600),
        SurahInfo(103, "العصر", "Al-Asr", 3, 601),
        SurahInfo(104, "الهمزة", "Al-Humazah", 9, 601),
        SurahInfo(105, "الفيل", "Al-Fil", 5, 601),
        SurahInfo(106, "قريش", "Quraysh", 4, 602),
        SurahInfo(107, "الماعون", "Al-Ma'un", 7, 602),
        SurahInfo(108, "الكوثر", "Al-Kawthar", 3, 602),
        SurahInfo(109, "الكافرون", "Al-Kafirun", 6, 603),
        SurahInfo(110, "النصر", "An-Nasr", 3, 603),
        SurahInfo(111, "المسد", "Al-Masad", 5, 603),
        SurahInfo(112, "الإخلاص", "Al-Ikhlas", 4, 604),
        SurahInfo(113, "الفلق", "Al-Falaq", 5, 604),
        SurahInfo(114, "الناس", "An-Nas", 6, 604)
    )

    fun surah(num: Int): SurahInfo = SURAHS[(num - 1).coerceIn(0, SURAHS.lastIndex)]

    fun estimatePage(surahNum: Int, ayahNum: Int): Int {
        val s = surah(surahNum)
        val nextStart = if (s.number < 114) surah(s.number + 1).startPage else TOTAL_PAGES
        val span = (nextStart - s.startPage).coerceAtLeast(0)
        val frac = ((ayahNum - 1).coerceAtLeast(0).toFloat() / s.ayahCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        return (s.startPage + (span * frac).toInt()).coerceIn(1, TOTAL_PAGES)
    }

    fun surahAyahForPage(page: Int): Pair<Int, Int> {
        val p = page.coerceIn(1, TOTAL_PAGES)
        val s = SURAHS.lastOrNull { it.startPage <= p } ?: SURAHS.first()
        val nextStart = if (s.number < 114) surah(s.number + 1).startPage else TOTAL_PAGES + 1
        val span = (nextStart - s.startPage).coerceAtLeast(1)
        val frac = ((p - s.startPage).toFloat() / span.toFloat()).coerceIn(0f, 0.99f)
        val ayah = (1 + (frac * s.ayahCount).toInt()).coerceIn(1, s.ayahCount)
        return s.number to ayah
    }

    fun juzForPage(page: Int): Int = (((page.coerceIn(1, TOTAL_PAGES) - 1) / 20) + 1).coerceIn(1, 30)

    fun estimateRangePages(fromSurah: Int, fromAyah: Int, toSurah: Int, toAyah: Int): Float {
        val p1 = estimatePage(fromSurah, fromAyah)
        val p2 = estimatePage(toSurah, toAyah)
        if (p2 > p1) return (p2 - p1 + 1).toFloat()
        val s = surah(fromSurah)
        val ayahs = (toAyah - fromAyah + 1).coerceAtLeast(1)
        return (ayahs.toFloat() / 15f).coerceIn(0.25f, 2f)
    }
}
