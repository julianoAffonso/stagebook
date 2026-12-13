# Release compactado (R8). Hilt, Compose e kotlinx.serialization trazem as próprias regras; estas
# garantem as classes salvas no stagebook.json e as rotas de navegação (que viram JSON por nome).
-keep @kotlinx.serialization.Serializable class br.app.stagebook.** { *; }
-keepclassmembers class br.app.stagebook.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum br.app.stagebook.** { *; }

# PdfBox-Android without BouncyCastle (left out on purpose: password PDFs are refused before PdfBox opens them)
-dontwarn org.bouncycastle.**
-dontwarn com.gemalto.jp2.**

# No log on the devices (user, 13/12: the Fire HD 10 is weak): every android.util.Log call leaves the release. A serious
# error goes by itself to the maker's topic instead (data/ErrorReports). The audio engine's own lines (C, only when the
# USB interface opens or changes) are not touched here.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static boolean isLoggable(...);
}

# An error report is only worth reading with real names and lines in it (the code is public anyway)
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
