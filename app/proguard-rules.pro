# Proguard and R8 optimization rules for Gemini Voice Type

# --- 1. Vosk Kaldi On-Device Offline Speech-to-Text JNI ---
-keep class org.vosk.** { *; }
-dontwarn org.vosk.**
# Vosk calls native code through JNA. JNA's native side looks up fields and methods
# by name (Pointer.peer, Structure fields, callbacks), so R8 must not rename or strip them.
# Without this the release build fails with "Can't obtain peer field ID for class com.sun.jna.Pointer".
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { public *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**
-keepclasseswithmembernames class * {
    native <methods>;
}

# --- 2. OkHttp & Okio ---
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }

# --- 3. Android Security & Keystore ---
-dontwarn com.google.errorprone.annotations.**
-dontwarn com.google.api.client.**
-dontwarn org.joda.time.**
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }

# --- 4. Coroutines ---
-dontwarn kotlinx.coroutines.**
-keep class kotlinx.coroutines.** { *; }

# --- 5. Privacy & Security: release keeps only Log.e (no sizes, models or timings in logcat) ---
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}
