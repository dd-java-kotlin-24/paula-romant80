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
        val steps: List<String>,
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
                    steps = listOf(
                        "Place the dinner plate in the center of the placemat or seating area.",
                        "Place the dinner fork on the left side of the plate (napkin underneath or to the left).",
                        "Place the dinner knife on the right side of the plate, blade pointing inward toward the plate.",
                        "Place the soup/dessert spoon to the right of the knife.",
                        "Set the water or drinking glass at the top-right corner, just above the knife."
                    ),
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
                    steps = listOf(
                        "Clip on leash or harness securely; double-check that collar and ID tags are on.",
                        "Pack essentials: dog waste bags, a pocket of training treats, house keys, and phone.",
                        "Check pavement temperature with the back of your hand (if too hot for 7 seconds, walk on grass).",
                        "Maintain a relaxed, loose leash; let your dog sniff grass and poles for mental enrichment.",
                        "Clean up waste immediately with bags and dispose in outdoor garbage cans.",
                        "Wipe paws at the door upon return, give praise, and offer a bowl of cool, clean water."
                    ),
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
                    steps = listOf(
                        "Check your transit app or school schedule for your route number and departure time.",
                        "Pack essentials: backpack, student ID or bus pass, fare/phone, and house keys.",
                        "Arrive at the bus stop 5 minutes early so you never have to rush or worry about missing it.",
                        "Check the digital sign above the windshield as the bus approaches to confirm route and direction.",
                        "Step on board, tap your pass or show ID, and take a seat or hold a secure handrail.",
                        "Watch for your stop and pull the yellow cord or press the stop button one block ahead."
                    ),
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
                    steps = listOf(
                        "Wash your hands with warm soapy water for 20 seconds before handling food.",
                        "Mise en place: Gather all ingredients, cutting board, knife, pans, and spices onto the counter first.",
                        "Prep first: Chop, measure, and open cans before you turn on the stove or oven.",
                        "Cook with a timer running so you never lose track of food on the burner.",
                        "Clean as you go: Wipe down counters and rinse prep bowls while food simmers."
                    ),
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
                    steps = listOf(
                        "Check your student portal or planner to list today's exact assignments.",
                        "Pack your backpack the night before: notebooks, laptop, charger, pens, and homework folders.",
                        "Set a 25-minute timer (Pomodoro technique) and silence phone notifications.",
                        "Tackle the hardest or most urgent assignment first while your energy is fresh.",
                        "Take a 5-minute break to stretch and drink water after each completed focus block."
                    ),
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
                    steps = listOf(
                        "Brush your teeth for 2 full minutes, reaching front, back, and chewing surfaces, then floss.",
                        "Wash your face with warm water and cleanser, then pat dry with a clean towel.",
                        "Take scheduled daily vitamins or medications with a full glass of water.",
                        "Apply deodorant and dress in fresh, comfortable clothes suited for the day's weather."
                    ),
                    searchKeywords = "daily personal hygiene routine habits step by step"
                )
            }

            // Pet Care & Feeding (Indoor care / bowls / litter)
            combined.containsAny("pet", "feed dog", "feed cat", "litter", "litter box", "clean cage", "aquarium", "fish", "puppy food", "cat food") -> {
                HowToGuide(
                    choreTitle = "Pet Care & Feeding",
                    summary = "Pets thrive on consistent schedules, and caring for them builds rewarding daily momentum.",
                    steps = listOf(
                        "Check and wash pet food and water bowls; refill with fresh, clean water.",
                        "Measure exact food portion according to their diet guidelines.",
                        "For cats: scoop the litter box daily into a bag and dispose properly.",
                        "Seal pet food bag or bin tightly to preserve freshness and keep pests away."
                    ),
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
                    steps = listOf(
                        "Put on athletic clothes and comfortable workout shoes.",
                        "Fill a reusable water bottle and grab a small towel.",
                        "Warm up for 3–5 minutes with light dynamic stretches or easy walking.",
                        "Follow your planned workout routine with steady breathing and good form.",
                        "Cool down for 2 minutes and hydrate with plenty of water."
                    ),
                    searchKeywords = "beginner workout routine easy step by step at home"
                )
            }

            // Folding laundry / clothes
            combined.containsAny("laundry", "fold", "folding", "clothes", "shirt", "pants", "blanket", "quilt") -> {
                HowToGuide(
                    choreTitle = "Folding Laundry Neatly",
                    summary = "Folding immediately prevents wrinkles and keeps closet shelves organized.",
                    steps = listOf(
                        "Clear a flat, clean surface like a bed, table, or clean counter.",
                        "For shirts: Lay face down, smooth wrinkles, fold sleeves in, then fold bottom up in half.",
                        "For pants: Shake out legs, align seams, fold one leg over the other, then fold in half or thirds.",
                        "Stack folded clothes by category (shirts, pants, towels) before putting them away."
                    ),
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
                    steps = listOf(
                        "Scrape all leftover food scraps into the trash or compost bin.",
                        "Stack like items together (glasses, cutlery, plates, cookware) beside the sink.",
                        "Wash from cleanest to dirtiest: glasses first, then silverware, plates, and pots/pans last.",
                        "Rinse with hot clean water and place upside-down in the drying rack to air dry."
                    ),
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
                    steps = listOf(
                        "Pull the fitted sheet taut over all four corners of the mattress.",
                        "Pull the flat top sheet up to the headboard, smoothing out any creases or folds.",
                        "Pull your comforter or quilt up, folding the top sheet back about 6 inches over it.",
                        "Fluff your pillows with both hands and place them neatly against the headboard."
                    ),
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
                    steps = listOf(
                        "Remove bath mats, towels, and counter clutter so all surfaces are clear.",
                        "Apply toilet cleaner under the rim and spray bathroom cleaner on sink and counters; let sit 2 minutes.",
                        "Wipe the mirror with glass cleaner and a microfiber cloth for a streak-free shine.",
                        "Scrub the sink bowl, faucet, and counters with a damp sponge, then wipe dry.",
                        "Scrub the inside of the toilet with the bowl brush, flush, and wipe the seat and exterior."
                    ),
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
                    steps = listOf(
                        "Pick up shoes, wires, rugs, and clutter off the floor first.",
                        "Start at the furthest corner or perimeter of the room and sweep toward the entryway.",
                        "Gather debris into a dustpan and empty directly into the trash.",
                        "If mopping: dip mop in warm cleaning solution, wring out thoroughly, and mop in gentle figure-8 strokes.",
                        "Allow the floor to air dry completely before replacing rugs or walking on it."
                    ),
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
                    steps = listOf(
                        "Walk the yard first to pick up sticks, stones, pet items, and garden toys.",
                        "Work section by section rather than trying to do the entire yard at once.",
                        "Rake leaves into manageable piles on a tarp or collect directly into yard-waste bags.",
                        "Sweep or blow clippings off walkways and driveways for a crisp, clean finish.",
                        "Clean and return all garden tools to the garage or shed when finished."
                    ),
                    searchKeywords = "how to clean up yard lawn care for beginners step by step"
                )
            }

            // General / Fallback for any other custom task (Executive-Dysfunction Friendly)
            else -> {
                val capitalized = title.replaceFirstChar { it.uppercase() }
                HowToGuide(
                    choreTitle = capitalized,
                    summary = "Break \"$title\" into calm, manageable micro-actions with Paula's guidance.",
                    steps = listOf(
                        "Clarify the finish line: What does 'done' look like for this task?",
                        "Gather the essentials: Collect whatever tools, items, or information you need first.",
                        "Take the 2-minute starter action: Complete the very first micro-step to build momentum.",
                        "Stay focused on this single task until finished or until your timer rings.",
                        "Review your finished work, celebrate your follow-through, and check it off!"
                    ),
                    searchKeywords = "how to $title step by step tutorial for beginners"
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
