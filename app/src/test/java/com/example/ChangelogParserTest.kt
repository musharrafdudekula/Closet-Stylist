package com.example

import com.example.data.ChangelogParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ChangelogParserTest {

    private val sampleJson = """
        [
          {
            "versionCode": 4,
            "versionName": "1.0.3",
            "date": "",
            "new": [],
            "improved": [],
            "fixed": []
          },
          {
            "versionCode": 3,
            "versionName": "1.0.2",
            "date": "2027-01-10",
            "new": ["Future feature"],
            "improved": [],
            "fixed": ["Bug fix"]
          },
          {
            "versionCode": 2,
            "versionName": "1.0.1",
            "date": "2026-12-27",
            "new": ["Haptics"],
            "improved": ["Spacing"],
            "fixed": []
          },
          {
            "versionCode": 1,
            "versionName": "1.0.0",
            "date": "2026-12-01",
            "new": ["Launch"],
            "improved": [],
            "fixed": []
          }
        ]
    """.trimIndent()

    @Test
    fun parseJsonSortsNewestFirst() {
        val entries = ChangelogParser.parseJson(sampleJson)
        assertEquals(listOf(4, 3, 2, 1), entries.map { it.versionCode })
    }

    @Test
    fun entriesToShowAfterUpdateFiltersRangeAndEmptyEntries() {
        val entries = ChangelogParser.parseJson(sampleJson)
        val shown = ChangelogParser.entriesToShowAfterUpdate(
            entries = entries,
            lastSeenVersionCode = 1,
            installedVersionCode = 4,
        )
        assertEquals(listOf(3, 2), shown.map { it.versionCode })
    }

    @Test
    fun entriesToShowAfterUpdateReturnsEmptyWhenNotUpdated() {
        val entries = ChangelogParser.parseJson(sampleJson)
        assertTrue(
            ChangelogParser.entriesToShowAfterUpdate(
                entries = entries,
                lastSeenVersionCode = 2,
                installedVersionCode = 2,
            ).isEmpty(),
        )
    }

    @Test
    fun entriesForCurrentVersionFallsBackToLatestNonEmpty() {
        val entries = ChangelogParser.parseJson(sampleJson)
        val current = ChangelogParser.entriesForCurrentVersion(
            entries = entries,
            installedVersionCode = 4,
        )
        assertEquals(listOf(3), current.map { it.versionCode })
    }
}
