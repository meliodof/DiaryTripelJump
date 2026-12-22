package com.example.diarytripeljump.data

object CompetitionLevel {
    private val rules = linkedMapOf(
        "Международный" to Regex("""\b(международн[а-я]*|(?:чемпионат|первенство|кубок) (?:мира|европы|азии)|олимпийские игры|diamond league|world athletics|бриллиантовая лига)\b"""),
        "Всероссийский" to Regex("""\b(всероссийск[а-я]*|россии|рф|национальн[а-я]*)\b"""),
        "Областной" to Regex("""\b(област[а-я]*|региональн[а-я]*|краев[а-я]*|края|республики|республиканск[а-я]*)\b"""),
        "Городской" to Regex("""\b(городск[а-я]*|города|муниципальн[а-я]*|москвы|санкт-петербурга)\b|\bг\.\s*[а-я]""")
    )
    val choices = rules.keys.toList().asReversed()

    fun infer(name: String): String? {
        val text = name.lowercase().replace('ё', 'е').replace(Regex("""\s+"""), " ")
        return rules.entries.firstOrNull { it.value.containsMatchIn(text) }?.key
    }
}

fun Competition.levelLabel(): String? = levelOverride ?: CompetitionLevel.infer(name)
