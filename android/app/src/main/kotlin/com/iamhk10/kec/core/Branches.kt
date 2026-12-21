package com.iamhk10.kec.core

/** Institution levels and their branches / trades for the setup screen. */
object Branches {
    data class Level(val id: String, val name: String, val hint: String, val branches: List<String>, val maxSem: Int)

    val LEVELS: List<Level> = listOf(
        Level(
            "engg", "Engineering", "B.Tech / B.E.",
            listOf(
                "EEE", "EE", "ECE", "ETC", "CSE", "IT", "AI & ML", "Data Science", "Cyber Security", "ME", "CE", "MSM",
                "Chemical", "Production", "Mining", "Metallurgy", "Aerospace", "Automobile", "Biotechnology",
                "Instrumentation", "Textile", "Agriculture", "Food Technology", "Petroleum", "Marine", "Robotics",
            ),
            8,
        ),
        Level(
            "poly", "Polytechnic", "Diploma",
            listOf(
                "Civil", "Mechanical", "Electrical", "Electronics & Comm.", "Computer Science", "IT", "Automobile", "Chemical",
                "Mining", "Mechatronics", "Textile", "Architecture", "Fashion Design", "Pharmacy",
            ),
            6,
        ),
        Level(
            "iti", "ITI", "Trades",
            listOf(
                "Electrician", "Wireman", "Fitter", "Welder", "Turner", "Machinist", "Mechanic Motor Vehicle", "Mechanic Diesel",
                "Refrigeration & AC", "Electronics Mechanic", "Instrument Mechanic", "COPA", "Draughtsman Civil",
                "Draughtsman Mechanical", "Plumber", "Carpenter",
            ),
            4,
        ),
        Level(
            "iit", "IIT / NIT / IIIT", "Institutes of national importance",
            listOf(
                "CSE", "EE", "ECE", "ME", "CE", "Chemical", "Aerospace", "Metallurgy & Materials", "Engineering Physics",
                "Mathematics & Computing", "Biological Sciences", "Energy",
            ),
            8,
        ),
        Level("other", "Other", "University / college", emptyList(), 12),
    )

    fun level(id: String): Level? = LEVELS.firstOrNull { it.id == id }

}
