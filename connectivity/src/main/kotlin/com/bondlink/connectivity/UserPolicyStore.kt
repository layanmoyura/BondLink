package com.bondlink.connectivity

import android.content.Context
import com.bondlink.core.ConnectionMode
import com.bondlink.core.PathPolicy

class UserPolicyStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): PathPolicy {
        val allowCellular = prefs.getBoolean(KEY_ALLOW_CELLULAR, false)
        val modeName = prefs.getString(KEY_PREFERRED_MODE, ConnectionMode.WIFI_ONLY.name)
        val preferredMode = runCatching {
            ConnectionMode.valueOf(modeName ?: ConnectionMode.WIFI_ONLY.name)
        }.getOrDefault(ConnectionMode.WIFI_ONLY)

        return PathPolicy(
            allowCellular = allowCellular,
            preferredMode = preferredMode,
        )
    }

    fun save(policy: PathPolicy) {
        prefs.edit()
            .putBoolean(KEY_ALLOW_CELLULAR, policy.allowCellular)
            .putString(KEY_PREFERRED_MODE, policy.preferredMode.name)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "bondlink_policy"
        private const val KEY_ALLOW_CELLULAR = "allow_cellular"
        private const val KEY_PREFERRED_MODE = "preferred_mode"
    }
}
