package com.capstone.nik.mixology.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.capstone.nik.mixology.Network.RemoteShoppingTrip
import com.capstone.nik.mixology.Network.ShoppingTripService
import com.capstone.nik.mixology.Network.ShoppingTripWrite
import com.capstone.nik.mixology.data.Session
import com.capstone.nik.mixology.data.SessionStore
import com.capstone.nik.mixology.data.ShoppingTrip
import com.capstone.nik.mixology.data.ShoppingTripDao
import com.capstone.nik.mixology.data.ShoppingTripEntity
import com.capstone.nik.mixology.data.ShoppingTripItem
import com.capstone.nik.mixology.data.encodeTripItems
import com.capstone.nik.mixology.data.parseIsoMillis
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.util.Collections.synchronizedSet
import javax.inject.Inject
import javax.inject.Singleton

/** Shopping trips recorded by Done shopping, kept on the device and the account. */
interface ShoppingTripRepository {
    /** Newest first. */
    val trips: Flow<List<ShoppingTrip>>

    /** Saves the trip here straight away and sends it to the account in the background. */
    suspend fun record(items: List<ShoppingTripItem>): ShoppingTrip

    /** Removes the trip here and from the account. */
    suspend fun delete(id: Long)

    /** Sends trips recorded offline, then pulls the account's trips. */
    suspend fun sync(): Boolean

    companion object {
        /** For tests and previews: trips stay in memory. */
        fun inMemory(): ShoppingTripRepository = InMemoryShoppingTrips()
    }
}

private class InMemoryShoppingTrips : ShoppingTripRepository {
    private val state = MutableStateFlow<List<ShoppingTrip>>(emptyList())
    private var nextId = 1L
    override val trips: Flow<List<ShoppingTrip>> = state.asStateFlow()

    override suspend fun record(items: List<ShoppingTripItem>): ShoppingTrip {
        val trip = ShoppingTrip(nextId++, null, System.currentTimeMillis(), items)
        state.value = listOf(trip) + state.value
        return trip
    }

    override suspend fun delete(id: Long) {
        state.value = state.value.filterNot { it.id == id }
    }

    override suspend fun sync() = true
}

