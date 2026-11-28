package app.aidroid.remaster.ai

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidControlToolsTest {
    @Test
    fun definitionsOnlyExposeEnabledAndroidTools() {
        val tools = AndroidControlTools.definitions(
            setOf("android_device_status", "android_set_media_volume", "android_set_display_parameter")
        )

        assertEquals(
            listOf(
                "android_device_status",
                "android_set_media_volume",
                "android_set_display_parameter"
            ),
            tools.map { it.name }
        )
    }

    @Test
    fun appLauncherToolsAreExposedOnlyWhenEnabled() {
        val tools = AndroidControlTools.definitions(setOf("android_app_launcher"))

        assertEquals(
            listOf("android_open_app", "android_list_apps"),
            tools.map { it.name }
        )
        val launchSchema = tools.first().parameters
        assertEquals(
            "app",
            launchSchema["required"]!!.jsonArray.first().jsonPrimitive.content
        )
    }

    @Test
    fun appLauncherDoesNotOfferSettingsAsAnAlternativeLaunchTool() {
        val tools = AndroidControlTools.definitions(setOf("android_app_launcher"))

        assertFalse(tools.any { it.name == "android_open_app_settings" })
    }

    @Test
    fun appSearchMatchesNameOrPackageCaseInsensitivelyAndDeduplicates() {
        val apps = listOf(
            LaunchableApp("YouTube", "com.google.android.youtube"),
            LaunchableApp("Maps", "com.google.android.maps"),
            LaunchableApp("YouTube duplicate", "com.google.android.youtube"),
            LaunchableApp("Browser", "org.example.browser")
        )

        assertEquals(
            listOf("Browser", "Maps", "YouTube"),
            filterLaunchableApps(apps, "").map { it.label }
        )
        assertEquals(
            listOf("YouTube"),
            filterLaunchableApps(apps, "YOUTUBE").map { it.label }
        )
        assertEquals(
            listOf("Browser"),
            filterLaunchableApps(apps, "ORG.EXAMPLE").map { it.label }
        )
    }

    @Test
    fun resolvesExactAppNameWithoutNeedingAnIntermediateListCall() {
        val apps = listOf(
            LaunchableApp("YouTube", "com.google.android.youtube"),
            LaunchableApp("YouTube Music", "com.google.android.apps.youtube.music"),
            LaunchableApp("Chrome", "com.android.chrome")
        )

        assertEquals(
            "com.google.android.youtube",
            resolveLaunchableApp(apps, "YouTube").packageName
        )
    }

    @Test
    fun resolvesExactPackageName() {
        val app = LaunchableApp("YouTube", "com.google.android.youtube")
        assertEquals(app, resolveLaunchableApp(listOf(app), "com.google.android.youtube"))
    }

    @Test
    fun resolvesAppNamesWithSpacesHyphensAndUnderscores() {
        val app = LaunchableApp("ChatGPT", "com.openai.chatgpt")

        assertEquals(app, resolveLaunchableApp(listOf(app), "Chat GPT"))
        assertEquals(app, resolveLaunchableApp(listOf(app), "chat-gpt"))
        assertEquals(app, resolveLaunchableApp(listOf(app), "CHAT_GPT"))
        assertEquals(listOf(app), filterLaunchableApps(listOf(app), "chat gpt"))
    }

    @Test
    fun resolvesCommonRussianAppAliases() {
        val app = LaunchableApp("YouTube", "com.google.android.youtube")
        assertEquals(app, resolveLaunchableApp(listOf(app), "ютуб"))
    }

    @Test
    fun ambiguousAppNameIsRejectedInsteadOfLaunchingTheWrongApp() {
        assertThrows(IllegalArgumentException::class.java) {
            resolveLaunchableApp(
                listOf(
                    LaunchableApp("Google", "com.example.google"),
                    LaunchableApp("Google Drive", "com.example.drive")
                ),
                "Goog"
            )
        }
    }

    @Test
    fun localFastPathExtractsAnExplicitRussianAppLaunchCommand() {
        assertEquals("YouTube", parseExplicitAppLaunchQuery("Открой YouTube"))
        assertEquals("YouTube", parseExplicitAppLaunchQuery("Запусти YouTube"))
        assertEquals("Telegram", parseExplicitAppLaunchQuery("Пожалуйста, открой приложение Telegram!"))
        assertEquals("Chrome", parseExplicitAppLaunchQuery("Аидроид, можешь открыть мне Chrome?"))
        assertEquals("Chrome", parseExplicitAppLaunchQuery("Пожалуйста, можешь открыть Chrome"))
        assertEquals("Telegram", parseExplicitAppLaunchQuery("Зайди в Telegram"))
        assertEquals("YouTube", parseExplicitAppLaunchQuery("Открой YouTube, пожалуйста"))
    }

    @Test
    fun localFastPathExtractsAnExplicitEnglishAppLaunchCommand() {
        assertEquals("Telegram", parseExplicitAppLaunchQuery("Open Telegram"))
        assertEquals("Chrome", parseExplicitAppLaunchQuery("Please, launch Chrome!"))
    }

    @Test
    fun localFastPathIgnoresQuestionsNegationsAndMultiPartRequests() {
        assertEquals(null, parseExplicitAppLaunchQuery("Расскажи, что такое YouTube"))
        assertEquals(null, parseExplicitAppLaunchQuery("Не открывай YouTube"))
        assertEquals(null, parseExplicitAppLaunchQuery("Don't open YouTube"))
        assertEquals(null, parseExplicitAppLaunchQuery("Открой YouTube и расскажи о нём"))
    }

    @Test
    fun appLaunchRequiresAnExplicitUserRequest() {
        assertTrue(hasExplicitAppLaunchIntent("Открой YouTube"))
        assertTrue(hasExplicitAppLaunchIntent("Пожалуйста, запусти Chrome"))
        assertTrue(hasExplicitAppLaunchIntent("Open Telegram"))
        assertFalse(hasExplicitAppLaunchIntent("Расскажи, что такое YouTube"))
        assertFalse(hasExplicitAppLaunchIntent("Не открывай YouTube"))
    }

    @Test
    fun openingSettingsCreatesAnActionForAnAllowedSection() {
        val result = AndroidControlTools.prepare(
            "android_open_settings",
            buildJsonObject { put("section", "wifi") },
            chatId = 42L
        )

        assertEquals(AgentActionType.ANDROID_CONTROL, result.action?.type)
        assertEquals("open_settings", result.action?.subject)
        assertEquals("wifi", result.action?.body)
        assertEquals(42L, result.action?.chatId)
    }

    @Test
    fun openingAValidGenericAndroidSettingsActionIsAllowed() {
        val result = AndroidControlTools.prepare(
            "android_open_settings",
            buildJsonObject { put("section", "android.settings.APP_SEARCH_SETTINGS") },
            chatId = 42L
        )

        assertEquals("open_settings", result.action?.subject)
        assertEquals("android.settings.APP_SEARCH_SETTINGS", result.action?.body)
    }

    @Test
    fun genericAndroidSettingsActionIsNormalizedWhenInputIsLowercase() {
        val result = AndroidControlTools.prepare(
            "android_open_settings",
            buildJsonObject { put("section", "android.settings.app_search_settings") },
            chatId = 42L
        )

        assertEquals("android.settings.APP_SEARCH_SETTINGS", result.action?.body)
    }

    @Test
    fun openingCriticalFactoryResetSettingsIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AndroidControlTools.prepare(
                "android_open_settings",
                buildJsonObject { put("section", "android.settings.FACTORY_RESET") },
                chatId = 42L
            )
        }
    }

    @Test
    fun openingAnUnlistedSettingsSectionIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AndroidControlTools.prepare(
                "android_open_settings",
                buildJsonObject { put("section", "unknown_intent") },
                chatId = 42L
            )
        }
    }

    @Test
    fun wifiPanelCreatesAnAllowlistedSystemPanelAction() {
        val result = AndroidControlTools.prepare(
            "android_open_settings_panel",
            buildJsonObject { put("panel", "wifi") },
            chatId = 7L
        )

        assertEquals("open_settings_panel", result.action?.subject)
        assertEquals("wifi", result.action?.body)
        assertTrue(AndroidControlTools.isEligibleForAutonomousExecution(result.action!!))
    }

    @Test
    fun unknownPanelIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AndroidControlTools.prepare(
                "android_open_settings_panel",
                buildJsonObject { put("panel", "arbitrary_intent") },
                chatId = 7L
            )
        }
    }

    @Test
    fun audioVolumeSupportsSelectedStreamAndKeepsRequestedPercent() {
        val result = AndroidControlTools.prepare(
            "android_set_media_volume",
            buildJsonObject {
                put("stream", "alarm")
                put("percent", 65)
            },
            chatId = 7L
        )

        assertNotNull(result.action)
        assertEquals(AgentActionType.ANDROID_CONTROL, result.action?.type)
        assertEquals("set_audio_volume", result.action?.subject)
        assertEquals("alarm:65", result.action?.body)
        assertTrue(AndroidControlTools.isEligibleForAutonomousExecution(result.action!!))
    }

    @Test
    fun mediaVolumeRejectsOutOfRangeValues() {
        assertThrows(IllegalArgumentException::class.java) {
            AndroidControlTools.prepare(
                "android_set_media_volume",
                buildJsonObject { put("percent", 101) },
                chatId = 7L
            )
        }
    }

    @Test
    fun audioVolumeRejectsUnknownStreams() {
        assertThrows(IllegalArgumentException::class.java) {
            AndroidControlTools.prepare(
                "android_set_media_volume",
                buildJsonObject {
                    put("stream", "private")
                    put("percent", 50)
                },
                chatId = 7L
            )
        }
    }

    @Test
    fun displayBrightnessActionValidatesSafeRange() {
        val result = AndroidControlTools.prepare(
            "android_set_display_parameter",
            buildJsonObject {
                put("setting", "brightness")
                put("value", 65)
            },
            chatId = 7L
        )

        assertEquals("set_display_parameter", result.action?.subject)
        assertEquals("brightness:65", result.action?.body)
        assertTrue(AndroidControlTools.isEligibleForAutonomousExecution(result.action!!))
    }

    @Test
    fun displayBrightnessRejectsValuesThatCouldBlankTheScreen() {
        assertThrows(IllegalArgumentException::class.java) {
            AndroidControlTools.prepare(
                "android_set_display_parameter",
                buildJsonObject {
                    put("setting", "brightness")
                    put("value", 0)
                },
                chatId = 7L
            )
        }
    }

    @Test
    fun displayTimeoutRejectsUnboundedValues() {
        assertThrows(IllegalArgumentException::class.java) {
            AndroidControlTools.prepare(
                "android_set_display_parameter",
                buildJsonObject {
                    put("setting", "screen_timeout")
                    put("value", 3601)
                },
                chatId = 7L
            )
        }
    }

    @Test
    fun persistentAndroidPermissionCannotApproveOtherActionTypes() {
        val codeAction = AgentExternalAction(
            id = "test",
            chatId = 7L,
            type = AgentActionType.CODE_EXECUTION,
            title = "Run code",
            subject = "python"
        )

        assertFalse(AndroidControlTools.isEligibleForAutonomousExecution(codeAction))
    }
}
