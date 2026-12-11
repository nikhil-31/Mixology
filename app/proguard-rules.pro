# Add project specific ProGuard rules here.

-keepattributes Signature
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Gson models used by Retrofit, Room converters, and the bundled catalog seed
-keep class com.capstone.nik.mixology.Network.remoteModel.** { *; }
-keep class com.capstone.nik.mixology.data.CatalogSeedPayload { *; }
-keep class com.capstone.nik.mixology.data.CatalogSeedDrink { *; }
-keep class com.capstone.nik.mixology.ui.model.IngredientMeasure { *; }

# Gson models outside remoteModel. Gson reads and writes these by field name through
# reflection, so the fields keep their names and the constructors stay for it to call.
# Request and response bodies declared beside their Retrofit service:
-keep class com.capstone.nik.mixology.Network.BarStateDto { <fields>; <init>(...); }
-keep class com.capstone.nik.mixology.Network.BarIngredientsBody { <fields>; <init>(...); }
-keep class com.capstone.nik.mixology.Network.BarIngredientBody { <fields>; <init>(...); }
-keep class com.capstone.nik.mixology.Network.RatingDto { <fields>; <init>(...); }
-keep class com.capstone.nik.mixology.Network.RatingWrite { <fields>; <init>(...); }
-keep class com.capstone.nik.mixology.Network.RemoteShoppingItem { <fields>; <init>(...); }
-keep class com.capstone.nik.mixology.Network.RemoteShoppingTrip { <fields>; <init>(...); }
-keep class com.capstone.nik.mixology.Network.ShoppingTripWrite { <fields>; <init>(...); }
-keep class com.capstone.nik.mixology.Network.SavedSyncDto { <fields>; <init>(...); }
-keep class com.capstone.nik.mixology.Network.NoteBody { <fields>; <init>(...); }
# Sent to the server and stored as JSON in the shopping_trips table:
-keep class com.capstone.nik.mixology.data.ShoppingTripItem { <fields>; <init>(...); }
# Stored as JSON in the shopping_sync preferences (a private class in ShoppingSync.kt):
-keep class com.capstone.nik.mixology.repository.ShoppingBase { <fields>; <init>(...); }

# Anything else Gson maps by annotation, enum constants included, keeps those members.
-keepclassmembers class * {
  @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

-keep class * implements android.os.Parcelable {
  public static final android.os.Parcelable$Creator *;
}

-dontwarn okio.**
-dontwarn okhttp3.**
-dontwarn retrofit2.Platform$Java8
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
# Play review ktx references a compile-time-only annotation that is not shipped at runtime.
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite
