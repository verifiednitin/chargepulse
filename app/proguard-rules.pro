# Keep Room Database constructor
-keepclassmembers class * extends androidx.room.RoomDatabase {
    void <init>();
}

# Keep AppWidgetProvider and Service components referenced by AndroidManifest
-keep class com.nitinindore99.chargepulse.widget.ChargePulseWidgetProvider
-keep class com.nitinindore99.chargepulse.service.ChargeMonitorService
-keep class com.nitinindore99.chargepulse.service.BootCompletedReceiver
