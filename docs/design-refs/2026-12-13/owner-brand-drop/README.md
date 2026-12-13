# واجهة الدخول Naje AI Studios (Kotlin / Jetpack Compose)

## التركيب
1. انسخ `java/com/naje/studio/ui/` إلى `app/src/main/java/...`
2. انسخ `res/drawable-nodpi/` إلى `app/src/main/res/`
3. غيّر `com.naje.studio` لاسم الحزمة عندك (سطر `package` وسطر `import com.naje.studio.R`)
4. تأكد من وجود `androidx.compose.material3:material3`

## الاستخدام
```kotlin
LoginScreen(
    loading = isLoading,
    onGoogle = { /* دخول Google */ },
    onEmailLogin = { email, password -> /* الدخول */ },
    onRegister = { },
    onForgotPassword = { email -> },
    onTerms = { },
    onPrivacy = { },
)
```
`dark = true` النسخة البيضاء على خلفية غامقة، `dark = false` النسخة السوداء على خلفية فاتحة.
الافتراضي حسب وضع الجهاز.

ملاحظة: الأزرار بتستدعي دوالك أنت، ربط الحسابات (Firebase وغيره) مش ضمن الملفات.
الكود لم يُترجم (compile) بعد.
