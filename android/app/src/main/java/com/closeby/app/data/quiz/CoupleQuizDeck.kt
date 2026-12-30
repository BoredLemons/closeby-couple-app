package com.closeby.app.data.quiz

import com.closeby.app.data.model.QuizCategory
import kotlin.random.Random

data class CoupleQuizQuestion(
    val id: String,
    val category: QuizCategory,
    val text: String,
    val options: List<String> = emptyList()
)

/**
 * Curated built-in Couple Quiz prompt deck ("Answer & Reveal").
 * 100 unique prompts per category (400 total). No custom questions by design.
 * For [QuizCategory.WHOS_MORE_LIKELY], option tokens are strictly ["BOY", "GIRL"]
 * so partner labels render with actual display names and matching is role-exact.
 */
object CoupleQuizDeck {

    val questions: List<CoupleQuizQuestion> = buildList {
        // =========================================================================
        // THIS_OR_THAT (100 unique prompts)
        // =========================================================================
        add(CoupleQuizQuestion("tot_01", QuizCategory.THIS_OR_THAT, "Cozy rainy weekend plan?", listOf("Movie marathon", "Board games", "Long nap", "Bake something")))
        add(CoupleQuizQuestion("tot_02", QuizCategory.THIS_OR_THAT, "Ideal morning drink together?", listOf("Iced latte", "Hot coffee", "Matcha", "Hot chocolate")))
        add(CoupleQuizQuestion("tot_03", QuizCategory.THIS_OR_THAT, "Late-night craving?", listOf("Ramen", "Ice cream", "Fries", "Toast & jam")))
        add(CoupleQuizQuestion("tot_04", QuizCategory.THIS_OR_THAT, "Dream getaway vibe?", listOf("Beach cabin", "Mountain lodge", "City stroll", "Countryside")))
        add(CoupleQuizQuestion("tot_05", QuizCategory.THIS_OR_THAT, "Date night mood?", listOf("Street food walk", "Cozy café", "Cook at home", "Rooftop dinner")))
        add(CoupleQuizQuestion("tot_06", QuizCategory.THIS_OR_THAT, "Better surprise gift?", listOf("Handwritten note", "Favorite snack", "Mini bouquet", "Planned date")))
        add(CoupleQuizQuestion("tot_07", QuizCategory.THIS_OR_THAT, "Pick our next movie genre:", listOf("Rom-com", "Animated", "Mystery", "Slice of life")))
        add(CoupleQuizQuestion("tot_08", QuizCategory.THIS_OR_THAT, "Best season for dates?", listOf("Spring", "Summer", "Autumn", "Winter")))
        add(CoupleQuizQuestion("tot_09", QuizCategory.THIS_OR_THAT, "Window seat or aisle seat?", listOf("Window", "Aisle")))
        add(CoupleQuizQuestion("tot_10", QuizCategory.THIS_OR_THAT, "Sunset walk or sunrise coffee?", listOf("Sunset walk", "Sunrise coffee")))
        add(CoupleQuizQuestion("tot_11", QuizCategory.THIS_OR_THAT, "Pancakes or waffles on Sunday?", listOf("Pancakes", "Waffles")))
        add(CoupleQuizQuestion("tot_12", QuizCategory.THIS_OR_THAT, "Sweet breakfast or savory breakfast?", listOf("Sweet", "Savory")))
        add(CoupleQuizQuestion("tot_13", QuizCategory.THIS_OR_THAT, "Pizza style tonight?", listOf("Thin crust", "Thick & cheesy", "Brick oven", "Stuffed crust")))
        add(CoupleQuizQuestion("tot_14", QuizCategory.THIS_OR_THAT, "Iced drink or hot drink right now?", listOf("Iced", "Hot")))
        add(CoupleQuizQuestion("tot_15", QuizCategory.THIS_OR_THAT, "Text call or voice note?", listOf("Long text", "Quick call", "Voice note", "Video call")))
        add(CoupleQuizQuestion("tot_16", QuizCategory.THIS_OR_THAT, "Road trip or quick flight?", listOf("Road trip", "Quick flight")))
        add(CoupleQuizQuestion("tot_17", QuizCategory.THIS_OR_THAT, "Hotel breakfast or local bakery?", listOf("Hotel buffet", "Local bakery")))
        add(CoupleQuizQuestion("tot_18", QuizCategory.THIS_OR_THAT, "Bookstore date or thrift shop date?", listOf("Bookstore", "Thrift shop")))
        add(CoupleQuizQuestion("tot_19", QuizCategory.THIS_OR_THAT, "Arcade night or bowling night?", listOf("Arcade", "Bowling")))
        add(CoupleQuizQuestion("tot_20", QuizCategory.THIS_OR_THAT, "Stargazing or bonfire s'mores?", listOf("Stargazing", "Bonfire s'mores")))
        add(CoupleQuizQuestion("tot_21", QuizCategory.THIS_OR_THAT, "Cats or dogs in our future home?", listOf("Cat", "Dog", "Both!", "Quiet plants")))
        add(CoupleQuizQuestion("tot_22", QuizCategory.THIS_OR_THAT, "Warm lamp lighting or bright sunshine?", listOf("Warm lamp", "Bright sunshine")))
        add(CoupleQuizQuestion("tot_23", QuizCategory.THIS_OR_THAT, "Spotify playlist or rainy lo-fi?", listOf("Upbeat playlist", "Rainy lo-fi")))
        add(CoupleQuizQuestion("tot_24", QuizCategory.THIS_OR_THAT, "Takeout noodles or homemade pasta?", listOf("Takeout noodles", "Homemade pasta")))
        add(CoupleQuizQuestion("tot_25", QuizCategory.THIS_OR_THAT, "Cinema popcorn: sweet or salty?", listOf("Caramel sweet", "Buttery salty", "Mix of both", "Nachos instead")))
        add(CoupleQuizQuestion("tot_26", QuizCategory.THIS_OR_THAT, "Morning hug or goodnight cuddle?", listOf("Morning hug", "Goodnight cuddle")))
        add(CoupleQuizQuestion("tot_27", QuizCategory.THIS_OR_THAT, "Board game vibe?", listOf("Co-op team", "Friendly rivalry", "Card game", "Trivia night")))
        add(CoupleQuizQuestion("tot_28", QuizCategory.THIS_OR_THAT, "City lights or ocean waves?", listOf("City lights", "Ocean waves")))
        add(CoupleQuizQuestion("tot_29", QuizCategory.THIS_OR_THAT, "Museum stroll or botanical garden?", listOf("Museum", "Botanical garden")))
        add(CoupleQuizQuestion("tot_30", QuizCategory.THIS_OR_THAT, "Ice cream format?", listOf("Waffle cone", "Cup & spoon", "Pint on couch", "Sundae")))
        add(CoupleQuizQuestion("tot_31", QuizCategory.THIS_OR_THAT, "Sushi night or taco night?", listOf("Sushi night", "Taco night")))
        add(CoupleQuizQuestion("tot_32", QuizCategory.THIS_OR_THAT, "Picnic blanket or café corner?", listOf("Picnic blanket", "Café corner")))
        add(CoupleQuizQuestion("tot_33", QuizCategory.THIS_OR_THAT, "Early bird or night owl mode?", listOf("Early bird", "Night owl")))
        add(CoupleQuizQuestion("tot_34", QuizCategory.THIS_OR_THAT, "Cook together or clean together?", listOf("Cook together", "Clean together")))
        add(CoupleQuizQuestion("tot_35", QuizCategory.THIS_OR_THAT, "Polaroid photos or phone album?", listOf("Polaroids", "Phone album")))
        add(CoupleQuizQuestion("tot_36", QuizCategory.THIS_OR_THAT, "Comedy show or cozy concert?", listOf("Comedy show", "Cozy concert")))
        add(CoupleQuizQuestion("tot_37", QuizCategory.THIS_OR_THAT, "Matching hoodies or matching mugs?", listOf("Matching hoodies", "Matching mugs")))
        add(CoupleQuizQuestion("tot_38", QuizCategory.THIS_OR_THAT, "Rainy porch or sunny balcony?", listOf("Rainy porch", "Sunny balcony")))
        add(CoupleQuizQuestion("tot_39", QuizCategory.THIS_OR_THAT, "Dessert first or dessert last?", listOf("Dessert first", "Dessert last")))
        add(CoupleQuizQuestion("tot_40", QuizCategory.THIS_OR_THAT, "Binge whole season or one episode a day?", listOf("Binge it all", "One a day")))
        add(CoupleQuizQuestion("tot_41", QuizCategory.THIS_OR_THAT, "Bike ride or slow walk?", listOf("Bike ride", "Slow walk")))
        add(CoupleQuizQuestion("tot_42", QuizCategory.THIS_OR_THAT, "Lemonade or milk tea?", listOf("Lemonade", "Milk tea")))
        add(CoupleQuizQuestion("tot_43", QuizCategory.THIS_OR_THAT, "Small town charm or bustling downtown?", listOf("Small town", "Downtown")))
        add(CoupleQuizQuestion("tot_44", QuizCategory.THIS_OR_THAT, "Breakfast for dinner or pizza for breakfast?", listOf("Brinner", "Cold pizza")))
        add(CoupleQuizQuestion("tot_45", QuizCategory.THIS_OR_THAT, "Handwritten card or cute voice memo?", listOf("Handwritten card", "Voice memo")))
        add(CoupleQuizQuestion("tot_46", QuizCategory.THIS_OR_THAT, "Mini golf or karaoke?", listOf("Mini golf", "Karaoke")))
        add(CoupleQuizQuestion("tot_47", QuizCategory.THIS_OR_THAT, "Bakery croissant or cinnamon roll?", listOf("Croissant", "Cinnamon roll")))
        add(CoupleQuizQuestion("tot_48", QuizCategory.THIS_OR_THAT, "Snow day inside or pool day outside?", listOf("Snow day inside", "Pool day outside")))
        add(CoupleQuizQuestion("tot_49", QuizCategory.THIS_OR_THAT, "Farmer's market or night market?", listOf("Farmer's market", "Night market")))
        add(CoupleQuizQuestion("tot_50", QuizCategory.THIS_OR_THAT, "Spontaneous detour or carefully mapped plan?", listOf("Spontaneous", "Mapped plan")))
        add(CoupleQuizQuestion("tot_51", QuizCategory.THIS_OR_THAT, "Chocolate cake or strawberry shortcake?", listOf("Chocolate cake", "Strawberry cake")))
        add(CoupleQuizQuestion("tot_52", QuizCategory.THIS_OR_THAT, "Window shopping or online cart browsing?", listOf("Window shopping", "Online cart")))
        add(CoupleQuizQuestion("tot_53", QuizCategory.THIS_OR_THAT, "Forehead kiss or cheek kiss?", listOf("Forehead kiss", "Cheek kiss")))
        add(CoupleQuizQuestion("tot_54", QuizCategory.THIS_OR_THAT, "Scented candle or fresh flowers?", listOf("Scented candle", "Fresh flowers")))
        add(CoupleQuizQuestion("tot_55", QuizCategory.THIS_OR_THAT, "Fries: curly or shoestring?", listOf("Curly fries", "Shoestring", "Waffle fries", "Tater tots")))
        add(CoupleQuizQuestion("tot_56", QuizCategory.THIS_OR_THAT, "Cozy sweater or oversized tee?", listOf("Cozy sweater", "Oversized tee")))
        add(CoupleQuizQuestion("tot_57", QuizCategory.THIS_OR_THAT, "Documentary or fantasy series?", listOf("Documentary", "Fantasy")))
        add(CoupleQuizQuestion("tot_58", QuizCategory.THIS_OR_THAT, "Aquarium date or zoo date?", listOf("Aquarium", "Zoo")))
        add(CoupleQuizQuestion("tot_59", QuizCategory.THIS_OR_THAT, "Dumplings: steamed or pan-fried?", listOf("Steamed", "Pan-fried")))
        add(CoupleQuizQuestion("tot_60", QuizCategory.THIS_OR_THAT, "Tea house or espresso bar?", listOf("Tea house", "Espresso bar")))
        add(CoupleQuizQuestion("tot_61", QuizCategory.THIS_OR_THAT, "Camping tent or glamping cabin?", listOf("Camping tent", "Glamping cabin")))
        add(CoupleQuizQuestion("tot_62", QuizCategory.THIS_OR_THAT, "Puzzle together or paint together?", listOf("Puzzle", "Paint")))
        add(CoupleQuizQuestion("tot_63", QuizCategory.THIS_OR_THAT, "Big couch or giant beanbag?", listOf("Big couch", "Giant beanbag")))
        add(CoupleQuizQuestion("tot_64", QuizCategory.THIS_OR_THAT, "Soup in winter or smoothie in summer?", listOf("Warm soup", "Cold smoothie")))
        add(CoupleQuizQuestion("tot_65", QuizCategory.THIS_OR_THAT, "Hot pot or Korean BBQ?", listOf("Hot pot", "Korean BBQ")))
        add(CoupleQuizQuestion("tot_66", QuizCategory.THIS_OR_THAT, "Scenic train or convertible drive?", listOf("Scenic train", "Coastal drive")))
        add(CoupleQuizQuestion("tot_67", QuizCategory.THIS_OR_THAT, "Vinyl record sound or studio headphones?", listOf("Vinyl speaker", "Headphones")))
        add(CoupleQuizQuestion("tot_68", QuizCategory.THIS_OR_THAT, "Cheesecake or tiramisu?", listOf("Cheesecake", "Tiramisu")))
        add(CoupleQuizQuestion("tot_69", QuizCategory.THIS_OR_THAT, "Soft plush blanket or weighted blanket?", listOf("Soft plush", "Weighted")))
        add(CoupleQuizQuestion("tot_70", QuizCategory.THIS_OR_THAT, "Ferris wheel or roller coaster?", listOf("Ferris wheel", "Roller coaster")))
        add(CoupleQuizQuestion("tot_71", QuizCategory.THIS_OR_THAT, "Pottery class or cooking class?", listOf("Pottery class", "Cooking class")))
        add(CoupleQuizQuestion("tot_72", QuizCategory.THIS_OR_THAT, "Donuts or macarons?", listOf("Donuts", "Macarons")))
        add(CoupleQuizQuestion("tot_73", QuizCategory.THIS_OR_THAT, "Slow dance in kitchen or silly living room jam?", listOf("Slow dance", "Silly jam")))
        add(CoupleQuizQuestion("tot_74", QuizCategory.THIS_OR_THAT, "Morning shower or evening bath?", listOf("Morning shower", "Evening wind-down")))
        add(CoupleQuizQuestion("tot_75", QuizCategory.THIS_OR_THAT, "Peanut butter or hazelnut spread?", listOf("Peanut butter", "Hazelnut spread")))
        add(CoupleQuizQuestion("tot_76", QuizCategory.THIS_OR_THAT, "Subtitles on or subtitles off?", listOf("Subtitles on", "Subtitles off")))
        add(CoupleQuizQuestion("tot_77", QuizCategory.THIS_OR_THAT, "Photo booth strip or selfie at sunset?", listOf("Photo booth", "Sunset selfie")))
        add(CoupleQuizQuestion("tot_78", QuizCategory.THIS_OR_THAT, "Crunchy cookies or chewy cookies?", listOf("Crunchy", "Chewy")))
        add(CoupleQuizQuestion("tot_79", QuizCategory.THIS_OR_THAT, "Ice skating or roller skating?", listOf("Ice skating", "Roller skating")))
        add(CoupleQuizQuestion("tot_80", QuizCategory.THIS_OR_THAT, "Drive-in movie or pillow fort movie?", listOf("Drive-in", "Pillow fort")))
        add(CoupleQuizQuestion("tot_81", QuizCategory.THIS_OR_THAT, "Burgers or fried chicken?", listOf("Burgers", "Fried chicken")))
        add(CoupleQuizQuestion("tot_82", QuizCategory.THIS_OR_THAT, "Two pillows or four pillows on the bed?", listOf("Two pillows", "Four+ pillows")))
        add(CoupleQuizQuestion("tot_83", QuizCategory.THIS_OR_THAT, "Daydream future home: cottage or modern loft?", listOf("Cozy cottage", "Modern loft")))
        add(CoupleQuizQuestion("tot_84", QuizCategory.THIS_OR_THAT, "Vanilla bean or dark chocolate?", listOf("Vanilla bean", "Dark chocolate")))
        add(CoupleQuizQuestion("tot_85", QuizCategory.THIS_OR_THAT, "Hold hands walking or link arms?", listOf("Hold hands", "Link arms")))
        add(CoupleQuizQuestion("tot_86", QuizCategory.THIS_OR_THAT, "Audio book on road trip or sing-along?", listOf("Audiobook", "Sing-along")))
        add(CoupleQuizQuestion("tot_87", QuizCategory.THIS_OR_THAT, "Grilled cheese with tomato soup or Caesar salad?", listOf("Grilled cheese", "Chicken wrap")))
        add(CoupleQuizQuestion("tot_88", QuizCategory.THIS_OR_THAT, "Freshly washed sheets or cool fan breeze?", listOf("Fresh sheets", "Cool breeze")))
        add(CoupleQuizQuestion("tot_89", QuizCategory.THIS_OR_THAT, "Early dinner at 6 or late dinner at 9?", listOf("6 PM dinner", "9 PM dinner")))
        add(CoupleQuizQuestion("tot_90", QuizCategory.THIS_OR_THAT, "Fruit tart or brownie sundae?", listOf("Fruit tart", "Brownie sundae")))
        add(CoupleQuizQuestion("tot_91", QuizCategory.THIS_OR_THAT, "Museum gift shop or airport bookstore?", listOf("Museum shop", "Airport books")))
        add(CoupleQuizQuestion("tot_92", QuizCategory.THIS_OR_THAT, "Cozy mystery novel or feel-good anime?", listOf("Mystery novel", "Feel-good anime")))
        add(CoupleQuizQuestion("tot_93", QuizCategory.THIS_OR_THAT, "Sparkling water or iced juice?", listOf("Sparkling water", "Iced juice")))
        add(CoupleQuizQuestion("tot_94", QuizCategory.THIS_OR_THAT, "Rewatch a favorite or start something new?", listOf("Rewatch favorite", "Start new")))
        add(CoupleQuizQuestion("tot_95", QuizCategory.THIS_OR_THAT, "Surprise breakfast in bed or surprise dinner?", listOf("Breakfast in bed", "Surprise dinner")))
        add(CoupleQuizQuestion("tot_96", QuizCategory.THIS_OR_THAT, "Quiet bookstore café or lively food hall?", listOf("Bookstore café", "Food hall")))
        add(CoupleQuizQuestion("tot_97", QuizCategory.THIS_OR_THAT, "Lavender or citrus home scent?", listOf("Lavender", "Citrus")))
        add(CoupleQuizQuestion("tot_98", QuizCategory.THIS_OR_THAT, "Paper map road trip or GPS shortcut?", listOf("Scenic detour", "Fastest GPS")))
        add(CoupleQuizQuestion("tot_99", QuizCategory.THIS_OR_THAT, "Extra cheese or extra sauce?", listOf("Extra cheese", "Extra sauce")))
        add(CoupleQuizQuestion("tot_100", QuizCategory.THIS_OR_THAT, "End the night laughing or deep-talking?", listOf("Laughing", "Deep talk")))

        // =========================================================================
        // WHOS_MORE_LIKELY (100 unique prompts — strictly BOY/GIRL tokens)
        // =========================================================================
        val wmlPrompts = listOf(
            "Who's more likely to fall asleep during the movie?",
            "Who's more likely to steal the blanket at 3 AM?",
            "Who's more likely to get hangry first?",
            "Who's more likely to say 'just one more episode'?",
            "Who's more likely to take a photo before eating?",
            "Who's more likely to lose their phone right beside them?",
            "Who's more likely to cry at a cute video?",
            "Who's more likely to plan a whole trip spreadsheet?",
            "Who's more likely to say 'I told you so' with a grin?",
            "Who's more likely to adopt a stray cat on sight?",
            "Who's more likely to hit snooze three times?",
            "Who's more likely to forget where they parked?",
            "Who's more likely to finish their snacks before the trailers end?",
            "Who's more likely to wave back at someone waving behind them?",
            "Who's more likely to buy an iced drink in cold weather?",
            "Who's more likely to sing loudly in the shower?",
            "Who's more likely to stay up scrolling way too late?",
            "Who's more likely to trip on completely flat ground?",
            "Who's more likely to remember random anniversaries or dates?",
            "Who's more likely to get overly competitive at board games?",
            "Who's more likely to pack three extra outfits 'just in case'?",
            "Who's more likely to forget to charge their phone overnight?",
            "Who's more likely to befriend the café barista?",
            "Who's more likely to spill a tiny drop of coffee on a white shirt?",
            "Who's more likely to cry happy tears first at a wedding?",
            "Who's more likely to leave 47 browser tabs open?",
            "Who's more likely to ask 'are you mad at me?' playfully?",
            "Who's more likely to impulse-buy something cute at the checkout?",
            "Who's more likely to talk to pets in a baby voice?",
            "Who's more likely to check the menu online before going out?",
            "Who's more likely to get cold first in an AC room?",
            "Who's more likely to lose track of time in a bookstore?",
            "Who's more likely to laugh at their own joke before finishing it?",
            "Who's more likely to be ready 20 minutes early?",
            "Who's more likely to need a snack packed in their bag?",
            "Who's more likely to insist we ask for extra sauce?",
            "Who's more likely to binge a whole show while waiting for the other?",
            "Who's more likely to accidentally send a typo and own it?",
            "Who's more likely to get distracted by a passing puppy?",
            "Who's more likely to memorize song lyrics perfectly?",
            "Who's more likely to burn toast while multitasking?",
            "Who's more likely to keep ticket stubs and cute receipts?",
            "Who's more likely to turn on the cozy lamp first?",
            "Who's more likely to order the exact same dish every visit?",
            "Who's more likely to try the weirdest flavor on the menu?",
            "Who's more likely to forget why they walked into a room?",
            "Who's more likely to plan a surprise picnic?",
            "Who's more likely to take 20 photos to get one good shot?",
            "Who's more likely to fall in love with a tiny mug?",
            "Who's more likely to turn down the music to see street signs?",
            "Who's more likely to suggest dessert right after finishing dinner?",
            "Who's more likely to leave half-finished water glasses around?",
            "Who's more likely to start decorating for holidays early?",
            "Who's more likely to give the longest warm hugs?",
            "Who's more likely to text 'home safe?' first?",
            "Who's more likely to misplace their sunglasses on their own head?",
            "Who's more likely to fall asleep on the couch upright?",
            "Who's more likely to suggest a spontaneous midnight snack run?",
            "Who's more likely to read the reviews for every single restaurant?",
            "Who's more likely to talk in their sleep?",
            "Who's more likely to win a staring contest?",
            "Who's more likely to keep a secret gift poorly because they're excited?",
            "Who's more likely to start a pillow fight?",
            "Who's more likely to hoard cute stickers or stationery?",
            "Who's more likely to spend an hour rearranging furniture?",
            "Who's more likely to get emotional watching an animated movie?",
            "Who's more likely to always offer the last bite?",
            "Who's more likely to say 'we have food at home'?",
            "Who's more likely to break that rule five minutes later?",
            "Who's more likely to wake up cheerful before coffee?",
            "Who's more likely to replay a funny meme ten times?",
            "Who's more likely to over-tip a really sweet waiter?",
            "Who's more likely to spot a typo from across the room?",
            "Who's more likely to invent silly nicknames for everything?",
            "Who's more likely to turn a quick errand into a two-hour outing?",
            "Who's more likely to insist on holding the umbrella?",
            "Who's more likely to pick the movie after scrolling for 30 minutes?",
            "Who's more likely to remember everyone's birthday in the family?",
            "Who's more likely to bring home a new houseplant?",
            "Who's more likely to name the new houseplant?",
            "Who's more likely to start humming the wrong lyrics confidently?",
            "Who's more likely to always keep mints or lip balm handy?",
            "Who's more likely to get stuck talking to a friendly stranger?",
            "Who's more likely to laugh hardest during serious moments?",
            "Who's more likely to double-check that the front door is locked?",
            "Who's more likely to request a window table for the vibe?",
            "Who's more likely to take the scenic route on purpose?",
            "Who's more likely to save cute voice notes forever?",
            "Who's more likely to cheer loudest at the smallest win?",
            "Who's more likely to cook an amazing meal with random leftovers?",
            "Who's more likely to fold laundry cleanly right away?",
            "Who's more likely to live out of the clean laundry basket?",
            "Who's more likely to forget an umbrella right before it rains?",
            "Who's more likely to drop everything to comfort the other?",
            "Who's more likely to crack a pun in the middle of a hug?",
            "Who's more likely to buy matching pajamas for both of us?",
            "Who's more likely to get excited seeing clouds shaped like animals?",
            "Who's more likely to keep a secret stash of chocolate?",
            "Who's more likely to suggest taking a nap after lunch?",
            "Who's more likely to say 'I love you' first when we wake up?"
        )
        wmlPrompts.forEachIndexed { i, prompt ->
            val num = (i + 1).toString().padStart(2, '0')
            add(CoupleQuizQuestion("wml_$num", QuizCategory.WHOS_MORE_LIKELY, prompt, listOf("BOY", "GIRL")))
        }

        // =========================================================================
        // DAILY_FUN (100 unique prompts)
        // =========================================================================
        val dailyPrompts = listOf(
            "What tiny thing made you smile today?" to listOf("Coffee / food", "A funny meme", "Thinking of you", "Good music"),
            "Rate your energy battery right now:" to listOf("100% Charged", "Pretty good", "Low power", "Need cuddles"),
            "If we teleported for lunch today, where?" to listOf("Tokyo", "Seoul", "Paris", "Local favorite"),
            "What song matches your mood today?" to listOf("Chill lo-fi", "Upbeat pop", "Acoustic cozy", "Throwback jam"),
            "Tonight's ideal dinner in 3 words?" to listOf("Spicy ramen bowl", "Crispy chicken rice", "Fresh pasta night", "Breakfast for dinner"),
            "First thing you'd do with a free surprise afternoon?" to listOf("Nap hard", "Café hop", "Play games", "Go outside"),
            "Which dessert are we sharing right now?" to listOf("Tiramisu", "Cheesecake", "Cookie skillet", "Boba & cake"),
            "Your current cozy corner vibe?" to listOf("Blanket burrito", "Warm desk lamp", "Sunny window", "Couch slump"),
            "Pick a mini-adventure for this month:" to listOf("Night market", "Picnic date", "Thrift stroll", "Arcade night"),
            "What's your comfort show forever?" to listOf("Sitcom rerun", "Cozy anime", "Food travel", "Nature doc"),
            "Best snack emergency backup?" to listOf("Chips", "Chocolate", "Fruit bowl", "Cookies"),
            "Which weather sounds nicest right now?" to listOf("Light drizzle", "Crisp breeze", "Sunny & cool", "Snowy calm"),
            "How many iced drinks is too many in one day?" to listOf("2 max", "3 is fine", "No limit", "Ask my wallet"),
            "Your spirit animal today?" to listOf("Sleepy cat", "Happy golden pup", "Capybara chill", "Busy squirrel"),
            "Pick a superpower for one hour:" to listOf("Teleport to me", "Freeze time", "Read minds", "Instant cooking"),
            "What's on your desk or pocket right now?" to listOf("Lip balm", "Earbuds", "Half a coffee", "Mystery receipt"),
            "Favorite time of day together?" to listOf("Slow morning", "Golden hour", "Dinner talk", "Midnight giggle"),
            "Which emoji sums up your week?" to listOf("☕ Cozy", "😮‍💨 Busy", "🥰 Soft", "😂 Chaos"),
            "Dream bakery order for two?" to listOf("Butter croissant", "Garlic bread", "Berry Danish", "Egg tart"),
            "What's your go-to karaoke banger?" to listOf("Power ballad", "90s pop hit", "Disney duet", "Indie sing-along"),
            "Pick our next phone wallpaper vibe:" to listOf("Candid laugh", "Sunset view", "Cute pet pic", "Pastel sketch"),
            "If our week were a soup, what flavor?" to listOf("Warm ramen", "Creamy tomato", "Chicken noodle", "Spicy hot pot"),
            "Current craving level (honest scale)?" to listOf("Not hungry", "Snackish", "Need a feast", "Dessert only"),
            "Which movie universe would we survive longest in?" to listOf("Studio Ghibli", "Rom-com city", "Cozy mystery", "Pixar town"),
            "Pick a fun hobby we should try once:" to listOf("Ceramics", "Baking bread", "Rollerblading", "Terrarium making"),
            "What sound instantly relaxes you?" to listOf("Rain on window", "Cat purring", "Coffee pouring", "Soft laughter"),
            "Your brain's current Wi-Fi status?" to listOf("Full bars", "2 bars buffering", "No internet", "Airplane mode"),
            "Best excuse to cancel plans and stay in?" to listOf("Rain outside", "Too comfy", "New episode", "Need us time"),
            "If we opened a tiny café, our signature item?" to listOf("Honey oat latte", "Matcha cookie", "Mini waffles", "Iced choc"),
            "Which smell feels like home?" to listOf("Fresh coffee", "Clean laundry", "Warm bread", "Rainy earth"),
            "Pick a silly dare for our next hangout:" to listOf("Swap hoodies", "Cook blind-pick", "No phones 2h", "Draw portraits"),
            "Your dream bed sheet color?" to listOf("Warm cream", "Soft sage", "Dusty blue", "Oat beige"),
            "Most underrated snack combo?" to listOf("Fries + shake", "Apple + PB", "Popcorn + choc", "Toast + honey"),
            "Which holiday vibe do you enjoy most?" to listOf("Cozy winter", "Spooky autumn", "Bright spring", "Lazy summer"),
            "Ideal length of a lazy Sunday nap?" to listOf("20-min boost", "1 hour exact", "2-hour coma", "Until dinner"),
            "If you won $50 right now, what's the treat?" to listOf("Fancy dinner", "Snacks + movie", "Cute plushie", "Café hopping"),
            "Pick a theme for a homemade dinner night:" to listOf("Taco bar", "Pasta candlelit", "Ramen night", "Breakfast spread"),
            "Your default reply when I say 'guess what'?" to listOf("Tell me now!", "Good or bad?", "Food?", "Ooh spill!"),
            "Best kind of surprise photo from me?" to listOf("Goofy selfie", "What I'm eating", "Cute animal", "Our view"),
            "Which board game always sparks laughter?" to listOf("Uno chaos", "Charades", "Codenames", "Jenga panic"),
            "Your comfort drink when sick or tired?" to listOf("Honey tea", "Warm cocoa", "Ginger soda", "Just water"),
            "Pick a cute date under $10:" to listOf("Ice cream walk", "Sunset park", "Thrift browse", "Library hangout"),
            "If we got matching tattoos (hypothetically)?" to listOf("Tiny heart", "Stars/moon", "Coffee mugs", "Never!"),
            "What do you check first on a food delivery app?" to listOf("Craving search", "Deals tab", "Past favorites", "Ratings"),
            "Best part of finishing a long workday?" to listOf("Comfy clothes", "Texting you", "Good meal", "Horizontal mode"),
            "Pick a dreamy breakfast spot view:" to listOf("Ocean breeze", "Misty pines", "Quiet alley", "Our kitchen"),
            "What's the funniest typo you've ever sent?" to listOf("Autocorrect fail", "Wrong emoji", "Keyboard smash", "Half sentence"),
            "Current procrastination level?" to listOf("Laser focused", "Mild drifting", "Deep scrolling", "Tomorrow me"),
            "Which pasta shape tastes best (yes it matters)?" to listOf("Fettuccine", "Penne", "Rigatoni", "Shells"),
            "Pick an animal we'd definitely adopt in a cartoon:" to listOf("Chubby shiba", "Orange tabby", "Duckling", "Mini bunny"),
            "If you could replay one meal from this year?" to listOf("Date night", "Home cooked", "Street food", "Birthday cake"),
            "Your go-to comfort footwear?" to listOf("Fluffy slippers", "Cloud slides", "Beat-up sneakers", "Thick socks"),
            "What makes a road trip playlist elite?" to listOf("Nostalgic pop", "Road rock", "Soft indie", "Chaotic mix"),
            "Pick a cozy rainy-day snack board item:" to listOf("Cheese & crackers", "Warm brownie", "Grapes & nuts", "Pretzels"),
            "If our pets could talk, first complaint?" to listOf("More treats!", "Stop hugging me", "Where are you?", "Wake up!"),
            "Best way to spend an unexpected hour?" to listOf("Power nap", "Coffee chat", "Quick walk", "Read a bit"),
            "What kind of cloud watcher are you?" to listOf("Spot shapes", "Take pics", "Ignore sky", "Wait for sunset"),
            "Pick a fun weekend challenge:" to listOf("Try new café", "No-spend day", "Cook from scratch", "Photo walk"),
            "Your phone wallpaper right now is:" to listOf("Us!", "Aesthetic art", "Pet / nature", "Default"),
            "Which fruit is S-tier no debate?" to listOf("Strawberry", "Mango", "Peach", "Watermelon"),
            "If we built a blanket fort today, inside is:" to listOf("Fairy lights", "Snacks bowl", "Laptop movie", "All pillows"),
            "Pick a random skill to master overnight:" to listOf("Latte art", "Piano", "Photography", "Baking sourdough"),
            "Best kind of hug after a rough day?" to listOf("Tight squeeze", "Long silent", "Back rub", "Lift & spin"),
            "Which color feels happiest to wear?" to listOf("Warm cream", "Soft sage", "Butter yellow", "Denim blue"),
            "What's your snack mood right this second?" to listOf("Salty crunch", "Sweet bite", "Chewy candy", "Sip only"),
            "If we ran a tiny food stall, we'd sell:" to listOf("Corn dogs", "Crepes", "Takoyaki", "Cookies"),
            "Pick a fictional cozy town to move into:" to listOf("Stars Hollow", "Stardew Valley", "Shire", "Kiki's town"),
            "What's a tiny victory from this week?" to listOf("Drank water", "Finished a task", "Slept well", "Showed up"),
            "Favorite seat at a movie theater?" to listOf("Middle center", "Back corner", "Slightly high", "Aisle edge"),
            "Best topping on vanilla ice cream?" to listOf("Hot fudge", "Strawberries", "Crushed cookie", "Caramel"),
            "How quickly do you reply to memes?" to listOf("Instantly", "With 2 back", "Laugh IRL first", "Hours later"),
            "If you could teleport one item here now?" to listOf("Iced latte", "Warm blanket", "Favorite meal", "You!"),
            "Pick a soundtrack vibe for cooking dinner:" to listOf("Jazz kitchen", "Oldies soul", "Pop dance", "Podcast"),
            "What's the cutest room light color?" to listOf("Warm amber", "Golden glow", "Soft peach", "Lamp dim"),
            "Which dessert smells the absolute best baking?" to listOf("Cinnamon roll", "Choc chip cookie", "Banana bread", "Apple pie"),
            "Pick a goofy trophy to award yourself today:" to listOf("Still standing", "Snack queen/king", "Overthinker gold", "Best hugger"),
            "Your ideal Saturday wakeup time?" to listOf("7 AM fresh", "9 AM cozy", "11 AM lazy", "Whenever"),
            "Best way to end a hot summer day?" to listOf("Cold shower", "Popsicle walk", "AC blanket", "Iced tea"),
            "If we started a tiny garden, what grows first?" to listOf("Basil/herbs", "Strawberries", "Sunflowers", "Succulents"),
            "What's your coffee order personality?" to listOf("Sweet & creamy", "Strong & simple", "Experimental", "Tea drinker"),
            "Pick a classic game to replay together:" to listOf("Mario Kart", "Minecraft", "Overcooked", "Stardew"),
            "Best kind of text to wake up to?" to listOf("Good morning!", "Funny thought", "Can't wait to see u", "Dream note"),
            "Which condiment deserves respect?" to listOf("Garlic mayo", "Hot honey", "Chili crisp", "Ranch"),
            "Current craving: adventure or hibernation?" to listOf("Mini adventure", "Light outing", "Stay cozy", "Full hibernate"),
            "Pick a cute candle name for us:" to listOf("Sunday Coffee", "Rainy Sofa", "Warm Toast", "Midnight Laughs"),
            "What's your secret nap superpower?" to listOf("Sleep anywhere", "Fast fall asleep", "No alarm needed", "Still tired"),
            "Favorite street food smell?" to listOf("Grilled skewers", "Fresh waffles", "Roasted nuts", "Garlic noodles"),
            "Pick a random photo challenge for today:" to listOf("Something yellow", "My current view", "Weird shadow", "Cute mug"),
            "How spicy can you actually handle?" to listOf("Zero spice", "Mild kick", "Medium heat", "Bring fire"),
            "Best kind of weather for iced coffee?" to listOf("Scorching sun", "Rainy day", "Freezing snow", "Literally always"),
            "If we took a day trip with zero GPS?" to listOf("Follow coastline", "Nearest town", "Random cafe", "Get lost & laugh"),
            "Your go-to comfort cereal or breakfast?" to listOf("Choc cereal", "Eggs & toast", "Yogurt bowl", "Skip to lunch"),
            "Pick a movie snack upgrade:" to listOf("Extra butter", "Candy mix-in", "Warm pretzel", "Bubble tea"),
            "What's making you look forward to the weekend?" to listOf("Sleeping in", "Seeing you", "Good food", "Zero alarms"),
            "Biggest mood booster in under 5 minutes?" to listOf("Short walk", "Favorite song", "Sweet snack", "Hug / text"),
            "Pick a silly couple band name vibe:" to listOf("The Cozy Beans", "Toast & Jam", "Late Night Club", "Oat Milk Duo"),
            "Best spot in the house to unwind?" to listOf("Bed pillows", "Sofa corner", "Desk lamp", "Sunny floor"),
            "What's one random thing you're curious about?" to listOf("A new recipe", "A city to visit", "A new show", "A weird fact"),
            "Pick tonight's vibe word:" to listOf("Soft", "Silly", "Peaceful", "Sparkly"),
            "What's your honest hug rating today?" to listOf("Need 1 quick", "Need 5 long", "Need burrito", "Always open")
        )
        dailyPrompts.forEachIndexed { i, (prompt, opts) ->
            val num = (i + 1).toString().padStart(2, '0')
            add(CoupleQuizQuestion("fun_$num", QuizCategory.DAILY_FUN, prompt, opts))
        }

        // =========================================================================
        // DEEP_SWEET (100 unique prompts)
        // =========================================================================
        val deepPrompts = listOf(
            "Which memory of us always makes you smile?" to listOf("Our first date", "A funny trip", "A quiet night in", "A surprise hug"),
            "What makes you feel most loved lately?" to listOf("Quality time", "Sweet texts", "Warm hugs", "Little favors"),
            "One small ritual you want us to keep forever?" to listOf("Morning check-in", "Coffee dates", "Goodnight call", "Sunday walk"),
            "What do you admire most about us as a team?" to listOf("We laugh a lot", "We listen well", "We stay patient", "We hype each other"),
            "When do you feel safest with me?" to listOf("Talking late", "Long hugs", "Quiet company", "Laughing together"),
            "A dream place you want us to wake up together?" to listOf("By the ocean", "Snowy cabin", "Quiet countryside", "Cozy loft city"),
            "What little habit of mine do you secretly love?" to listOf("My laugh", "How I care", "Random jokes", "Sleepy voice"),
            "How can I make your week 10% easier?" to listOf("Listen & cheer", "Send check-ins", "Plan a treat", "Give extra grace"),
            "Best part of coming home to each other?" to listOf("Real hugs", "Sharing stories", "Total calm", "Inside jokes"),
            "One promise you love keeping for us?" to listOf("Stay curious", "Never stop dating", "Talk kindly", "Always be a team"),
            "What moment made you realize you really liked me?" to listOf("First big laugh", "A sweet gesture", "Easy silence", "Felt like home"),
            "What does 'cozy home' mean to you?" to listOf("Warm light", "Good food", "Being together", "Total peace"),
            "Which compliment from me stays with you longest?" to listOf("I'm proud of you", "You're gorgeous", "You make life fun", "I appreciate you"),
            "How do you most like to be comforted when sad?" to listOf("Hold me close", "Just listen", "Distract with laughs", "Bring warm food"),
            "What kind of adventure are you craving this year?" to listOf("New city trip", "Slow cabin stay", "Learning together", "More local dates"),
            "When do you feel proudest of us?" to listOf("Solving things", "Supporting dreams", "Simple joy", "Growing together"),
            "One thing I do that instantly calms your mind?" to listOf("Your voice", "Soft reassurance", "Holding hands", "Making tea/food"),
            "What's your favorite way to say 'I love you' without words?" to listOf("Cooking/snacks", "Squeezing hand", "Checking in", "Showing up"),
            "Which season reminds you of us most?" to listOf("Bloomy spring", "Warm summer", "Golden autumn", "Cozy winter"),
            "What makes our quiet days feel just as special?" to listOf("No pressure", "Shared space", "Tiny looks", "Warm routines"),
            "What's something sweet you've been grateful for lately?" to listOf("Our patience", "Daily laughs", "Small surprises", "Good health"),
            "How do you want us to celebrate small wins?" to listOf("Dinner out", "Sweet dessert", "Big hype hug", "Photo memory"),
            "What's a tradition you'd love to start this year?" to listOf("Monthly date", "Letter exchange", "Annual trip", "Sunday cooking"),
            "What makes you feel truly heard during talks?" to listOf("Eye contact", "No rushing", "Kind tone", "Remembering details"),
            "One word that describes how we feel together?" to listOf("Safe", "Joyful", "Warm", "Unstoppable"),
            "What part of your day do you most want to tell me about?" to listOf("Funny moments", "Little stressors", "Random thoughts", "Wins"),
            "When do you miss me the most?" to listOf("Waking up", "Meals alone", "Seeing cute stuff", "Before sleep"),
            "What's a dream you hope we chase side by side?" to listOf("Travel more", "Build a home", "Creative project", "Peaceful life"),
            "Which version of me is your favorite?" to listOf("Sleepy soft", "Goofy excited", "Focused calm", "Caring sweet"),
            "What's one tiny thing you hope never changes between us?" to listOf("Our silliness", "Kindness first", "Honest talks", "Holding hands"),
            "How do you know a day with me was 10/10?" to listOf("Stomach hurts laughing", "Didn't check phone", "Long cozy talk", "Great food"),
            "What makes apologizing and fixing things easier for us?" to listOf("Going gently", "Listening first", "Quick hugs", "Us vs problem"),
            "What's a memory from our early days you'd relive?" to listOf("First butterflies", "Early chats", "First outing", "First trip"),
            "How can I cheer you up from far away?" to listOf("Sweet voice note", "Photo update", "Funny meme", "Quick call"),
            "What feels most romantic to you?" to listOf("Thoughtful plans", "Slow mornings", "Handwritten note", "Undivided time"),
            "One quality you love about our future together?" to listOf("Kindness", "Laughter", "Loyalty", "Curiosity"),
            "What's something you've learned from loving me?" to listOf("More patience", "Opening up", "Enjoying small things", "Trusting deeply"),
            "When do you feel most appreciated?" to listOf("Thank-yous", "Helping unasked", "Sweet praise", "Warm touch"),
            "What kind of old couple will we be?" to listOf("Still giggling", "Bakery regulars", "Holding hands", "World travelers"),
            "Which shared inside joke still gets you every time?" to listOf("A trip moment", "A silly voice", "Food story", "Typo legend"),
            "What's a boundary or need you appreciate us respecting?" to listOf("Rest time", "Honest check-ins", "Pace & space", "Kind words"),
            "How do you feel about the pace of our life together?" to listOf("Just right", "Want more rest", "Ready for adventure", "Grateful"),
            "What's one way I surprised you in the best way?" to listOf("How thoughtful", "How funny", "How calm", "How loyal"),
            "If you bottled one feeling from our relationship?" to listOf("Sunday peace", "Pure laughter", "Deep comfort", "First spark"),
            "What makes you feel most connected even when busy?" to listOf("Goodnight text", "Pic drops", "Quick voice note", "Knowing you care"),
            "Which simple act means way more than people realize?" to listOf("Saving last bite", "Walking me home", "Listening closely", "Making coffee"),
            "What's a fear we're better at facing together?" to listOf("Change", "Stressful weeks", "Uncertainty", "Self-doubt"),
            "How do we balance silliness and seriousness?" to listOf("Laugh then talk", "Know the cue", "Always gentle", "Pretty effortlessly"),
            "What's something you want more of next month?" to listOf("Slow dates", "Deep talks", "Outdoors time", "Rest together"),
            "When I hug you, what do you notice first?" to listOf("Warmth", "Familiar scent", "Instant relief", "Safe squeeze"),
            "What makes our communication feel safe?" to listOf("Zero judgment", "Honest tone", "Patience", "Hearing both sides"),
            "One lesson this past year taught us as a couple?" to listOf("Choose kindness", "Rest matters", "Communicate early", "Cherish little days"),
            "Which photo of us would you frame forever?" to listOf("Candid laughing", "Travel sunset", "Cozy home pic", "Milestone day"),
            "How can I love you better when you're stressed?" to listOf("Give quiet hugs", "Take one chore", "Remind to breathe", "Listen patiently"),
            "What kind of home atmosphere makes your heart full?" to listOf("Peaceful & soft", "Music & smells", "Laughter & games", "Warm & tidy"),
            "What's something you're proud of yourself for lately?" to listOf("Staying kind", "Working hard", "Growing calmly", "Setting boundaries"),
            "Why do you think we make such good friends too?" to listOf("Same humor", "Real honesty", "Total comfort", "Always curious"),
            "What's a gentle reminder you need to hear more?" to listOf("You're enough", "Take your time", "I'm on your side", "You're so loved"),
            "Which milestone are you most excited for next?" to listOf("Our anniversary", "Next getaway", "Simple holiday", "Everyday wins"),
            "What small comfort do you love sharing with me?" to listOf("Morning cup", "Blanket corner", "Headphones song", "Evening stroll"),
            "When did you feel most seen by me recently?" to listOf("Noticed my mood", "Remembered detail", "Sweet check-in", "Warm support"),
            "What's one dream morning routine for us?" to listOf("Late sleep-in", "Fresh coffee", "Cook breakfast", "Slow walk"),
            "How do you want us to handle hard days?" to listOf("Pause & breathe", "Hold hands", "Talk openly", "Extra grace"),
            "What song would play during our happy movie montage?" to listOf("Warm acoustic", "Feel-good indie", "Soft piano", "Sweet pop"),
            "What makes trusting me feel natural?" to listOf("Consistency", "Honesty", "Kind heart", "Showing up"),
            "One thing you'd write on a sticky note for future us?" to listOf("Keep laughing", "Always choose us", "Slow down", "So grateful"),
            "What's a little sacrifice I make that you notice?" to listOf("Time & energy", "Patience", "Listening late", "Sharing treats"),
            "How do you like ending a really busy day together?" to listOf("Silent cuddle", "Vent & laugh", "Warm tea/snack", "Early sleep"),
            "What makes our love feel cozy instead of stressful?" to listOf("Real honesty", "Zero games", "Mutual care", "Steady warmth"),
            "Which trip memory still warms you up?" to listOf("Good food find", "Funny detour", "View together", "Lazy hotel night"),
            "What's one thing you want to thank me for today?" to listOf("Being steady", "Making me smile", "Checking in", "Loving me well"),
            "How do we keep things playful even during busy weeks?" to listOf("Quick jokes", "Cute pic drops", "Mini games", "Little teases"),
            "What does loyalty look like in everyday life?" to listOf("Having each other's back", "Speaking kindly", "Keeping promises", "Consistent care"),
            "If we wrote a tiny book about us, chapter 1 title?" to listOf("The First Spark", "Easy Laughter", "Coffee & Chaos", "Instant Comfort"),
            "What makes your heart feel light around me?" to listOf("Being myself", "Your smile", "No pretending", "Shared peace"),
            "One kind wish you have for me this week?" to listOf("Deep rest", "Good energy", "Little joys", "Zero overwhelm"),
            "Which part of your personality shines brightest with me?" to listOf("Playful side", "Soft caring side", "Curious side", "Calm side"),
            "What's the sweetest way we've grown since day one?" to listOf("Closer trust", "Better listening", "Deeper comfort", "More laughter"),
            "When you look ahead a year, what makes you smile?" to listOf("More memories", "Still growing", "New places", "Us together"),
            "What simple moment feels like pure luxury with me?" to listOf("Unrushed morning", "Good takeout", "Fresh sheets", "Quiet sunset"),
            "How do you want us to celebrate our love regularly?" to listOf("Date nights", "Sweet notes", "Trying new things", "Presence"),
            "What's something you love about how I treat others?" to listOf("Kindness", "Patience", "Warm humor", "Respect"),
            "Which love language hits deepest for you lately?" to listOf("Quality time", "Sweet words", "Warm touch", "Thoughtful acts"),
            "What helps you feel grounded after a long week?" to listOf("Hearing your voice", "Cozy night in", "Good sleep", "Honest talk"),
            "One thing that always makes us reconnect fast?" to listOf("A real hug", "Silly joke", "Sharing coffee", "Honest sorry"),
            "What's a sweet goal we can accomplish this year?" to listOf("Save for a trip", "Cook more", "Stay healthy", "Make more time"),
            "How do you notice when I'm really happy?" to listOf("Bright eyes", "Big laugh", "Chatty energy", "Sweet hugs"),
            "What's your favorite way to spend a quiet evening?" to listOf("Movie & snacks", "Music & talk", "Reading side by side", "Drawing/games"),
            "What kind of energy do we bring into a room?" to listOf("Warm & calm", "Playful & bright", "Kind & easy", "Cozy team"),
            "Which little detail about me do you always remember?" to listOf("Food favorite", "Tiny habit", "What makes me smile", "Comfort order"),
            "What makes you feel truly chosen every day?" to listOf("Small check-ins", "Prioritizing time", "Kind words", "Holding hands"),
            "If we had a jar of happy moments, what's on top?" to listOf("Recent laugh", "Sweet text", "Cozy meal", "Long hug"),
            "How do you like starting a fresh new week with me?" to listOf("Sweet morning text", "Plan one date", "Good breakfast", "Quick call"),
            "What's one thing that always reminds you of me?" to listOf("A certain song", "Coffee shops", "Cute animals", "Warm sunsets"),
            "What does 'growing old happily' look like to you?" to listOf("Kind patience", "Still flirting", "Simple peace", "Shared stories"),
            "What's the gentlest part of our relationship?" to listOf("No pressure", "Safe honesty", "Soft forgiveness", "Quiet care"),
            "When you're tired, what sounds loveliest?" to listOf("Resting near you", "No chores tonight", "Warm meal ready", "Head scratches"),
            "One thing you never want to take for granted?" to listOf("Our health", "Our laughs", "Daily messages", "How hard we try"),
            "How can we protect more time just for us?" to listOf("Phones away", "Schedule dates", "Say no kindly", "Slow weekends"),
            "If I asked what you're grateful for right now?" to listOf("You & us", "This moment", "Warm comfort", "Our future")
        )
        deepPrompts.forEachIndexed { i, (prompt, opts) ->
            val num = (i + 1).toString().padStart(2, '0')
            add(CoupleQuizQuestion("dsw_$num", QuizCategory.DEEP_SWEET, prompt, opts))
        }
    }

