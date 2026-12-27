-keepattributes JavascriptInterface,*Annotation*,Signature,Exceptions,InnerClasses
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Razorpay Checkout SDK rules
-dontwarn com.razorpay.**
-keep class com.razorpay.** { *; }
-optimizations !method/inlining/*

# Retrofit & Gson DTO models
-keep class com.safar.** { *; }
