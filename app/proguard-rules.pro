# Proguard and R8 optimization rules for Gemini Voice Type

# --- 1. Vosk Kaldi On-Device Offline Speech-to-Text JNI ---
-keep class org.vosk.** { *; }
-dontwarn org.vosk.**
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
