package com.example.data.content

enum class TrailNodeType {
    CHARACTER,
    WORD,
    NAME_STUDIO,
    PHONICS_QUIZ,
    TREASURE_CHEST
}

data class TrailNode(
    val id: String,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val type: TrailNodeType,
    val targetId: String,
    val bonusStars: Int = 5,
    val bonusTreats: Int = 3
)

data class TrailChapter(
    val id: String,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val nodes: List<TrailNode>
)

object TrailMapCatalog {

    val CHAPTERS: List<TrailChapter> = listOf(
        TrailChapter(
            id = "chapter_1_meadow",
            title = "Chapter 1: Meadow Strokes",
            subtitle = "Warm up little fingers with lines & first letters",
            emoji = "🌿",
            nodes = listOf(
                TrailNode("node_line", "Straight Line", "Trace a smooth line", "📏", TrailNodeType.CHARACTER, "stroke_h_line"),
                TrailNode("node_num1", "Number 1", "Trace & count 1", "1️⃣", TrailNodeType.CHARACTER, "num_1"),
                TrailNode("node_alphaA", "Letter A", "A is for Apple", "🍎", TrailNodeType.CHARACTER, "alpha_A"),
                TrailNode("node_alphaB", "Letter B", "B is for Ball", "⚽", TrailNodeType.CHARACTER, "alpha_B"),
                TrailNode("chest_meadow", "Meadow Chest", "Claim +5 ⭐ & +3 🍪", "🎁", TrailNodeType.TREASURE_CHEST, "chest_meadow", bonusStars = 5, bonusTreats = 3)
            )
        ),
        TrailChapter(
            id = "chapter_2_woods",
            title = "Chapter 2: Letter Woods",
            subtitle = "Master letters & write your very own name!",
            emoji = "🌲",
            nodes = listOf(
                TrailNode("node_alphaC", "Letter C", "C is for Cat", "🐱", TrailNodeType.CHARACTER, "alpha_C"),
                TrailNode("node_alphaM", "Letter M", "M is for Monkey", "🐵", TrailNodeType.CHARACTER, "alpha_M"),
                TrailNode("node_my_name", "Trace My Name", "Write your name!", "✍️", TrailNodeType.NAME_STUDIO, "name_studio"),
                TrailNode("node_alphaS", "Letter S", "S is for Sun", "☀️", TrailNodeType.CHARACTER, "alpha_S"),
                TrailNode("chest_woods", "Woodland Chest", "Claim +6 ⭐ & +3 🍪", "🎁", TrailNodeType.TREASURE_CHEST, "chest_woods", bonusStars = 6, bonusTreats = 3)
            )
        ),
        TrailChapter(
            id = "chapter_3_ridge",
            title = "Chapter 3: Word Ridge",
            subtitle = "Blend 3-letter words like a reading hero!",
            emoji = "⛰️",
            nodes = listOf(
                TrailNode("node_word_cat", "Word: CAT", "Trace & blend C-A-T", "🐱", TrailNodeType.WORD, "word_cat"),
                TrailNode("node_word_sun", "Word: SUN", "Trace & blend S-U-N", "☀️", TrailNodeType.WORD, "word_sun"),
                TrailNode("node_word_dog", "Word: DOG", "Trace & blend D-O-G", "🐶", TrailNodeType.WORD, "word_dog"),
                TrailNode("node_word_bus", "Word: BUS", "Trace & blend B-U-S", "🚌", TrailNodeType.WORD, "word_bus"),
                TrailNode("chest_ridge", "Ridge Chest", "Claim +8 ⭐ & +4 🍪", "🎁", TrailNodeType.TREASURE_CHEST, "chest_ridge", bonusStars = 8, bonusTreats = 4)
            )
        ),
        TrailChapter(
            id = "chapter_4_peak",
            title = "Chapter 4: Phonics Peak",
            subtitle = "Listen, match sounds & earn the Star Crown!",
            emoji = "🏔️",
            nodes = listOf(
                TrailNode("node_phonics_quiz_1", "Sound Quiz", "Match 5 letter sounds", "🎵", TrailNodeType.PHONICS_QUIZ, "quiz"),
                TrailNode("node_word_hat", "Word: HAT", "Trace & blend H-A-T", "🎩", TrailNodeType.WORD, "word_hat"),
                TrailNode("node_alpha_a_lower", "Little a", "Lowercase tracing", "🐜", TrailNodeType.CHARACTER, "alpha_a"),
                TrailNode("node_word_pig", "Word: PIG", "Trace & blend P-I-G", "🐷", TrailNodeType.WORD, "word_pig"),
                TrailNode("chest_peak", "Star Peak Chest", "Claim +10 ⭐ & +5 🍪", "👑", TrailNodeType.TREASURE_CHEST, "chest_peak", bonusStars = 10, bonusTreats = 5)
            )
        )
    )
}
