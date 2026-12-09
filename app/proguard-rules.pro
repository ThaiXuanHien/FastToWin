# Room 2.2.5 keeps the generated WorkManager database class name, but its
# consumer rule omits the no-argument constructor called by Room.getGeneratedImplementation.
# R8 full mode removes that constructor unless it is explicitly retained.
-keepclassmembers class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}

# Firebase discovers its components by reflection: FirebaseInitProvider reads each
# ComponentRegistrar class name from the manifest and calls its no-argument constructor.
# R8 full mode removed CrashlyticsRegistrar.<init>(), so Crashlytics never started in
# release builds ("Could not instantiate ...CrashlyticsRegistrar" in logcat).
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
}
