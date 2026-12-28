# Retrofit 2 & OkHttp 4
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.Platform$Java8
-keep class retrofit2.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# Gson & App Models
-keep class com.avaroom.app.data.model.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Socket.IO & Engine.IO
-keep class io.socket.** { *; }
-dontwarn io.socket.**
-dontwarn org.json.**

# Glide
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}

# Mapbox Maps SDK
-keep class com.mapbox.** { *; }
-dontwarn com.mapbox.**

# Firebase Messaging & Security Crypto / Tink
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**
