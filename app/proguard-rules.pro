# Naje Studio release rules (R8 full mode). Libraries ship their own consumer rules; these cover the app itself.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
# Messaging service and activity are referenced from the manifest (kept by AAPT), keep FCM entry points explicitly anyway.
-keep class com.qelva.naje.NajeMessagingService { *; }
# Credential Manager / Google ID token parsing uses reflection on these.
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.playservices.** { *; }
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
# Rhino runs the shared web CV/data scripts and reflects over its own classes.
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-dontwarn java.beans.**
-dontwarn javax.script.**
-dontwarn jdk.dynalink.**
# Rhino's desktop debugger/shell (Swing, AWT) is never loaded on Android.
-dontwarn java.awt.**
-dontwarn javax.swing.**
-dontwarn javax.lang.model.**
-dontwarn org.mozilla.javascript.tools.**
# Reply stage reports its height and nothing else.
-keep class com.qelva.naje.StageHeight { *; }
