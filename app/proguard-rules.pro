# Keep Application, Activities, all 12 Widgets, and BroadcastReceivers
-keep class com.makmirza.addon.MakmirzaAddonApp { *; }
-keep class com.makmirza.addon.widgets.** { *; }
-keep class com.makmirza.addon.receivers.** { *; }
-keep class com.makmirza.addon.ui.MainActivity { *; }
-keep class com.makmirza.addon.ui.TasbeehBlackActivity { *; }
-keep class com.makmirza.addon.registry.** { *; }

# Keep WorkManager CoroutineWorker & AGP 9 R8 Full-Mode Room/WorkDatabase constructors
-keep class com.makmirza.addon.workers.WidgetRefreshWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.room.RoomDatabase { void <init>(); }
-keep class androidx.work.impl.WorkDatabase { *; }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class androidx.work.impl.model.** { *; }
-keep class androidx.startup.** { *; }

# Keep DataStore preferences & protobuf classes intact under R8
-keep class androidx.datastore.** { *; }
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite { *; }

-dontwarn java.lang.invoke.StringConcatFactory
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement

-keep class com.makmirza.addon.workers.OtaCheckWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.makmirza.addon.engines.OtaUpdateManager { *; }

-keep class com.makmirza.addon.widgets.MedicationWidgetProvider { *; }
-keep class com.makmirza.addon.receivers.MedicationAlarmReceiver { *; }
