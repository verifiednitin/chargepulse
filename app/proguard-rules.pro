# Keep Room entities and DataStore model classes cleanly
-keepclassmembers class * extends androidx.room.RoomDatabase {
    void <init>();
}
