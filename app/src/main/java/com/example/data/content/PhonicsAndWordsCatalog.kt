package com.example.data.content

import com.example.data.model.AgeTier

data class PhonicsLetterItem(
    val letter: Char,
    val phonemeDisplay: String,
    val spokenPhoneme: String,
    val exampleWord: String,
    val emoji: String,
    val chimeFreqHz: Float
) {
    val upper: String get() = letter.uppercaseChar().toString()
    val lower: String get() = letter.lowercaseChar().toString()
}

enum class WordCategory(val title: String, val emoji: String) {
    ANIMALS("Animals", "🐾"),
    NATURE("Nature", "🌤️"),
    EVERYDAY("Everyday", "🎒"),
    BLENDS("Star Blends", "🌟")
}

data class WordLesson(
    val id: String,
    val word: String,
    val emoji: String,
    val category: WordCategory,
    val minAgeTier: AgeTier,
    val letterPhonemes: List<String>,
    val spokenHint: String
)

object PhonicsAndWordsCatalog {

    private val pentatonicScale = listOf(
        523.25f, 587.33f, 659.25f, 783.99f, 880.00f,
        1046.50f, 1174.66f, 1318.51f, 1567.98f, 1760.00f
    )

    val PHONICS_LETTERS: List<PhonicsLetterItem> = listOf(
        PhonicsLetterItem('A', "/a/", "ah", "Apple", "🍎", pentatonicScale[0]),
        PhonicsLetterItem('B', "/b/", "buh", "Ball", "⚽", pentatonicScale[1]),
        PhonicsLetterItem('C', "/k/", "kuh", "Cat", "🐱", pentatonicScale[2]),
        PhonicsLetterItem('D', "/d/", "duh", "Dog", "🐶", pentatonicScale[3]),
        PhonicsLetterItem('E', "/e/", "eh", "Elephant", "🐘", pentatonicScale[4]),
        PhonicsLetterItem('F', "/f/", "fff", "Fish", "🐟", pentatonicScale[5]),
        PhonicsLetterItem('G', "/g/", "guh", "Grapes", "🍇", pentatonicScale[6]),
        PhonicsLetterItem('H', "/h/", "huh", "Hat", "🎩", pentatonicScale[7]),
        PhonicsLetterItem('I', "/i/", "ih", "Igloo", "🧊", pentatonicScale[8]),
        PhonicsLetterItem('J', "/j/", "juh", "Jam", "🍓", pentatonicScale[9]),
        PhonicsLetterItem('K', "/k/", "kuh", "Kite", "🪁", pentatonicScale[0]),
        PhonicsLetterItem('L', "/l/", "lll", "Lion", "🦁", pentatonicScale[1]),
        PhonicsLetterItem('M', "/m/", "mmm", "Monkey", "🐵", pentatonicScale[2]),
        PhonicsLetterItem('N', "/n/", "nnn", "Nest", "🪹", pentatonicScale[3]),
        PhonicsLetterItem('O', "/o/", "aw", "Octopus", "🐙", pentatonicScale[4]),
        PhonicsLetterItem('P', "/p/", "puh", "Panda", "🐼", pentatonicScale[5]),
        PhonicsLetterItem('Q', "/kw/", "kwuh", "Queen", "👑", pentatonicScale[6]),
        PhonicsLetterItem('R', "/r/", "rrr", "Rocket", "🚀", pentatonicScale[7]),
        PhonicsLetterItem('S', "/s/", "sss", "Sun", "☀️", pentatonicScale[8]),
        PhonicsLetterItem('T', "/t/", "tuh", "Tiger", "🐯", pentatonicScale[9]),
        PhonicsLetterItem('U', "/u/", "uh", "Umbrella", "☂️", pentatonicScale[0]),
        PhonicsLetterItem('V', "/v/", "vvv", "Van", "🚐", pentatonicScale[1]),
        PhonicsLetterItem('W', "/w/", "wuh", "Whale", "🐳", pentatonicScale[2]),
        PhonicsLetterItem('X', "/ks/", "ks", "Fox", "🦊", pentatonicScale[3]),
        PhonicsLetterItem('Y', "/y/", "yuh", "Yo-yo", "🪀", pentatonicScale[4]),
        PhonicsLetterItem('Z', "/z/", "zzz", "Zebra", "🦓", pentatonicScale[5])
    )

    private val phonicsByChar: Map<Char, PhonicsLetterItem> =
        PHONICS_LETTERS.associateBy { it.letter.uppercaseChar() }

    fun findPhonics(ch: Char): PhonicsLetterItem? = phonicsByChar[ch.uppercaseChar()]

