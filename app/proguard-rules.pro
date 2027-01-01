-keep class is.xyz.mpv.** { *; }
-keep class com.nuvio.mpvbridge.player.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn kotlinx.coroutines.**
