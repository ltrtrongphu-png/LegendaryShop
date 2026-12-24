-dontshrink
-dontoptimize
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions
-keep public class com.example.legendaryshop.LegendaryShop { *; }
-keep class com.example.legendaryshop.premium.PremiumEditionFeatures {
    public <init>(com.example.legendaryshop.LegendaryShop);
}
-keepclassmembers class * { @org.bukkit.event.EventHandler <methods>; }
-dontwarn
