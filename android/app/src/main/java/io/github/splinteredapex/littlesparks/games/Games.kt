package io.github.splinteredapex.littlesparks.games

import io.github.splinteredapex.littlesparks.data.Store

class HomeCat(val id: String, val label: String, val icon: String, val c: String, val items: List<GameDef>)

/** Every game, grouped the way the home screen shows them. */
object Games {
    val cats: List<HomeCat> by lazy {
        listOf(
            HomeCat("words", "Words", "📖", "blue", listOf(LettersGame, RhymeGame, WordPuzzle, GardenPuzzle)),
            HomeCat("numbers", "Numbers & shapes", "🔢", "red", listOf(CountGame, ShopGame, ShapesGame, CopyGame)),
            HomeCat("think", "Thinking & memory", "🧠", "green", listOf(NextGame, SortPuzzle, PairsGame, LightGame, TrolleyGame, SpotGame, RobotGame, HousesGame)),
            HomeCat("quick", "Quick fingers", "⚡", "purple", listOf(MoleGame, BalloonGame, BrickGame, RaceGame, CapyGame)),
        )
    }

    fun isXmas(): Boolean = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) == java.util.Calendar.DECEMBER

    fun sleepsText(): String {
        val c = java.util.Calendar.getInstance()
        if (c.get(java.util.Calendar.MONTH) != java.util.Calendar.DECEMBER) return "3 festive games"
        val n = 25 - c.get(java.util.Calendar.DAY_OF_MONTH)
        return when { n > 1 -> "$n sleeps until Christmas"; n == 1 -> "1 sleep until Christmas"; n == 0 -> "Merry Christmas!"; else -> "Happy Christmas time!" }
    }

    /** Tile pictures (the web app's tileIcon). Text icons start with "T:". */
    fun tileIcon(id: String): List<String> = when (id) {
        "count" -> listOf("T:1 2 3")
        "letters" -> listOf("T:a b c")
        "moles" -> listOf(MoleArt.svg("mole"))
        "shapes" -> listOf("""<svg viewBox="0 0 100 100"><polygon points="50,8 94,88 6,88" fill="#fff"/></svg>""", """<svg viewBox="0 0 100 100"><circle cx="50" cy="50" r="42" fill="#fff"/></svg>""")
        "next" -> listOf("""<svg viewBox="0 0 100 100"><circle cx="50" cy="50" r="40" fill="#fff"/></svg>""", """<svg viewBox="0 0 100 100"><rect x="12" y="12" width="76" height="76" rx="8" fill="#fff"/></svg>""", """<svg viewBox="0 0 100 100"><circle cx="50" cy="50" r="38" fill="none" stroke="#fff" stroke-width="8" stroke-dasharray="14 12"/></svg>""")
        "pairs" -> listOf("""<svg viewBox="0 0 100 100"><rect x="14" y="6" width="72" height="88" rx="12" fill="#fff"/></svg>""", """<svg viewBox="0 0 100 100"><rect x="14" y="6" width="72" height="88" rx="12" fill="#fff"/></svg>""")
        "copy" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><rect x="4" y="4" width="42" height="42" rx="8"/><rect x="54" y="54" width="42" height="42" rx="8"/><rect x="54" y="4" width="42" height="42" rx="8" opacity=".35"/><rect x="4" y="54" width="42" height="42" rx="8" opacity=".35"/></g></svg>""")
        "lights" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><path d="M46 46 H6 A40 40 0 0 1 46 6Z"/><path d="M54 46 V6 A40 40 0 0 1 94 46Z" opacity=".45"/><path d="M46 54 V94 A40 40 0 0 1 6 54Z" opacity=".45"/><path d="M54 54 H94 A40 40 0 0 1 54 94Z" opacity=".45"/></g></svg>""")
        "race" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><rect x="32" y="8" width="36" height="62" rx="12"/><rect x="24" y="16" width="8" height="14" rx="3"/><rect x="68" y="16" width="8" height="14" rx="3"/><rect x="24" y="48" width="8" height="14" rx="3"/><rect x="68" y="48" width="8" height="14" rx="3"/></g><rect x="37" y="22" width="26" height="11" rx="4" fill="#1f6c96"/><rect x="47" y="8" width="6" height="62" fill="#e0584b"/><g fill="#fff" opacity=".55"><rect x="10" y="76" width="6" height="16"/><rect x="84" y="76" width="6" height="16"/><rect x="47" y="78" width="6" height="14"/></g></svg>""")
        "capy" -> listOf("""<svg viewBox="0 0 100 100"><circle cx="50" cy="14" r="11" fill="#f39a2b"/><ellipse cx="55" cy="4" rx="5" ry="2.4" fill="#3ea567"/><ellipse cx="28" cy="32" rx="7" ry="5" fill="#5a3a1c"/><ellipse cx="72" cy="32" rx="7" ry="5" fill="#5a3a1c"/><rect x="20" y="28" width="60" height="58" rx="22" fill="#e8c49a"/><rect x="29" y="56" width="42" height="26" rx="13" fill="#cfa477"/><ellipse cx="43" cy="63" rx="4" ry="2.4" fill="#3b2614"/><ellipse cx="57" cy="63" rx="4" ry="2.4" fill="#3b2614"/><g fill="none" stroke="#3b2614" stroke-width="2.6" stroke-linecap="round"><path d="M33 46 q4 -4 8 0"/><path d="M59 46 q4 -4 8 0"/><path d="M45 73 q5 4 10 0"/></g></svg>""")
        "balloons" -> listOf("""<svg viewBox="0 0 100 100"><path d="M30 62 Q28 80 36 96" fill="none" stroke="#fff" stroke-width="2.5"/><path d="M66 58 Q70 78 62 96" fill="none" stroke="#fff" stroke-width="2.5"/><ellipse cx="30" cy="38" rx="19" ry="23" fill="#fff"/><ellipse cx="66" cy="34" rx="17" ry="21" fill="#fff" opacity=".75"/><ellipse cx="23" cy="29" rx="4" ry="7" fill="#b9548f" opacity=".35"/></svg>""")
        "robot" -> listOf("""<svg viewBox="0 0 100 100"><path d="M50 22 V10" stroke="#fff" stroke-width="5" stroke-linecap="round"/><circle cx="50" cy="8" r="6" fill="#fff"/><rect x="18" y="22" width="64" height="50" rx="12" fill="#fff"/><circle cx="37" cy="44" r="8" fill="#2a8fd0"/><circle cx="63" cy="44" r="8" fill="#2a8fd0"/><rect x="36" y="58" width="28" height="6" rx="3" fill="#2a8fd0"/><rect x="30" y="76" width="40" height="18" rx="6" fill="#fff" opacity=".8"/></svg>""")
        "trolley" -> listOf("""<svg viewBox="0 0 100 100"><path d="M6 22 H18 L28 66 H86 L94 34 H24" fill="none" stroke="#fff" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"/><circle cx="36" cy="82" r="7" fill="#fff"/><circle cx="78" cy="82" r="7" fill="#fff"/><circle cx="46" cy="40" r="9" fill="#fff" opacity=".7"/><circle cx="66" cy="44" r="8" fill="#fff" opacity=".7"/></svg>""")
        "spot" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><rect x="4" y="22" width="42" height="56" rx="6" opacity=".9"/><rect x="54" y="22" width="42" height="56" rx="6" opacity=".9"/></g><circle cx="25" cy="44" r="8" fill="#22a6a1"/><circle cx="75" cy="44" r="8" fill="#e0584b"/><circle cx="75" cy="44" r="15" fill="none" stroke="#fff" stroke-width="4" stroke-dasharray="6 4"/></svg>""")
        "word" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><rect x="3" y="34" width="29" height="29" rx="6"/><rect x="36" y="34" width="29" height="29" rx="6" opacity=".6"/><rect x="69" y="34" width="29" height="29" rx="6" opacity=".3"/></g></svg>""")
        "sort" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><circle cx="20" cy="30" r="9"/><circle cx="34" cy="44" r="9"/><circle cx="16" cy="54" r="9"/><rect x="58" y="22" width="16" height="16" rx="3" opacity=".6"/><rect x="78" y="34" width="16" height="16" rx="3" opacity=".6"/><rect x="62" y="46" width="16" height="16" rx="3" opacity=".6"/><polygon points="50,66 62,88 38,88" opacity=".35"/></g></svg>""")
        "garden" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><circle cx="50" cy="26" r="13"/><circle cx="72" cy="42" r="13"/><circle cx="64" cy="66" r="13"/><circle cx="36" cy="66" r="13"/><circle cx="28" cy="42" r="13"/></g><circle cx="50" cy="48" r="11" fill="#e8b13f"/></svg>""")
        "bricks" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><rect x="4" y="8" width="28" height="12" rx="3"/><rect x="36" y="8" width="28" height="12" rx="3"/><rect x="68" y="8" width="28" height="12" rx="3" opacity=".45"/><rect x="20" y="24" width="28" height="12" rx="3" opacity=".45"/><rect x="52" y="24" width="28" height="12" rx="3"/><circle cx="60" cy="62" r="7"/><rect x="26" y="84" width="48" height="9" rx="4.5"/></g></svg>""")
        "rhyme" -> listOf("T:cat hat")
        "shop" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><path d="M14 40 L24 14 H76 L86 40Z"/><rect x="18" y="40" width="64" height="48" rx="4" opacity=".75"/></g><circle cx="50" cy="64" r="14" fill="#e8b13f"/><circle cx="50" cy="64" r="8" fill="none" stroke="#6b4a10" stroke-width="3"/></svg>""")
        "houses" -> listOf("""<svg viewBox="0 0 100 100"><g fill="#fff"><polygon points="4,46 26,24 48,46"/><rect x="9" y="46" width="34" height="34"/><polygon points="52,46 74,24 96,46" opacity=".6"/><rect x="57" y="46" width="34" height="34" opacity=".6"/></g><circle cx="26" cy="62" r="7" fill="#8461c9"/></svg>""")
        else -> listOf("T:🎄")
    }
}
