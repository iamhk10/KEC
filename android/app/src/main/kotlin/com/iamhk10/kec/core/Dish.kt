package com.iamhk10.kec.core

/** What a dish looks like on the mess menu. The icon is picked from the words in the dish name. */
enum class DishKind(val label: String, val veg: Boolean = true) {
    PANEER("Paneer"), CHICKEN("Chicken", false), FISH("Fish", false), EGG("Egg", false),
    PURI("Puri"), ROTI("Roti"), PARATHA("Paratha"), RICE("Rice"), DAL("Dal"), RICE_DAL("Dal chawal"),
    CHOLE("Chole"), BHATURE("Bhature"), ALOO("Aloo"), SABZI("Sabzi"), SAMOSA("Snack"),
    TEA("Tea"), MILK("Milk"), SWEET("Sweet"), SALAD("Salad"), CURD("Curd"),
    NOODLES("Noodles"), BREAD("Bread"), POHA("Poha"), DOSA("Dosa"), OTHER("Other"),
}

object Dish {
    private val rules: List<Pair<DishKind, List<String>>> = listOf(
        DishKind.CHICKEN to listOf("chicken", "murgh", "murg", "kukkad"),
        DishKind.FISH to listOf("fish", "machhli", "machli", "macchi", "machhi"),
        DishKind.EGG to listOf("egg", "anda", "omelette", "omlet", "omelet"),
        DishKind.PANEER to listOf("paneer", "cheese"),
        DishKind.BHATURE to listOf("bhature", "bhatura", "bature"),
        DishKind.CHOLE to listOf("chole", "chhole", "chana", "rajma", "chhola"),
        DishKind.PURI to listOf("puri", "poori", "luchi"),
        DishKind.PARATHA to listOf("paratha", "parantha", "parotta"),
        DishKind.ROTI to listOf("roti", "chapati", "chapatti", "phulka", "naan", "chilla", "cheela", "kulcha"),
        DishKind.SAMOSA to listOf("samosa", "kachori", "pakora", "pakoda", "bhajiya", "bhajia", "vada", "tikki", "cutlet", "kebab"),
        DishKind.POHA to listOf("poha", "upma", "khichda", "daliya", "dalia", "oats", "cornflakes", "cereal"),
        DishKind.DOSA to listOf("dosa", "idli", "uttapam", "uthappam", "appam"),
        DishKind.NOODLES to listOf("noodle", "chowmein", "chow mein", "maggi", "pasta", "macaroni", "hakka"),
        DishKind.BREAD to listOf("sandwich", "bread", "toast", "burger", "pav", "bun"),
        DishKind.TEA to listOf("tea", "chai", "coffee"),
        DishKind.MILK to listOf("milk", "doodh", "bournvita", "horlicks", "boost", "shake"),
        DishKind.SWEET to listOf("jamun", "jalebi", "kheer", "halwa", "halva", "laddu", "ladoo", "rasgulla", "sweet", "meetha", "custard", "ice cream", "icecream", "gajar", "barfi", "rasmalai", "payasam"),
        DishKind.CURD to listOf("curd", "dahi", "raita", "lassi", "chaas", "chhach", "buttermilk", "yogurt", "yoghurt"),
        DishKind.SALAD to listOf("salad", "kheera", "kakdi", "cucumber", "pyaz", "onion", "sprout", "tamatar", "tomato", "achar", "pickle", "papad"),
        DishKind.ALOO to listOf("aloo", "alu", "potato", "dum aloo"),
        DishKind.DAL to listOf("dal", "daal", "sambar", "sambhar", "rasam", "kadhi", "kadi"),
        DishKind.RICE to listOf("chawal", "rice", "bhaat", "bhat", "pulao", "pulav", "biryani", "khichdi", "khichri", "jeera"),
        DishKind.SABZI to listOf("sabzi", "sabji", "subji", "bhaji", "veg", "gobi", "gobhi", "bhindi", "baingan", "lauki", "tori", "palak", "saag", "matar", "mushroom", "kofta", "curry", "masala", "karela", "kaddu", "parwal", "soya", "soyabean", "nutrela"),
    )

    private fun words(name: String): List<String> = name.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }

    /** The icon kind for a dish name, e.g. "Matar paneer" -> PANEER, "Dal chawal" -> RICE_DAL, "Chhote bhature" -> BHATURE. */
    fun kindOf(name: String): DishKind {
        val low = name.lowercase()
        val ws = words(name)
        fun has(keys: List<String>) = keys.any { k -> if (k.contains(' ')) low.contains(k) else ws.any { it == k || (k.length >= 4 && it.startsWith(k)) } }
        val dal = has(listOf("dal", "daal", "sambar", "sambhar", "rasam", "kadhi", "kadi"))
        val rice = has(listOf("chawal", "rice", "bhaat", "bhat", "pulao", "pulav", "biryani", "khichdi", "khichri"))
        if (dal && rice) return DishKind.RICE_DAL
        for ((kind, keys) in rules) if (has(keys)) return kind
        return DishKind.OTHER
    }

    /** "Roti, Dal, Aloo sabzi" -> ["Roti", "Dal", "Aloo sabzi"]. A new line also separates dishes. */
    fun split(text: String): List<String> =
        text.split(',', '\n', ';').map { it.trim() }.filter { it.isNotEmpty() }.map { it.take(40) }

    fun join(dishes: List<String>): String = dishes.joinToString(", ")
}
