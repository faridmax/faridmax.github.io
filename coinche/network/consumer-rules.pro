# La désérialisation Firebase (CustomClassMapper) passe par la réflexion : garder les DTO tels quels.
-keep class com.coinche.protocol.dto.** { *; }
-keepclassmembers class com.coinche.protocol.dto.** {
    <init>();
    public *** get*();
    public void set*(***);
}
