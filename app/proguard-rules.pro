# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Spotify App Remote uses Gson by default; the optional Jackson mapper is not used.
# Limit missing-class warnings to the two unused Jackson base classes and SDK annotation.
-dontwarn com.fasterxml.jackson.databind.deser.std.StdDeserializer
-dontwarn com.fasterxml.jackson.databind.ser.std.StdSerializer
-dontwarn com.spotify.base.annotations.NotNull

# Spotify protocol models are deserialized reflectively by Gson. Preserve their fields
# and names in minified RELEASE builds so that player-state events remain readable.
-keep class com.spotify.protocol.types.** { *; }

# App Remote instantiates its Spotify locator by reflection (Class.forName + public constructor).
# R8 can otherwise staticize ReleaseSpotifyLocator and remove its constructor/interface,
# making the release build fail before it even attempts Spotify authorization.
# Keep the relatively small App Remote SDK intact; the application remains minified.
-keep class com.spotify.android.appremote.** { *; }

# Keep SDK exception names readable in production diagnostics.
-keepnames class com.spotify.** extends java.lang.Throwable
