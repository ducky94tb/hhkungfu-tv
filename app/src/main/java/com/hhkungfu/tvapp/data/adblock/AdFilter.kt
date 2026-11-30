package com.hhkungfu.tvapp.data.adblock

/**
 * Network-request filter using Adblock Plus filter syntax (EasyList, ABPVN):
 * `||host^`, `|`/`*`/`^` patterns, `@@` exceptions, and the options `third-party`, `domain=`
 * and resource types. Element hiding (`##`), regex rules and options that need a browser
 * (popup, csp, redirect, …) are skipped: the embed players live in cross-origin iframes.
 */
class AdFilter private constructor(private val block: RuleIndex, private val allow: RuleIndex) {
    val size: Int get() = block.size + allow.size

    fun shouldBlock(url: String, pageHost: String, accept: String? = null): Boolean {
        val u = url.lowercase()
        if (!u.startsWith("http://") && !u.startsWith("https://")) return false
        val req = Request(u, hostOf(u), pageHost.lowercase(), typeOf(u, accept))
        return block.matches(req) && !allow.matches(req)
    }

    companion object {
        fun parse(text: String): AdFilter {
            val block = RuleIndex()
            val allow = RuleIndex()
            text.lineSequence().forEach { line -> parseLine(line)?.let { (rule, exception) -> (if (exception) allow else block).add(rule) } }
            return AdFilter(block, allow)
        }

        val EMPTY: AdFilter = parse("")

        private val TYPES = mapOf(
            "script" to Type.SCRIPT, "image" to Type.IMAGE, "stylesheet" to Type.STYLESHEET, "media" to Type.MEDIA,
            "xmlhttprequest" to Type.XHR, "subdocument" to Type.SUBDOCUMENT, "font" to Type.FONT, "object" to Type.OTHER,
            "other" to Type.OTHER, "websocket" to Type.OTHER, "ping" to Type.OTHER, "webrtc" to Type.OTHER,
        )
        private val IGNORED_OPTIONS = setOf("match-case", "important", "all")
        private val OPTION_SYNTAX = Regex("""^~?[a-z0-9_-]+(=.*)?$""")

        private fun parseLine(raw: String): Pair<Rule, Boolean>? {
            var line = raw.trim()
            if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) return null
            if (listOf("##", "#@#", "#?#", "#$#", "#%#").any { it in line }) return null
            val exception = line.startsWith("@@")
            if (exception) line = line.substring(2)

            var options = emptyList<String>()
            val dollar = line.lastIndexOf('$')
            if (dollar >= 0) {
                val opts = line.substring(dollar + 1).split(',').map { it.trim().lowercase() }
                if (opts.all { OPTION_SYNTAX.matches(it) }) {
                    options = opts
                    line = line.substring(0, dollar)
                }
            }
            val pattern = line.lowercase()
            if (pattern.isEmpty() || pattern == "*" || pattern == "|" || pattern == "||") return null
            if (pattern.length > 2 && pattern.startsWith("/") && pattern.endsWith("/")) return null // regex rules

            var thirdParty: Boolean? = null
            val types = mutableSetOf<Type>()
            val notTypes = mutableSetOf<Type>()
            val include = mutableListOf<String>()
            val exclude = mutableListOf<String>()
            for (o in options) {
                val neg = o.startsWith("~")
                val name = o.removePrefix("~")
                when {
                    name == "third-party" || name == "3p" -> thirdParty = !neg
                    name == "first-party" || name == "1p" -> thirdParty = neg
                    name.startsWith("domain=") -> name.removePrefix("domain=").split('|').filter { it.isNotBlank() }.forEach {
                        if (it.startsWith("~")) exclude += it.removePrefix("~") else include += it
                    }
                    name in TYPES -> (if (neg) notTypes else types) += TYPES.getValue(name)
                    name in IGNORED_OPTIONS -> {}
                    else -> return null // popup, document, csp, redirect, removeparam, … need a browser
                }
            }
            val rule = Rule(toRegex(pattern), pattern, thirdParty, types, notTypes, include, exclude)
            return rule to exception
        }

        private fun toRegex(pattern: String): Regex {
            val sb = StringBuilder()
            var p = pattern
            when {
                p.startsWith("||") -> { sb.append("^[a-z][a-z0-9+.-]*://(?:[^/?#]*\\.)?"); p = p.substring(2) }
                p.startsWith("|") -> { sb.append('^'); p = p.substring(1) }
            }
            val endAnchor = p.endsWith("|")
            if (endAnchor) p = p.dropLast(1)
            for (c in p) when (c) {
                '*' -> sb.append(".*")
                '^' -> sb.append("(?:[^a-z0-9_.%-]|$)")
                else -> sb.append(Regex.escape(c.toString()).let { if (c.isLetterOrDigit()) c.toString() else it })
            }
            if (endAnchor) sb.append('$')
            return Regex(sb.toString())
        }

        internal fun hostOf(url: String): String =
            url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@').substringBefore(':')

        /** Approximate registrable domain: "a.b.example.com" → "example.com", "x.com.vn" → "x.com.vn". */
        internal fun siteOf(host: String): String {
            val parts = host.split('.').filter { it.isNotEmpty() }
            if (parts.size <= 2) return host
            val secondLevel = parts[parts.size - 2]
            val n = if (parts.last().length == 2 && secondLevel in setOf("com", "net", "org", "gov", "edu", "co", "ac")) 3 else 2
            return parts.takeLast(n).joinToString(".")
        }

