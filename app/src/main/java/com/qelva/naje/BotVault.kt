package com.qelva.naje

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Naje Bot Vault screen behind BiometricPrompt / device-credential confirmation (P08-01),
 * plus secure FLAG_SECURE helpers for sensitive inputs (P08-02).
 *
 * Security invariants:
 * - Vault access requires native biometric authentication (`android.hardware.biometrics.BiometricPrompt`
 *   on API 28+) or OS device-credential confirmation (`KeyguardManager.createConfirmDeviceCredentialIntent`),
 *   keeping the project 100% offline-buildable without adding uncached external dependencies.
 * - `WindowManager.LayoutParams.FLAG_SECURE` is enabled while the vault or any secure form is visible,
 *   blocking screenshots and screen recordings, and cleanly restored on dispose.
 * - Secret values (passwords, OTPs, PINs) are never persisted in `rememberSaveable`, chat state,
 *   `Local`, memory, or logs. Cards store only brand + last4 + provider token reference (raw PANs rejected).
 * - Entry is hidden unless the server enables `NAJE_BOT_*` flags; missing endpoints show Arabic «قريباً».
 */

private fun bv(ar: String, en: String): String = Loc.pick(ar, en)

// ── Window FLAG_SECURE helper ────────────────────────────────────────────────

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Applies `WindowManager.LayoutParams.FLAG_SECURE` to both the current dialog/sheet window (if any)
 * and the hosting Activity window while [active] is true, restoring the prior state on dispose.
 * Uses reference counting per window so nested sheets/cards never prematurely strip FLAG_SECURE.
 */
object BotSecureWindowTracker {
    private val refCounts = java.util.WeakHashMap<Window, Int>()
    private val hadPriorFlag = java.util.WeakHashMap<Window, Boolean>()

    @Synchronized
    fun acquire(window: Window?) {
        if (window == null) return
        val cur = refCounts[window] ?: 0
        if (cur == 0) {
            val alreadySecure = (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
            hadPriorFlag[window] = alreadySecure
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        refCounts[window] = cur + 1
    }

    @Synchronized
    fun release(window: Window?) {
        if (window == null) return
        val cur = refCounts[window] ?: 0
        if (cur <= 1) {
            refCounts.remove(window)
            val keep = hadPriorFlag.remove(window) == true
            if (!keep) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        } else {
            refCounts[window] = cur - 1
        }
    }

    @Synchronized
    fun activeCount(window: Window?): Int = if (window == null) 0 else (refCounts[window] ?: 0)
}

@Composable
fun BotWindowSecureEffect(active: Boolean = true) {
    val ctx = LocalContext.current
    val view = LocalView.current
    DisposableEffect(active, view, ctx) {
        if (!active) return@DisposableEffect onDispose {}
        val activityWindow = ctx.findActivity()?.window
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val windows = listOfNotNull(activityWindow, dialogWindow).distinct()
        windows.forEach { BotSecureWindowTracker.acquire(it) }
        onDispose {
            windows.forEach { BotSecureWindowTracker.release(it) }
        }
    }
}

// ── Vault Item Models (P08-01) ───────────────────────────────────────────────

enum class BotVaultItemKind(val wire: String) {
    LOGIN("login"),
    CARD("card"),
    ADDRESS("address"),
    CONTACT("contact");

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        LOGIN -> Loc.pick("تسجيل دخول", "Login", en)
        CARD -> Loc.pick("بطاقة دفع", "Card", en)
        ADDRESS -> Loc.pick("عنوان", "Address", en)
        CONTACT -> Loc.pick("جهة اتصال", "Contact", en)
    }

    fun pluralLabel(en: Boolean = !Lang.rtl): String = when (this) {
        LOGIN -> Loc.pick("تسجيلات الدخول", "Logins", en)
        CARD -> Loc.pick("البطاقات", "Cards", en)
        ADDRESS -> Loc.pick("العناوين", "Addresses", en)
        CONTACT -> Loc.pick("جهات الاتصال", "Contacts", en)
    }

    fun icon(): ImageVector = when (this) {
        LOGIN -> Icons.Outlined.Key
        CARD -> Icons.Outlined.CreditCard
        ADDRESS -> Icons.Outlined.Home
        CONTACT -> Icons.Outlined.ContactPage
    }

    fun toneColor(): Color = when (this) {
        LOGIN -> W.live
        CARD -> W.emerald
        ADDRESS -> W.amber
        CONTACT -> Color(0xFF7C3AED)
    }

    companion object {
        fun fromWire(raw: String?): BotVaultItemKind = when (raw?.trim()?.lowercase()) {
            "login", "credential", "password", "account" -> LOGIN
            "card", "payment", "payment_card", "credit_card" -> CARD
            "address", "shipping", "billing_address" -> ADDRESS
            "contact", "person", "identity" -> CONTACT
            else -> LOGIN
        }
    }
}

enum class BotVaultFilter(val kind: BotVaultItemKind?) {
    ALL(null),
    LOGIN(BotVaultItemKind.LOGIN),
    CARD(BotVaultItemKind.CARD),
    ADDRESS(BotVaultItemKind.ADDRESS),
    CONTACT(BotVaultItemKind.CONTACT);

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        ALL -> Loc.pick("الكل", "All", en)
        else -> kind!!.pluralLabel(en)
    }

    fun matches(item: BotVaultItem): Boolean = kind == null || item.kind == kind
}

/**
 * D6 vault categories: Logins / Cards / Personal info. Personal info groups
 * the existing address + contact kinds; the wire kinds are unchanged, so old
 * items and payloads stay compatible.
 */
enum class BotVaultCategory(val kinds: Set<BotVaultItemKind>) {
    LOGINS(setOf(BotVaultItemKind.LOGIN)),
    CARDS(setOf(BotVaultItemKind.CARD)),
    PERSONAL_INFO(setOf(BotVaultItemKind.ADDRESS, BotVaultItemKind.CONTACT));

    fun label(en: Boolean = !Lang.rtl): String = when (this) {
        LOGINS -> Loc.pick("تسجيلات الدخول", "Logins", en)
        CARDS -> Loc.pick("البطاقات", "Cards", en)
        PERSONAL_INFO -> Loc.pick("معلومات شخصية", "Personal info", en)
    }

    fun matches(item: BotVaultItem): Boolean = item.kind in kinds

    companion object {
        fun of(kind: BotVaultItemKind): BotVaultCategory =
            entries.first { kind in it.kinds }
    }
}

/**
 * Vault item metadata returned by the server.
 * Note: Raw passwords and raw card numbers (PAN) are NEVER returned by the API or stored in this model.
 */
data class BotVaultItem(
    val id: String,
    val kind: BotVaultItemKind,
    val label: String = "",
    // Login metadata (password is write-only on the server)
    val site: String = "",
    val username: String = "",
    val hasPassword: Boolean = false,
    /** D6: an authenticator (TOTP) key is stored server-side; the raw key is never returned. */
    val hasAuthenticatorKey: Boolean = false,
    /** D6: website bindings this login may be filled on (hosts/domains only). */
    val websites: List<String> = emptyList(),
    // Card metadata (tokenized reference only — never raw PAN)
    val cardBrand: String = "",
    val cardLast4: String = "",
    val cardExpMonth: String = "",
    val cardExpYear: String = "",
    val tokenRefMasked: String = "",
    // Address metadata
    val addressLine: String = "",
    val city: String = "",
    val country: String = "",
    val postalCode: String = "",
    // Contact metadata
    val contactName: String = "",
    val contactEmail: String = "",
    val contactPhone: String = "",
    val updatedAt: Long = 0L,
    val lastUsedAt: Long = 0L,
) {
    fun title(en: Boolean = !Lang.rtl): String {
        val cleanLabel = sanitizeBotCopy(label)
        if (cleanLabel.isNotBlank()) return cleanLabel
        return when (kind) {
            BotVaultItemKind.LOGIN -> sanitizeBotCopy(site).ifBlank { Loc.pick("تسجيل دخول محفوظ", "Saved login", en) }
            BotVaultItemKind.CARD -> {
                val br = sanitizeBotCopy(cardBrand).ifBlank { Loc.pick("بطاقة", "Card", en) }
                if (cardLast4.isNotBlank()) "$br •••• $cardLast4" else br
            }
            BotVaultItemKind.ADDRESS -> sanitizeBotCopy(city).ifBlank { sanitizeBotCopy(addressLine) }.ifBlank { Loc.pick("عنوان محفوظ", "Saved address", en) }
            BotVaultItemKind.CONTACT -> sanitizeBotCopy(contactName).ifBlank { Loc.pick("جهة اتصال محفوظة", "Saved contact", en) }
        }
    }

    fun subtitle(en: Boolean = !Lang.rtl): String = when (kind) {
        BotVaultItemKind.LOGIN -> buildList {
            sanitizeBotCopy(username).takeIf { it.isNotBlank() }?.let { add(it) }
            sanitizeBotCopy(site).takeIf { it.isNotBlank() && it != title(en) }?.let { add(it) }
            if (hasPassword) add("••••••••")
            if (hasAuthenticatorKey) add(Loc.pick("مفتاح مصادقة", "Authenticator", en))
            websites.firstOrNull { it.isNotBlank() && it != site }?.let { add(it) }
        }.joinToString(" · ")
        BotVaultItemKind.CARD -> buildList {
            if (cardLast4.isNotBlank()) add("•••• $cardLast4")
            if (cardExpMonth.isNotBlank() && cardExpYear.isNotBlank()) add("$cardExpMonth/$cardExpYear")
            if (tokenRefMasked.isNotBlank()) add(Loc.pick("مرجع مشفّر", "Tokenized", en))
        }.joinToString(" · ")
        BotVaultItemKind.ADDRESS -> listOf(addressLine, city, country, postalCode)
            .map { sanitizeBotCopy(it) }
            .filter { it.isNotBlank() }
            .joinToString("، ")
        BotVaultItemKind.CONTACT -> listOf(contactEmail, contactPhone)
            .map { sanitizeBotCopy(it) }
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }
}

/**
 * Ephemeral create-item payload. `toString()` intentionally redacts secrets so it can never leak into logs.
 */
