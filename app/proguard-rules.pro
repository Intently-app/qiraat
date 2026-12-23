# R8 rules for the release build. The libraries (Hilt, Room, Media3, kotlinx.serialization,
# Navigation, Wear) ship their own consumer rules, and our serialization always goes through the
# compiler-generated serializers, so nothing of ours needs keeping by name.

# Readable stack traces in Play's crash reports: keep line numbers (the mapping file R8 writes,
# uploaded with the bundle, restores the names) and hide the source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Glance draws the widgets in WorkManager, which makes its input mergers by reflection. WorkManager's own
# rule keeps the class but, under R8's full mode, not its constructor: without this every widget stays empty,
# in the release build only.
-keep class * extends androidx.work.InputMerger { <init>(); }

# Glance tells widgets apart by their class, and remembers its name on the phone from one version to the next.
# R8 would otherwise merge them into one class, and each would show what the last one drawn shows.
-keep class * extends androidx.glance.appwidget.GlanceAppWidget

# What a widget's button does is made by reflection too; without its constructor a tap does nothing.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
