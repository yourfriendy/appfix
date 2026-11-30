package com.afmir.typerboard

import android.graphics.Paint
import android.graphics.Typeface

object EmojiData {
    class Category(val icon: String, val emojis: List<String>)

    private fun split(s: String): List<String> = s.trim().split(" ").filter { it.isNotEmpty() }

    private fun seq(vararg cps: Int): String {
        val sb = StringBuilder()
        for (cp in cps) sb.appendCodePoint(cp)
        return sb.toString()
    }

    private val paint = Paint()
    private var catCache: List<Category>? = null
    private var latestCache: List<String>? = null

    // Call with the installed emoji font (or null for the phone's font) - rebuilds the lists.
    fun useTypeface(tf: Typeface?) {
        paint.typeface = tf
        catCache = null
        latestCache = null
    }

    // Keep only emoji the device font can really draw (hides empty boxes on older phones).
    private fun strict(list: List<String>): List<String> = list.filter { paint.hasGlyph(it) }

    private fun filterOrAll(list: List<String>): List<String> {
        val ok = strict(list)
        return if (ok.size < list.size / 4) list else ok
    }

    // Newest first: Unicode 16 (2024), 15.1 (2023), 15.0 (2022), 14.0 (2021)
    private val latestRaw: List<String> by lazy {
        val l = mutableListOf<String>()
        l.addAll(split("🫩 🫆 🪾 🫜 🪉 🪏 🫟"))
        l.add(seq(0x1F642, 0x200D, 0x2194, 0xFE0F))
        l.add(seq(0x1F642, 0x200D, 0x2195, 0xFE0F))
        l.add(seq(0x1F426, 0x200D, 0x1F525))
        l.add(seq(0x1F34B, 0x200D, 0x1F7E9))
        l.add(seq(0x1F344, 0x200D, 0x1F7EB))
        l.add(seq(0x26D3, 0xFE0F, 0x200D, 0x1F4A5))
        l.addAll(split("🫨 🩷 🩵 🩶 🫷 🫸 🫎 🫏 🪽 🪿 🪼 🪻 🫚 🫛 🪭 🪮 🪇 🪈 🪯 🛜"))
        l.add(seq(0x1F426, 0x200D, 0x2B1B))
        l.addAll(split("🫠 🫢 🫣 🫡 🫥 🫤 🥹 🫱 🫲 🫳 🫴 🫰 🫵 🫶 🧌 🪸 🪷 🪹 🪺 🫘 🫗 🫙 🛝 🛞 🛟 🪬 🪩 🪫 🩼 🩻 🫧 🪪 🟰"))
        l
    }

    val latestSupported: List<String>
        get() {
            val c = latestCache
            if (c != null) return c
            val v = strict(latestRaw)
            latestCache = v
            return v
        }