        private val IMAGE_EXT = setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "ico", "bmp", "avif")
        private val MEDIA_EXT = setOf("mp4", "m3u8", "ts", "webm", "mp3", "m4a", "m4s", "aac", "vtt", "mpd")
        private val FONT_EXT = setOf("woff", "woff2", "ttf", "otf", "eot")

        private fun typeOf(url: String, accept: String?): Type {
            val a = accept?.lowercase().orEmpty()
            when {
                a.startsWith("image/") -> return Type.IMAGE
                a.startsWith("text/css") -> return Type.STYLESHEET
                a.startsWith("text/html") -> return Type.SUBDOCUMENT
            }
            val ext = url.substringBefore('?').substringBefore('#').substringAfterLast('/').substringAfterLast('.', "")
            return when (ext) {
                "js", "mjs" -> Type.SCRIPT
                "css" -> Type.STYLESHEET
                in IMAGE_EXT -> Type.IMAGE
                in MEDIA_EXT -> Type.MEDIA
                in FONT_EXT -> Type.FONT
                else -> Type.UNKNOWN
            }
        }
    }

    internal enum class Type { SCRIPT, IMAGE, STYLESHEET, MEDIA, XHR, SUBDOCUMENT, FONT, OTHER, UNKNOWN }

    internal class Request(val url: String, val host: String, val pageHost: String, val type: Type) {
        val thirdParty: Boolean by lazy { siteOf(host) != siteOf(pageHost) }
        val tokens: Set<String> by lazy { url.split(TOKEN_SPLIT).filter { it.length >= 3 }.toSet() }
    }

    internal class Rule(
        private val regex: Regex,
        val pattern: String,
        private val thirdParty: Boolean?,
        private val types: Set<Type>,
        private val notTypes: Set<Type>,
        private val include: List<String>,
        private val exclude: List<String>,
    ) {
        fun matches(r: Request): Boolean {
            if (thirdParty != null && thirdParty != r.thirdParty) return false
            if (!typeAllowed(r.type)) return false
            if (include.isNotEmpty() && include.none { onDomain(r.pageHost, it) }) return false
            if (exclude.any { onDomain(r.pageHost, it) }) return false
            return regex.containsMatchIn(r.url)
        }

        private fun typeAllowed(t: Type): Boolean {
            if (types.isEmpty() && notTypes.isEmpty()) return true
            if (t == Type.UNKNOWN) {
                // Can't tell (XHR, extension-less script…): apply rules aimed at scripts/requests, not at files we can identify.
                val loose = setOf(Type.SCRIPT, Type.XHR, Type.OTHER)
                return if (types.isNotEmpty()) types.any { it in loose } else true
            }
            if (types.isNotEmpty()) return t in types
            return t !in notTypes
        }

        private fun onDomain(host: String, d: String) = host == d || host.endsWith(".$d")
    }

    /** Rules indexed by anchored host and by a keyword token, so each request checks only a few rules. */
    internal class RuleIndex {
        private val byHost = HashMap<String, MutableList<Rule>>()
        private val byToken = HashMap<String, MutableList<Rule>>()
        private val rest = mutableListOf<Rule>()
        var size = 0; private set

        fun add(rule: Rule) {
            size++
            val p = rule.pattern
            if (p.startsWith("||")) {
                val host = p.substring(2).takeWhile { it.isLetterOrDigit() || it == '.' || it == '-' }.trim('.')
                val next = p.getOrNull(2 + host.length)
                if (host.contains('.') && (next == null || next == '^' || next == '/' || next == '|' || next == ':')) {
                    byHost.getOrPut(host) { mutableListOf() } += rule
                    return
                }
            }
            val token = keyword(p)
            if (token != null) byToken.getOrPut(token) { mutableListOf() } += rule else rest += rule
        }

        fun matches(r: Request): Boolean {
            var h = r.host
            while (true) {
                if (byHost[h]?.any { it.matches(r) } == true) return true
                val dot = h.indexOf('.')
                if (dot < 0) break
                h = h.substring(dot + 1)
            }
            if (r.tokens.any { t -> byToken[t]?.any { it.matches(r) } == true }) return true
            return rest.any { it.matches(r) }
        }

        /** Longest whole token of the pattern (not touching '*' or an unanchored edge), as in Adblock Plus. */
        private fun keyword(p: String): String? {
            val body = p.removePrefix("||").removePrefix("|")
            val startAnchored = p.startsWith("|")
            val endAnchored = body.endsWith("|") || body.endsWith("^")
            var best: String? = null
            for (m in TOKEN.findAll(body)) {
                val before = body.getOrNull(m.range.first - 1)
                val after = body.getOrNull(m.range.last + 1)
                val okBefore = if (before == null) startAnchored else before != '*'
                val okAfter = if (after == null) endAnchored else after != '*'
                if (okBefore && okAfter && m.value.length >= 3 && (best == null || m.value.length > best.length)) best = m.value
            }
            return best
        }
    }
}

private val TOKEN = Regex("[a-z0-9%]+")
private val TOKEN_SPLIT = Regex("[^a-z0-9%]+")