    val WORD_LESSONS: List<WordLesson> = listOf(
        // Animals (Starter Ages 3-5)
        WordLesson("word_cat", "CAT", "🐱", WordCategory.ANIMALS, AgeTier.PRESCHOOL_3_5, listOf("kuh", "ah", "tuh"), "A cuddly kitten says meow!"),
        WordLesson("word_dog", "DOG", "🐶", WordCategory.ANIMALS, AgeTier.PRESCHOOL_3_5, listOf("duh", "aw", "guh"), "A playful puppy wags its tail!"),
        WordLesson("word_pig", "PIG", "🐷", WordCategory.ANIMALS, AgeTier.PRESCHOOL_3_5, listOf("puh", "ih", "guh"), "A pink piggy says oink!"),
        WordLesson("word_fox", "FOX", "🦊", WordCategory.ANIMALS, AgeTier.PRESCHOOL_3_5, listOf("fff", "aw", "ks"), "A clever orange fox!"),
        WordLesson("word_bee", "BEE", "🐝", WordCategory.ANIMALS, AgeTier.PRESCHOOL_3_5, listOf("buh", "ee", "ee"), "A busy buzzing honey bee!"),
        WordLesson("word_owl", "OWL", "🦉", WordCategory.ANIMALS, AgeTier.KINDERGARTEN_5_7, listOf("ow", "wuh", "lll"), "A wise night owl says hoo!"),

        // Nature (Starter Ages 3-5 + 5-7)
        WordLesson("word_sun", "SUN", "☀️", WordCategory.NATURE, AgeTier.PRESCHOOL_3_5, listOf("sss", "uh", "nnn"), "Bright and warm in the sky!"),
        WordLesson("word_sky", "SKY", "☁️", WordCategory.NATURE, AgeTier.PRESCHOOL_3_5, listOf("sss", "kuh", "eye"), "High above with fluffy clouds!"),
        WordLesson("word_bug", "BUG", "🐞", WordCategory.NATURE, AgeTier.PRESCHOOL_3_5, listOf("buh", "uh", "guh"), "A tiny spotted ladybug!"),
        WordLesson("word_mud", "MUD", "🪴", WordCategory.NATURE, AgeTier.PRESCHOOL_3_5, listOf("mmm", "uh", "duh"), "Squishy garden soil!"),
        WordLesson("word_dew", "DEW", "💧", WordCategory.NATURE, AgeTier.KINDERGARTEN_5_7, listOf("duh", "oo", "wuh"), "Sparkling morning water drops!"),
        WordLesson("word_log", "LOG", "🪵", WordCategory.NATURE, AgeTier.KINDERGARTEN_5_7, listOf("lll", "aw", "guh"), "A wooden tree trunk in the forest!"),

        // Everyday (Starter Ages 3-5 + 5-7)
        WordLesson("word_bus", "BUS", "🚌", WordCategory.EVERYDAY, AgeTier.PRESCHOOL_3_5, listOf("buh", "uh", "sss"), "Big yellow wheels on the road!"),
        WordLesson("word_hat", "HAT", "🎩", WordCategory.EVERYDAY, AgeTier.PRESCHOOL_3_5, listOf("huh", "ah", "tuh"), "Wear it right on your head!"),
        WordLesson("word_cup", "CUP", "🥤", WordCategory.EVERYDAY, AgeTier.PRESCHOOL_3_5, listOf("kuh", "uh", "puh"), "Take a yummy sip!"),
        WordLesson("word_bed", "BED", "🛏️", WordCategory.EVERYDAY, AgeTier.PRESCHOOL_3_5, listOf("buh", "eh", "duh"), "Cozy place for sweet dreams!"),
        WordLesson("word_car", "CAR", "🚗", WordCategory.EVERYDAY, AgeTier.KINDERGARTEN_5_7, listOf("kuh", "ar", "rrr"), "Zoom zoom down the street!"),
        WordLesson("word_pen", "PEN", "🖊️", WordCategory.EVERYDAY, AgeTier.KINDERGARTEN_5_7, listOf("puh", "eh", "nnn"), "Great for writing stories!"),

        // Star Blends (4-letter early reader words for Ages 5-7)
        WordLesson("word_star", "STAR", "⭐", WordCategory.BLENDS, AgeTier.KINDERGARTEN_5_7, listOf("sss", "tuh", "ar", "rrr"), "Twinkling bright in space!"),
        WordLesson("word_frog", "FROG", "🐸", WordCategory.BLENDS, AgeTier.KINDERGARTEN_5_7, listOf("fff", "rrr", "aw", "guh"), "Hops on green lily pads!"),
        WordLesson("word_ship", "SHIP", "🚢", WordCategory.BLENDS, AgeTier.KINDERGARTEN_5_7, listOf("shh", "shh", "ih", "puh"), "Sails across the blue ocean!"),
        WordLesson("word_tree", "TREE", "🌳", WordCategory.BLENDS, AgeTier.KINDERGARTEN_5_7, listOf("tuh", "rrr", "ee", "ee"), "Tall branches and green leaves!"),
        WordLesson("word_cake", "CAKE", "🎂", WordCategory.BLENDS, AgeTier.KINDERGARTEN_5_7, listOf("kuh", "ay", "kuh", "silent e"), "Sweet birthday celebration treat!"),
        WordLesson("word_fish", "FISH", "🐟", WordCategory.BLENDS, AgeTier.KINDERGARTEN_5_7, listOf("fff", "ih", "shh", "shh"), "Swims splashy in the sea!")
    )

    fun findWordById(id: String): WordLesson? = WORD_LESSONS.firstOrNull { it.id == id }

    fun wordsForAgeTier(tier: AgeTier, category: WordCategory? = null): List<WordLesson> {
        val base = if (category != null) WORD_LESSONS.filter { it.category == category } else WORD_LESSONS
        return if (tier == AgeTier.PRESCHOOL_3_5) {
            base.filter { it.minAgeTier == AgeTier.PRESCHOOL_3_5 }
        } else {
            base
        }
    }
}