    private val rawCategories: List<Pair<String, List<String>>> = listOf(
        Pair("😀", split("😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 😚 😙 🥲 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 🤥 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🤧 🥵 🥶 🥴 😵 🤯 🤠 🥳 🥸 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 💩 🤡 👹 👺 👻 👽 👾 🤖 😺 😸 😹 😻 😼 😽 🙀 😿 😾")),
        Pair("👋", split("👋 🤚 🖐 ✋ 🖖 👌 🤌 🤏 ✌ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 ✍ 💅 🤳 💪 🦾 🦵 🦶 👂 👃 🧠 🦷 👀 👅 👄 👶 🧒 👦 👧 🧑 👱 👨 👩 🧔 👴 👵 🙍 🙎 🙅 🙆 💁 🙋 🙇 🤦 🤷 💆 💇 🚶 🏃 💃 🕺 👯 🧘")),
        Pair("❤", split("❤ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣ 💕 💞 💓 💗 💖 💘 💝 💟 💌 💋 💯 💢 💥 💫 💦 💨 💬 💭 💤 ✨ 🌟 ⭐ 🔥 🎉 🎊 🎈 🎁 🏆 🥇 🥈 🥉 👑 💎 🔔 🎵 🎶")),
        Pair("🐶", split("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐒 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🕷 🦂 🐢 🐍 🦎 🐙 🦑 🦐 🦀 🐡 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐅 🐆 🦓 🦍 🐘 🦛 🦏 🐪 🐫 🦒 🦘 🐃 🐂 🐄 🐎 🐖 🐏 🐑 🐐 🦌 🐕 🐩 🐈 🐓 🦃 🦚 🦜 🦢 🐇 🦝 🦨 🦦 🦥 🐁 🐀 🌵 🎄 🌲 🌳 🌴 🌱 🌿 🍀 🍁 🍂 🍃 🌺 🌻 🌹 🌷 🌼 🌸 💐 🍄 🌎 🌙 ☀ ⛅ ☁ 🌈 ⚡ ❄ 💧 🌊")),
        Pair("🍕", split("🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍈 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥒 🌶 🌽 🥕 🧄 🧅 🥔 🍠 🥐 🍞 🥖 🥨 🧀 🥚 🍳 🥞 🥓 🥩 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🥙 🌮 🌯 🥗 🍝 🍜 🍲 🍛 🍣 🍱 🥟 🍤 🍙 🍚 🍘 🍥 🍢 🍡 🍧 🍨 🍦 🥧 🧁 🍰 🎂 🍮 🍭 🍬 🍫 🍿 🍩 🍪 🌰 🥜 🍯 🥛 🍼 ☕ 🍵 🧃 🥤 🍶 🍺 🍻 🥂 🍷 🥃 🍸 🍹 🍾 🧊")),
        Pair("⚽", split("⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🥏 🎱 🏓 🏸 🏒 🏑 🏏 🥅 ⛳ 🏹 🎣 🥊 🥋 🎽 🛹 ⛸ 🎿 🏂 🏋 🤼 🤸 🤺 🏇 🏄 🏊 🚣 🧗 🚴 🏅 🎖 🎫 🎪 🎭 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🎷 🎺 🎸 🎻 🎲 🎯 🎳 🎮 🎰 🧩")),
        Pair("🚗", split("🚗 🚕 🚙 🚌 🚎 🏎 🚓 🚑 🚒 🚐 🚚 🚛 🚜 🏍 🛵 🚲 🛴 🚨 🚔 🚍 🚘 🚖 🚃 🚄 🚅 🚂 🚆 🚇 🚉 ✈ 🛫 🛬 🚀 🛸 🚁 ⛵ 🚤 🚢 ⚓ ⛽ 🚧 🚦 🗺 🗿 🗽 🗼 🏰 🏯 🎡 🎢 🎠 ⛲ 🏖 🏝 🌋 ⛰ 🗻 ⛺ 🏠 🏡 🏢 🏥 🏦 🏨 🏪 🏫 🏭 🌃 🌆 🌇 🌉")),
        Pair("💡", split("⌚ 📱 💻 ⌨ 🖥 🖨 🖱 💽 💾 💿 📷 📸 📹 🎥 📞 ☎ 📺 📻 ⏰ ⏳ 📡 🔋 🔌 💡 🔦 🕯 💰 💳 ⚖ 🔧 🔨 🛠 ⚙ 🧰 🧲 💣 🔪 🛡 🔮 🧿 💊 💉 🩸 🩺 🧬 🦠 🧪 🌡 🧹 🚽 🚿 🛁 🧼 🔑 🚪 🛋 🛏 🧸 🛍 🎀 ✉ 📦 📝 📁 📅 📌 📎 ✂ 🔒 🔓 📣 📢")),
        Pair("🔣", split("✔ ✅ ❌ ❎ ➕ ➖ ➗ ✖ ♾ ‼ ⁉ ❓ ❔ ❕ ❗ 〰 © ® ™ 🔟 🔠 🔡 🔢 🔣 🔤 🆎 🆑 🆒 🆓 🆔 🆕 🆖 🆗 🆘 🆙 🆚 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪ 🟤 🔺 🔻 🔸 🔹 🔶 🔷 ⬛ ⬜ 🟥 🟧 🟨 🟩 🟦 🟪 ⬆ ➡ ⬇ ⬅ ↕ ↔ 🔄 ⏪ ⏩ ▶ ⏸ ⏹ ⚠ ⛔ 🚫 ♻ 🔱 ⚜ ☮ ☯")),
        Pair("🏁", split("🏁 🚩 🎌 🏴 🏳 🇺🇸 🇬🇧 🇮🇳 🇵🇰 🇧🇩 🇨🇦 🇦🇺 🇩🇪 🇫🇷 🇮🇹 🇪🇸 🇧🇷 🇦🇷 🇲🇽 🇯🇵 🇰🇷 🇨🇳 🇷🇺 🇹🇷 🇸🇦 🇦🇪 🇪🇬 🇿🇦 🇳🇬 🇮🇩 🇲🇾 🇸🇬 🇹🇭 🇻🇳 🇵🇭 🇳🇵 🇱🇰 🇦🇫 🇮🇷 🇮🇶 🇶🇦 🇰🇼 🇳🇱 🇸🇪 🇳🇴 🇨🇭 🇵🇹 🇬🇷 🇺🇦 🇵🇱"))
    )

