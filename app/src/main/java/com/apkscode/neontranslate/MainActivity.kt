package com.apkscode.neontranslate

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apkscode.neontranslate.ui.TranslateScreen
import com.apkscode.neontranslate.ui.theme.LocalNeon
import com.apkscode.neontranslate.ui.theme.NeonAppearance
import com.apkscode.neontranslate.ui.theme.NeonTypography
import com.apkscode.neontranslate.ui.theme.SettingsStore
import com.apkscode.neontranslate.ui.theme.neonColorScheme
import java.util.Locale

object LocaleHelper {
    fun wrap(base: Context): Context {
        val tag = SettingsStore.language(base)
        if (tag.isBlank()) return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }
}

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val activity = this
        setContent {
            var settings by remember { mutableStateOf(SettingsStore.load(activity)) }
            val dark = when (settings.appearance) {
                NeonAppearance.SYSTEM -> isSystemInDarkTheme()
                NeonAppearance.LIGHT -> false
                NeonAppearance.DARK -> true
            }
            val palette = settings.theme.palette(dark)
            CompositionLocalProvider(LocalNeon provides palette) {
                MaterialTheme(
                    colorScheme = neonColorScheme(palette, dark),
                    typography = NeonTypography,
                ) {
                    TranslateScreen(
                        vm = viewModel(),
                        settings = settings,
                        onSettingsChange = { updated ->
                            val languageChanged = updated.language != settings.language
                            SettingsStore.save(activity, updated)
                            settings = updated
                            if (languageChanged) activity.recreate()
                        },
                    )
                }
            }
        }
    }
}
