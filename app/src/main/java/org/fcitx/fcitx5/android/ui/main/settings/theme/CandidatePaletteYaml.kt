/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings.theme

import org.fcitx.fcitx5.android.data.WanxiangYaml
import org.fcitx.fcitx5.android.data.theme.Theme
import org.yaml.snakeyaml.nodes.MappingNode
import org.yaml.snakeyaml.nodes.ScalarNode

/** Only the six desktop colors with a matching Android theme field can enter a draft. */
internal object CandidatePaletteYaml {
    private const val MAX_BYTES = 256 * 1024
    private val fields = mapOf(
        "back_color" to "Bar",
        "candidate_text_color" to "Candidate Text",
        "label_color" to "Candidate Label",
        "comment_text_color" to "Candidate Comment",
        "hilited_candidate_back_color" to "Generic Active Background",
        "hilited_candidate_text_color" to "Generic Active Foreground",
    )

    fun encode(theme: Theme.Custom, items: List<ThemeColorEditItem>) = buildString {
        appendLine("preset_color_schemes:")
        appendLine("  zhongzhou_goose:")
        appendLine("    name: 中州鹅")
        appendLine("    color_format: argb")
        for ((key, id) in fields) {
            val color = items.single { it.id == id }.getter(theme)
            appendLine("    $key: 0x" + color.toHexString())
        }
    }

    fun decode(text: String): Map<String, Int> {
        require(text.length <= MAX_BYTES && text.toByteArray().size <= MAX_BYTES)
        val yaml = WanxiangYaml()
        val root = yaml.document(text)
        val group = yaml.member(root, "preset_color_schemes") as? MappingNode
        require(group != null && group.value.size == 1)
        val palette = group.value.single().valueNode
        require(palette is MappingNode)
        fun scalar(key: String): String? {
            val node = yaml.member(palette, key) ?: return null
            require(node is ScalarNode)
            return node.value.trim()
        }
        val format = scalar("color_format")?.lowercase() ?: "abgr"
        return buildMap {
            for ((key, id) in fields) scalar(key)?.let { put(id, color(it, format)) }
            require(isNotEmpty())
        }
    }

    private fun color(value: String, format: String): Int {
        val hex = when {
            value.startsWith("0x", ignoreCase = true) -> value.drop(2)
            value.startsWith('#') -> value.drop(1)
            else -> error("Expected a hexadecimal color")
        }
        require((hex.length == 6 || hex.length == 8) && hex.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' })
        val bits = hex.toLong(16).toInt()
        if (format == "rgba" && hex.length == 8) return bits.rotateRight(8)
        val argb = if (hex.length == 6) bits or 0xff000000.toInt() else bits
        return when (format) {
            "argb", "rgb", "rgba" -> argb
            "abgr", "bgr" -> (argb and 0xff00ff00.toInt()) or
                ((argb and 0xff) shl 16) or ((argb ushr 16) and 0xff)
            else -> error("Unsupported color format")
        }
    }
}
