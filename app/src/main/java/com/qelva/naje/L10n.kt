package com.qelva.naje

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

/** App-wide language: "ar" (default, RTL) or "en" (LTR). Strings live in res/values (ar) and res/values-en. */
object L10n {
    private var res0: Resources? = null
    val res: Resources get() = res0 ?: Resources.getSystem()
    fun code(ctx: Context) = ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).getString("lang", "ar") ?: "ar"
    fun wrap(base: Context, code: String = code(base)): Context {
        val loc = Locale(code); Locale.setDefault(loc)
        val cfg = Configuration(base.resources.configuration); cfg.setLocale(loc); cfg.setLayoutDirection(loc)
        return base.createConfigurationContext(cfg)
    }
    fun apply(ctx: Context, code: String = code(ctx)) { res0 = wrap(ctx, code).resources; Lang.en = code == "en" }
    fun set(ctx: Context, code: String) { ctx.getSharedPreferences("naje", Context.MODE_PRIVATE).edit().putString("lang", code).commit(); apply(ctx.applicationContext, code) }
}

fun tr(id: Int): String = runCatching { L10n.res.getString(id) }.getOrDefault("")
fun tr(id: Int, vararg a: Any?): String = runCatching { L10n.res.getString(id, *a) }.getOrDefault("")

class NajeApp : Application() {
    override fun onCreate() { super.onCreate(); L10n.apply(this) }
}
