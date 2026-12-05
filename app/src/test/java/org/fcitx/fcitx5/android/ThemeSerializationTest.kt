/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2023 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android

import kotlinx.serialization.json.Json
import org.fcitx.fcitx5.android.data.theme.CustomThemeSerializer
import org.fcitx.fcitx5.android.data.theme.Theme
import org.fcitx.fcitx5.android.data.theme.KeySurfaceImages
import org.fcitx.fcitx5.android.data.theme.mapSurfacePaths
import org.fcitx.fcitx5.android.data.theme.surfacePaths
import org.fcitx.fcitx5.android.data.theme.ThemePreset
import org.fcitx.fcitx5.android.data.theme.ThemeSurface
import org.junit.Assert
import org.junit.Test

class ThemeSerializationTest {

    private fun Theme.Custom.toJson() = Json.encodeToString(CustomThemeSerializer, this)
    private fun String.toCustomTheme() =
        Json.decodeFromString(CustomThemeSerializer.WithMigrationStatus, this)

    @Test
    fun preservation() {
        val fakeCustomTheme =
            ThemePreset
                .TransparentDark
                .deriveCustomBackground("", "", "")

        val (decoded, migrated) = fakeCustomTheme.toJson().toCustomTheme()

        Assert.assertEquals("Migration shouldn't happen", false, migrated)
        Assert.assertEquals("Versioning preserves the original structure", fakeCustomTheme, decoded)
    }

    @Test
    fun candidateNinePatchSettingsRoundTripIndependently() {
        val legacyTheme = ThemePreset.PixelLight.deriveCustomNoBackground("Sample").copy(
            surfaceImages = mapOf(ThemeSurface.CANDIDATE to "candidate.9.png")
        )
        val legacyJson = legacyTheme.toJson()
        Assert.assertFalse(legacyJson.contains("candidateBarUsesNinePatch"))
        Assert.assertFalse(legacyJson.contains("floatingCandidatesUseNinePatch"))
        val decoded = legacyJson.toCustomTheme().first
        Assert.assertTrue(decoded.candidateBarUsesNinePatch)
        Assert.assertTrue(decoded.floatingCandidatesUseNinePatch)

        for (theme in listOf(
            legacyTheme.copy(candidateBarUsesNinePatch = false),
            legacyTheme.copy(floatingCandidatesUseNinePatch = false),
            legacyTheme.copy(candidateBarUsesNinePatch = false, floatingCandidatesUseNinePatch = false),
        )) {
            Assert.assertEquals(theme, theme.toJson().toCustomTheme().first)
        }
    }

    @Test
    fun perKeyImagesRoundTripAndRewriteAsThemeAssets() {
        val legacy = ThemePreset.PixelLight.deriveCustomNoBackground("Sample")
        Assert.assertTrue(legacy.toJson().toCustomTheme().first.keySurfaceImages.isEmpty())
        val theme = legacy.copy(
            surfaceImages = mapOf(ThemeSurface.KEY to "default.9.png"),
            keySurfaceImages = mapOf(
                "text/1/1" to KeySurfaceImages(normal = "q.9.png", pressed = "q-down.9.png", preserveArt = true),
                "number/1/1" to KeySurfaceImages(pressed = "number-down.png")
            )
        )
        val portable = theme.mapSurfacePaths { "surfaces/$it" }
        Assert.assertEquals(portable, portable.toJson().toCustomTheme().first)
        Assert.assertEquals(
            setOf("surfaces/default.9.png", "surfaces/q.9.png", "surfaces/q-down.9.png", "surfaces/number-down.png"),
            portable.surfacePaths().toSet()
        )
        Assert.assertEquals(theme, portable.mapSurfacePaths { it.removePrefix("surfaces/") })
    }

    @Test
    fun version1() {
        // Version 1.0, outdated
        val raw = """
            {
                "name": "",
                "backgroundImage": {
                    "croppedFilePath": "",
                    "srcFilePath": "",
                    "cropRect": null
                },
                "backgroundColor": -13816531,
                "barColor": 1275068416,
                "keyboardColor": 0,
                "keyBackgroundColor": 1275068415,
                "keyTextColor": -1,
                "altKeyBackgroundColor": 218103807,
                "altKeyTextColor": -905969665,
                "accentKeyBackgroundColor": -10577930,
                "accentKeyTextColor": -1,
                "keyPressHighlightColor": 520093696,
                "keyShadowColor": 0,
                "spaceBarColor": 1275068415,
                "dividerColor": 536870911,
                "clipboardEntryColor": 855638015,
                "isDark": true,
                "version": "1.0"
            }
        """.trimIndent()
        val (decoded, migrated) = raw.toCustomTheme()
        Assert.assertEquals("Migration should happen", true, migrated)
        Assert.assertEquals("Round trip", decoded, decoded.toJson().toCustomTheme().first)
    }

    /**
     * A 2.0 document now needs migrating: CURRENT_VERSION moved to 2.1 when the candidate
     * label/text/comment colors were added, along with a 2.0 -> 2.1 migration that derives
     * them from the key colors.
     */
    @Test
    fun version2() {
        // Version 2.0
        val raw = """
            {
               "name":"",
               "backgroundImage":{
                  "croppedFilePath":"",
                  "srcFilePath":"",
                  "cropRect": null
               },
               "backgroundColor":-13816531,
               "barColor":1275068416,
               "keyboardColor":0,
               "keyBackgroundColor":1275068415,
               "keyTextColor":-1,
               "altKeyBackgroundColor":218103807,
               "altKeyTextColor":-905969665,
               "accentKeyBackgroundColor":-10577930,
               "accentKeyTextColor":-1,
               "keyPressHighlightColor":520093696,
               "keyShadowColor":0,
               "popupBackgroundColor":-13158601,
               "popupTextColor":-1,
               "spaceBarColor":1275068415,
               "dividerColor":536870911,
               "clipboardEntryColor":855638015,
               "genericActiveBackgroundColor":-10577930,
               "genericActiveForegroundColor":-1,
               "isDark":true,
               "version":"2.0"
            }
        """.trimIndent()
        val (decoded, migrated) = raw.toCustomTheme()
        Assert.assertEquals("Migration should happen", true, migrated)
        // The 2.0 -> 2.1 migration derives the candidate colors from the key colors.
        Assert.assertEquals("candidateTextColor from keyTextColor", -1, decoded.candidateTextColor)
        Assert.assertEquals("candidateLabelColor from keyTextColor", -1, decoded.candidateLabelColor)
        Assert.assertEquals(
            "candidateCommentColor from altKeyTextColor",
            -905969665,
            decoded.candidateCommentColor
        )
        Assert.assertEquals("Round trip", decoded, decoded.toJson().toCustomTheme().first)
    }

    /** The current version round-trips without being migrated. */
    @Test
    fun currentVersion() {
        val current = ThemePreset
            .TransparentDark
            .deriveCustomBackground("", "", "")
        val (decoded, migrated) = current.toJson().toCustomTheme()
        Assert.assertEquals("Migration shouldn't happen", false, migrated)
        Assert.assertEquals("Round trip", current, decoded)
    }
}