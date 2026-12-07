package com.example.core.audio

import com.example.data.model.CategoryType
import com.example.data.model.CharacterContent

/**
 * Provides cute, adorable, playful Indian child voice scripts ("Chutki")
 * in both natural Indian English and native Hindi.
 *
 * Crafted with gentle pauses, cheerful excitement, friendly encouragement,
 * and warm Indian cartoon-friend expressions for ages 4–7.
 */
object ChildVoiceExplainer {

    fun getGreetingLine(childName: String, isHindi: Boolean): String {
        val cleanName = childName.trim().ifBlank { if (isHindi) "प्यारे दोस्त" else "little champ" }
        return if (isHindi) {
            "अरे वाह! नमस्ते $cleanName! चलो बच्चों, आज कुछ नया सीखते हैं!"
        } else {
            "Hey $cleanName! Are you ready to learn? Let's learn some new words together!"
        }
    }

    fun explainCharacter(character: CharacterContent, isHindi: Boolean = false): String {
        val display = character.displayValue.trim()
        val example = character.exampleWord.trim()

        if (isHindi) {
            return when {
                character.category == CategoryType.NUMBERS || display.toIntOrNull() != null -> when (display) {
                    "0" -> "अरे वाह! यह है शून्य... ज़ीरो! गोल गोल लड्डू जैसा! चलो साथ मिलकर बनाते हैं!"
                    "1" -> "देखो देखो! यह है नंबर एक! आसमान में चमकता एक सूरज! ऊपर से नीचे आराम से बनाओ!"
                    "2" -> "क्वैक क्वैक! यह है नंबर दो! दो प्यारी बत्तखें! चलो उंगली से सुंदर दो बनाएं!"
                    "3" -> "वाह! यह है नंबर तीन! तीन मीठे कपकेक! गोल घुमाओ, फिर गोल घुमाओ!"
                    "4" -> "अरे वाह! नंबर चार! कार के चार पहिये! चलो साथ मिलकर नंबर चार बनाएं!"
                    "5" -> "हाई फाइव दोस्त! यह है नंबर पाँच! हाथ की पाँच उंगलियाँ! चलो इसे प्यार से बनाएं!"
                    "6" -> "देखो बच्चों! यह है नंबर छह! नीचे आओ और प्यारा गोल बनाओ!"
                    "7" -> "वाह! नंबर सात! इंद्रधनुष के सात सुंदर रंग! चलो सात बनाते हैं!"
                    "8" -> "अरे वाह! नंबर आठ! गोल ऊपर और गोल नीचे! चलो साथ मिलकर आठ बनाएं!"
                    "9" -> "शाबाश! यह है नंबर नौ! नौ रंग-बिरंगे गुब्बारे! चलो सुंदर नौ बनाएं!"
                    else -> "अरे वाह! यह है नंबर $display! चलो साथ मिलकर $display बनाते हैं!"
                }
                character.category == CategoryType.SHAPES -> when (character.id) {
                    "shape_circle" -> "अरे वाह! यह है गोल आकार... सर्कल! गोल गोल रोटी जैसा! चलो साथ मिलकर बनाएं!"
                    "shape_square" -> "देखो! यह है चौकोर... स्क्वायर! इसके चार बराबर किनारे हैं! एक, दो, तीन, चार!"
                    "shape_triangle" -> "वाह! यह है त्रिकोण... ट्रायंगल! समोसे जैसा प्यारा आकार! चलो इसे बनाएं!"
                    "shape_star" -> "टिम टिम तारा! यह है चमकता स्टार! चलो अपनी उंगली से तारा बनाएं!"
                    "shape_heart" -> "कितना प्यारा दिल है! चलो प्यार से हार्ट बनाते हैं!"
                    else -> "अरे वाह! देखो कितना सुंदर आकार है! चलो साथ मिलकर उंगली से बनाएं!"
                }
                else -> "अरे वाह! यह है अक्षर $display! $display से होता है $example! चलो बच्चों, इसे सुंदर बनाएं!"
            }
        }

        // 1. Shapes & Pre-Writing Stroke Patterns (Indian English)
        if (character.category == CategoryType.SHAPES || character.id.startsWith("stroke_") || character.id.startsWith("shape_")) {
            return when (character.id) {
                "stroke_h_line" -> "Hey little champ! Look, a straight sleeping line! Like a happy little train going chuk-chuk... left to right!"
                "stroke_v_line" -> "Wow! A tall standing line! Tall like a big green mango tree! Slide slowly from top to bottom!"
                "stroke_zigzag" -> "Ooh, a zigzag trail! Up and down... up and down! Are you ready to trace it with me?"
                "stroke_wave" -> "Look, an ocean wave! Swish and splash, like a happy little fish swimming! Let's trace together!"
                "shape_circle" -> "Yay! A round circle! Round and round like a yummy laddu! No corners at all!"
                "shape_square" -> "Look, a neat square! Four equal sides like a gift box! One, two, three, four!"
                "shape_triangle" -> "Ooh, a triangle! Three cute corners like a yummy samosa! Let's trace it slowly!"
                "shape_star" -> "Wow! A sparkly star! Twinkle twinkle little star! Let's trace every shiny point!"
                "shape_heart" -> "Aww, a sweet heart! Sending you a big warm hug! Trace gently around the curves!"
                else -> "Hey little champ! Look at this fun shape, $example! Let's trace it together!"
            }
        }

        // 2. Numbers 0-9 (Indian English)
        if (character.category == CategoryType.NUMBERS || display.toIntOrNull() != null) {
            return when (display) {
                "0" -> "Hey little champ! Look, number zero! Round and round like a tasty doughnut! Let's trace zero!"
                "1" -> "Look! Number one! One bright golden sun in the sky! Trace slowly from top to bottom!"
                "2" -> "Quack quack! Number two! Two cute little duckies swimming together! Curve around and slide across!"
                "3" -> "Yay! Number three! Three yummy cupcakes! Curve around once... and curve around again!"
                "4" -> "Beep beep! Number four! Four wheels on a happy red car! Down, across, and straight down!"
                "5" -> "High five, little champ! Number five! Five little fingers waving hello! Let's trace number five!"
                "6" -> "Ooh! Number six! Six tiny ladybugs sitting on a green leaf! Slide down and curl into a round tummy!"
                "7" -> "Wow! Number seven! Seven pretty colours in the rainbow! Slide across and zip right down!"
                "8" -> "Look! Number eight! Eight wiggly arms on a friendly octopus! Let's trace the curvy loops!"
                "9" -> "Yay! Number nine! Nine colourful balloons floating up high! Make a round circle and a line down!"
                else -> "Hey little champ! Look, number $display! Let's count and trace number $display together!"
            }
        }

        // 3. Uppercase Letters (Indian English)
        if (character.category == CategoryType.ALPHABET_UPPER) {
            return when (display.uppercase()) {
                "A" -> "Hey little champ! Big letter A! A is for yummy red apple! Crunch crunch! Let's trace letter A!"
                "B" -> "Look, look! Big letter B! B is for bouncy ball! Boing boing! Down, and two round bumps!"
                "C" -> "Meow meow! Letter C is for cute cuddly cat! Let's trace a big round curve together!"
                "D" -> "Stomp stomp! Big letter D! D is for friendly dinosaur! Straight line down, and a big round tummy!"
                "E" -> "Toot toot! Letter E is for happy baby elephant! Look how cute! Let's trace letter E!"
                "F" -> "Splish splash! Letter F is for little swimming fish! Let's trace letter F slowly!"
                "G" -> "Wow! Letter G is for tall, gentle giraffe! Round we go and step right inside!"
                "H" -> "Gallop gallop! Letter H is for happy horse! Two tall poles and a bridge across!"
                "I" -> "Ooh, so cool! Letter I is for cosy little igloo! Straight line down from top to bottom!"
                "J" -> "Hehe! Letter J is for sweet jellyfish floating in the sea! Down and curl up!"
                "K" -> "Woohoo! Letter K is for colourful kite flying high in the blue sky!"
                "L" -> "Hear him roar! Letter L is for brave little lion! Down and slide right across!"
                "M" -> "Ooh ooh aah aah! Letter M is for playful little monkey! Up, down, up, and down!"
                "N" -> "Chirp chirp! Letter N is for cosy little bird nest! Down, slant, and straight back up!"
                "O" -> "Hoot hoot! Letter O is for wise little owl! Round and round like a big circle!"
                "P" -> "Look! Letter P is for cute little parrot! Straight down and a round little head!"
                "Q" -> "So sparkly! Letter Q is for lovely queen with a golden crown! Round circle and a tiny tail!"
                "R" -> "Hop hop hop! Letter R is for fluffy bunny rabbit! Down, curve, and slide out!"
                "S" -> "Warm and bright! Letter S is for happy smiling sun! Curve gently like a playful snake!"
                "T" -> "Wow! Letter T is for speedy tiger with stripes! Tall line down and a neat hat on top!"
                "U" -> "Pitter patter! Letter U is for rainbow umbrella in the rain! Down, curve, and back up!"
                "V" -> "Vroom vroom! Letter V is for speedy little van! Slant down and slant straight up!"
                "W" -> "Whoosh! Letter W is for friendly whale splashing in the sea! Down, up, down, up!"
                "X" -> "Ting ting ting! Letter X is for musical xylophone! Cross one way, and cross the other!"
                "Y" -> "Spin spin! Letter Y is for super fun yo-yo! Let's trace letter Y together!"
                "Z" -> "Zoom zoom! Letter Z is for happy zebra with stripes! Across, slant down, and across!"
                else -> "Hey little champ! It's letter $display! $display is for $example! Let's trace it together!"
            }
        }

        // 4. Lowercase Letters (Indian English)
        if (character.category == CategoryType.ALPHABET_LOWER) {
            val upper = display.uppercase()
            return when (upper) {
                "A" -> "Yay! Small letter a! a is for tiny busy ant! Around in a circle and straight down!"
                "B" -> "Buzz buzz! Small letter b! b is for busy honeybee! Tall line down and a round belly!"
                "C" -> "Purr purr! Small letter c! c is for sweet cuddly kitten! Just a neat little curve!"
                "D" -> "Woof woof! Small letter d! d is for playful puppy dog! Round tummy first, then a tall line up!"
                else -> "Look, little champ! Small letter $display! $display is for $example! Let's trace it slowly!"
            }
        }

        return "Hey little champ! Look, it's $display! $display is for $example! Let's trace together!"
    }

