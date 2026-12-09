package app.xercizleyici.data.repo

import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.OwnCard
import app.xercizleyici.data.SourceApp
import kotlinx.coroutines.flow.Flow

/** Which apps are read for bank notifications, and which cards are the user's own. */
class SourceRepository(
    private val db: AppDatabase,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    fun observeApps(): Flow<List<SourceApp>> = db.sourceAppDao().observeAll()

    suspend fun state(pkg: String): String? = db.sourceAppDao().get(pkg)?.state

    suspend fun setState(pkg: String, state: String, label: String?) {
        db.sourceAppDao().upsert(SourceApp(pkg, state, label, now()))
    }

    fun observeCards(): Flow<List<OwnCard>> = db.ownCardDao().observeAll()

    suspend fun ownCards(): Set<String> = db.ownCardDao().all().map { it.last4 }.toSet()

    suspend fun addOwnCard(last4: String, bankLabel: String?, auto: Boolean) {
        val dao = db.ownCardDao()
        if (auto) dao.insertIgnore(OwnCard(last4, bankLabel, auto, now())) else dao.upsert(OwnCard(last4, bankLabel, auto, now()))
    }

    suspend fun removeOwnCard(last4: String) {
        db.ownCardDao().markRemoved(last4)
    }
}
