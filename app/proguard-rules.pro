# Add project specific ProGuard/R8 rules here.
# Default rules are provided by proguard-android-optimize.txt, and modern
# libraries (Kotlin, Coroutines, kotlinx.serialization, OkHttp, Ktor, Apollo,
# Firebase, Koin, Coil) bundle their own consumer keep rules.

# Preserve line numbers for deobfuscated Crashlytics stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Optional compile-time annotations referenced by dependencies (absent at runtime).
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite
-dontwarn org.joda.convert.FromString
-dontwarn org.joda.convert.ToString
