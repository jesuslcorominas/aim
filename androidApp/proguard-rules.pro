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
# ML Kit finds its component registrars by name from the manifest and builds them by reflection.
# firebase-components 16.1.0 (pulled in by ML Kit) keeps only the classes, and R8 full mode then
# drops their no-arg constructors: ML Kit fails to start and InputImage.fromFilePath crashes.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
