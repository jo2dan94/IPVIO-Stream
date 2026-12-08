package com.ipvio.stream

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/**
 * Import of lists exported from other services (Letterboxd ZIP/CSV, MyAnimeList XML). Trakt JSON is not supported. Pure Kotlin so it can be unit tested.
 * The parsers are tolerant: unknown columns/fields are ignored, anything without a title is skipped.
 */
object ListImportLogic {
    enum class Status { WATCHED, WATCHLIST }

    data class Row(val title: String, val year: Int?, val status: Status, val series: Boolean?)

    /** largest list file taken from the TV's file picker or the phone (as before: 16 MB). */
    const val MAX_FILE_BYTES = 16L * 1024 * 1024
    /** largest unpacked file inside a ZIP export, and all of them together. */
    const val MAX_ENTRY_BYTES = 32L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 64L * 1024 * 1024

    /** all bytes of [ins] when there are at most [max]; null when there are more (only max + 1 are read). */
    fun readCapped(ins: java.io.InputStream, max: Long): ByteArray? {
        if (max < 0) return null
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var n = 0L
        while (true) {
            val r = ins.read(buf, 0, minOf(buf.size.toLong(), max + 1 - n).toInt().coerceAtLeast(1))
            if (r < 0) break
            n += r
            if (n > max) return null
            out.write(buf, 0, r)
        }
        return out.toByteArray()
    }

    /** Entry point: detects the format from the content (ZIP magic, leading '<' or '[' / '{', else CSV). */
    fun parse(fileName: String, bytes: ByteArray): List<Row> {
        val lname = fileName.lowercase()
        if (bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) return parseZip(bytes)
        val text = String(bytes, Charsets.UTF_8).removePrefix("﻿")
        val t = text.trimStart()
        val defaultStatus = if (lname.contains("watchlist") || lname.contains("plan")) Status.WATCHLIST else Status.WATCHED
        return when {
            t.startsWith("<") -> parseMal(t)
            t.startsWith("[") || t.startsWith("{") -> emptyList()  // Trakt JSON files are not supported
            else -> parseCsv(t, defaultStatus)
        }
    }

