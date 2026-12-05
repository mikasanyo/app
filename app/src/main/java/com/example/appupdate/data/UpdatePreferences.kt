package com.example.appupdate.data

import android.content.Context

internal class UpdatePreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    var skippedVersionCode: Long
        get() = preferences.getLong(KEY_SKIPPED_VERSION_CODE, 0L)
        set(value) {
            preferences.edit().putLong(KEY_SKIPPED_VERSION_CODE, value).apply()
        }

    private companion object {
        const val PREFERENCES_NAME = "app_update_preferences"
        const val KEY_SKIPPED_VERSION_CODE = "skipped_version_code"
    }
}