@Singleton
class NetworkShoppingTripRepository internal constructor(
    private val service: ShoppingTripService,
    private val dao: ShoppingTripDao,
    private val sessionStore: SessionStore,
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) : ShoppingTripRepository {

    @Inject
    constructor(
        service: ShoppingTripService,
        dao: ShoppingTripDao,
        sessionStore: SessionStore,
        @ApplicationContext context: Context,
    ) : this(
        service,
        dao,
        sessionStore,
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
    )

    private val lock = Mutex()
    private val runs = SharedRun<Boolean>(scope)

    /**
     * Server ids of trips deleted here that the server still has, until the
     * delete goes through. Kept in [prefs] so an offline delete isn't undone by
     * the next pull, even after a restart.
     */
    private val deleted: MutableSet<Long> = synchronizedSet(loadDeleted())

    init {
        scope.launch {
            // Signing in (or starting signed in) brings the account's trips down; a renewed token doesn't.
            sessionStore.account.collect { account ->
                if (account != null) {
                    // A sync the history screen has already started will do.
                    sync(fresh = false)
                } else {
                    runs.forget()
                    if (sessionStore.signedOut()) {
                        // Signed out: this account's trips, sent or not, leave the device.
                        // An expired session keeps them for when the same account signs back in.
                        lock.withLock {
                            dao.deleteAll()
                            prefs.edit().remove(KEY_ACCOUNT).apply()
                            forgetDeletes()
                        }
                    }
                }
            }
        }
    }

    override val trips: Flow<List<ShoppingTrip>> = dao.observeEntities().map { rows -> rows.map { it.toTrip() } }

    override suspend fun record(items: List<ShoppingTripItem>): ShoppingTrip {
        val entity = ShoppingTripEntity(at = now(), items = encodeTripItems(items))
        val id = dao.insert(entity)
        scope.launch { lock.withLock { runCatchingNetwork { pushPending() } } }
        return entity.copy(id = id).toTrip()
    }

    override suspend fun delete(id: Long) {
        val row = dao.get(id) ?: return
        dao.delete(id)
        val remoteId = row.remoteId ?: return
        markDeleted(remoteId)
        scope.launch { runCatchingNetwork { deleteRemote(remoteId) } }
    }

    override suspend fun sync(): Boolean = sync(fresh = true)

    /** With [fresh] false, a sync already on its way for this account is waited for instead of starting another. */
    private suspend fun sync(fresh: Boolean): Boolean {
        val session = sessionStore.current() ?: return true
        return runs.run(session.accountState(), join = !fresh) {
            lock.withLock {
                runCatchingNetwork {
                    val account = account(session)
                    val claimed = prefs.getString(KEY_ACCOUNT, null)
                    // Another account's history must not show, or be sent up as this one's.
                    if (claimed != null && claimed != account) {
                        dao.deleteAll()
                        forgetDeletes()
                    }
                    prefs.edit().putString(KEY_ACCOUNT, account).apply()
                    pushPending()
                    synchronized(deleted) { deleted.toList() }.forEach { deleteRemote(it) }
                    val response = service.trips()
                    if (!response.isSuccessful) throw HttpException(response)
                    val remote = response.body().orEmpty().filterNot { synchronized(deleted) { it.id in deleted } }
                    dao.applyRemote(remote.map { it.toEntity() })
                }
            }
        }
    }

    private suspend fun pushPending() {
        if (sessionStore.current() == null) return
        dao.pending().forEach { row ->
            val response = service.add(ShoppingTripWrite(row.toTrip().items))
            if (!response.isSuccessful) throw HttpException(response)
            val stored = response.body() ?: return@forEach
            if (dao.get(row.id) == null) {
                // Deleted (or undone) while it was on its way: take it back off the account.
                markDeleted(stored.id)
                deleteRemote(stored.id)
            } else {
                dao.setRemoteId(row.id, stored.id)
            }
        }
    }

    /** Deletes the trip on the server; one it no longer has counts as deleted. */
    private suspend fun deleteRemote(remoteId: Long) {
        val response = service.delete(remoteId)
        if (!response.isSuccessful && response.code() != HTTP_NOT_FOUND) throw HttpException(response)
        synchronized(deleted) {
            deleted.remove(remoteId)
            persistDeletes()
        }
    }

    private fun markDeleted(remoteId: Long) {
        synchronized(deleted) {
            deleted.add(remoteId)
            persistDeletes()
        }
    }

    private fun forgetDeletes() {
        synchronized(deleted) {
            deleted.clear()
            persistDeletes()
        }
    }

    private fun loadDeleted(): MutableSet<Long> =
        prefs.getStringSet(KEY_DELETED, emptySet()).orEmpty().mapNotNullTo(mutableSetOf()) { it.toLongOrNull() }

    /** Call while holding the [deleted] monitor. */
    private fun persistDeletes() {
        prefs.edit().putStringSet(KEY_DELETED, deleted.map { it.toString() }.toSet()).apply()
    }

    private fun RemoteShoppingTrip.toEntity() = ShoppingTripEntity(
        remoteId = id,
        at = parseIsoMillis(at) ?: now(),
        items = encodeTripItems(items),
    )

    private fun account(session: Session) = session.uid.ifEmpty { session.email }

    /** False when [block] failed; the failure is logged and left for the next sync. */
    private suspend fun runCatchingNetwork(block: suspend () -> Unit): Boolean {
        return try {
            block()
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // Offline or signed out: trips stay here, and the next sync sends them.
            Log.w(TAG, "Shopping trip sync failed", error)
            false
        }
    }

    private companion object {
        const val TAG = "ShoppingTrips"
        const val PREFS = "shopping_trips"
        const val KEY_DELETED = "deleted"
        const val KEY_ACCOUNT = "account"
        const val HTTP_NOT_FOUND = 404
    }
}