data class BotVaultItemDraft(
    val kind: BotVaultItemKind = BotVaultItemKind.LOGIN,
    val label: String = "",
    val site: String = "",
    val username: String = "",
    val password: String = "",
    /** D6: write-only authenticator (TOTP) key; redacted from toString like the password. */
    val authenticatorKey: String = "",
    /** D6: website binding list for logins (hosts/domains the login belongs to). */
    val websites: List<String> = emptyList(),
    val cardBrand: String = "",
    val cardLast4: String = "",
    val cardExpMonth: String = "",
    val cardExpYear: String = "",
    val tokenRef: String = "",
    val addressLine: String = "",
    val city: String = "",
    val country: String = "",
    val postalCode: String = "",
    val contactName: String = "",
    val contactEmail: String = "",
    val contactPhone: String = "",
) {
    override fun toString(): String =
        "BotVaultItemDraft(kind=$kind, label=$label, site=$site, hasPassword=${password.isNotEmpty()}, hasAuthenticatorKey=${authenticatorKey.isNotEmpty()}, websites=${websites.size}, cardLast4=$cardLast4)"

    fun toMaskedFallbackItem(id: String): BotVaultItem = BotVaultItem(
        id = id,
        kind = kind,
        label = sanitizeBotCopy(label),
        site = sanitizeBotCopy(site),
        username = sanitizeBotCopy(username),
        hasPassword = password.isNotEmpty(),
        hasAuthenticatorKey = authenticatorKey.isNotBlank(),
        websites = normalizeVaultWebsites(websites, site),
        cardBrand = sanitizeBotCopy(cardBrand),
        cardLast4 = cardLast4.filter { it.isDigit() }.takeLast(4),
        cardExpMonth = cardExpMonth.trim(),
        cardExpYear = cardExpYear.trim(),
        tokenRefMasked = if (tokenRef.isNotBlank()) "tok_••••" else "",
        addressLine = sanitizeBotCopy(addressLine),
        city = sanitizeBotCopy(city),
        country = sanitizeBotCopy(country),
        postalCode = sanitizeBotCopy(postalCode),
        contactName = sanitizeBotCopy(contactName),
        contactEmail = sanitizeBotCopy(contactEmail),
        contactPhone = sanitizeBotCopy(contactPhone),
        updatedAt = System.currentTimeMillis(),
    )
}

data class BotVaultValidation(
    val valid: Boolean,
    val errorsAr: List<String> = emptyList(),
    val errorsEn: List<String> = emptyList(),
)

private val RAW_PAN_REGEX = Regex("""(?<!\d)(?:\d[\s-]?){13,19}(?!\d)""")

/** Detects raw 13–19 digit payment card numbers (PAN) so we never store raw PANs (P08-01 / bot-s13 item 4). */
fun containsRawCardPan(text: String): Boolean {
    if (text.isBlank()) return false
    return RAW_PAN_REGEX.findAll(text).any { match ->
        val digits = match.value.filter { it.isDigit() }
        digits.length in 13..19 && luhnCheck(digits)
    }
}

private fun luhnCheck(digits: String): Boolean {
    var sum = 0
    var alt = false
    for (i in digits.length - 1 downTo 0) {
        var n = digits[i] - '0'
        if (alt) {
            n *= 2
            if (n > 9) n -= 9
        }
        sum += n
        alt = !alt
    }
    return sum % 10 == 0
}

/**
 * D6: normalizes a website binding list — trims, strips scheme/path, drops
 * blanks and duplicates, and always includes the primary [site] first so old
 * single-site logins keep working unchanged.
 */
fun normalizeVaultWebsites(websites: List<String>, site: String = ""): List<String> {
    fun host(raw: String): String = raw.trim()
        .removePrefix("https://").removePrefix("http://")
        .substringBefore('/').substringBefore('?').trim().lowercase()
    val out = mutableListOf<String>()
    for (candidate in listOf(site) + websites) {
        val h = host(candidate)
        if (h.isNotEmpty() && h !in out) out += h
    }
    return out
}

/** Parses the editor's one-per-line / comma-separated website bindings. */
fun parseVaultWebsitesInput(raw: String): List<String> =
    normalizeVaultWebsites(raw.split(',', '\n', ';'))

/**
 * Authenticator keys are base32 secrets (often shown grouped with spaces).
 * Optional field: blank is fine; anything present must look like base32.
 */
fun isValidAuthenticatorKey(raw: String): Boolean {
    val clean = raw.replace(" ", "").replace("-", "").trim().uppercase()
    if (clean.isEmpty()) return true
    return clean.length in 16..128 && clean.all { it in 'A'..'Z' || it in '2'..'7' || it == '=' }
}

fun validateBotVaultDraft(draft: BotVaultItemDraft): BotVaultValidation {
    val errAr = mutableListOf<String>()
    val errEn = mutableListOf<String>()

    // Global guard: never allow raw PANs in any card/token/label field.
    val panCheckFields = listOf(draft.label, draft.cardLast4, draft.tokenRef, draft.cardBrand, draft.addressLine, draft.site) + draft.websites
    if (panCheckFields.any { containsRawCardPan(it) }) {
        errAr += "لا يُسمح بحفظ رقم البطاقة الكامل. أدخل آخر ٤ أرقام والمرجع المشفّر فقط."
        errEn += "Full card numbers are not allowed. Enter last 4 digits and token reference only."
    }

    when (draft.kind) {
        BotVaultItemKind.LOGIN -> {
            if (draft.site.trim().isEmpty()) {
                errAr += "اكتب اسم الموقع أو الرابط."
                errEn += "Enter the website or domain."
            }
            if (draft.username.trim().isEmpty()) {
                errAr += "اكتب اسم المستخدم أو البريد."
                errEn += "Enter the username or email."
            }
            if (draft.password.isEmpty()) {
                errAr += "اكتب كلمة المرور."
                errEn += "Enter the password."
            }
            if (!isValidAuthenticatorKey(draft.authenticatorKey)) {
                errAr += "مفتاح المصادقة غير صالح. الصقه كما هو من إعدادات التحقق بخطوتين."
                errEn += "That authenticator key looks invalid. Paste it as shown in two-step settings."
            }
            if (normalizeVaultWebsites(draft.websites, draft.site).any { it.contains(' ') || !it.contains('.') }) {
                errAr += "راجع قائمة المواقع المرتبطة: اكتب نطاقاً واحداً في كل سطر."
                errEn += "Check the website bindings: one domain per line."
            }
        }
        BotVaultItemKind.CARD -> {
            val digits = draft.cardLast4.filter { it.isDigit() }
            if (digits.length != 4 || draft.cardLast4.trim().length > 4) {
                errAr += "أدخل آخر ٤ أرقام فقط من البطاقة."
                errEn += "Enter exactly the last 4 digits of the card."
            }
            if (draft.cardBrand.trim().isEmpty()) {
                errAr += "اختر نوع البطاقة (مثل Visa أو Mastercard)."
                errEn += "Select the card brand (e.g., Visa or Mastercard)."
            }
            if (draft.tokenRef.trim().isEmpty()) {
                errAr += "أدخل مرجع البطاقة المشفّر من مزوّد الدفع."
                errEn += "Enter the payment provider token reference."
            }
        }
        BotVaultItemKind.ADDRESS -> {
            if (draft.addressLine.trim().isEmpty() && draft.city.trim().isEmpty()) {
                errAr += "اكتب تفاصيل العنوان والمدينة."
                errEn += "Enter the street address and city."
            }
        }
        BotVaultItemKind.CONTACT -> {
            if (draft.contactName.trim().isEmpty()) {
                errAr += "اكتب اسم جهة الاتصال."
                errEn += "Enter the contact name."
            }
            if (draft.contactEmail.trim().isEmpty() && draft.contactPhone.trim().isEmpty()) {
                errAr += "أدخل بريداً إلكترونياً أو رقم هاتف واحد على الأقل."
                errEn += "Enter at least an email or phone number."
            }
        }
    }

    return BotVaultValidation(valid = errAr.isEmpty(), errorsAr = errAr, errorsEn = errEn)
}

fun buildBotVaultDraftPayload(draft: BotVaultItemDraft): JSONObject {
    val body = JSONObject().put("kind", draft.kind.wire)
    if (draft.label.isNotBlank()) body.put("label", draft.label.trim())
    when (draft.kind) {
        BotVaultItemKind.LOGIN -> {
            body.put("site", draft.site.trim())
            body.put("username", draft.username.trim())
            body.put("password", draft.password)
            if (draft.authenticatorKey.isNotBlank()) {
                body.put("authenticatorKey", draft.authenticatorKey.replace(" ", "").trim())
            }
            val bindings = normalizeVaultWebsites(draft.websites, draft.site)
            if (bindings.isNotEmpty()) body.put("websites", JSONArray(bindings))
        }
        BotVaultItemKind.CARD -> {
            body.put("brand", draft.cardBrand.trim())
            body.put("last4", draft.cardLast4.filter { it.isDigit() }.takeLast(4))
            if (draft.cardExpMonth.isNotBlank()) body.put("expMonth", draft.cardExpMonth.trim())
            if (draft.cardExpYear.isNotBlank()) body.put("expYear", draft.cardExpYear.trim())
            body.put("tokenRef", draft.tokenRef.trim())
        }
        BotVaultItemKind.ADDRESS -> {
            body.put("line1", draft.addressLine.trim())
            if (draft.city.isNotBlank()) body.put("city", draft.city.trim())
            if (draft.country.isNotBlank()) body.put("country", draft.country.trim())
            if (draft.postalCode.isNotBlank()) body.put("postalCode", draft.postalCode.trim())
        }
        BotVaultItemKind.CONTACT -> {
            body.put("name", draft.contactName.trim())
            if (draft.contactEmail.isNotBlank()) body.put("email", draft.contactEmail.trim())
            if (draft.contactPhone.isNotBlank()) body.put("phone", draft.contactPhone.trim())
        }
    }
    return body
}

// ── Vault Parsing & Filtering ────────────────────────────────────────────────

