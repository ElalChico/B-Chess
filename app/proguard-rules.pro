# Keep chess engine and bluetooth
-keep class com.chessbt.** { *; }
-dontwarn org.json.**

# --- Reglas para R8 (minificacion) ---
# Los enums de la app se guardan por NOMBRE en SharedPreferences y se restauran
# con Enum.valueOf(). R8 podria renombrar las constantes y perder los ajustes
# del usuario, asi que se conservan sus nombres.
-keepclassmembers enum com.bchess.android.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public static **[] $VALUES;
    public static ** *;
}

# org.json viene del propio Android: R8 avisa de clases ausentes.
-dontwarn org.json.**
