# Keep source file names and line numbers for readable crash stack traces in debug logs
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Android Auto Car App Library services & session classes
-keep class dev.dashcast.app.car.** { *; }
-keep class dev.dashcast.app.DashCastApplication { *; }
-keep class dev.dashcast.app.mirror.ScreenMirrorService { *; }
-keep class dev.dashcast.app.mirror.MirrorAccessibilityService { *; }
-keep class dev.dashcast.app.mirror.MirrorConsentActivity { *; }
-keep class dev.dashcast.app.media.DashCastMediaListenerService { *; }
