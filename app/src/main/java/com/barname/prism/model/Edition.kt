package com.barname.prism.model

import com.barname.prism.BuildConfig

// The language is fixed per installed edition, independent of system locale.
// Keep the original model names stable for saved patches and chord arithmetic.
val persian = BuildConfig.PERSIAN
fun words(english: String, farsi: String) = if (persian) farsi else english

fun digits(value: String): String = if (!persian) value else buildString {
    for (ch in value) append(when (ch) {
        in '0'..'9' -> '۰' + (ch - '0')
        '.' -> '٫'
        '%' -> '٪'
        else -> ch
    })
}

private val pitches = listOf("دو", "دو♯", "ر", "می♭", "می", "فا", "فا♯", "سل", "لا♭", "لا", "سی♭", "سی")

fun pitch(midi: Int, octave: Boolean = false): String {
    if (!persian) return if (octave) Notes.fullName(midi) else Notes.name(midi)
    val name = pitches[Notes.pitchClass(midi)]
    return if (octave) "$name ${digits((Math.floorDiv(midi, 12) - 1).toString())}" else name
}

fun harmony(label: String): String {
    if (!persian) return label
    val rootLength = if (label.getOrNull(1) == '♯' || label.getOrNull(1) == '♭') 2 else 1
    val index = Notes.names.indexOf(label.take(rootLength))
    val suffix = label.drop(Notes.names[index].length)
        .replace("maj", " بزرگ ").replace("dim", " کاسته ").replace("aug", " افزوده ")
        .replace("sus", " آویخته ").replace("add", " افزوده ").replace("m", " کوچک ")
    return digits((pitches[index] + " " + suffix.trim()).trim())
}

private val soundNames = mapOf(
    "Horizon" to "کرانه", "Starlight bells" to "زنگ ستاره‌ها", "Titan brass" to "شیپور کوهستان",
    "Ether choir" to "همسرایی آسمان", "Glass harp" to "چنگ شیشه‌ای", "Cathedral" to "نیایشگاه",
    "Deep pulse" to "تپش ژرف", "Suitcase keys" to "شستی‌های سفر", "Smoky vibes" to "لرزش دود",
    "Club organ" to "نوای شبانه", "Hollow-body" to "کاسهٔ چوبی", "Muted horn" to "شیپور خفته",
    "Lo-fi keys" to "شستی‌های کهنه", "Velvet voices" to "آوای نرم", "Upright bass" to "زه بم",
    "Rosewood marimba" to "چوب گل‌سرخ", "Glass choir" to "همسرایی شیشه‌ای", "Neon lead" to "پرتو درخشان",
    "Velvet pad" to "پردهٔ نرم", "Night bass" to "بم شب", "Rain pluck" to "مضراب باران",
    "Aurora" to "شفق", "Hollow square" to "چهارگوش تهی", "Moon sine" to "موج ماه",
    "Silk tide" to "خیزاب ابریشم", "Amber felt" to "نمد کهربایی", "Silver rain" to "باران سیمین",
    "Lanterns" to "چراغان", "Porcelain" to "چینی", "Night garden" to "باغ شب",
)
val Preset.title get() = if (persian) soundNames.getValue(name) else name

val Category.title get() = words(label, when (this) {
    Category.Cinematic -> "داستانی"
    Category.Jazz -> "بداهه"
    Category.Synth -> "ساختگی"
    Category.Nocturne -> "شبانه"
})

private val scales = listOf("بزرگ", "کوچک", "کوچک با ششم بالا", "بزرگ با چهارم بالا",
    "بزرگ با هفتم پایین", "کوچک با هفتم بالا", "پنج‌صدایی بزرگ", "پنج‌صدایی کوچک",
    "آبی شش‌صدایی", "پنج‌صدایی خاوری", "تمام‌پرده", "نیم‌پرده")
private val shortScales = listOf("بزرگ", "کوچک", "ششم بالا", "چهارم بالا", "هفتم پایین", "هفتم بالا",
    "پنج‌تاییِ بزرگ", "پنج‌تاییِ کوچک", "شش‌صدایی", "خاوری", "تمام‌پرده", "نیم‌پرده")
fun Scale.title(short: Boolean = false) = if (persian) {
    (if (short) shortScales else scales)[Scales.all.indexOf(this)]
} else if (short) shortName.lowercase() else name

fun ChordMode.title(compact: Boolean = false) = words(if (compact) short else label, when (this) {
    ChordMode.Off -> if (compact) "تکی" else "تک‌صدا"
    ChordMode.Triad -> "سه‌تایی"
    ChordMode.Seventh -> "هفتم"
    ChordMode.Ninth -> "نهم"
    ChordMode.Quartal -> "چهارم"
    ChordMode.Power -> "پنجم"
})
val Strum.title get() = words(label, listOf("هم‌زمان", "تند", "آهسته", "چنگ")[ordinal])
val LaneSize.title get() = words(label, listOf("باریک", "میانه", "پهن")[ordinal])

val Engine.title get() = words(label, listOf("موج", "شستی", "زهی", "بادی", "کوبه‌ای", "آواز")[ordinal])
val Engine.description get() = words(blurb, listOf(
    "آمیختن موج‌های هم‌صدا", "شستی‌های برقی", "ارتعاش سیم زخمه‌خورده", "آمیزهٔ لوله‌های بادی",
    "طنین تیغه و زنگ", "همسرایی با واکه‌های گوناگون",
)[ordinal])
val Engine.timbre get() = words(colorLabel, listOf("شکل", "تیزی", "روشنی", "لوله‌ها", "جنس", "واکه")[ordinal])

private val paramNames = listOf(
    "شکل", "گستره", "زیرصدا", "خش‌خش", "برش", "تشدید", "پوش", "بلندی لمس",
    "آغاز", "افت", "پایداری", "رهایی", "لغزش", "سرعت", "لرزش", "هم‌نوا",
    "زمان", "تکرار", "پژواک", "گنجایش", "طنین", "بلندی صدا", "فشار", "افت پوش",
    "ساز", "رنگ", "نوسان", "چرخش", "درخشش", "نوار", "شناوری", "رنگ پژواک",
    "روشنی", "پهنا", "آمیزش",
)
val Param.title get() = if (persian) paramNames[ordinal] else label

private val stops = mapOf(
    "Sine" to "نرم", "Tri" to "سه‌گوش", "Triangle" to "سه‌گوش", "Saw" to "اره‌ای", "Square" to "چهارگوش",
    "Flute" to "نی", "Jazz" to "بداهه", "Gospel" to "آیینی", "Bright" to "روشن", "Full" to "پر",
    "Marimba" to "چوب", "Vibes" to "فلز", "Bell" to "زنگ", "Oo" to "او", "Oh" to "اُ",
    "Ah" to "آ", "Eh" to "اِ", "Ee" to "ای", "Off" to "خاموش",
)

fun reading(value: String): String {
    if (!persian) return value
    if (value.first().isLetter()) return value.split('/').joinToString(" / ") { stops.getValue(it) }
    return digits(value.replace(" kHz", " هزار دور در ثانیه").replace(" Hz", " دور در ثانیه")
        .replace(" ms", " هزارم ثانیه").replace(" s", " ثانیه"))
}