    fun getPromptText(key: AudioPromptKey, isHindi: Boolean = false): String {
        if (isHindi) {
            return when (key) {
                AudioPromptKey.WATCH_DEMO -> "देखो देखो! चलो पहले मुझे बनाते हुए देखो!"
                AudioPromptKey.NOW_YOUR_TURN -> "अरे वाह! अब तुम्हारी बारी है प्यारे दोस्त!"
                AudioPromptKey.START_TRACING -> "चलो बच्चों, अपनी उंगली से धीरे-धीरे रेखा बनाओ!"
                AudioPromptKey.GREAT_JOB -> "अरे वाह! बहुत अच्छे! शाबाश!"
                AudioPromptKey.SUPERSTAR -> "शाबाश! तुमने बिल्कुल सही जवाब दिया! तुम तो सुपरस्टार हो!"
                AudioPromptKey.TRY_AGAIN -> "कोई बात नहीं प्यारे दोस्त! चलो फिर से कोशिश करते हैं... तुम कर सकते हो!"
                AudioPromptKey.ACTIVITY_COMPLETE -> "अरे वाह! बहुत अच्छे! हमने पूरा कर लिया!"
                AudioPromptKey.COUNT_OBJECTS -> "चलो बच्चों, साथ मिलकर गिनते हैं! एक, दो, तीन!"
                AudioPromptKey.POP_BALLOONS -> "गुब्बारे फोड़ो! फट फट! कितना मज़ा आ रहा है!"
                AudioPromptKey.FIND_OBJECT -> "कहाँ छुपा है? चलो ढूँढते हैं!"
                AudioPromptKey.MATCH_CARDS -> "चलो एक जैसी प्यारी तस्वीरें मिलाएं!"
                AudioPromptKey.FEED_ANIMAL -> "वाह! कितना प्यारा जानवर है! चलो इसे प्यार से खाना खिलाएं!"
                AudioPromptKey.TAP_CORRECT -> "सही वाले पर टैप करो प्यारे दोस्त!"
                AudioPromptKey.GARDEN_WELCOME -> "अरे वाह! हमारे सुंदर बगीचे में स्वागत है! चलो बच्चों, आज कुछ नया सीखते हैं!"
                AudioPromptKey.STICKER_COLLECTION -> "किसी भी स्टिकर को छुओ और उसका नाम सुनो!"
            }
        }

        return when (key) {
            AudioPromptKey.WATCH_DEMO -> "Look, little champ! Watch how I trace it slowly first!"
            AudioPromptKey.NOW_YOUR_TURN -> "Yay! Now it's your turn! Follow the sparkly trail slowly!"
            AudioPromptKey.START_TRACING -> "Put your little finger on the green star and trace with me!"
            AudioPromptKey.GREAT_JOB -> "Wow! That's amazing! Yay! You got it right!"
            AudioPromptKey.SUPERSTAR -> "Yay! You got it right! You are such a clever little champ!"
            AudioPromptKey.TRY_AGAIN -> "It's okay, little friend! Let's try one more time together... you can do it!"
            AudioPromptKey.ACTIVITY_COMPLETE -> "Wow! That's amazing! We finished it together! High five!"
            AudioPromptKey.COUNT_OBJECTS -> "Hey little champ! Let's tap and count together! One... two... three!"
            AudioPromptKey.POP_BALLOONS -> "Pop the colourful balloons! Pop, pop, pop! So much fun!"
            AudioPromptKey.FIND_OBJECT -> "Where is it hiding? Let's find it together, little champ!"
            AudioPromptKey.MATCH_CARDS -> "Let's match the cute pictures! Peek-a-boo, let's find the pair!"
            AudioPromptKey.FEED_ANIMAL -> "Aww, what a cute little animal! Let's feed them yummy treats!"
            AudioPromptKey.TAP_CORRECT -> "Can you find the right one? Give it a happy tap!"
            AudioPromptKey.GARDEN_WELCOME -> "Hey little champ! Welcome to our magical garden! Let's learn and grow flowers together!"
            AudioPromptKey.STICKER_COLLECTION -> "Tap any cute sticker to hear its name! Let's learn some new words!"
        }
    }

