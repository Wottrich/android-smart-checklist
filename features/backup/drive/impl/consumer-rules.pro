# Google Drive backup provider (issue #94).
# kotlinx-serialization ships consumer rules for @Serializable classes; keep the
# Drive wire models explicitly so backup/restore survive R8 in minified
# release builds.
-keepclassmembers class wottrich.github.io.smartchecklist.backup.drive.api.** {
    *** Companion;
}
-keepclasseswithmembers class wottrich.github.io.smartchecklist.backup.drive.api.** {
    kotlinx.serialization.KSerializer serializer(...);
}
