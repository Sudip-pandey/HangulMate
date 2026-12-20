# HangulMate ProGuard rules — R8 is ON for the debug build (APK size).
# Libraries (Hilt, Room, Compose, CameraX, ML Kit, TFLite, WorkManager,
# DataStore) ship their own consumer rules; these keeps cover the app's
# own code that R8 cannot see is used (generated Room/Hilt code paths,
# ML Kit + TFLite native entry points).

# Room entities, DAOs and the database (generated _Impl is referenced
# reflectively by Room at runtime).
-keep class com.hangulmate.data.local.** { *; }

# Domain + repository models (kept whole: small, and avoids any
# reflection surprise in mappers/quiz code).
-keep class com.hangulmate.domain.model.** { *; }
-keep class com.hangulmate.domain.repository.** { *; }

# ML Kit text recognition + TFLite (native libs + model loading).
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit.** { *; }
-keep class org.tensorflow.lite.** { *; }
-keep class org.tensorflow.lite.support.** { *; }

# CameraX (lifecycle-bound camera code).
-keep class androidx.camera.** { *; }

# Startup safety: R8 minifies the debug APK Byte installs. Keep the
# whole app data/DI/speech/ml/work surface — small app, and a stripped
# startup class = white screen then back to launcher on some phones.
-keep class com.hangulmate.data.** { *; }
-keep class com.hangulmate.di.** { *; }
-keep class com.hangulmate.speech.** { *; }
-keep class com.hangulmate.ml.** { *; }
-keep class com.hangulmate.work.** { *; }
-keep class com.hangulmate.HangulMateApp { *; }
-keep class com.hangulmate.MainActivity { *; }
-keep enum com.hangulmate.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