    fun getCelebratoryPraise(
        displayValue: String,
        stars: Int = 3,
        exampleWord: String? = null,
        isHindi: Boolean = false
    ): String {
        val cleanVal = displayValue.trim()
        val withExample = if (!exampleWord.isNullOrBlank()) " as in $exampleWord" else ""

        if (isHindi) {
            return if (stars >= 3) {
                if (cleanVal.isNotEmpty()) {
                    listOf(
                        "अरे वाह! बहुत अच्छे! तुमने $cleanVal बिल्कुल सही बनाया! तीन चमकते सितारे!",
                        "शाबाश! तुमने बिल्कुल सही जवाब दिया! $cleanVal बहुत सुंदर बनाया!",
                        "वाह! कमाल कर दिया प्यारे दोस्त! $cleanVal के लिए पूरे तीन सितारे!"
                    ).random()
                } else {
                    listOf(
                        "अरे वाह! बहुत अच्छे! पूरे तीन सितारे मिले!",
                        "शाबाश! तुमने बिल्कुल सही जवाब दिया! बहुत बढ़िया!",
                        "वाह! कमाल कर दिया प्यारे दोस्त!"
                    ).random()
                }
            } else {
                if (cleanVal.isNotEmpty()) {
                    listOf(
                        "शाबाश! तुमने $cleanVal बहुत अच्छा बनाया! चलो फिर से मज़े करते हैं!",
                        "अरे वाह! बहुत बढ़िया कोशिश की $cleanVal बनाने की!"
                    ).random()
                } else {
                    listOf(
                        "अरे वाह! बहुत अच्छे! बहुत बढ़िया कोशिश की!",
                        "शाबाश प्यारे दोस्त! तुम बहुत अच्छा सीख रहे हो!"
                    ).random()
                }
            }
        }

        return if (stars >= 3) {
            if (cleanVal.isNotEmpty()) {
                listOf(
                    "Wow! That's amazing! Three shiny stars for $cleanVal! Yay! You got it right!",
                    "Yay! You got it right! Look how neatly you traced $cleanVal! Shabash, little champ!",
                    "Woohoo! That's amazing! You traced $cleanVal$withExample! High five, friend!",
                    "Hey little champ! You did a super job on $cleanVal! Three golden stars for you!"
                ).random()
            } else {
                listOf(
                    "Wow! That's amazing! Three shiny stars! Yay! You got it right!",
                    "Yay! Fantastic job, little champ! Give me a high five!",
                    "Woohoo! That's amazing! I am so proud of you!"
                ).random()
            }
        } else {
            if (cleanVal.isNotEmpty()) {
                listOf(
                    "Yay! Good try on $cleanVal, little champ! Let's practice again for three shiny stars!",
                    "Well done, friend! You made $cleanVal! You are doing so well!"
                ).random()
            } else {
                "Yay! Good try, little champ! Let's keep learning together!"
            }
        }
    }

