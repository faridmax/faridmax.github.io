# Règles R8 propagées à l'application : garder les serializers générés du modèle sauvegardé.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers @kotlinx.serialization.Serializable class com.coinche.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.coinche.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.coinche.**$$serializer { *; }
-keepnames class com.coinche.domain.model.** { *; }