private fun JSONObject.vStr(vararg keys: String): String {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = optString(k).trim()
        if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
    }
    return ""
}

/** Website bindings from websites[]/siteBindings[] (strings or {host|domain|url}), plus the primary site. */
fun parseVaultWebsites(json: JSONObject, meta: JSONObject = json): List<String> {
    val out = mutableListOf<String>()
    for (src in listOf(json, meta)) {
        for (key in listOf("websites", "siteBindings", "site_bindings", "domains")) {
            val arr = src.optJSONArray(key) ?: continue
            for (i in 0 until arr.length()) {
                val entry = arr.opt(i)
                val raw = when (entry) {
                    is String -> entry
                    is JSONObject -> entry.vStr("host", "domain", "url", "site")
                    else -> ""
                }
                if (raw.isNotBlank()) out += raw
            }
        }
    }
    val site = json.vStr("site", "domain", "url").ifBlank { meta.vStr("site", "domain", "url") }
    return normalizeVaultWebsites(out, site)
}

fun parseBotVaultItem(json: JSONObject): BotVaultItem? {
    val id = json.vStr("id", "itemId", "_id")
    if (id.isEmpty()) return null
    val meta = json.optJSONObject("meta") ?: json.optJSONObject("data") ?: json
    val kind = BotVaultItemKind.fromWire(json.vStr("kind", "type", "category").ifBlank { meta.vStr("kind", "type") })
    val rawLast4 = json.vStr("last4", "cardLast4").ifBlank { meta.vStr("last4", "cardLast4") }
        .filter { it.isDigit() }.takeLast(4)
    val rawToken = json.vStr("tokenRef", "token_ref", "tokenRefMasked").ifBlank { meta.vStr("tokenRef", "token_ref") }
    return BotVaultItem(
        id = id,
        kind = kind,
        label = sanitizeBotCopy(json.vStr("label", "title", "name")),
        site = sanitizeBotCopy(json.vStr("site", "domain", "url").ifBlank { meta.vStr("site", "domain", "url") }),
        username = sanitizeBotCopy(json.vStr("username", "login", "account").ifBlank { meta.vStr("username", "login") }),
        hasPassword = json.optBoolean("hasPassword", json.optBoolean("hasSecret", kind == BotVaultItemKind.LOGIN)),
        // Presence only: a raw authenticator key must never land in the model.
        hasAuthenticatorKey = json.optBoolean(
            "hasAuthenticatorKey",
            json.optBoolean("has_authenticator_key", meta.vStr("authenticatorKey", "authenticator_key", "totpKey").isNotBlank() || json.vStr("authenticatorKey", "authenticator_key", "totpKey").isNotBlank()),
        ),
        websites = parseVaultWebsites(json, meta),
        cardBrand = sanitizeBotCopy(json.vStr("brand", "cardBrand").ifBlank { meta.vStr("brand", "cardBrand") }),
        cardLast4 = rawLast4,
        cardExpMonth = json.vStr("expMonth", "exp_month").ifBlank { meta.vStr("expMonth", "exp_month") },
        cardExpYear = json.vStr("expYear", "exp_year").ifBlank { meta.vStr("expYear", "exp_year") },
        tokenRefMasked = if (rawToken.isNotBlank()) "tok_••••${rawToken.takeLast(4)}" else "",
        addressLine = sanitizeBotCopy(json.vStr("line1", "address", "street").ifBlank { meta.vStr("line1", "address", "street") }),
        city = sanitizeBotCopy(json.vStr("city").ifBlank { meta.vStr("city") }),
        country = sanitizeBotCopy(json.vStr("country").ifBlank { meta.vStr("country") }),
        postalCode = sanitizeBotCopy(json.vStr("postalCode", "postal_code", "zip").ifBlank { meta.vStr("postalCode", "zip") }),
        contactName = sanitizeBotCopy(json.vStr("contactName", "fullName", "name").ifBlank { meta.vStr("name", "fullName") }),
        contactEmail = sanitizeBotCopy(json.vStr("email", "contactEmail").ifBlank { meta.vStr("email") }),
        contactPhone = sanitizeBotCopy(json.vStr("phone", "contactPhone").ifBlank { meta.vStr("phone") }),
        updatedAt = json.optLong("updatedAt", json.optLong("updated_at", json.optLong("createdAt", 0L))),
        lastUsedAt = json.optLong("lastUsedAt", json.optLong("last_used_at", 0L)),
    )
}

fun parseBotVaultItemList(json: JSONObject): List<BotVaultItem> {
    val arr: JSONArray = json.optJSONArray("items")
        ?: json.optJSONArray("vault")
        ?: json.optJSONArray("data")
        ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { parseBotVaultItem(it) }?.let { add(it) }
        }
    }
}

fun filterBotVaultItems(
    items: List<BotVaultItem>,
    filter: BotVaultFilter,
    query: String,
): List<BotVaultItem> {
    val q = query.trim().lowercase()
    return items.filter { item ->
        if (!filter.matches(item)) return@filter false
        if (q.isEmpty()) return@filter true
        val haystack = listOf(
            item.label,
            item.site,
            item.websites.joinToString(" "),
            item.username,
            item.cardBrand,
            item.cardLast4,
            item.addressLine,
            item.city,
            item.country,
            item.contactName,
            item.contactEmail,
            item.contactPhone,
            item.kind.label(false),
            item.kind.label(true),
        ).joinToString(" ").lowercase()
        q in haystack
    }.sortedByDescending { maxOf(it.updatedAt, it.lastUsedAt) }
}

/** D6: category + search filtering for the restyled vault list. */
fun filterBotVaultItemsByCategory(
    items: List<BotVaultItem>,
    category: BotVaultCategory?,
    query: String,
): List<BotVaultItem> {
    val inCategory = if (category == null) items else items.filter { category.matches(it) }
    return filterBotVaultItems(inCategory, BotVaultFilter.ALL, query)
}

fun countBotVaultItemsByCategory(items: List<BotVaultItem>): Map<BotVaultCategory, Int> =
    BotVaultCategory.entries.associateWith { c -> items.count { c.matches(it) } }

fun countBotVaultItemsByFilter(items: List<BotVaultItem>): Map<BotVaultFilter, Int> =
    BotVaultFilter.entries.associateWith { f -> items.count { f.matches(it) } }

fun sampleBotVaultItems(): List<BotVaultItem> {
    val now = System.currentTimeMillis()
    return listOf(
        BotVaultItem(
            id = "vt_demo_login",
            kind = BotVaultItemKind.LOGIN,
            label = "بوابة الفواتير",
            site = "billing.example.com",
            username = "finance@example.com",
            hasPassword = true,
            hasAuthenticatorKey = true,
            websites = listOf("billing.example.com", "example.com"),
            updatedAt = now - 3_600_000L,
        ),
        BotVaultItem(
            id = "vt_demo_card",
            kind = BotVaultItemKind.CARD,
            label = "بطاقة العمل",
            cardBrand = "Visa",
            cardLast4 = "4242",
            cardExpMonth = "09",
            cardExpYear = "28",
            tokenRefMasked = "tok_••••9a1c",
            updatedAt = now - 86_400_000L,
        ),
        BotVaultItem(
            id = "vt_demo_addr",
            kind = BotVaultItemKind.ADDRESS,
            label = "عنوان المكتب",
            addressLine = "شارع عين سارة، مبنى ١٤",
            city = "الخليل",
            country = "فلسطين",
            updatedAt = now - 2 * 86_400_000L,
        ),
        BotVaultItem(
            id = "vt_demo_contact",
            kind = BotVaultItemKind.CONTACT,
            label = "المحاسب",
            contactName = "طارق منصور",
            contactEmail = "tariq@example.com",
            contactPhone = "+970590000000",
            updatedAt = now - 3 * 86_400_000L,
        ),
    )
}

// ── BiometricPrompt + Device-Credential Fallback (Offline-buildable) ─────────

enum class BotVaultAuthMethod {
    BIOMETRIC_PROMPT,
    DEVICE_CREDENTIAL_INTENT,
    UNAVAILABLE_NO_LOCK,
}

sealed class BotVaultAuthResult {
    data object Unlocked : BotVaultAuthResult()
    data object Cancelled : BotVaultAuthResult()
    data class Error(val messageAr: String, val messageEn: String) : BotVaultAuthResult()
}

/**
 * Determines which native authentication path is available without requiring external
 * uncached `androidx.biometric` artifacts.
 */
fun resolveVaultAuthMethod(context: Context): BotVaultAuthMethod {
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val deviceSecure = runCatching { km?.isDeviceSecure == true }.getOrDefault(false)
    if (!deviceSecure) return BotVaultAuthMethod.UNAVAILABLE_NO_LOCK
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        BotVaultAuthMethod.BIOMETRIC_PROMPT
    } else {
        BotVaultAuthMethod.DEVICE_CREDENTIAL_INTENT
    }
}

@Suppress("DEPRECATION")
private fun createDeviceCredentialIntent(
    context: Context,
    title: String,
    subtitle: String,
): Intent? {
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return null
    return runCatching { km.createConfirmDeviceCredentialIntent(title, subtitle) }.getOrNull()
}

/**
 * Invokes Android's native [BiometricPrompt] (API 28+) with automatic fallback to
 * [KeyguardManager.createConfirmDeviceCredentialIntent] when biometric hardware is absent/unenrolled
 * or on API 26–27.
 */