    fun getBadgeExplanation(title: String, isUnlocked: Boolean, isHindi: Boolean = false): String {
        if (isHindi) {
            return if (isUnlocked) {
                "अरे वाह! बहुत अच्छे! तुम्हें $title का चमकता बैज मिल गया! शाबाश!"
            } else {
                "अरे देखो! यह खास बैज अभी बंद है! चलो बच्चों, थोड़ा और सीखें और इसे खोलें!"
            }
        }
        return if (isUnlocked) {
            "Wow! That's amazing! You unlocked the $title badge! High five, little champ!"
        } else {
            "Ooh, a shiny mystery badge! Let's keep learning together and unlock it soon!"
        }
    }

    fun getProgressSummaryAudio(totalStars: Int, isHindi: Boolean = false): String {
        return if (isHindi) {
            "अरे वाह! देखो हमारे पास $totalStars चमकते सितारे हैं! तुम बहुत अच्छे से सीख रहे हो!"
        } else {
            "Wow! That's amazing! We have collected $totalStars shiny stars! You are such a clever little champ!"
        }
    }

    fun getGardenWelcomeAudio(isHindi: Boolean = false): String {
        return if (isHindi) {
            "अरे वाह! हमारे प्यारे बगीचे में स्वागत है! हर बार नया सीखने पर यहाँ सुंदर फूल खिलते हैं!"
        } else {
            "Hey little champ! Welcome to our sunny garden! Every time we learn together, pretty flowers bloom!"
        }
    }

