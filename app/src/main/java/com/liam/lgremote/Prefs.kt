package com.liam.lgremote

import android.content.Context

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("lgremote", Context.MODE_PRIVATE)

    fun str(c: Context, k: String, def: String = ""): String = sp(c).getString(k, def) ?: def
    fun setStr(c: Context, k: String, v: String) {
        sp(c).edit().putString(k, v).apply()
    }

    fun bool(c: Context, k: String, def: Boolean): Boolean = sp(c).getBoolean(k, def)
    fun setBool(c: Context, k: String, v: Boolean) {
        sp(c).edit().putBoolean(k, v).apply()
    }
}