    val categories: List<Category>
        get() {
            val c = catCache
            if (c != null) return c
            val v = rawCategories.map { Category(it.first, filterOrAll(it.second)) }
            catCache = v
            return v
        }

    private val suggestions: Map<String, List<String>> = mapOf(
        "love" to split("❤ 😍 🥰 😘 🩷 🫶"),
        "like" to split("👍 ❤ 🫶"),
        "heart" to split("❤ 💖 🩵 🩶 💜 🩷"),
        "happy" to split("😊 😄 🥳 🤩"),
        "sad" to split("😢 😭 💔 🥺"),
        "tired" to split("🫩 😴 🥱"),
        "sleep" to split("😴 💤 🛌"),
        "lol" to split("😂 🤣 💀"),
        "haha" to split("😂 🤣 😆"),
        "funny" to split("😂 🤣 😹"),
        "fire" to split("🔥 💯 ⚡"),
        "hot" to split("🥵 🔥 🫠"),
        "melt" to split("🫠 🥵"),
        "cool" to split("😎 🆒 🧊"),
        "nice" to split("👍 ✨ 😎"),
        "good" to split("👍 😊 ✨ 💯"),
        "great" to split("🔥 💪 🙌"),
        "wow" to split("😮 🤩 🫨"),
        "shock" to split("🫨 😱 🤯"),
        "shake" to split("🫨"),
        "thanks" to split("🙏 🤝 🫶"),
        "thank" to split("🙏 🤝 🫶"),
        "please" to split("🙏 🥺 🫶"),
        "sorry" to split("😔 🙏 🥺"),
        "hello" to split("👋 😊 🙂"),
        "hey" to split("👋 😊 🫡"),
        "bye" to split("👋 🫡"),
        "yes" to split("✅ 👍 🙌"),
        "no" to split("❌ 🙅 🚫"),
        "ok" to split("👌 👍 ✅"),
        "okay" to split("👌 👍 ✅"),
        "win" to split("🏆 🥇 🎉 🔥"),
        "gg" to split("🏆 👏 🫡"),
        "game" to split("🎮 🎯 🎲"),
        "play" to split("🎮 ⚽ 🎲"),
        "fast" to split("⚡ 🚀 💨"),
        "ready" to split("✅ 🔥 🫡"),
        "party" to split("🎉 🥳 🍾 🪩"),
        "dance" to split("💃 🕺 🪩"),
        "food" to split("🍕 🍔 🍟"),
        "pizza" to split("🍕"),
        "coffee" to split("☕"),
        "cry" to split("😭 😢 🥹"),
        "angry" to split("😡 🤬 😤"),
        "mad" to split("😡 🤬 😤"),
        "kiss" to split("😘 💋 😚"),
        "money" to split("💰 🤑 💸"),
        "time" to split("⏰ ⏳"),
        "sun" to split("☀ 🌞 😎"),
        "rain" to split("🌧 ☔"),
        "music" to split("🎵 🎧 🎶 🎸"),
        "dog" to split("🐶 🐕"),
        "cat" to split("🐱 🐈"),
        "king" to split("👑"),
        "queen" to split("👑"),
        "bro" to split("🤝 💪 😎"),
        "wait" to split("⏳ ✋ 🫷"),
        "stop" to split("✋ 🛑 🫸"),
        "think" to split("🤔 💭 🧠"),
        "hug" to split("🤗 🫂"),
        "pink" to split("🩷 🌸"),
        "blue" to split("🩵 💙"),
        "grey" to split("🩶"),
        "goose" to split("🪿"),
        "moose" to split("🫎"),
        "jellyfish" to split("🪼"),
        "flower" to split("🌸 🪻 🌺"),
        "wing" to split("🪽"),
        "birthday" to split("🎂 🎉 🎁 🥳"),
        "congrats" to split("🎉 👏 🥳"),
        "morning" to split("☀ ☕ 🌅"),
        "night" to split("🌙 😴 ✨")
    )

    fun suggest(word: String): List<String> {
        if (word.length < 2) return emptyList()
        val exact = suggestions[word]
        val found = exact ?: (if (word.length >= 3) suggestions.entries.firstOrNull { it.key.startsWith(word) }?.value else null)
        return if (found == null) emptyList() else strict(found)
    }

    fun defaults(): List<String> = filterOrAll(split("😂 ❤ 👍 🔥 🙏 😭 🥰 😊 🎉 💯 😎 🤝"))
}