@Composable
fun rememberBotVaultAuthenticator(
    onResult: (BotVaultAuthResult) -> Unit,
): () -> Unit {
    val ctx = LocalContext.current
    val latestOnResult by rememberUpdatedState(onResult)

    val credentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            latestOnResult(BotVaultAuthResult.Unlocked)
        } else {
            latestOnResult(BotVaultAuthResult.Cancelled)
        }
    }

    fun launchDeviceCredentialFallback(title: String, subtitle: String) {
        val intent = createDeviceCredentialIntent(ctx, title, subtitle)
        if (intent != null) {
            runCatching { credentialLauncher.launch(intent) }
                .onFailure {
                    latestOnResult(
                        BotVaultAuthResult.Error(
                            messageAr = "تعذّر فتح شاشة تأكيد القفل على جهازك.",
                            messageEn = Loc.en("Could not open device lock confirmation."),
                        ),
                    )
                }
        } else {
            latestOnResult(
                BotVaultAuthResult.Error(
                    messageAr = "فعّل قفل الشاشة أو البصمة في إعدادات الجهاز أولاً لفتح الخزنة.",
                    messageEn = Loc.en("Enable a screen lock or biometric lock in device settings first."),
                ),
            )
        }
    }

    return remember(ctx, credentialLauncher) {
        {
            val title = Loc.pick("افتح خزنة ناجي", "Unlock Naje Vault")
            val subtitle = Loc.pick("أكّد هويتك بالبصمة أو رمز القفل للوصول إلى الخزنة", "Confirm your identity to view saved vault items")

            when (resolveVaultAuthMethod(ctx)) {
                BotVaultAuthMethod.UNAVAILABLE_NO_LOCK -> {
                    latestOnResult(
                        BotVaultAuthResult.Error(
                            messageAr = "فعّل قفل الشاشة أو البصمة في إعدادات الجهاز أولاً لفتح الخزنة.",
                            messageEn = Loc.en("Enable a screen lock or biometric lock in device settings first."),
                        ),
                    )
                }
                BotVaultAuthMethod.DEVICE_CREDENTIAL_INTENT -> {
                    launchDeviceCredentialFallback(title, subtitle)
                }
                BotVaultAuthMethod.BIOMETRIC_PROMPT -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val executor = ContextCompat.getMainExecutor(ctx)
                        val cancelSignal = CancellationSignal()
                        val callback = object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                                latestOnResult(BotVaultAuthResult.Unlocked)
                            }

                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                                val fallbackCodes = setOf(
                                    BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS,
                                    BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT,
                                    BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE,
                                    BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL,
                                )
                                when {
                                    errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> {
                                        latestOnResult(BotVaultAuthResult.Cancelled)
                                    }
                                    errorCode in fallbackCodes -> {
                                        launchDeviceCredentialFallback(title, subtitle)
                                    }
                                    else -> {
                                        val msg = errString?.toString().orEmpty()
                                        latestOnResult(
                                            BotVaultAuthResult.Error(
                                                messageAr = if (msg.isNotBlank()) sanitizeBotCopy(msg) else "تعذّر التحقق بالبصمة. جرّب مرة ثانية.",
                                                messageEn = if (msg.isNotBlank()) sanitizeBotCopy(msg) else Loc.en("Biometric verification failed. Please try again."),
                                            ),
                                        )
                                    }
                                }
                            }
                        }

                        runCatching {
                            val builder = BiometricPrompt.Builder(ctx)
                                .setTitle(title)
                                .setSubtitle(subtitle)
                            when {
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                                    builder.setAllowedAuthenticators(
                                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                            BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                                    )
                                }
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                                    @Suppress("DEPRECATION")
                                    builder.setDeviceCredentialAllowed(true)
                                }
                                else -> {
                                    builder.setNegativeButton(
                                        Loc.pick("استخدام رمز القفل", "Use device PIN"),
                                        executor,
                                    ) { _, _ ->
                                        launchDeviceCredentialFallback(title, subtitle)
                                    }
                                }
                            }
                            builder.build().authenticate(cancelSignal, executor, callback)
                        }.onFailure {
                            launchDeviceCredentialFallback(title, subtitle)
                        }
                    } else {
                        launchDeviceCredentialFallback(title, subtitle)
                    }
                }
            }
        }
    }
}

// ── Entry Banner ─────────────────────────────────────────────────────────────

@Composable
fun BotVaultEntryBanner(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 4.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("bot_vault_entry_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(W.zinc100),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.EnhancedEncryption, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bv("خزنة ناجي", "Naje Vault"),
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = bv("تسجيلات الدخول والبطاقات المشفّرة محمية بالبصمة", "Encrypted logins & cards behind biometric lock"),
                color = W.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (!Lang.rtl) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft,
            contentDescription = null,
            tint = W.muted,
            modifier = Modifier.size(18.dp),
        )
    }
}

// ── Lock Gate UI ─────────────────────────────────────────────────────────────

@Composable
fun BotVaultLockGate(
    errorText: String?,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 20.dp, lift = 8.dp)
            .padding(horizontal = 20.dp, vertical = 26.dp)
            .testTag("bot_vault_lock_gate"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.12f))
                .border(1.dp, W.emerald.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = W.emerald, modifier = Modifier.size(28.dp))
        }
        Text(
            text = bv("خزنة ناجي مقفلة", "Naje Vault is locked"),
            color = Ink,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = bv(
                "بياناتك مشفّرة بمفتاح خاص بحسابك. المساعد بيعبّي الحقول بالنيابة عنك بدون ما يشوف كلمات السر أو أرقام البطاقات.",
                "Your secrets are encrypted with a per-account key. The assistant fills fields without ever seeing raw passwords or card numbers.",
            ),
            color = W.muted,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(W.emerald.copy(alpha = if (IsDark) 0.15f else 0.08f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Outlined.Shield, contentDescription = null, tint = W.emerald, modifier = Modifier.size(13.dp))
            Text(
                text = bv("حماية لقطات الشاشة مفعّلة", "Screen capture blocked"),
                color = W.emerald,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                color = W.rose,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("bot_vault_auth_error"),
            )
        }
        Button(
            onClick = onUnlock,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("bot_vault_unlock_btn"),
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
        ) {
            Icon(Icons.Outlined.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = bv("فتح بالبصمة أو رمز القفل", "Unlock with biometric or PIN"),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

// ── Top-level Vault Screen Sheet (P08-01) ────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotVaultScreenSheet(
    preview: Boolean = false,
    onDismiss: () -> Unit,
) {
    // Block screenshots & recordings while the Vault sheet is mounted.
    BotWindowSecureEffect(active = true)

    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var unlocked by remember { mutableStateOf(preview) }
    var authError by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf(if (preview) sampleBotVaultItems() else emptyList()) }
    var filter by remember { mutableStateOf(BotVaultFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var comingSoon by remember { mutableStateOf(false) }
    var comingSoonMsg by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bannerError by remember { mutableStateOf<BotArabicError?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    // D6: detail → edit flow. editingItem != null means the editor updates it.
    var editingItem by remember { mutableStateOf<BotVaultItem?>(null) }
    var detailItem by remember { mutableStateOf<BotVaultItem?>(null) }
    var editorBusy by remember { mutableStateOf(false) }
    var editorError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<BotVaultItem?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var importMsg by remember { mutableStateOf<String?>(null) }
    fun loadVault() {
        if (preview) return
        scope.launch {
            loading = true
            bannerError = null
            when (val res = BotApi.listVaultItems()) {
                is BotApiResult.Success -> {
                    comingSoon = false
                    items = res.data
                }
                is BotApiResult.ComingSoon -> {
                    comingSoon = true
                    comingSoonMsg = res.messageAr to res.messageEn
                }
                is BotApiResult.Error -> bannerError = res.error
            }
            loading = false
        }
    }

    val importCtx = androidx.compose.ui.platform.LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = runCatching {
                importCtx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            }.getOrDefault("")
            val drafts = parseVaultCsv(text)
            if (drafts.isEmpty()) {
                importMsg = bv("ما لقينا تسجيلات دخول بالملف.", "No logins found in that file.")
                return@launch
            }
            var ok = 0
            for ((index, draft) in drafts.withIndex()) {
                if (preview) {
                    // Preview is local-only, but the import must still show up.
                    items = listOf(draft.toMaskedFallbackItem("vt_preview_import_${System.currentTimeMillis()}_$index")) + items
                    ok++
                    continue
                }
                if (BotApi.createVaultItem(draft) is BotApiResult.Success) ok++
            }
            importMsg = bv("استوردنا $ok من ${drafts.size} تسجيل دخول.", "Imported $ok of ${drafts.size} logins.")
            if (!preview && ok > 0) loadVault()
        }
    }

    // Auto-lock the vault if the app moves to the background.
    DisposableEffect(lifecycleOwner, preview) {
        if (preview) return@DisposableEffect onDispose {}
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                unlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val authenticate = rememberBotVaultAuthenticator { result ->
        when (result) {
            is BotVaultAuthResult.Unlocked -> {
                authError = null
                unlocked = true
                loadVault()
            }
            is BotVaultAuthResult.Cancelled -> {
                authError = null
            }
            is BotVaultAuthResult.Error -> {
                authError = Loc.pick(result.messageAr, result.messageEn)
            }
        }
    }

    // Prompt immediately on first open (outside preview mode).
    LaunchedEffect(preview) {
        if (!preview && !unlocked) {
            authenticate()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bv("خزنة ناجي", "Naje Vault"),
                        color = Ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = bv("حفظ مشفّر · المساعد لا يرى القيم السرية", "Encrypted storage · Assistant never reads raw secrets"),
                        color = W.muted,
                        fontSize = 12.sp,
                    )
                }
                if (unlocked) {
                    IconButton(onClick = { editorError = null; editingItem = null; editorOpen = true }, modifier = Modifier.floatingCircle().testTag("bot_vault_add_btn")) {
                        Icon(Icons.Outlined.Add, contentDescription = bv("إضافة عنصر", "Add item"), tint = Ink)
                    }
                    IconButton(onClick = { importLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain")) }, modifier = Modifier.floatingCircle().testTag("bot_vault_import_btn")) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = bv("استيراد CSV", "Import CSV"), tint = Ink)
                    }
                    IconButton(onClick = { loadVault() }, enabled = !loading && !preview, modifier = Modifier.floatingCircle()) {
                        Icon(Icons.Outlined.Refresh, contentDescription = bv("تحديث", "Refresh"), tint = Ink)
                    }
                    IconButton(onClick = { unlocked = false }, modifier = Modifier.floatingCircle()) {
                        Icon(Icons.Outlined.Lock, contentDescription = bv("قفل الخزنة", "Lock vault"), tint = W.muted)
                    }
                }
            }

            if (!unlocked) {
                BotVaultLockGate(
                    errorText = authError,
                    onUnlock = {
                        if (preview) {
                            unlocked = true
                        } else {
                            authenticate()
                        }
                    },
                )
            } else {
                importMsg?.let { Text(it, color = W.muted, fontSize = 12.sp) }
                BotVaultContent(
                    items = items,
                    filter = filter,
                    query = query,
                    loading = loading,
                    comingSoon = comingSoon,
                    comingSoonMsg = comingSoonMsg,
                    bannerError = bannerError,
                    busyIds = busyIds,
                    onFilterChange = { filter = it },
                    onQueryChange = { query = it },
                    onAddClick = { editorError = null; editingItem = null; editorOpen = true },
                    onDeleteClick = { confirmDelete = it },
                    onItemClick = { detailItem = it },
                )
            }
        }
    }

    if (editorOpen && unlocked) {
        BotVaultItemEditorSheet(
            busy = editorBusy,
            errorText = editorError,
            initial = editingItem,
            onDismiss = { if (!editorBusy) { editorOpen = false; editingItem = null } },
            onSave = { draft ->
                val v = validateBotVaultDraft(draft)
                if (!v.valid) {
                    editorError = Loc.pick(v.errorsAr.firstOrNull() ?: "", v.errorsEn.firstOrNull() ?: "").ifBlank { null }
                    return@BotVaultItemEditorSheet
                }
                if (preview) {
                    val saved = draft.toMaskedFallbackItem(
                        editingItem?.id ?: "vt_preview_${System.currentTimeMillis()}",
                    )
                    items = listOf(saved) + items.filterNot { it.id == saved.id }
                    editorOpen = false
                    editingItem = null
                    return@BotVaultItemEditorSheet
                }
                editorBusy = true
                editorError = null
                val editingId = editingItem?.id
                scope.launch {
                    val result = if (editingId != null) {
                        BotApi.updateVaultItem(editingId, draft)
                    } else {
                        BotApi.createVaultItem(draft)
                    }
                    when (val res = result) {
                        is BotApiResult.Success -> {
                            comingSoon = false
                            items = listOf(res.data) + items.filterNot { it.id == res.data.id }
                            editorOpen = false
                            editingItem = null
                        }
                        is BotApiResult.ComingSoon -> {
                            comingSoon = true
                            comingSoonMsg = res.messageAr to res.messageEn
                            editorOpen = false
                            editingItem = null
                        }
                        is BotApiResult.Error -> {
                            editorError = res.error.message(!Lang.rtl)
                        }
                    }
                    editorBusy = false
                }
            },
        )
    }

    detailItem?.let { item ->
        BotVaultItemDetailSheet(
            item = item,
            onDismiss = { detailItem = null },
            onEdit = {
                detailItem = null
                editorError = null
                editingItem = item
                editorOpen = true
            },
            onDelete = {
                detailItem = null
                confirmDelete = item
            },
        )
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(bv("حذف من الخزنة؟", "Delete from Vault?")) },
            text = { Text(bv("رح ينحذف «${target.title(false)}» نهائياً من خزنتك المشفّرة.", "«${target.title(true)}» will be permanently deleted from your encrypted vault.")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        confirmDelete = null
                        if (preview) {
                            items = items.filterNot { it.id == id }
                            return@TextButton
                        }
                        busyIds = busyIds + id
                        scope.launch {
                            when (val res = BotApi.deleteVaultItem(id)) {
                                is BotApiResult.Success -> items = items.filterNot { it.id == id }
                                is BotApiResult.ComingSoon -> {
                                    comingSoon = true
                                    comingSoonMsg = res.messageAr to res.messageEn
                                }
                                is BotApiResult.Error -> bannerError = res.error
                            }
                            busyIds = busyIds - id
                        }
                    },
                ) {
                    Text(bv("حذف", "Delete"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) {
                    Text(bv("إلغاء", "Cancel"), color = Ink)
                }
            },
        )
    }
}