    private fun parseZip(bytes: ByteArray): List<Row> {
        val out = ArrayList<Row>()
        var total = 0L   // unpacked bytes so far
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val n = e.name.substringAfterLast('/').lowercase()
                if (e.isDirectory || !n.endsWith(".csv")) continue
                // Letterboxd: watchlist.csv = to watch; watched.csv and ratings.csv = seen; other files are ignored
                val st = when (n) { "watchlist.csv" -> Status.WATCHLIST; "watched.csv", "ratings.csv" -> Status.WATCHED; else -> null } ?: continue
                // at most MAX_ENTRY_BYTES per file and MAX_TOTAL_BYTES in all; a bigger file is no list export (a small
                // ZIP can unpack to gigabytes and filled the memory). Rows read before stay.
                val data = readCapped(z, minOf(MAX_ENTRY_BYTES, MAX_TOTAL_BYTES - total)) ?: break
                total += data.size
                val text = String(data, Charsets.UTF_8).removePrefix("﻿")
                out += parseCsv(text, st)
            }
        }
        return out
    }

    /** CSV with a header row; needs a "Name" or "Title" column, optional "Year". */
    fun parseCsv(text: String, status: Status): List<Row> {
        val rows = csvRows(text)
        if (rows.isEmpty()) return emptyList()
        val head = rows[0].map { it.trim().lowercase() }
        val ti = head.indexOfFirst { it == "name" || it == "title" }
        if (ti < 0) return emptyList()
        val yi = head.indexOf("year")
        return rows.drop(1).mapNotNull { r ->
            val title = r.getOrNull(ti)?.trim().orEmpty()
            if (title.isEmpty()) null else Row(title, r.getOrNull(yi)?.trim()?.toIntOrNull(), status, null)
        }
    }

    /** Minimal CSV reader: quotes, doubled quotes, commas and line breaks inside quotes. */
    fun csvRows(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var cur = ArrayList<String>()
        val sb = StringBuilder()
        var q = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (q) {
                if (c == '"') { if (i + 1 < text.length && text[i + 1] == '"') { sb.append('"'); i++ } else q = false } else sb.append(c)
            } else when (c) {
                '"' -> q = true
                ',' -> { cur.add(sb.toString()); sb.setLength(0) }
                '\n' -> { cur.add(sb.toString()); sb.setLength(0); rows.add(cur); cur = ArrayList() }
                '\r' -> Unit
                else -> sb.append(c)
            }
            i++
        }
        if (sb.isNotEmpty() || cur.isNotEmpty()) { cur.add(sb.toString()); rows.add(cur) }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }

    private fun tag(block: String, name: String): String? {
        val m = Regex("<$name>(.*?)</$name>", RegexOption.DOT_MATCHES_ALL).find(block) ?: return null
        return unxml(m.groupValues[1])
    }

    private fun unxml(s: String): String {
        var t = s.trim()
        if (t.startsWith("<![CDATA[") && t.endsWith("]]>")) t = t.substring(9, t.length - 3)
        return t.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'").trim()
    }

    /** MyAnimeList export: &lt;anime&gt; blocks with series_title, series_type, my_status. */
    fun parseMal(xml: String): List<Row> =
        Regex("<anime>(.*?)</anime>", RegexOption.DOT_MATCHES_ALL).findAll(xml).mapNotNull { m ->
            val b = m.groupValues[1]
            val title = tag(b, "series_title")?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val status = tag(b, "my_status").orEmpty().lowercase()
            val st = if (status.contains("plan")) Status.WATCHLIST else Status.WATCHED
            val movie = tag(b, "series_type").orEmpty().lowercase() == "movie"
            Row(title, null, st, !movie)
        }.toList()


    /** Matches rows against the library; returns pairs of (item, status). Same normalized title and (if both known) year ±1. */
    fun match(rows: List<Row>, items: List<Item>): List<Pair<Item, Status>> = matchChunks(rows, sequenceOf(items))

    /**
     * T-108e (E20): [match] over a playlist given in parts in playlist order ([chunks]; the database mode reads it page by
     * page). Same result as [match] on the whole list: each row takes the first fitting title in playlist order.
     */
    fun matchChunks(rows: List<Row>, chunks: Sequence<List<Item>>): List<Pair<Item, Status>> = pairs(rows, hitsChunks(rows, chunks))

    /** The hits of [matchChunks] in a list as found, one per row (null = not in the playlist), before duplicates are removed. */
    fun pairs(rows: List<Row>, hits: Array<Item?>): List<Pair<Item, Status>> {
        val out = ArrayList<Pair<Item, Status>>()
        val seen = HashSet<String>()
        for ((n, r) in rows.withIndex()) {
            val hit = hits[n] ?: continue
            if (seen.add(hit.id + r.status)) out.add(hit to r.status)
        }
        return out
    }

    /** T-108 (E20): the title each row finds (first fitting title in playlist order over [chunks]); null = none. */
    fun hitsChunks(rows: List<Row>, chunks: Sequence<List<Item>>): Array<Item?> {
        val keys = rows.map { MatchLogic.norm(it.title) }
        val hits = arrayOfNulls<Item>(rows.size)
        for (items in chunks) {
            val byTitle = HashMap<String, MutableList<Item>>()
            for (i in items) if (i.kind != Kind.LIVE) byTitle.getOrPut(MatchLogic.norm(MatchLogic.searchTitle(i.title))) { ArrayList() }.add(i)
            for ((n, r) in rows.withIndex()) {
                if (hits[n] != null) continue
                val c = byTitle[keys[n]] ?: continue
                hits[n] = c.firstOrNull { i ->
                    (r.year == null || i.year == null || Math.abs(r.year - i.year) <= 1) &&
                        (r.series == null || (i.kind == Kind.SERIES) == r.series)
                }
            }
        }
        return hits
    }
}
