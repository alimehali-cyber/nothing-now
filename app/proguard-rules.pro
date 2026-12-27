# Release builds run R8 with resource shrinking. The only thing that survives
# by name is kotlinx.serialization's generated serializers (the library is the
# app's whole data model) and the enum companions they sit on.

-dontwarn org.jetbrains.annotations.**

-keepattributes *Annotation*,InnerClasses,EnclosingMethod,Signature

-keepclassmembers class app.yal.fit.**$$serializer { *; }
-keepclasseswithmembers class app.yal.fit.** {
    public static ** Companion;
}
-keepclasseswithmembers class app.yal.fit.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum app.yal.fit.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Compose draws through reflection-free code, but the runtime keeps a few
# synthetic classes alive by name.
-keepclassmembers class androidx.compose.runtime.** {
    <init>(...);
}