// ── Pure Compose-Testable Vault Content ──────────────────────────────────────

@Composable
fun BotVaultContent(
    items: List<BotVaultItem>,
    filter: BotVaultFilter,
    query: String,
    loading: Boolean,
    comingSoon: Boolean,
    comingSoonMsg: Pair<String, String>?,
    bannerError: BotArabicError?,
    busyIds: Set<String>,
    onFilterChange: (BotVaultFilter) -> Unit,
    onQueryChange: (String) -> Unit,
    onAddClick: () -> Unit,
    onDeleteClick: (BotVaultItem) -> Unit,
    modifier: Modifier = Modifier,
    onItemClick: (BotVaultItem) -> Unit = {},
) {
    // D6 categories (Logins / Cards / Personal info); null = all. The legacy
    // kind filter still applies underneath for existing callers/tests.
    var category by remember { mutableStateOf<BotVaultCategory?>(null) }
    val categoryCounts = remember(items) { countBotVaultItemsByCategory(items) }
    val filtered = remember(items, filter, category, query) {
        filterBotVaultItems(filterBotVaultItemsByCategory(items, category, query), filter, "")
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Security banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(W.emerald.copy(alpha = if (IsDark) 0.14f else 0.08f))
                .border(1.dp, W.emerald.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = W.emerald, modifier = Modifier.size(16.dp))
            Text(
                text = bv(
                    "محمية ضد لقطات الشاشة · البطاقات تُحفظ كمرجع مشفّر بدون رقم كامل",
                    "Screen capture blocked · Cards are stored as token references only",
                ),
                color = Ink,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
        }

        if (loading && items.isEmpty() && !comingSoon) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = W.zinc100)
        }

        if (!comingSoon) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().testTag("bot_vault_search"),
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = W.muted, modifier = Modifier.size(18.dp)) },
                placeholder = { Text(bv("ابحث بالموقع أو الاسم…", "Search site or label…"), color = W.muted, fontSize = 13.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                    disabledContainerColor = W.groupedCard,
                    focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BotFilterPill(
                    label = "${bv("الكل", "All")} (${items.size})",
                    selected = category == null,
                    accent = W.ink,
                    onClick = { category = null; onFilterChange(BotVaultFilter.ALL) },
                )
                BotVaultCategory.entries.forEach { c ->
                    BotFilterPill(
                        label = "${c.label(!Lang.rtl)} (${categoryCounts[c] ?: 0})",
                        selected = category == c,
                        accent = W.ink,
                        onClick = { category = c },
                    )
                }
            }
        }

        bannerError?.let { err ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(W.rose.copy(alpha = if (IsDark) 0.15f else 0.08f))
                    .border(1.dp, W.rose.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = W.rose, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(err.message(!Lang.rtl), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(err.nextStep(!Lang.rtl), color = W.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }

        when {
            comingSoon -> {
                BotComingSoonCard(
                    messageAr = comingSoonMsg?.first ?: "خزنة ناجي قريباً على حسابك.",
                    messageEn = comingSoonMsg?.second ?: Loc.en("Naje Vault is coming soon to your account."),
                )
            }
            !loading && filtered.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .najeGlass(radius = 18.dp, lift = 6.dp)
                        .padding(20.dp)
                        .testTag("bot_vault_empty"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.EnhancedEncryption, contentDescription = null, tint = W.muted, modifier = Modifier.size(28.dp))
                    Text(
                        text = if (items.isEmpty()) bv("خزنتك فاضية حالياً", "Your vault is empty")
                        else bv("لا توجد عناصر مطابقة للبحث", "No matching vault items"),
                        color = Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = bv("أضف تسجيل دخول أو بطاقة مشفّرة أو عنوان ليستخدمها المساعد بأمان.", "Add a login, tokenized card, or address for the assistant to use securely."),
                        color = W.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    OutlinedButton(
                        onClick = onAddClick,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(bv("إضافة أول عنصر", "Add first item"))
                    }
                }
            }
            else -> {
                filtered.forEach { item ->
                    BotVaultItemCard(
                        item = item,
                        busy = item.id in busyIds,
                        onDelete = { onDeleteClick(item) },
                        onClick = { onItemClick(item) },
                    )
                }
            }
        }
    }
}

@Composable
fun BotVaultItemCard(
    item: BotVaultItem,
    busy: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val tone = item.kind.toneColor()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 16.dp, lift = 6.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("bot_vault_item_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tone.copy(alpha = if (IsDark) 0.18f else 0.11f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.kind.icon(), contentDescription = null, tint = tone, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = item.title(!Lang.rtl),
                    color = Ink,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = item.kind.label(!Lang.rtl),
                    color = tone,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(tone.copy(alpha = if (IsDark) 0.16f else 0.09f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
            val sub = item.subtitle(!Lang.rtl)
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    color = W.muted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = onDelete,
            enabled = !busy,
            modifier = Modifier.testTag("bot_vault_delete_${item.id}"),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = W.muted)
            } else {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = bv("حذف", "Delete"), tint = W.rose, modifier = Modifier.size(19.dp))
            }
        }
    }
}


// ── Item detail (D6: categories → list → detail → add/edit) ─────────────────

/**
 * Read-only vault item detail. Secrets are never shown: password/authenticator
 * appear as presence only, cards as brand + last4 + tokenized note.
 */
