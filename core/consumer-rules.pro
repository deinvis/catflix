# Consumer proguard rules for :core module
-keep class kotlin.coroutines.jvm.internal.SpillingKt { *; }
-keep class com.dokar.quickjs.** { *; }
-keep class com.catflix.core.sync.supabase.** { *; }
-keepclassmembers class com.catflix.core.sync.supabase.** { *; }
