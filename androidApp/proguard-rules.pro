# kotlinx.serialization: keep the generated serializers of the stored state.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.jesuslcorominas.aim.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.jesuslcorominas.aim.**$$serializer { *; }
# Ktor and OkHttp reference optional classes that are not on Android.
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
