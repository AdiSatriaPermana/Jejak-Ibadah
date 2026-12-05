package lat.pam.jejakibadah

import android.app.Application
import lat.pam.jejakibadah.data.local.AppDatabase
import lat.pam.jejakibadah.data.preferences.UserPreferencesRepository
import lat.pam.jejakibadah.data.repository.IbadahRepository

/**
 * Penyedia singleton untuk seluruh lapisan data (Fase 1 — Orang 2).
 *
 * Sebelum kelas ini ada, `AppDatabase.getDatabase()` tidak pernah dipanggil
 * dari mana pun sehingga Room benar-benar tidak pernah aktif. Kini:
 *  - [database]  dibuat lazy saat pertama kali dibutuhkan,
 *  - [preferences] sumber DataStore (sesi, tema, tab, kunci Orang 1),
 *  - [ibadahRepository] satu-satunya pintu data untuk layar Beranda & Jejak.
 *
 * Pengambilan dari Activity/ViewModel:
 * ```kotlin
 * val app = context.applicationContext as JejakIbadahApplication
 * app.ibadahRepository
 * ```
 */
class JejakIbadahApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }

    val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }

    val ibadahRepository: IbadahRepository by lazy {
        IbadahRepository(database.jejakIbadahDao(), preferences)
    }
}
