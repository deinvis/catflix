package com.catflix.data.preferences

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.catflix.ui.util.findActivity
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppLocaleManagerTest {

    private lateinit var context: Context
    private lateinit var repository: PreferencesRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        repository = PreferencesRepository.getInstance(context)
        AppLocaleManager.saveTagSync(context, "pt-BR")
    }

    @After
    fun tearDown() = runBlocking {
        repository.setAppLanguageTag("pt-BR")
        AppLocaleManager.saveTagSync(context, "pt-BR")
    }

    @Test
    fun appLanguageFromTag_resolvesSupportedCodesAndFallsBackToBrazilianPortuguese() {
        // Unset or unknown tags land on the app default, Brazilian Portuguese.
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("   "))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("xx-UNKNOWN"))

        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("EN-US"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTag("es"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTag("es-MX"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("pt-BR"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("pt_br"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("pt"))
        assertEquals(AppLanguage.FRENCH, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.FRENCH, AppLanguage.fromTag("fr-CA"))

        // Retired locales are no longer offered and fall back to pt-BR.
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("hi"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("ar"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("id"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("tr"))
    }

    @Test
    fun supportedLanguages_areExactlyTheFourShippedLocales() {
        assertEquals(
            listOf("pt-BR", "en", "es", "fr"),
            AppLanguage.entries.map { it.tag },
        )
    }

    @Test
    fun rtlDetection_flagsRtlScriptsEvenWhenUnsupported() {
        assertTrue(AppLocaleManager.isRtlLocale(Locale.forLanguageTag("ar")))
        assertFalse(AppLocaleManager.isRtlLocale(Locale.forLanguageTag("en")))
        assertFalse(AppLocaleManager.isRtlLocale(Locale.forLanguageTag("es")))
        assertFalse(AppLocaleManager.isRtlLocale(Locale.forLanguageTag("pt-BR")))
        assertFalse(AppLocaleManager.isRtlLocale(Locale.forLanguageTag("fr")))
    }

    @Test
    fun localizedContextWrapper_preservesActivityForFindActivity() {
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        val (wrappedContext, localizedConfig) = AppLocaleManager.createLocalizedContextWrapper(
            activityContext = activity,
            tag = "fr"
        )

        assertSame(activity, wrappedContext.findActivity())
        assertEquals("fr", localizedConfig.locales[0].language)
        assertFalse(AppLocaleManager.isRtlLocale(localizedConfig.locales[0]))
        assertEquals("fr", wrappedContext.resources.configuration.locales[0].language)
    }

    @Test
    fun appLocaleManager_saveReadAndWrapBaseContextWorkTogether() {
        AppLocaleManager.saveTagSync(context, "es")
        assertEquals("es", AppLocaleManager.readSavedTagSync(context))

        val wrappedEs = AppLocaleManager.wrapAttachBaseContext(context)
        assertEquals("es", wrappedEs.resources.configuration.locales[0].language)

        AppLocaleManager.saveTagSync(context, "pt_br")
        assertEquals("pt-BR", AppLocaleManager.readSavedTagSync(context))

        // Unsupported tags collapse to Brazilian Portuguese, never to a blank/system tag.
        AppLocaleManager.saveTagSync(context, "hi")
        assertEquals("pt-BR", AppLocaleManager.readSavedTagSync(context))
    }

    @Test
    fun preferencesRepository_persistsAndSyncRoundTripsAppLanguageTag() = runBlocking {
        repository.setAppLanguageTag("")
        assertEquals("pt-BR", repository.appLanguageTag.first())

        repository.setAppLanguageTag("fr")
        assertEquals("fr", repository.appLanguageTag.first())

        repository.setAppLanguageTag("es")
        assertEquals("es", repository.appLanguageTag.first())

        val exported = repository.getAllSyncableSettings()
        assertEquals("es", exported["app_language_tag"])

        repository.applySyncableSettings(mapOf("app_language_tag" to "en"))
        assertEquals("en", repository.appLanguageTag.first())

        repository.applySyncableSettings(mapOf("app_language_tag" to "unsupported-locale"))
        assertEquals("pt-BR", repository.appLanguageTag.first())
    }

    @Test
    fun localizedContextWrapper_propagatesLandscapeConfigAndUnwrapsActivityForOrientationControl() {
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        val landscapeBase = Configuration(activity.resources.configuration).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
            screenWidthDp = 844
            screenHeightDp = 390
        }
        val (wrappedContext, localizedConfig) = AppLocaleManager.createLocalizedContextWrapper(
            activityContext = activity,
            tag = "en",
            baseConfig = landscapeBase,
        )

        // Direct `as? Activity` fails on ContextWrapper, while `findActivity()` must always resolve the host Activity.
        assertFalse(wrappedContext is Activity)
        val resolved = wrappedContext.findActivity()
        assertSame(activity, resolved)

        resolved?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)
        assertEquals(Configuration.ORIENTATION_LANDSCAPE, localizedConfig.orientation)
        assertEquals(844, localizedConfig.screenWidthDp)
        assertEquals(390, localizedConfig.screenHeightDp)
    }
}
