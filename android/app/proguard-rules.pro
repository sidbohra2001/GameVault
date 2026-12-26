# Preserve Kotlin/Java metadata for Gson reflection & Room
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses

# Keep domain models serialized by Gson (DiscoverCache / Room JSON columns)
-keep class com.gamevault.core.model.** { *; }

# Gson
-keep class com.google.gson.** { *; }
-keep class com.google.gson.reflect.TypeToken
-keep class * extends com.google.gson.reflect.TypeToken

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# OkHttp / Coil optional annotations
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
