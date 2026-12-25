# R8 rules for the release build. The app has no reflection-based dependencies
# (no Room, no serialization runtime, no WebView JS bridges), so the defaults
# from proguard-android-optimize.txt are sufficient; keep rules only if a future
# dependency requires them.
