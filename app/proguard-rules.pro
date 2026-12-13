# Keep Android framework entry points declared in AndroidManifest.xml.
-keep public class com.modira.app.SplashActivity { public <init>(); }
-keep public class com.modira.app.MainActivity { public <init>(); }
-keep public class com.modira.app.AlarmRingActivity { public <init>(); }
-keep public class com.modira.app.ReminderReceiver { public <init>(); }
-keep public class com.modira.app.BootReceiver { public <init>(); }
-keep public class com.modira.app.ShareProvider { public <init>(); }
# Keep database schema helpers and model entry points stable.
-keep class com.modira.app.DBHelper { *; }
-keep class com.modira.app.Jalali { *; }
-dontwarn org.json.**

# LiteRT-LM runtime and Kotlin bridge
-keep class com.modira.app.LocalLlm { *; }
-keep class com.modira.app.AiResponseCallback { *; }
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlin.**
-dontwarn kotlinx.coroutines.**
