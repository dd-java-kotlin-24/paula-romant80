package edu.cnm.deepdive.paula.service

/**
 * Knowledge base providing structured, ADHD-friendly step-by-step guidance
 * and curated distraction-free video tutorials for common household tasks and life skills.
 */
object HowToKnowledgeBase {

    data class VideoOption(
        val label: String,
        val videoId: String
    )

    data class HowToGuide(
        val choreTitle: String,
        val summary: String,
        val steps: List<String> = emptyList(),
        val searchKeywords: String,
        val videoOptions: List<VideoOption> = emptyList()
    )

    fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val clean = url.trim()
        if (clean.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) {
            return clean
        }
        val pattern = "(?:youtube\\.com\\/(?:[^\\/\\n\\s]+\\/\\S+\\/|(?:v|e(?:mbed)?)\\/|.*[?&]v=)|youtu\\.be\\/)([a-zA-Z0-9_-]{11})".toRegex()
        return pattern.find(clean)?.groupValues?.get(1)
    }

    fun resolveGuide(title: String, notes: String? = null, customUrl: String? = null): HowToGuide {
        val combined = "${title.lowercase()} ${notes?.lowercase().orEmpty()}".trim()
        val customId = extractVideoId(customUrl)

        val baseGuide = when {
            // Setting table
            combined.containsAny("table", "set the table", "setting table", "place setting", "dining") -> {
                HowToGuide(
                    choreTitle = "Setting the Table",
                    summary = "A proper basic place setting makes any meal feel intentional and organized.",
                    searchKeywords = "how to set a table basic place setting step by step",
                    videoOptions = listOf(
                        VideoOption("⚡ Quick Demo", "U8ZCaB7XyJQ"),
                        VideoOption("📋 Step-by-Step", "V52nGn-coKo")
                    )
                )
            }

            // Dedicated: Walking the Dog (outdoor exercise, leash, waste bags)
            combined.containsAny("walk dog", "walking dog", "walking the dog", "walk the dog", "dog walk", "waling the dog", "waling dog", "walk puppy", "dog walking") -> {
                HowToGuide(
                    choreTitle = "Walking the Dog",
                    summary = "Daily walks give your dog essential physical exercise, calming sensory enrichment, and a healthy routine.",
                    searchKeywords = "how to walk a dog on a leash training tips for beginners",
                    videoOptions = listOf(
                        VideoOption("⚡ Leash Walking Tips", "pgw7vhXWik0")
                    )
                )
            }

            // Public Transit & School Bus
            combined.containsAny("bus", "transit", "train", "subway", "commute", "ride the bus", "take the bus", "school bus", "metro", "catch the bus") -> {
                HowToGuide(
                    choreTitle = "Taking Public Transit & School Bus",
                    summary = "Riding the bus is smooth and stress-free when you check your schedule and prep your pass before walking out the door.",
                    searchKeywords = "how to ride city bus public transit for beginners",
                    videoOptions = listOf(
                        VideoOption("⚡ How to Ride the Bus", "JpMvH2UerNg"),
                        VideoOption("📋 Transit Basics", "T8ezFxfIfbk")
                    )
                )
            }

            // Cooking & Meal Preparation
            combined.containsAny("cook", "cooking", "meal prep", "prepare meal", "make breakfast", "make lunch", "make dinner", "bake", "recipe", "groceries", "eggs", "pack lunch", "sandwich") -> {
                HowToGuide(
                    choreTitle = "Cooking & Meal Preparation",
                    summary = "Cooking at home is simple and satisfying when you prep all your ingredients before turning on the heat.",
                    searchKeywords = "basic cooking skills for beginners easy step by step",
                    videoOptions = listOf(
                        VideoOption("⚡ Knife & Prep Basics", "dCGS067s0zo")
                    )
                )
            }

            // School & Homework & Studying
            combined.containsAny("school", "homework", "study", "studying", "class", "backpack", "pack bag", "exam", "test", "assignment", "project") -> {
                HowToGuide(
                    choreTitle = "School & Homework Focus",
                    summary = "Breaking school assignments into short, focused sprints prevents burnout and keeps you on top of deadlines.",
                    searchKeywords = "how to focus on homework ADHD study tips pomodoro",
                    videoOptions = listOf(
                        VideoOption("⚡ Study Focus", "V52nGn-coKo")
                    )
                )
            }

            // Morning Routine & Personal Hygiene
            combined.containsAny("hygiene", "shower", "teeth", "brush teeth", "shave", "meds", "medicine", "vitamins", "get dressed", "groom") -> {
                HowToGuide(
                    choreTitle = "Personal Care & Hygiene Routine",
                    summary = "A steady self-care routine grounds your morning and gives you clear mental energy for the whole day.",
                    searchKeywords = "daily personal hygiene routine habits step by step"
                )
            }

            // Pet Care & Feeding (Indoor care / bowls / litter)
            combined.containsAny("pet", "feed dog", "feed cat", "litter", "litter box", "clean cage", "aquarium", "fish", "puppy food", "cat food") -> {
                HowToGuide(
                    choreTitle = "Pet Care & Feeding",
                    summary = "Pets thrive on consistent schedules, and caring for them builds rewarding daily momentum.",
                    searchKeywords = "how to care for pets daily routine feeding cleaning",
                    videoOptions = listOf(
                        VideoOption("⚡ Pet Care Tips", "pgw7vhXWik0")
                    )
                )
            }

            // Fitness & Exercise
            combined.containsAny("workout", "gym", "exercise", "run", "running", "stretch", "cardio", "lift", "weights") -> {
                HowToGuide(
                    choreTitle = "Fitness & Workout Session",
                    summary = "Moving your body releases endorphins, sharpens focus, and clears mental fatigue.",
                    searchKeywords = "beginner workout routine easy step by step at home"
                )
            }

            // Folding laundry / clothes
            combined.containsAny("laundry", "fold", "folding", "clothes", "shirt", "pants", "blanket", "quilt") -> {
                HowToGuide(
                    choreTitle = "Folding Laundry Neatly",
                    summary = "Folding immediately prevents wrinkles and keeps closet shelves organized.",
                    searchKeywords = "how to fold clothes fast neat laundry tutorial",
                    videoOptions = listOf(
                        VideoOption("⚡ 2-Sec Fold", "uz6rjbw0ZA0")
                    )
                )
            }

            // Washing dishes
            combined.containsAny("dish", "dishes", "wash dishes", "sink", "dishwasher", "pots", "pans") -> {
                HowToGuide(
                    choreTitle = "Washing & Clearing Dishes",
                    summary = "Tackling dishes in the right order saves water, soap, and time.",
                    searchKeywords = "how to wash dishes efficiently by hand step by step",
                    videoOptions = listOf(
                        VideoOption("⚡ Hand Wash Routine", "qddGMCplL2o")
                    )
                )
            }

            // Making bed
            combined.containsAny("bed", "make bed", "making bed", "sheets", "pillow", "comforter", "duvet") -> {
                HowToGuide(
                    choreTitle = "Making the Bed",
                    summary = "Starting your day with a made bed gives you an instant mental win.",
                    searchKeywords = "how to make a bed military neat hospital corners tutorial",
                    videoOptions = listOf(
                        VideoOption("⚡ Bed Making Guide", "mJIKB8D3650")
                    )
                )
            }

            // Cleaning bathroom
            combined.containsAny("bathroom", "toilet", "bath", "shower", "tub", "mirror", "restroom") -> {
                HowToGuide(
                    choreTitle = "Cleaning the Bathroom",
                    summary = "A clean bathroom feels fresh and hygienic with just a few focused steps.",
                    searchKeywords = "how to clean a bathroom fast and thoroughly step by step",
                    videoOptions = listOf(
                        VideoOption("⚡ Fast Bathroom Clean", "YKpuELbeZQM")
                    )
                )
            }

            // Sweeping / Mopping / Vacuuming
            combined.containsAny("sweep", "sweeping", "mop", "mopping", "vacuum", "vacuuming", "floor") -> {
                HowToGuide(
                    choreTitle = "Sweeping & Mopping Floors",
                    summary = "Clean floors instantly make the entire home feel open and peaceful.",
                    searchKeywords = "how to sweep and mop floors properly beginner tutorial",
                    videoOptions = listOf(
                        VideoOption("⚡ Clean Floors", "YKpuELbeZQM")
                    )
                )
            }

            // Yard work / Gardening
            combined.containsAny("yard", "lawn", "garden", "rake", "raking", "mow", "mowing", "weed", "weeding", "patio") -> {
                HowToGuide(
                    choreTitle = "Tackling Yard & Garden Work",
                    summary = "Fresh air and tidy outdoor spaces give a strong sense of accomplishment.",
                    searchKeywords = "how to clean up yard lawn care for beginners step by step"
                )
            }

            // Custom user task (Option 2: Pure Tutorial Vault - zero fake steps)
            else -> {
                val capitalized = title.replaceFirstChar { it.uppercase() }
                val customSummary = if (!notes.isNullOrBlank()) {
                    notes
                } else if (customId != null) {
                    "Distraction-free video tutorial linked for this task."
                } else {
                    "Search YouTube for tutorials or link any video to watch right here distraction-free."
                }
                HowToGuide(
                    choreTitle = capitalized,
                    summary = customSummary,
                    steps = emptyList(),
                    searchKeywords = "how to $title tutorial step by step"
                )
            }
        }

        return if (customId != null) {
            val customOption = VideoOption("Your Linked Video", customId)
            baseGuide.copy(videoOptions = listOf(customOption) + baseGuide.videoOptions)
        } else {
            baseGuide
        }
    }

    private fun String.containsAny(vararg keywords: String): Boolean {
        return keywords.any { this.contains(it) }
    }
}
