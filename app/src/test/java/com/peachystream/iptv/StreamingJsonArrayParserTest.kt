package com.peachystream.iptv

import com.peachystream.iptv.data.remote.StreamingJsonArrayParser
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamingJsonArrayParserTest {

    @Test
    fun parsesDirtyXtreamJsonWithBomNestedFieldsNullsAndBooleans() {
        val dirtyJson = "\uFEFF" + """
            [
              {
                "num": 1,
                "name": "US | ESPN \"HD\" \u0026 Live",
                "stream_id": 10045,
                "stream_icon": "http:\/\/cdn.example.com\/espn.png",
                "epg_channel_id": "espn.us",
                "is_adult": 0,
                "category_id": "12",
                "category_ids": [12, 44],
                "nested_meta": {"foo": ["bar", {"baz": 1}]},
                "rating": false,
                "null_field": null
              },
              {
                "stream_id": "20088",
                "name": "HBO Cinema",
                "is_adult": "1",
                "category_id": "99"
              }
            ]
        """.trimIndent()

        val parsed = mutableListOf<Map<String, String>>()
        StreamingJsonArrayParser.parseObjectArray(dirtyJson.byteInputStream(Charsets.UTF_8)) { obj ->
            parsed.add(HashMap(obj))
        }

        assertEquals(2, parsed.size)
        assertEquals("10045", parsed[0]["stream_id"])
        assertEquals("US | ESPN \"HD\" & Live", parsed[0]["name"])
        assertEquals("http://cdn.example.com/espn.png", parsed[0]["stream_icon"])
        assertEquals("12", parsed[0]["category_id"])
        assertEquals("false", parsed[0]["rating"])
        assertEquals(null, parsed[0]["null_field"])

        assertEquals("20088", parsed[1]["stream_id"])
        assertEquals("1", parsed[1]["is_adult"])
    }

    @Test
    fun handlesEmptyObjectAndStreamsTenThousandItemsCleanly() {
        var emptyCount = 0
        StreamingJsonArrayParser.parseObjectArray("{}".byteInputStream()) { emptyCount++ }
        assertEquals(0, emptyCount)

        val sb = StringBuilder(1024 * 1024)
        sb.append('[')
        val total = 10_000
        for (i in 1..total) {
            if (i > 1) sb.append(',')
            sb.append("""{"stream_id":$i,"name":"Channel $i","category_id":"5"}""")
        }
        sb.append(']')

        var seen = 0
        var lastId = ""
        StreamingJsonArrayParser.parseObjectArray(sb.toString().byteInputStream()) { obj ->
            seen++
            lastId = obj["stream_id"].orEmpty()
        }
        assertEquals(total, seen)
        assertEquals("10000", lastId)
    }

    @Test
    fun parsesPhpAssociativeObjectWrappedArraysAndCategoryIdsFirst() {
        // Real PHP json_encode output when keys have gaps (common in Xtream get_series)
        val phpObjectJson = """
            {
              "0": {
                "num": 1,
                "name": "Breaking Bad",
                "series_id": 501,
                "cover": "https://img.example.com/bb.jpg",
                "category_id": null,
                "category_ids": [52, 99],
                "backdrop_path": ["https://img.example.com/bb_bg.jpg"]
              },
              "7": {
                "num": 8,
                "name": "The Wire",
                "series_id": "502",
                "category_id": "14"
              }
            }
        """.trimIndent()

        val parsed = mutableListOf<Map<String, String>>()
        StreamingJsonArrayParser.parseObjectArray(phpObjectJson.byteInputStream(Charsets.UTF_8)) { obj ->
            parsed.add(HashMap(obj))
        }

        assertEquals(2, parsed.size)
        assertEquals("501", parsed[0]["series_id"])
        assertEquals("Breaking Bad", parsed[0]["name"])
        assertEquals("52", parsed[0]["category_ids_first"])
        assertEquals("https://img.example.com/bb_bg.jpg", parsed[0]["backdrop_path_first"])
        assertEquals("502", parsed[1]["series_id"])
        assertEquals("The Wire", parsed[1]["name"])

        // Error object with only scalars should yield 0 items
        var errCount = 0
        StreamingJsonArrayParser.parseObjectArray("""{"error":"rate limited"}""".byteInputStream()) { errCount++ }
        assertEquals(0, errCount)
    }
}
