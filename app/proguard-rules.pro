# PeachyStream ProGuard / R8 Rules
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keep class com.peachystream.iptv.data.local.** { *; }
-keep class com.peachystream.iptv.data.backup.** { *; }
-keep class com.peachystream.iptv.data.remote.** { *; }
-keep class com.peachystream.iptv.data.sports.** { *; }
-keep class com.peachystream.iptv.data.sync.** { *; }
-keep class com.peachystream.iptv.player.** { *; }

# Keep Media3 / ExoPlayer classes instantiated via reflection
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep Kotlinx Serialization
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }

# Keep Room generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
