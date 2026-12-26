# Keep JNI bridge methods called from libmoddy_bridge.so
-keep class com.moddy.moddylauncher.android.runtime.NativeGameBridge { *; }
-keep class com.moddy.moddylauncher.android.controls.** { *; }
-keep class com.moddy.moddylauncher.android.game.** { *; }
