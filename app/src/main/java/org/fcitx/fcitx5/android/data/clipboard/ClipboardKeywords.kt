/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.data.clipboard

import java.net.Inet6Address
import java.net.InetAddress

/** 可提取的字串类别；顺序即展示与存储顺序。 */
enum class ClipboardKeywordType { Number, Phone, Ip, Url, Email }

/**
 * 从复制的文字中提取数字、电话、IP、网址与电邮。
 *
 * 历史提取、条目菜单的“提取”弹窗和地址建议共用同一套规则：
 * 先按类别顺序占位（长结构优先于其中的数字片段），再按枚举顺序输出并去重。
 */
object ClipboardKeywords {
    /** 提取结果的条目来源；与本地/远端文字分开，避免污染两边的历史配额。 */
    const val SOURCE = "keyword"
    const val URL_TIMEOUT_MILLIS = 15_000L

    private val email = Regex("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+")
    private val url = Regex("(?i)(?<![A-Za-z0-9_@])https?://[A-Za-z0-9\\[\\]][^\\s<>\"'，。；！？、【】（）]*")
    private val domain = Regex("(?i)(?<![A-Za-z0-9_@.-])(?:[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}(?::[0-9]+)?(?:[/?#][^\\s<>\"'，。；！？、【】（）]*)?")
    private val phone = Regex("(?<![0-9])(?:\\+?86[ -]?)?1[3-9][0-9][ -]?[0-9]{4}[ -]?[0-9]{4}(?![0-9])")
    private val ipv4 = Regex("(?<![0-9.])(?:[0-9]{1,3}\\.){3}[0-9]{1,3}(?![0-9.])")
    private val ipv6 = Regex("(?<![0-9A-Za-z:])[0-9A-Fa-f]*:[0-9A-Fa-f:.]+(?![0-9A-Za-z:])")
    private val number = Regex("(?<![0-9])[+-]?[0-9]+(?:\\.[0-9]+)?(?![0-9])")

    /**
     * 按类别归类返回；没有命中的类别不会出现在结果里。
     */
    fun extract(text: String): Map<ClipboardKeywordType, List<String>> {
        val occupied = mutableListOf<IntRange>()
        val result = mutableMapOf<ClipboardKeywordType, List<String>>()
        fun collect(type: ClipboardKeywordType, pattern: Regex, valid: (String) -> Boolean = { true }) {
            val values = pattern.findAll(text).filter { match ->
                occupied.none { match.range.first <= it.last && it.first <= match.range.last } && valid(match.value)
            }.map { match ->
                occupied += match.range
                if (type == ClipboardKeywordType.Url) trimUrl(match.value) else match.value
            }.distinct().toList()
            if (values.isNotEmpty()) result[type] = result[type].orEmpty() + values
        }
        collect(ClipboardKeywordType.Url, url) {
            val host = it.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
            host.isNotEmpty() && host != "www."
        }
        collect(ClipboardKeywordType.Email, email)
        collect(ClipboardKeywordType.Url, domain)
        collect(ClipboardKeywordType.Ip, ipv4) { it.split('.').all { part -> part.toInt() <= 255 } }
        collect(ClipboardKeywordType.Ip, ipv6) {
            it.count { c -> c == ':' } >= 2 && runCatching { InetAddress.getByName(it) is Inet6Address }.getOrDefault(false)
        }
        collect(ClipboardKeywordType.Phone, phone)
        collect(ClipboardKeywordType.Number, number)
        return ClipboardKeywordType.entries.mapNotNull { type -> result[type]?.let { type to it.distinct() } }.toMap()
    }

    /** 去掉网址末尾的标点，并按括号配对清掉多余的收尾括号。 */
    private fun trimUrl(value: String): String {
        var url = value.trimEnd('.', ',', ';', '!', '?', ':', '`')
        for ((open, close) in listOf('(' to ')', '[' to ']', '{' to '}')) {
            while (url.endsWith(close) && url.count { it == close } > url.count { it == open }) url = url.dropLast(1)
        }
        return url
    }

    /** 复制后 [URL_TIMEOUT_MILLIS] 内文本中的首个网址；用于地址栏建议。 */
    fun recentUrl(text: String, copiedAt: Long, now: Long): String? =
        if (now - copiedAt in 0 until URL_TIMEOUT_MILLIS) extract(text)[ClipboardKeywordType.Url]?.firstOrNull() else null
}
