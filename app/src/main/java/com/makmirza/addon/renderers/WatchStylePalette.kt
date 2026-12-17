package com.makmirza.addon.renderers

enum class WatchBezelStyle(
    val id: Int,
    val nameEn: String,
    val nameAr: String,
    val sweepColors: IntArray,
    val previewColor: Long
) {
    SILVER(
        id = 0,
        nameEn = "Brushed Steel",
        nameAr = "فولاذ فضي",
        sweepColors = intArrayOf(
            0xFF525E70.toInt(), 0xFFE5EAF2.toInt(), 0xFF3A4454.toInt(),
            0xFFD8E0EC.toInt(), 0xFF2E3746.toInt(), 0xFFC7D1DF.toInt(),
            0xFF525E70.toInt()
        ),
        previewColor = 0xFFCBD5E1
    ),
    YELLOW_GOLD(
        id = 1,
        nameEn = "18K Gold",
        nameAr = "ذهب ١٨ قيراط",
        sweepColors = intArrayOf(
            0xFF8A691E.toInt(), 0xFFFFE58F.toInt(), 0xFF6B4E12.toInt(),
            0xFFEBC55C.toInt(), 0xFF5C420E.toInt(), 0xFFF5D87A.toInt(),
            0xFF8A691E.toInt()
        ),
        previewColor = 0xFFD4AF37
    ),
    ROSE_GOLD(
        id = 2,
        nameEn = "Everose Gold",
        nameAr = "ذهب وردي",
        sweepColors = intArrayOf(
            0xFF8C5343.toInt(), 0xFFF7C9B6.toInt(), 0xFF6B3A2E.toInt(),
            0xFFE6A78E.toInt(), 0xFF592E24.toInt(), 0xFFF2BEAA.toInt(),
            0xFF8C5343.toInt()
        ),
        previewColor = 0xFFE0A088
    ),
    BLACK_TITANIUM(
        id = 3,
        nameEn = "Black Titanium",
        nameAr = "تيتانيوم أسود",
        sweepColors = intArrayOf(
            0xFF1E2430.toInt(), 0xFF556072.toInt(), 0xFF141820.toInt(),
            0xFF434C5C.toInt(), 0xFF10141C.toInt(), 0xFF4B5566.toInt(),
            0xFF1E2430.toInt()
        ),
        previewColor = 0xFF334155
    );

    companion object {
        fun fromId(id: Int): WatchBezelStyle = entries.firstOrNull { it.id == id } ?: SILVER
    }
}

enum class WatchDialStyle(
    val id: Int,
    val nameEn: String,
    val nameAr: String,
    val centerColor: Int,
    val midColor: Int,
    val edgeColor: Int,
    val isLightDial: Boolean,
    val previewColor: Long
) {
    OBSIDIAN(
        id = 0,
        nameEn = "Obsidian",
        nameAr = "أسود ملكي",
        centerColor = 0xFF161D2C.toInt(),
        midColor = 0xFF0C111C.toInt(),
        edgeColor = 0xFF05080F.toInt(),
        isLightDial = false,
        previewColor = 0xFF0E1422
    ),
    ROYAL_NAVY(
        id = 1,
        nameEn = "Royal Navy",
        nameAr = "أزرق ملكي",
        centerColor = 0xFF163567.toInt(),
        midColor = 0xFF0D2144.toInt(),
        edgeColor = 0xFF061126.toInt(),
        isLightDial = false,
        previewColor = 0xFF132E5C
    ),
    EMERALD(
        id = 2,
        nameEn = "Emerald",
        nameAr = "أخضر زمردي",
        centerColor = 0xFF114B3A.toInt(),
        midColor = 0xFF0A3227.toInt(),
        edgeColor = 0xFF041A14.toInt(),
        isLightDial = false,
        previewColor = 0xFF0F4434
    ),
    CHAMPAGNE_IVORY(
        id = 3,
        nameEn = "Ivory Classic",
        nameAr = "عاجي كلاسيكي",
        centerColor = 0xFFF7F1E1.toInt(),
        midColor = 0xFFEBE0C7.toInt(),
        edgeColor = 0xFFD5C5A3.toInt(),
        isLightDial = true,
        previewColor = 0xFFEDE2CA
    ),
    SMOKED_BURGUNDY(
        id = 4,
        nameEn = "Burgundy",
        nameAr = "عنابي فاخر",
        centerColor = 0xFF4F1725.toInt(),
        midColor = 0xFF330D17.toInt(),
        edgeColor = 0xFF1B060B.toInt(),
        isLightDial = false,
        previewColor = 0xFF471421
    );

    val primaryTextColor: Int get() = if (isLightDial) 0xFF1E293B.toInt() else 0xFFF8FAFC.toInt()
    val accentTextColor: Int get() = if (isLightDial) 0xFF8A6218.toInt() else 0xFFFFE082.toInt()
    val majorTickColor: Int get() = if (isLightDial) 0xFF1E293B.toInt() else 0xFFE2E8F0.toInt()
    val minorTickColor: Int get() = if (isLightDial) 0x88475569.toInt() else 0x6694A3B8.toInt()
    val dateBoxBgColor: Int get() = if (isLightDial) 0xFF1E293B.toInt() else 0xCC060912.toInt()
    val dateBoxBorderColor: Int get() = if (isLightDial) 0xFFB88A2C.toInt() else 0xAAD4AF37.toInt()
    val dateBoxTextColor: Int get() = 0xFFFFFFFF.toInt()
    val handFillColor: Int get() = if (isLightDial) 0xFF18202C.toInt() else 0xFFF8FAFC.toInt()

    companion object {
        fun fromId(id: Int): WatchDialStyle = entries.firstOrNull { it.id == id } ?: OBSIDIAN
    }
}
