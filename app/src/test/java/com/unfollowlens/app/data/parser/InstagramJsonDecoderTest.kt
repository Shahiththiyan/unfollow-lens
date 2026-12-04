package com.unfollowlens.app.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class InstagramJsonDecoderTest {

    @Test
    fun `decodes classic followers_1 root array schema`() {
        val rawJson = """
            [
              {
                "title": "",
                "string_list_data": [
                  {
                    "href": "https://www.instagram.com/Example_User",
                    "value": "  Example_User  ",
                    "timestamp": 1719830400
                  }
                ]
              }
            ]
        """.trimIndent()

        val entries = InstagramJsonDecoder.decodeEntries(rawJson, "followers_1.json")
        assertEquals(1, entries.size)
        assertEquals("example_user", entries[0].username)
        assertEquals(1719830400L, entries[0].timestampEpochSec)
    }

    @Test
    fun `decodes 2025-2026 following wrapped schema with title and omitted value`() {
        val rawJson = """
            {
              "relationships_following": [
                {
                  "title": "Modern_Creator",
                  "string_list_data": [
                    {
                      "href": "https://www.instagram.com/_u/Modern_Creator",
                      "timestamp": 1719830400
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val entries = InstagramJsonDecoder.decodeEntries(rawJson, "following.json")
        assertEquals(1, entries.size)
        assertEquals("modern_creator", entries[0].username)
        assertEquals(1719830400L, entries[0].timestampEpochSec)
    }

    @Test
    fun `falls back to href when both value and title are empty`() {
        val rawJson = """
            [
              {
                "title": "",
                "string_list_data": [
                  {
                    "href": "https://www.instagram.com/_u/Href_Only_User/",
                    "timestamp": 1700000123
                  }
                ]
              },
              {
                "title": "",
                "string_list_data": [
                  {
                    "href": "[https://www.instagram.com/Markdown_User](https://www.instagram.com/Markdown_User)",
                    "timestamp": 1700000456
                  }
                ]
              }
            ]
        """.trimIndent()

        val entries = InstagramJsonDecoder.decodeEntries(rawJson, "following.json")
        assertEquals(listOf("href_only_user", "markdown_user"), entries.map { it.username })
    }

    @Test
    fun `decodes Meta Latin-1 byte-escaped UTF-8 strings accurately`() {
        // Meta encodes UTF-8 bytes of "é" (0xC3 0xA9) as \u00c3\u00a9 and "😀" (F0 9F 98 80)
        val rawJson = """
            [
              {
                "title": "Caf\u00c3\u00a9_User",
                "string_list_data": [
                  {
                    "href": "https://www.instagram.com/_u/Caf\u00c3\u00a9_User",
                    "timestamp": 1710000000
                  }
                ]
              }
            ]
        """.trimIndent()

        val entries = InstagramJsonDecoder.decodeEntries(rawJson, "following.json")
        assertEquals(1, entries.size)
        assertEquals("café_user", entries[0].username)

        val emojiDecoded = InstagramJsonDecoder.decodeMetaUtf8("hello_\u00f0\u009f\u0098\u0080")
        assertEquals("hello_😀", emojiDecoded)
    }

    @Test
    fun `throws MalformedExportFile error on invalid JSON syntax`() {
        try {
            InstagramJsonDecoder.decodeEntries("{ broken json", "followers_1.json")
            fail("Expected ImportException")
        } catch (e: ImportException) {
            assertTrue(e.error is ImportError.MalformedExportFile)
        }
    }
}
