package com.unfollowlens.app.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class InstagramZipParserTest {

    @Test
    fun `parses nested top-level folder, merges numbered follower files, and ignores hashtags and threads`() {
        val zipBytes = buildZip(
            "instagram-shahi-2026-11-30/connections/followers_and_following/followers_1.json" to """
                [
                  {"title": "", "string_list_data": [{"value": "Alice", "timestamp": 1000}]},
                  {"title": "", "string_list_data": [{"value": "Bob", "timestamp": 2000}]}
                ]
            """.trimIndent(),
            "instagram-shahi-2026-11-30/connections/followers_and_following/followers_2.json" to """
                [
                  {"title": "", "string_list_data": [{"value": "  bob ", "timestamp": 2500}]},
                  {"title": "", "string_list_data": [{"value": "Charlie", "timestamp": 3000}]}
                ]
            """.trimIndent(),
            "instagram-shahi-2026-11-30/connections/followers_and_following/following.json" to """
                {
                  "relationships_following": [
                    {"title": "Alice", "string_list_data": [{"href": "https://www.instagram.com/_u/Alice", "timestamp": 1100}]},
                    {"title": "Ghost_Celebrity", "string_list_data": [{"href": "https://www.instagram.com/_u/Ghost_Celebrity", "timestamp": 4000}]}
                  ]
                }
            """.trimIndent(),
            // Should be ignored (hashtags & close friends & Threads)
            "instagram-shahi-2026-11-30/connections/followers_and_following/following_hashtags.json" to """
                {"relationships_following_hashtags": [{"title": "kotlin", "string_list_data": [{"value": "kotlin", "timestamp": 999}]}]}
            """.trimIndent(),
            "instagram-shahi-2026-11-30/your_instagram_activity/threads/followers.json" to """
                {"text_post_app_text_post_app_followers": [{"title": "threads_only_person", "string_list_data": [{"value": "threads_only_person", "timestamp": 999}]}]}
            """.trimIndent(),
            "instagram-shahi-2026-11-30/threads/connections/followers_and_following/followers_1.json" to """
                [{"title": "", "string_list_data": [{"value": "threads_nested_person", "timestamp": 999}]}]
            """.trimIndent()
        )

        val result = InstagramZipParser.parse(ByteArrayInputStream(zipBytes))

        assertEquals(2, result.followerFilesParsed)
        assertEquals(1, result.followingFilesParsed)
        assertEquals(setOf("alice", "bob", "charlie"), result.followers.keys)
        // Deduplicated bob should retain latest timestamp 2500
        assertEquals(2500L, result.followers["bob"])
        assertEquals(setOf("alice", "ghost_celebrity"), result.following.keys)
        assertFalse(result.following.containsKey("kotlin"))
        assertFalse(result.followers.containsKey("threads_only_person"))
        assertFalse(result.followers.containsKey("threads_nested_person"))
    }

    @Test
    fun `parses HTML export ZIP with numbered follower HTML files and ignores hashtags and threads`() {
        val zipBytes = buildZip(
            "instagram-shahi-html/start_here.html" to "<html><body>Index</body></html>",
            "instagram-shahi-html/connections/followers_and_following/followers_1.html" to """
                <html><body>
                  <div><a href="https://www.instagram.com/Alice">Alice</a></div>
                  <div>Jul 01, 2024 10:00 am</div>
                </body></html>
            """.trimIndent(),
            "instagram-shahi-html/connections/followers_and_following/followers_2.html" to """
                <html><body>
                  <div><a href="https://www.instagram.com/Charlie_99">Charlie_99</a></div>
                  <div>Jul 05, 2024 11:30 am</div>
                </body></html>
            """.trimIndent(),
            "instagram-shahi-html/connections/followers_and_following/following.html" to """
                <html><body>
                  <h2>Alice</h2>
                  <div><a href="https://www.instagram.com/_u/Alice">https://www.instagram.com/_u/Alice</a></div>
                  <div>Jun 20, 2024 9:15 am</div>
                  <h2>Unreciprocated_Brand</h2>
                  <div><a href="https://www.instagram.com/_u/Unreciprocated_Brand">https://www.instagram.com/_u/Unreciprocated_Brand</a></div>
                  <div>Sep 10, 2025 3:00 pm</div>
                </body></html>
            """.trimIndent(),
            "instagram-shahi-html/connections/followers_and_following/following_hashtags.html" to """
                <html><body><a href="https://www.instagram.com/explore/tags/android/">android</a></body></html>
            """.trimIndent(),
            "instagram-shahi-html/your_instagram_activity/threads/followers.html" to """
                <html><body><a href="https://www.instagram.com/threads_person">threads_person</a></body></html>
            """.trimIndent()
        )

        val result = InstagramZipParser.parse(ByteArrayInputStream(zipBytes))

        assertEquals(2, result.followerFilesParsed)
        assertEquals(1, result.followingFilesParsed)
        assertEquals(setOf("alice", "charlie_99"), result.followers.keys)
        assertEquals(setOf("alice", "unreciprocated_brand"), result.following.keys)
        assertFalse(result.followers.containsKey("threads_person"))
    }

    @Test
    fun `detects missing connections folder and surfaces MissingConnectionsFolder error`() {
        val zipBytes = buildZip(
            "personal_information/personal_information.json" to """{"profile_user": []}"""
        )

        try {
            InstagramZipParser.parse(ByteArrayInputStream(zipBytes))
            fail("Expected ImportException for missing connections folder")
        } catch (e: ImportException) {
            assertEquals(ImportError.MissingConnectionsFolder, e.error)
        }
    }

    @Test
    fun `detects Threads-only archive and surfaces ThreadsOnlyArchive error`() {
        val zipBytes = buildZip(
            "your_instagram_activity/threads/followers.json" to "[]"
        )

        try {
            InstagramZipParser.parse(ByteArrayInputStream(zipBytes))
            fail("Expected ImportException for Threads-only archive")
        } catch (e: ImportException) {
            assertEquals(ImportError.ThreadsOnlyArchive, e.error)
        }
    }

    @Test
    fun `detects non-zip or empty stream and surfaces EmptyOrCorruptZip error`() {
        try {
            InstagramZipParser.parse(ByteArrayInputStream("not a zip file".toByteArray()))
            fail("Expected ImportException for non-zip stream")
        } catch (e: ImportException) {
            assertEquals(ImportError.EmptyOrCorruptZip, e.error)
        }
    }

    private fun buildZip(vararg entries: Pair<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((path, content) in entries) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
