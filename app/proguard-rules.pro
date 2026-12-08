# ============================================================
# U-Panel - ProGuard / R8 rules - حماية الـ APK من الفك
# الملف ده بيشوّه الكود (Obfuscation) وبيصغّر الـ APK
# مكانه: app / proguard-rules.pro
# ولازم يتفعّل من build.gradle:
#   buildTypes {
#       release {
#           minifyEnabled true
#           shrinkResources true
#           proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
#       }
#   }
# ============================================================

# --- أساسيات التشويش ---
-dontwarn
-dontpreverify
-allowaccessmodification
-repackageclasses ''
-overloadaggressively
-useuniqueclassmembernames
-keepattributes Exceptions,InnerClasses,EnclosingMethod

# اخفي اسم ملف السورس في الـ StackTrace - عشان اللي يفك ميلاقيش اسامي ملفات حقيقية
-renamesourcefileattribute ProGuard
-keepattributes SourceFile,LineNumberTable

# --- الأنشطة والـ Components اللي النظام بيناديها بالاسم - تفضل زي ما هي ---
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
-keep public class * extends android.app.Application
-keep public class * extends android.app.Fragment
-keep public class * extends androidx.fragment.app.Fragment
-keep public class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# --- JSch (SSH / SFTP) - مكتبة الزرع - لازم تفضل كاملة ---
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**
-keepclassmembers class com.jcraft.jsch.** { *; }

# --- الـ Native Methods - متتشوّهش ---
-keepclasseswithmembernames class * {
    native <methods>;
}

# --- الـ Serializable / Parcelable ---
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# --- الـ Enum ---
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- الـ R8 ميحذفش الكلاسات اللي بتتنده بالـ Reflection من الـ Manifest ---
-keep public class com.uscript.web.** { *; }

# --- الـ Log - شيل كل الـ Log.d / Log.i / Log.v من نسخة الريليز ---
# (الـ Log.e بيفضل عشان تعرف الأخطاء - لو عايز تشيله كله شيل السطرين اللي تحته وخليك على دول بس)
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int i(...);
    public static int v(...);
    public static int println(...);
}

# --- ممنوع الـ Debugging ---
-dontoptimize class * {
    public static void main(java.lang.String[]);
}
