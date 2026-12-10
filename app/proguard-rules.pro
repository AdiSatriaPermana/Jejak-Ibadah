# =====================================================================
# Aturan R8/ProGuard untuk Jejak Ibadah (fix keamanan S7)
# ---------------------------------------------------------------------
# File ini berisi aturan KEEP khusus app. Aturan default Android sudah
# disertakan otomatis lewat proguard-android-optimize.txt di build.gradle.kts.
#
# Prinsip: tulis aturan sesedikit mungkin. Semakin sedikit -keep,
# semakin agresif R8 menghapus/mengubah kode (bagus untuk keamanan).
# Library Room, Compose, DataStore, WorkManager, dan Play Services sudah
# membawa consumer rules masing-masing — tidak perlu diulang di sini.
# =====================================================================

# --- Kotlin metadata (dibutuhkan library yang membaca anotasi Kotlin) ---
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses,EnclosingMethod

# --- Anotasi yang harus bertahan di runtime ---
-keepattributes RuntimeVisibleAnnotations
-keepattributes RuntimeInvisibleAnnotations

# --- Debugging: pertahankan nama file & baris di stacktrace release ---
# (agar crash report tetap bisa dibaca; tidak membocorkan logika app)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- Kelas yang diakses lewat mekanisme Android yang tidak terlihat R8 ---

# Parcelable: field CREATOR wajib ada (framework memakai Class.forName)
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator CREATOR;
}

# Enum: metode values()/valueOf() memakai refleksi
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# View: konstruktur (int)/(Context) dipanggil inflate dari XML
-keepclassmembers class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# --- Json/org.json: JSONObject dari framework Android, tidak perlu aturan ---

# --- Catatan S7 + S9 (jujur) ---
# R8 MENGHAPUS & MENGUBAH NAMA kode, tetapi TAK mengenkripsi string literal.
# Nilai BuildConfig.TURSO_AUTH_TOKEN tetap terbaca sebagai string di dex —
# sejak S9 nilai itu bukan lagi kredensial database: token Turso asli hanya
# hidup sebagai secret server di proxy Cloudflare Worker (lihat proxy/), dan
# APK hanya membawa app key yang dibatasi allowlist SQL + rate-limit login
# server-side. R8 tetap menaikkan barier reverse-engineering di sini.
