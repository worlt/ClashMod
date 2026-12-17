package com.github.kr328.clash.design.model

/** Display preferences only. Never accept a URL, a path, or credentials as a domain. */
data class HomeSite(val label: String, val host: String) {
    init {
        require(valid(label, host))
    }

    companion object {
        const val LIMIT = 12
        private val domain = Regex("""([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}""")

        val defaults = listOf(
            HomeSite("Google", "www.google.com"), HomeSite("GitHub", "github.com"),
            HomeSite("YouTube", "www.youtube.com"), HomeSite("Apple", "www.apple.com"),
        )

        internal fun validName(label: String) = label.length in 1..18 && label.isNotBlank() &&
            label.none { it.isISOControl() || it.category == CharCategory.FORMAT }

        private fun valid(label: String, host: String) = validName(label) &&
            host.length <= 90 && domain.matches(host)

        fun create(name: String, input: String): HomeSite? {
            val label = name.trim()
            val host = input.trim().lowercase()
            return if (valid(label, host)) HomeSite(label, host) else null
        }

        fun encode(sites: List<HomeSite>) = sites.joinToString("\n", prefix = "v2\n") { "${it.host}\t${it.label}" }

        fun decode(value: String): List<HomeSite> {
            if (!value.startsWith("v2\n")) {
                val enabled = value.split(',')
                return defaults.filter { it.label.lowercase() in enabled }
            }
            return value.lineSequence().drop(1).take(LIMIT).mapNotNull { line ->
                if ('\t' !in line) null else create(line.substringAfter('\t'), line.substringBefore('\t'))
            }.distinctBy { it.host }.toList()
        }
    }
}
