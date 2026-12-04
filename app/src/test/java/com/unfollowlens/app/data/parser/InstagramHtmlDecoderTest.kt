package com.unfollowlens.app.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramHtmlDecoderTest {

    @Test
    fun `decodes classic followers_1 HTML cards with timestamps`() {
        val rawHtml = """
            <!DOCTYPE html>
            <html>
            <head><title>Followers</title></head>
            <body>
              <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
                <div class="_a6-p">
                  <div>
                    <div><a target="_blank" href="https://www.instagram.com/Alice_Wonder">Alice_Wonder</a></div>
                    <div>Jul 01, 2024 10:00 am</div>
                  </div>
                </div>
              </div>
              <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
                <div class="_a6-p">
                  <div>
                    <div><a target="_blank" href="https://www.instagram.com/Bob.Builder/">Bob.Builder</a></div>
                    <div>Aug 15, 2025, 4:45 PM</div>
                  </div>
                </div>
              </div>
            </body>
            </html>
        """.trimIndent()

        val entries = InstagramHtmlDecoder.decodeEntries(rawHtml, "followers_1.html")
        assertEquals(2, entries.size)
        assertEquals("alice_wonder", entries[0].username)
        assertNotNull(entries[0].timestampEpochSec)
        assertEquals("bob.builder", entries[1].username)
        assertNotNull(entries[1].timestampEpochSec)
        assertTrue(entries[1].timestampEpochSec!! > entries[0].timestampEpochSec!!)
    }

    @Test
    fun `decodes 2025-2026 following HTML layout with h2 title and _u href and ignores footer links`() {
        val rawHtml = """
            <html>
            <body>
              <a href="https://help.instagram.com/12345">Help Center</a>
              <a href="https://www.instagram.com/">Instagram Home</a>
              <a href="https://www.instagram.com/accounts/login/">Login</a>
              <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
                <h2 class="_3-95 _2pim _a6-h _a6-i">Modern_Creator</h2>
                <div class="_a6-p">
                  <div>
                    <div><a target="_blank" href="https://www.instagram.com/_u/Modern_Creator">https://www.instagram.com/_u/Modern_Creator</a></div>
                    <div>Nov 30, 2026&nbsp;8:30 am</div>
                  </div>
                </div>
              </div>
            </body>
            </html>
        """.trimIndent()

        val entries = InstagramHtmlDecoder.decodeEntries(rawHtml, "following.html")
        assertEquals(1, entries.size)
        assertEquals("modern_creator", entries[0].username)
        assertNotNull(entries[0].timestampEpochSec)
    }
}
