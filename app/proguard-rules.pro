# Add project specific ProGuard rules here.

-keepattributes Signature
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Gson models used by Retrofit and Room converters
-keep class com.capstone.nik.mixology.Network.remoteModel.** { *; }
-keep class com.capstone.nik.mixology.ui.model.IngredientMeasure { *; }
# Gson bodies declared beside their Retrofit services, and JSON the app keeps on the device.
# Without these R8 renames their fields, and the JSON keys with them (NoteBody.notes went out as "a").
-keep class com.capstone.nik.mixology.Network.BarStateDto { <fields>; }
-keep class com.capstone.nik.mixology.Network.BarIngredientsBody { <fields>; }
-keep class com.capstone.nik.mixology.Network.BarIngredientBody { <fields>; }
-keep class com.capstone.nik.mixology.Network.RatingDto { <fields>; }
-keep class com.capstone.nik.mixology.Network.RatingWrite { <fields>; }
-keep class com.capstone.nik.mixology.Network.SavedSyncDto { <fields>; }
-keep class com.capstone.nik.mixology.Network.NoteBody { <fields>; }
-keep class com.capstone.nik.mixology.Network.RemoteShoppingItem { <fields>; }
-keep class com.capstone.nik.mixology.Network.RemoteShoppingTrip { <fields>; }
-keep class com.capstone.nik.mixology.Network.ShoppingTripWrite { <fields>; }
-keep class com.capstone.nik.mixology.data.ShoppingTripItem { <fields>; }
-keep class com.capstone.nik.mixology.repository.ShoppingBase { <fields>; }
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