@Composable
private fun BotVaultDetailRow(label: String, value: String) {
    if (value.isBlank()) return
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, color = W.muted, fontSize = 11.sp)
        Text(value, color = Ink, fontSize = 14.sp)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(W.line.copy(alpha = .6f)))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotVaultItemDetailSheet(
    item: BotVaultItem,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    BotWindowSecureEffect(active = true)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp).padding(bottom = 28.dp)
                .testTag("bot_vault_detail_${item.id}"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(item.title(!Lang.rtl), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                BotVaultCategory.of(item.kind).label(!Lang.rtl) + " · " + item.kind.label(!Lang.rtl),
                color = W.muted,
                fontSize = 12.sp,
            )
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(W.groupedCard)
                    .border(1.dp, W.line.copy(alpha = .6f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
            when (item.kind) {
                BotVaultItemKind.LOGIN -> {
                    BotVaultDetailRow(bv("اسم المستخدم", "Username"), item.username)
                    BotVaultDetailRow(bv("كلمة المرور", "Password"), if (item.hasPassword) "••••••••" else "")
                    BotVaultDetailRow(
                        bv("مفتاح المصادقة", "Authenticator key"),
                        if (item.hasAuthenticatorKey) bv("محفوظ ومشفّر", "Saved and encrypted") else "",
                    )
                    BotVaultDetailRow(
                        bv("المواقع المرتبطة", "Website bindings"),
                        item.websites.ifEmpty { listOf(item.site) }.filter { it.isNotBlank() }.joinToString("\n"),
                    )
                }
                BotVaultItemKind.CARD -> {
                    BotVaultDetailRow(bv("نوع البطاقة", "Card brand"), item.cardBrand)
                    BotVaultDetailRow(bv("آخر ٤ أرقام", "Last 4"), if (item.cardLast4.isNotBlank()) "•••• ${item.cardLast4}" else "")
                    BotVaultDetailRow(
                        bv("الانتهاء", "Expiry"),
                        listOf(item.cardExpMonth, item.cardExpYear).filter { it.isNotBlank() }.joinToString("/"),
                    )
                    BotVaultDetailRow(bv("الحفظ", "Storage"), bv("مرجع مشفّر فقط، بدون رقم كامل", "Token reference only, no full number"))
                }
                BotVaultItemKind.ADDRESS -> {
                    BotVaultDetailRow(bv("العنوان", "Address"), item.addressLine)
                    BotVaultDetailRow(bv("المدينة", "City"), item.city)
                    BotVaultDetailRow(bv("الدولة", "Country"), item.country)
                    BotVaultDetailRow(bv("الرمز البريدي", "Postal code"), item.postalCode)
                }
                BotVaultItemKind.CONTACT -> {
                    BotVaultDetailRow(bv("الاسم", "Name"), item.contactName)
                    BotVaultDetailRow(bv("البريد", "Email"), item.contactEmail)
                    BotVaultDetailRow(bv("الهاتف", "Phone"), item.contactPhone)
                }
            }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("bot_vault_detail_edit"),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
                ) { Text(bv("تعديل", "Edit"), fontWeight = FontWeight.SemiBold) }
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("bot_vault_detail_delete"),
                    shape = RoundedCornerShape(999.dp),
                ) { Text(bv("حذف", "Delete"), color = W.rose) }
            }
        }
    }
}

