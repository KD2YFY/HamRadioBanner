package net.kd2yfy.hamradiobanner.core

import java.net.URL

data class Headline(val source: String, val title: String, val link: String)

data class NewsResult(val headlines: List<Headline>, val errors: List<String>)

data class Feed(val name: String, val url: String)

val DEFAULT_FEEDS = "ARRL | https://www.arrl.org/arrl.rss\nNewsline | https://www.arnewsline.org\n" +
    "DX-World | https://www.dx-world.net"

/** "Name | address" or just an address, one per line; "#" lines are comments. */
fun parseFeedLines(text: String): List<Feed> = text.lines().map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") }
    .map { line ->
        val (name, url) = if ("|" in line) line.substringBeforeLast("|").trim() to line.substringAfterLast("|").trim() else "" to line
        Feed(name, if ("://" in url) url else "https://$url")
    }

private fun clean(text: String?): String {
    val unescaped = (text ?: "").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&#8211;", "–").replace("&nbsp;", " ")
    val plain = unescaped.replace(Regex("<[^>]+>"), "").replace(Regex("\\s+"), " ").trim()
    return if (plain.length <= 160) plain else plain.take(157).trimEnd() + "…"
}

/** Headlines from an RSS/Atom feed: (feed title, [(headline, link)]). A site's homepage works too. */
fun fetchFeed(url: String, max: Int, fetch: Fetcher = Http): Pair<String, List<Pair<String, String>>> {
    var r = fetch.get(url, mapOf("Accept" to "application/rss+xml, application/atom+xml, application/xml, text/xml, */*"))
    if (!r.ok) throw java.io.IOException("HTTP ${r.code}")
    val head = String(r.body.copyOf(minOf(2048, r.body.size))).trimStart().lowercase()
    if (head.startsWith("<!doctype html") || "<html" in head) {
        val page = r.text
        val tag = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(page).map { it.value }.firstOrNull {
            Regex("rel=[\"']?alternate", RegexOption.IGNORE_CASE).containsMatchIn(it) &&
                Regex("(rss|atom)\\+xml", RegexOption.IGNORE_CASE).containsMatchIn(it)
        } ?: throw IllegalArgumentException("no news feed found on that page")
        val href = Regex("href=[\"']([^\"']+)", RegexOption.IGNORE_CASE).find(tag)!!.groupValues[1]
        r = fetch.get(URL(URL(r.url), href).toString(), emptyMap())
        if (!r.ok) throw java.io.IOException("HTTP ${r.code}")
    }
    val root = parseXml(r.body)
    var title = ""
    val items = mutableListOf<Pair<String, String>>()
    for (el in root.all()) {
        when (el.name) {
            "title" -> if (title.isEmpty() && items.isEmpty() && el.parentNode.let { it is org.w3c.dom.Element && it.name in setOf("channel", "feed") })
                title = clean(el.textContent)
            "item", "entry" -> {
                val t = clean(el.childText("title"))
                var link = ""
                for (c in el.children()) {
                    if (c.name != "link") continue
                    val href = c.getAttribute("href")
                    if (href.isNotEmpty() && (c.getAttribute("rel").ifEmpty { "alternate" }) == "alternate") { link = href; break }
                    if (c.textContent.isNotBlank()) { link = c.textContent.trim(); break }
                }
                if (link.isEmpty()) link = el.children().firstOrNull { it.name == "guid" && it.getAttribute("isPermaLink") != "false" }
                    ?.textContent?.trim() ?: ""
                if (link.isNotEmpty()) link = runCatching { URL(URL(r.url), link).toString() }.getOrDefault("")
                if (!link.startsWith("http://") && !link.startsWith("https://")) link = ""
                if (t.isNotEmpty()) items += t to link
                if (items.size >= max) break
            }
        }
    }
    if (items.isEmpty() && root.name !in setOf("rss", "feed", "rdf")) throw IllegalArgumentException("not an RSS or Atom feed")
    return title to items
}

/** Headlines from every feed, taking turns so sources mix. A failing feed doesn't stop the others. */
fun fetchNews(feedText: String, perFeed: Int, fetch: Fetcher = Http): NewsResult {
    val lists = mutableListOf<Pair<String, List<Pair<String, String>>>>()
    val errors = mutableListOf<String>()
    for (feed in parseFeedLines(feedText)) {
        var label = feed.name.ifEmpty { feed.url.substringAfter("://").substringBefore("/").removePrefix("www.") }
        try {
            val (title, items) = fetchFeed(feed.url, perFeed, fetch)
            if (feed.name.isEmpty() && title.isNotEmpty()) label = title.split(" - ", " | ").first().take(24)
            if (items.isEmpty()) errors += "$label: no headlines" else lists += label to items
        } catch (e: Exception) {
            errors += "$label: couldn't load"
        }
    }
    val out = mutableListOf<Headline>()
    for (i in 0 until (lists.maxOfOrNull { it.second.size } ?: 0)) {
        for ((label, items) in lists) if (i < items.size) out += Headline(label, items[i].first, items[i].second)
    }
    return NewsResult(out, errors)
}
