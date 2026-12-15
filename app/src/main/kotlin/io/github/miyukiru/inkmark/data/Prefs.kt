package io.github.miyukiru.inkmark.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("inkmark_prefs", Context.MODE_PRIVATE)

    var disclaimerDontShow: Boolean
        get() = sp.getBoolean("disclaimer_dont_show", false)
        set(value) = sp.edit().putBoolean("disclaimer_dont_show", value).apply()

    var themeMode: String
        get() = sp.getString("theme_mode", "system") ?: "system"
        set(value) = sp.edit().putString("theme_mode", value).apply()
}

object AppInfo {
    const val APP_NAME = "墨印"
    const val APP_NAME_EN = "InkMark"
    const val VERSION = "1.0.3-alpha.1"
    const val AUTHOR = "Evelyn"
    const val QQ = "3633190269"
    const val EMAIL = "evelynrose520@sina.com"
    const val REPO_URL = "https://github.com/Miyukiru/InkMark"
    const val REPO_DISPLAY = "github.com/Miyukiru/InkMark"
}