// ── Add / edit vault item sheet ──────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotVaultItemEditorSheet(
    busy: Boolean,
    errorText: String?,
    onDismiss: () -> Unit,
    onSave: (BotVaultItemDraft) -> Unit,
    initial: BotVaultItem? = null,
) {
    // Ephemeral state ONLY (never rememberSaveable) + FLAG_SECURE while open.
    BotWindowSecureEffect(active = true)

    var kind by remember(initial?.id) { mutableStateOf(initial?.kind ?: BotVaultItemKind.LOGIN) }
    var label by remember(initial?.id) { mutableStateOf(initial?.label.orEmpty()) }
    var site by remember(initial?.id) { mutableStateOf(initial?.site.orEmpty()) }
    var username by remember(initial?.id) { mutableStateOf(initial?.username.orEmpty()) }
    // Secrets are write-only: editing starts blank and the user re-enters them.
    var password by remember(initial?.id) { mutableStateOf("") }
    var authenticatorKey by remember(initial?.id) { mutableStateOf("") }
    var websitesText by remember(initial?.id) {
        mutableStateOf(initial?.websites.orEmpty().joinToString("\n"))
    }
    var showPassword by remember { mutableStateOf(false) }
    var cardBrand by remember(initial?.id) { mutableStateOf(initial?.cardBrand?.ifBlank { "Visa" } ?: "Visa") }
    var cardLast4 by remember(initial?.id) { mutableStateOf(initial?.cardLast4.orEmpty()) }
    var cardExpMonth by remember(initial?.id) { mutableStateOf(initial?.cardExpMonth.orEmpty()) }
    var cardExpYear by remember(initial?.id) { mutableStateOf(initial?.cardExpYear.orEmpty()) }
    var tokenRef by remember(initial?.id) { mutableStateOf("") }
    var addressLine by remember(initial?.id) { mutableStateOf(initial?.addressLine.orEmpty()) }
    var city by remember(initial?.id) { mutableStateOf(initial?.city.orEmpty()) }
    var country by remember(initial?.id) { mutableStateOf(initial?.country.orEmpty()) }
    var postalCode by remember(initial?.id) { mutableStateOf(initial?.postalCode.orEmpty()) }
    var contactName by remember(initial?.id) { mutableStateOf(initial?.contactName.orEmpty()) }
    var contactEmail by remember(initial?.id) { mutableStateOf(initial?.contactEmail.orEmpty()) }
    var contactPhone by remember(initial?.id) { mutableStateOf(initial?.contactPhone.orEmpty()) }

    DisposableEffect(Unit) {
        onDispose {
            password = ""
            tokenRef = ""
            authenticatorKey = ""
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (initial != null) bv("تعديل عنصر الخزنة", "Edit vault item")
                else bv("إضافة عنصر للخزنة", "Add to Naje Vault"),
                color = Ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BotVaultItemKind.entries.forEach { k ->
                    BotFilterPill(
                        label = k.label(!Lang.rtl),
                        selected = kind == k,
                        accent = k.toneColor(),
                        onClick = { kind = k },
                    )
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                label = { Text(bv("الاسم (اختياري)", "Name (optional)")) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                    disabledContainerColor = W.groupedCard,
                    focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                ),
            )

            when (kind) {
                BotVaultItemKind.LOGIN -> {
                    OutlinedTextField(
                        value = site,
                        onValueChange = { site = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("الموقع أو النطاق", "Website or domain")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("اسم المستخدم أو البريد", "Username or email")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("كلمة المرور (تُشفّر فوراً)", "Password (encrypted immediately)")) },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = null,
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                    OutlinedTextField(
                        value = authenticatorKey,
                        onValueChange = { authenticatorKey = it },
                        modifier = Modifier.fillMaxWidth().testTag("bot_vault_authenticator_key"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("مفتاح المصادقة (اختياري)", "Authenticator key (optional)")) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                    OutlinedTextField(
                        value = websitesText,
                        onValueChange = { websitesText = it },
                        modifier = Modifier.fillMaxWidth().testTag("bot_vault_websites"),
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("المواقع المرتبطة (موقع بكل سطر)", "Website bindings (one per line)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                }
                BotVaultItemKind.CARD -> {
                    Text(
                        text = bv(
                            "للأمان: لا نطلب ولا نخزّن رقم البطاقة الكامل — آخر ٤ أرقام ومرجع المزوّد المشفّر فقط.",
                            "For security: full card numbers are never stored — last 4 digits and provider token reference only.",
                        ),
                        color = W.muted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    OutlinedTextField(
                        value = cardBrand,
                        onValueChange = { cardBrand = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("نوع البطاقة (Visa / Mastercard)", "Card brand (Visa / Mastercard)")) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = cardLast4,
                            onValueChange = { cardLast4 = it.filter { ch -> ch.isDigit() }.take(4) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(bv("آخر ٤ أرقام", "Last 4")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                                disabledContainerColor = W.groupedCard,
                                focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                            ),
                        )
                        OutlinedTextField(
                            value = cardExpMonth,
                            onValueChange = { cardExpMonth = it.filter { ch -> ch.isDigit() }.take(2) },
                            modifier = Modifier.weight(0.7f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(bv("شهر", "MM")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                                disabledContainerColor = W.groupedCard,
                                focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                            ),
                        )
                        OutlinedTextField(
                            value = cardExpYear,
                            onValueChange = { cardExpYear = it.filter { ch -> ch.isDigit() }.take(4) },
                            modifier = Modifier.weight(0.8f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(bv("سنة", "YY")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                                disabledContainerColor = W.groupedCard,
                                focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                            ),
                        )
                    }
                    OutlinedTextField(
                        value = tokenRef,
                        onValueChange = { tokenRef = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("مرجع البطاقة المشفّر (Token ref)", "Provider token reference")) },
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                }
                BotVaultItemKind.ADDRESS -> {
                    OutlinedTextField(
                        value = addressLine,
                        onValueChange = { addressLine = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("الشارع والمبنى", "Street & building")) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(bv("المدينة", "City")) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                                disabledContainerColor = W.groupedCard,
                                focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                            ),
                        )
                        OutlinedTextField(
                            value = country,
                            onValueChange = { country = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            label = { Text(bv("الدولة", "Country")) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                                disabledContainerColor = W.groupedCard,
                                focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                            ),
                        )
                    }
                    OutlinedTextField(
                        value = postalCode,
                        onValueChange = { postalCode = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("الرمز البريدي (اختياري)", "Postal code (optional)")) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                }
                BotVaultItemKind.CONTACT -> {
                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("الاسم الكامل", "Full name")) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                    OutlinedTextField(
                        value = contactEmail,
                        onValueChange = { contactEmail = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("البريد الإلكتروني", "Email")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        label = { Text(bv("رقم الهاتف", "Phone number")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                            disabledContainerColor = W.groupedCard,
                            focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                        ),
                    )
                }
            }

            if (!errorText.isNullOrBlank()) {
                Text(errorText, color = W.rose, fontSize = 12.5.sp)
            }

            Button(
                onClick = {
                    onSave(
                        BotVaultItemDraft(
                            kind = kind,
                            label = label,
                            site = site,
                            username = username,
                            password = password,
                            authenticatorKey = authenticatorKey,
                            websites = parseVaultWebsitesInput(websitesText),
                            cardBrand = cardBrand,
                            cardLast4 = cardLast4,
                            cardExpMonth = cardExpMonth,
                            cardExpYear = cardExpYear,
                            tokenRef = tokenRef,
                            addressLine = addressLine,
                            city = city,
                            country = country,
                            postalCode = postalCode,
                            contactName = contactName,
                            contactEmail = contactEmail,
                            contactPhone = contactPhone,
                        ),
                    )
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bot_vault_save_btn"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = W.inverse)
                } else {
                    Text(bv("حفظ مشفّر في الخزنة", "Save encrypted to Vault"), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}


// ── Secure In-Chat Form Card (P08-02) ────────────────────────────────────────
// Password / OTP / PIN fields rendered with FLAG_SECURE; values are held ONLY in
// ephemeral in-memory state (never rememberSaveable, never chat state/history/memory/logs)
// and posted directly to `POST /api/bot/forms/:id`, then wiped immediately.

enum class BotSecureFormFieldKind(val wire: String) {
    PASSWORD("password"),
    OTP("otp"),
    PIN("pin"),
    SECRET("secret"),
    EMAIL("email"),
    TEXT("text");

    val isMaskedByDefault: Boolean
        get() = this == PASSWORD || this == OTP || this == PIN || this == SECRET

    val isNumeric: Boolean
        get() = this == OTP || this == PIN

    fun defaultLabel(en: Boolean = !Lang.rtl): String = when (this) {
        PASSWORD -> Loc.pick("كلمة المرور", "Password", en)
        OTP -> Loc.pick("رمز التحقق (OTP)", "One-time code (OTP)", en)
        PIN -> Loc.pick("الرمز السري", "PIN code", en)
        SECRET -> Loc.pick("قيمة سرّية", "Secret value", en)
        EMAIL -> Loc.pick("البريد الإلكتروني", "Email", en)
        TEXT -> Loc.pick("القيمة", "Value", en)
    }

    companion object {
        fun fromWire(raw: String?): BotSecureFormFieldKind = when (raw?.trim()?.lowercase()) {
            "password", "pass", "pwd" -> PASSWORD
            "otp", "code", "2fa", "mfa", "totp", "sms_code", "verification_code" -> OTP
            "pin", "passcode" -> PIN
            "secret", "token", "api_key", "key" -> SECRET
            "email" -> EMAIL
            else -> TEXT
        }
    }
}

data class BotSecureFormField(
    val name: String,
    val kind: BotSecureFormFieldKind = BotSecureFormFieldKind.PASSWORD,
    val labelAr: String = "",
    val labelEn: String = "",
    val placeholderAr: String = "",
    val placeholderEn: String = "",
    val required: Boolean = true,
    val maxLength: Int = 128,
) {
    fun label(en: Boolean = !Lang.rtl): String {
        val raw = Loc.pick(labelAr, labelEn, en)
        return sanitizeBotCopy(raw).ifBlank { kind.defaultLabel(en) }
    }

    fun placeholder(en: Boolean = !Lang.rtl): String {
        val raw = Loc.pick(placeholderAr, placeholderEn, en)
        return sanitizeBotCopy(raw)
    }
}

data class BotSecureFormRequest(
    val formId: String,
    val botId: String = "",
    val taskId: String = "",
    val titleAr: String = "",
    val titleEn: String = "",
    val reasonAr: String = "",
    val reasonEn: String = "",
    val targetSite: String = "",
    val fields: List<BotSecureFormField> = emptyList(),
    val allowSaveToVault: Boolean = false,
    val expiresAt: Long = 0L,
) {
    fun title(en: Boolean = !Lang.rtl): String {
        val raw = Loc.pick(titleAr, titleEn, en)
        return sanitizeBotCopy(raw).ifBlank { Loc.pick("مطلوب إدخال بيانات آمنة", "Secure input required", en) }
    }

    fun reason(en: Boolean = !Lang.rtl): String {
        val raw = Loc.pick(reasonAr, reasonEn, en)
        return sanitizeBotCopy(raw)
    }
}

data class BotSecureFormSubmitResult(
    val formId: String,
    val ok: Boolean,
    val savedToVault: Boolean = false,
    val messageAr: String = "",
    val messageEn: String = "",
)

fun parseBotSecureFormRequest(
    json: JSONObject,
    fallbackBotId: String? = null,
    fallbackTaskId: String? = null,
): BotSecureFormRequest? {
    val formId = json.vStr("formId", "form_id", "id")
    if (formId.isEmpty()) return null
    val fieldsArr = json.optJSONArray("fields") ?: JSONArray()
    val fields = buildList {
        for (i in 0 until fieldsArr.length()) {
            val item = fieldsArr.opt(i)
            when (item) {
                is JSONObject -> {
                    val name = item.vStr("name", "key", "id").ifBlank { "field_$i" }
                    val kind = BotSecureFormFieldKind.fromWire(item.vStr("kind", "type", "inputType").ifBlank { name })
                    add(
                        BotSecureFormField(
                            name = name,
                            kind = kind,
                            labelAr = sanitizeBotCopy(item.vStr("labelAr", "label_ar", "label")),
                            labelEn = sanitizeBotCopy(item.vStr("labelEn", "label_en", "label")),
                            placeholderAr = sanitizeBotCopy(item.vStr("placeholderAr", "placeholder_ar", "placeholder")),
                            placeholderEn = sanitizeBotCopy(item.vStr("placeholderEn", "placeholder_en", "placeholder")),
                            required = item.optBoolean("required", true),
                            maxLength = item.optInt("maxLength", if (kind == BotSecureFormFieldKind.OTP) 12 else 128).coerceIn(4, 256),
                        ),
                    )
                }
                is String -> {
                    val clean = item.trim()
                    if (clean.isNotEmpty()) {
                        val kind = BotSecureFormFieldKind.fromWire(clean)
                        add(BotSecureFormField(name = clean, kind = kind))
                    }
                }
            }
        }
    }
    return BotSecureFormRequest(
        formId = formId,
        botId = json.vStr("botId", "bot_id").ifBlank { fallbackBotId.orEmpty() },
        taskId = json.vStr("taskId", "task_id").ifBlank { fallbackTaskId.orEmpty() },
        titleAr = sanitizeBotCopy(json.vStr("titleAr", "title_ar", "title")),
        titleEn = sanitizeBotCopy(json.vStr("titleEn", "title_en", "title")),
        reasonAr = sanitizeBotCopy(json.vStr("reasonAr", "reason_ar", "reason", "messageAr")),
        reasonEn = sanitizeBotCopy(json.vStr("reasonEn", "reason_en", "reason", "messageEn")),
        targetSite = sanitizeBotCopy(json.vStr("site", "targetSite", "target", "domain")),
        fields = fields.ifEmpty {
            listOf(BotSecureFormField(name = "otp", kind = BotSecureFormFieldKind.OTP))
        },
        allowSaveToVault = json.optBoolean("allowSaveToVault", json.optBoolean("saveToVault", false)),
        expiresAt = json.optLong("expiresAt", json.optLong("expires_at", 0L)),
    )
}

fun validateBotSecureFormValues(
    request: BotSecureFormRequest,
    values: Map<String, String>,
): BotVaultValidation {
    val errAr = mutableListOf<String>()
    val errEn = mutableListOf<String>()
    request.fields.forEach { field ->
        val raw = values[field.name].orEmpty()
        if (field.required && raw.isBlank()) {
            errAr += "الحقل «${field.label(false)}» مطلوب."
            errEn += Loc.en("«${field.label(true)}» is required.")
        }
        if (containsRawCardPan(raw)) {
            errAr += "لا تُدخل رقم بطاقة كامل في هذا النموذج."
            errEn += "Do not enter a full payment card number in this form."
        }
    }
    return BotVaultValidation(valid = errAr.isEmpty(), errorsAr = errAr, errorsEn = errEn)
}

/**
 * True only when a cancel-form response explicitly confirms cancellation.
 * `{}` or an unconfirmed body is NOT a cancel.
 */
internal fun isFormCancelConfirmed(json: JSONObject): Boolean =
    json.optBoolean("ok", json.optBoolean("cancelled", json.optBoolean("success", false)))

/**
 * Builds the direct JSON payload for `POST /api/bot/forms/:id` (never stored in chat state).
 * [idempotencyKey] is echoed in the body (mirrored in the `Idempotency-Key` header by the
 * caller) so a 401-refresh retry of the same submission cannot execute the sensitive
 * action twice on an idempotency-aware server.
 */
fun buildBotSecureFormPayload(
    values: Map<String, String>,
    saveToVault: Boolean = false,
    idempotencyKey: String? = null,
): JSONObject {
    val fieldsObj = JSONObject()
    values.forEach { (k, v) -> fieldsObj.put(k, v) }
    return JSONObject()
        .put("values", fieldsObj)
        .put("saveToVault", saveToVault)
        .apply {
            idempotencyKey?.trim()?.takeIf { it.isNotEmpty() }?.let { put("idempotencyKey", it) }
        }
}

fun sampleBotSecureFormRequest(): BotSecureFormRequest = BotSecureFormRequest(
    formId = "sf_demo_otp_1",
    titleAr = "أدخل رمز التحقق وكلمة المرور",
    titleEn = Loc.en("Enter verification code & password"),
    reasonAr = "الموقع طلب تأكيد تسجيل الدخول لمتابعة المهمة. القيم بتروح مباشرة للأداة وما بتنحفظ بالمحادثة.",
    reasonEn = "The website requested login verification to continue. Values go straight to the tool and are never saved in chat.",
    targetSite = "billing.example.com",
    fields = listOf(
        BotSecureFormField(
            name = "password",
            kind = BotSecureFormFieldKind.PASSWORD,
            labelAr = "كلمة المرور",
            labelEn = "Password",
            required = true,
        ),
        BotSecureFormField(
            name = "otp",
            kind = BotSecureFormFieldKind.OTP,
            labelAr = "رمز التحقق (OTP)",
            labelEn = "One-time code (OTP)",
            placeholderAr = "٦ أرقام",
            placeholderEn = Loc.en("6 digits"),
            required = true,
            maxLength = 8,
        ),
    ),
    allowSaveToVault = true,
)

/**
 * In-chat / overlay secure form card (P08-02).
 *
 * - Activates `WindowManager.LayoutParams.FLAG_SECURE` while mounted so screenshots/recordings are blocked.
 * - Keeps typed secrets ONLY in local ephemeral `remember` memory (never `rememberSaveable`, never chat state).
 * - Posts directly to `POST /api/bot/forms/:id` via [onSubmitDirect] (defaulting to [BotApi.submitSecureForm]),
 *   then clears all field values immediately from memory.
 */
@Composable
fun BotSecureFormCard(
    request: BotSecureFormRequest,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
    onSubmitted: (BotSecureFormSubmitResult) -> Unit = {},
    onCancelled: () -> Unit = {},
    onSubmitDirect: (suspend (formId: String, values: Map<String, String>, saveToVault: Boolean) -> BotApiResult<BotSecureFormSubmitResult>)? = null,
    onCancelDirect: (suspend (formId: String) -> BotApiResult<Boolean>)? = null,
) {
    // Enforce FLAG_SECURE for the entire lifetime of this card.
    BotWindowSecureEffect(active = true)

    val scope = rememberCoroutineScope()
    // Ephemeral state ONLY — intentionally NOT rememberSaveable so secrets never enter Bundle state.
    val fieldValues = remember(request.formId) { mutableStateMapOf<String, String>() }
    val revealedFields = remember(request.formId) { mutableStateMapOf<String, Boolean>() }
    var saveToVault by remember(request.formId) { mutableStateOf(false) }
    var busy by remember(request.formId) { mutableStateOf(false) }
    var errorText by remember(request.formId) { mutableStateOf<String?>(null) }
    var comingSoonText by remember(request.formId) { mutableStateOf<String?>(null) }

    fun wipeSecrets() {
        fieldValues.keys.toList().forEach { k -> fieldValues[k] = "" }
        fieldValues.clear()
        revealedFields.clear()
    }

    DisposableEffect(request.formId) {
        onDispose { wipeSecrets() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .najeGlass(radius = 18.dp, lift = 8.dp)
            .border(1.dp, W.emerald.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(14.dp)
            .testTag("bot_secure_form_card_${request.formId}"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header + FLAG_SECURE badge
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = W.emerald, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.title(!Lang.rtl),
                    color = Ink,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (request.targetSite.isNotBlank()) {
                    Text(
                        text = request.targetSite,
                        color = W.muted,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(W.emerald.copy(alpha = if (IsDark) 0.18f else 0.10f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("bot_secure_form_shield_badge"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = W.emerald, modifier = Modifier.size(12.dp))
                Text(
                    text = bv("آمن", "Secure"),
                    color = W.emerald,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        val reason = request.reason(!Lang.rtl)
        if (reason.isNotBlank()) {
            Text(text = reason, color = W.muted, fontSize = 12.5.sp, lineHeight = 18.sp)
        }

        // Ephemeral privacy assurance pill
        Text(
            text = bv(
                "حماية الشاشة مفعّلة · القيم تُرسل مباشرة للنموذج الآمن ولا تُحفظ في المحادثة.",
                "Screen capture blocked · Values post directly and are never kept in chat.",
            ),
            color = W.emerald,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(W.emerald.copy(alpha = if (IsDark) 0.12f else 0.06f))
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("bot_secure_form_privacy_note"),
        )

        // Input fields
        request.fields.forEach { field ->
            val currentVal = fieldValues[field.name].orEmpty()
            val revealed = revealedFields[field.name] == true
            val masked = field.kind.isMaskedByDefault && !revealed
            val kbType = when (field.kind) {
                BotSecureFormFieldKind.OTP, BotSecureFormFieldKind.PIN -> KeyboardType.NumberPassword
                BotSecureFormFieldKind.PASSWORD, BotSecureFormFieldKind.SECRET -> KeyboardType.Password
                BotSecureFormFieldKind.EMAIL -> KeyboardType.Email
                BotSecureFormFieldKind.TEXT -> KeyboardType.Text
            }
            OutlinedTextField(
                value = currentVal,
                onValueChange = { incoming ->
                    val filtered = if (field.kind.isNumeric) {
                        incoming.filter { it.isDigit() }.take(field.maxLength)
                    } else {
                        incoming.take(field.maxLength)
                    }
                    fieldValues[field.name] = filtered
                    errorText = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bot_secure_form_field_${field.name}"),
                singleLine = true,
                enabled = !busy,
                shape = RoundedCornerShape(12.dp),
                label = { Text(field.label(!Lang.rtl)) },
                placeholder = field.placeholder(!Lang.rtl).takeIf { it.isNotBlank() }?.let { ph -> { Text(ph, color = W.muted) } },
                visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = kbType, autoCorrectEnabled = false),
                trailingIcon = if (field.kind.isMaskedByDefault) {
                    {
                        IconButton(onClick = { revealedFields[field.name] = !revealed }) {
                            Icon(
                                imageVector = if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = bv("إظهار أو إخفاء", "Toggle visibility"),
                            )
                        }
                    }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = W.groupedCard, unfocusedContainerColor = W.groupedCard,
                    disabledContainerColor = W.groupedCard,
                    focusedBorderColor = NajeAccent.color, unfocusedBorderColor = W.line.copy(alpha = .6f),
                ),
            )
        }

        if (request.allowSaveToVault) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !busy) { saveToVault = !saveToVault },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = saveToVault, onCheckedChange = { if (!busy) saveToVault = it })
                Text(
                    text = bv("احفظ نسخة مشفّرة في خزنة ناجي", "Save an encrypted copy in Naje Vault"),
                    color = Ink,
                    fontSize = 12.5.sp,
                )
            }
        }

        if (!errorText.isNullOrBlank()) {
            Text(errorText!!, color = W.rose, fontSize = 12.sp, modifier = Modifier.testTag("bot_secure_form_error"))
        }

        if (!comingSoonText.isNullOrBlank()) {
            Text(comingSoonText!!, color = W.amber, fontSize = 12.sp, modifier = Modifier.testTag("bot_secure_form_coming_soon"))
        }

        // Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    if (busy) return@OutlinedButton
                    wipeSecrets()
                    if (preview) {
                        onCancelled()
                        return@OutlinedButton
                    }
                    busy = true
                    scope.launch {
                        val cancelFn = onCancelDirect ?: { id -> BotApi.cancelSecureForm(id) }
                        runCatching { cancelFn(request.formId) }
                        busy = false
                        onCancelled()
                    }
                },
                enabled = !busy,
                modifier = Modifier.weight(0.9f).height(44.dp).testTag("bot_secure_form_cancel_btn"),
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(bv("إلغاء", "Cancel"), color = Ink, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = {
                    if (busy) return@Button
                    val snapshot = fieldValues.toMap()
                    val validation = validateBotSecureFormValues(request, snapshot)
                    if (!validation.valid) {
                        errorText = Loc.pick(validation.errorsAr.firstOrNull() ?: "", validation.errorsEn.firstOrNull() ?: "").ifBlank { null }
                        return@Button
                    }
                    if (preview) {
                        wipeSecrets()
                        onSubmitted(
                            BotSecureFormSubmitResult(
                                formId = request.formId,
                                ok = true,
                                savedToVault = saveToVault,
                                messageAr = "تم إرسال البيانات بأمان ولن تُحفظ في المحادثة.",
                                messageEn = Loc.en("Submitted securely — never stored in chat."),
                            ),
                        )
                        return@Button
                    }
                    busy = true
                    errorText = null
                    comingSoonText = null
                    scope.launch {
                        val submitFn = onSubmitDirect ?: { id, vals, save -> BotApi.submitSecureForm(id, vals, save) }
                        when (val res = submitFn(request.formId, snapshot, saveToVault)) {
                            is BotApiResult.Success -> {
                                wipeSecrets()
                                busy = false
                                onSubmitted(res.data)
                            }
                            is BotApiResult.ComingSoon -> {
                                wipeSecrets()
                                busy = false
                                comingSoonText = Loc.pick(res.messageAr, res.messageEn)
                            }
                            is BotApiResult.Error -> {
                                busy = false
                                errorText = res.error.message(!Lang.rtl)
                            }
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.weight(1.3f).height(44.dp).testTag("bot_secure_form_submit_btn"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = W.ink, contentColor = W.inverse),
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = W.inverse)
                } else {
                    Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(bv("إرسال آمن", "Submit securely"), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BotSecureFormSheet(
    request: BotSecureFormRequest,
    preview: Boolean = false,
    onSubmitted: (BotSecureFormSubmitResult) -> Unit = {},
    onDismiss: () -> Unit,
) {
    BotWindowSecureEffect(active = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = W.groupedBg,
        dragHandle = { NajeGrabber() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
        ) {
            BotSecureFormCard(
                request = request,
                preview = preview,
                onSubmitted = { res ->
                    onSubmitted(res)
                    onDismiss()
                },
                onCancelled = onDismiss,
            )
        }
    }
}

/**
 * Parse a password-manager CSV export (name/title, url/website, username,
 * password columns, any order) into login drafts. Rows without a password
 * or without name+username are skipped; nothing is invented.
 */
internal fun parseVaultCsv(text: String): List<BotVaultItemDraft> {
    val rows = text.lines().filter { it.isNotBlank() }.map { splitCsvLine(it) }
    if (rows.size < 2) return emptyList()
    val header = rows.first().map { it.trim().lowercase(java.util.Locale.ROOT) }
    fun col(vararg names: String) = header.indexOfFirst { it in names }
    val nameI = col("name", "title", "label")
    val urlI = col("url", "website", "site", "web site", "login_uri")
    val userI = col("username", "user", "login", "email", "login_username")
    val passI = col("password", "pass", "login_password")
    if (passI < 0 || (nameI < 0 && userI < 0)) return emptyList()
    return rows.drop(1).mapNotNull { r ->
        fun v(i: Int) = if (i in r.indices) r[i].trim() else ""
        val password = v(passI)
        val label = v(nameI).ifBlank { v(urlI) }
        if (password.isEmpty() || (label.isBlank() && v(userI).isBlank())) null
        else BotVaultItemDraft(
            kind = BotVaultItemKind.LOGIN,
            label = label,
            site = v(urlI),
            username = v(userI),
            password = password,
            websites = listOf(v(urlI)).filter { it.isNotBlank() },
        )
    }
}

private fun splitCsvLine(line: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    var quoted = false
    var i = 0
    while (i < line.length) {
        val c = line[i]
        when {
            quoted && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
            c == '"' -> quoted = !quoted
            c == ',' && !quoted -> { out += cur.toString(); cur.clear() }
            else -> cur.append(c)
        }
        i++
    }
    out += cur.toString()
    return out
}
