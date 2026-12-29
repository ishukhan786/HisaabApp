# R8 / ProGuard rules for HisaabApp release builds

# Keep AndroidX WorkManager worker classes instantiated via reflection
-keep class com.ishtiaquddin.hisaab.data.ChatNotificationWorker { *; }

# Keep Firebase Messaging service instantiated by Android framework
-keep class com.ishtiaquddin.hisaab.data.HisaabFirebaseMessagingService { *; }

# OkHttp optional platform / Conscrypt / BouncyCastle / OpenJSSE references
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.invoke.**