    fun byId(id: String): CoupleQuizQuestion? = questions.firstOrNull { it.id == id }

    fun idsForCategory(category: QuizCategory?): Set<String> {
        return (if (category == null) questions else questions.filter { it.category == category })
            .map { it.id }
            .toSet()
    }

    fun totalCount(category: QuizCategory?): Int {
        return if (category == null) questions.size else questions.count { it.category == category }
    }

    fun remainingCount(category: QuizCategory?, answeredQuestionIds: Set<String>): Int {
        val pool = if (category == null) questions else questions.filter { it.category == category }
        return pool.count { it.id !in answeredQuestionIds }
    }

    /**
     * Picks a shuffled unanswered question from the requested category (or all 400 when null).
     * Strictly excludes [answeredQuestionIds] so answered questions NEVER repeat.
     * Returns `null` when every prompt in that pool has been answered.
     */
    fun nextShuffledQuestion(
        category: QuizCategory?,
        answeredQuestionIds: Set<String> = emptySet(),
        excludeId: String? = null,
        random: Random = Random.Default
    ): CoupleQuizQuestion? {
        val basePool = if (category == null) questions else questions.filter { it.category == category }
        val unanswered = basePool.filter { it.id !in answeredQuestionIds }
        if (unanswered.isEmpty()) return null
        val nonExcluded = unanswered.filter { it.id != excludeId }.ifEmpty { unanswered }
        return nonExcluded[random.nextInt(nonExcluded.size)]
    }
}