    fun getCertificateAudio(childName: String = "champ", isHindi: Boolean = false): String {
        val name = childName.trim().ifBlank { if (isHindi) "प्यारे दोस्त" else "little champ" }
        return if (isHindi) {
            "शाबाश $name! देखो तुम्हारा सुंदर सर्टिफिकेट! तुमने बहुत अच्छे से सीखा! चलो मम्मी-पापा को दिखाएं!"
        } else {
            "Wow, $name! That's amazing! Look at your shiny certificate! Let's show your family!"
        }
    }

    fun getColoringStudioAudio(isHindi: Boolean = false): String {
        return if (isHindi) {
            "अरे वाह! चलो प्यारे-प्यारे रंग भरते हैं! अपना पसंदीदा रंग चुनो और मज़े करो!"
        } else {
            "Hey little champ! Welcome to the colouring studio! Pick your favourite bright colour and let's paint!"
        }
    }

    fun getPetReaction(action: String, isHindi: Boolean = false): String {
        if (isHindi) {
            return when (action.lowercase()) {
                "tickle" -> listOf(
                    "ही ही ही! गुदगुदी हो रही है! वाह! कितना प्यारा जानवर है!",
                    "अरे वाह! पिप को तुम्हारे साथ खेलना बहुत पसंद है!"
                ).random()
                "feed" -> listOf(
                    "यम यम! कितना स्वादिष्ट खाना है! धन्यवाद प्यारे दोस्त!",
                    "अरे वाह! पिप का पेट भर गया! बहुत अच्छे!"
                ).random()
                "dance" -> listOf(
                    "वाह! चलो साथ मिलकर नाचते हैं! कितना मज़ा आ रहा है!",
                    "देखो पिप कितना प्यारा डांस कर रहा है!"
                ).random()
                else -> "वाह! कितना प्यारा जानवर है! पिप तुम्हारा सबसे अच्छा दोस्त है!"
            }
        }
        return when (action.lowercase()) {
            "tickle" -> listOf(
                "Hehe! That tickles my tummy! What a cute little friend!",
                "Giggle giggle! Pip loves playing with you, little champ!"
            ).random()
            "feed" -> listOf(
                "Yum yum! Thank you for the tasty treat, little champ!",
                "Mmm, so delicious! Pip is so happy!"
            ).random()
            "dance" -> listOf(
                "Yay! Let's dance together! Wiggle wiggle!",
                "Wow! Look at Pip's happy dino dance!"
            ).random()
            else -> "Aww, what a cute little friend! Pip loves learning with you!"
        }
    }
}
