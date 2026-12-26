-dontwarn org.slf4j.**
-dontwarn java.lang.management.**

# The QR scanner (ML Kit) creates its registrars by reflection. The rule shipped with the library keeps the
# classes but not their constructors, which R8 full mode then removes: the scan button crashed in release builds.
-keep class * implements com.google.firebase.components.ComponentRegistrar { void <init>(); }
