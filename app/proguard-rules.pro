# Add project specific ProGuard rules here.
# By default, the flags in this file are applied to all build variants.

# Keep data classes for Room
-keepclassmembers class * {
    @androidx.room.* <fields>;
}

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
