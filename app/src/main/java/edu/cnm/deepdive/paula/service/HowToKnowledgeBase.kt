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
                    searchKeywords = "how to fold clothes fast neat konmari laundry tutorial",
                    videoOptions = listOf(
                        VideoOption("⚡ 2-Sec Fold", "b5AWQ5aBpsE"),
                        VideoOption("📋 KonMari Fold", "w_l1q9z-6mE")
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
                        VideoOption("⚡ Fast Workflow", "7sE2Z9Y0zG0")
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
                        VideoOption("⚡ Hospital Corners", "yv3G2xS1j0U")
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
                        VideoOption("⚡ Fast Clean", "3e8L5T1_vI0")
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
                        VideoOption("⚡ Sweep & Mop", "V52nGn-coKo")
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

            // General / Fallback for any other custom task
            else -> {
                val capitalized = title.replaceFirstChar { it.uppercase() }
                HowToGuide(
                    choreTitle = capitalized,
                    summary = "Break $title into small, manageable milestones with Paula's guidance.",
                    steps = listOf(
                        "Prepare your space: Gather all needed tools and supplies before getting started.",
                        "Set a timer for 10–15 minutes and focus purely on the first small step.",
                        "Work with steady pacing—one step at a time, keeping your workspace neat as you go.",
                        "Review your finished work, celebrate your progress, and check it off your list!"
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
