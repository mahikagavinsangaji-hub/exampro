# ExamPro ProGuard / R8 Release Rules

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve WebView callbacks & custom WebView view subclass
-keepclassmembers class * extends android.webkit.WebViewClient {
    public *;
}
-keepclassmembers class * extends android.webkit.WebChromeClient {
    public *;
}
-keepclassmembers class * extends android.webkit.WebView {
    public *;
}

# Preserve enums used in UI state / policy checks
-keepclassmembers enum com.example.data.* {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
