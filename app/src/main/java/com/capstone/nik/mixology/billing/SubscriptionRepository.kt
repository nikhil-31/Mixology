package com.capstone.nik.mixology.billing

import com.capstone.nik.mixology.Network.BillingService
import com.capstone.nik.mixology.Network.remoteModel.BillingStatusDto
import com.capstone.nik.mixology.Network.remoteModel.ChatCreditsDto
import com.capstone.nik.mixology.Network.remoteModel.PlayVerifyRequest
import com.capstone.nik.mixology.data.SessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import com.capstone.nik.mixology.runCatchingCancellable

/** What the signed-in account may use. */
sealed interface Access {
    /** Not known yet (first launch before `/billing/status` answers). */
    data object Unknown : Access
    data class Trial(val daysLeft: Int) : Access
    data class Subscribed(val productId: String?, val expiresAt: String?) : Access
    /** The trial ended and there is no subscription: the app shows only the paywall. */
    data object Free : Access
}

/** Ada chat credits left this month; [resetsAt] is midnight UTC on the 1st. */
data class ChatCredits(val remaining: Int, val limit: Int, val resetsAt: Date?) {
    companion object {
        /** Null when the server doesn't meter chat. */
        fun from(dto: ChatCreditsDto?): ChatCredits? {
            if (dto == null || dto.unlimited) return null
            return ChatCredits(dto.remaining, dto.limit, parseDay(dto.resetsAt))
        }

        /** Reads the day of an ISO timestamp such as `2026-11-01T00:00:00+00:00`. */
        private fun parseDay(value: String?): Date? {
            val day = value?.take(10) ?: return null
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            return try {
                format.parse(day)
            } catch (_: ParseException) {
                null
            }
        }
    }
}

/**
 * The account's subscription state. The backend decides access; this keeps
 * the app in sync with it and sends store purchases there to be verified.
 */
@Singleton
class SubscriptionRepository @Inject constructor(
    private val billingService: BillingService,
    private val storeBilling: StoreBilling,
    private val sessionStore: SessionStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _access = MutableStateFlow(accessFor(sessionStore.current()?.access))
    val access: StateFlow<Access> = _access.asStateFlow()

    private val _chatCredits = MutableStateFlow<ChatCredits?>(null)
    /** Ada credits left this month; null until known, or when chat isn't metered. */
    val chatCredits: StateFlow<ChatCredits?> = _chatCredits.asStateFlow()

    /** Set when the user opens the paywall themselves, e.g. during the trial. */
    private val paywallRequested = MutableStateFlow(false)

    /** True when the paywall must cover the app: no access left, or the user asked for it. */
    val showPaywall: StateFlow<Boolean> = combine(_access, paywallRequested) { access, requested ->
        access is Access.Free || requested
    }.stateIn(scope, SharingStarted.Eagerly, _access.value is Access.Free)

    /** The `/billing/status` request on its way, and whose account it is for. */
    private class StatusRequest(val uid: String, val load: Deferred<Unit>)

    private val statusLock = Any()
    private var statusRequest: StatusRequest? = null

    /** Store product ids to sell, from the backend. */
    var products: List<String> = DEFAULT_PRODUCTS
        private set

    init {
        scope.launch {
            sessionStore.session.collect { session ->
                if (session == null) {
                    _access.value = Access.Unknown
                    _chatCredits.value = null
                    paywallRequested.value = false
                }
            }
        }
        scope.launch {
            storeBilling.purchaseUpdates.collect { purchase ->
                runCatchingCancellable { recordPurchase(purchase) }
            }
        }
    }

    /**
     * Reloads access from the backend; keeps the last known value when offline. A call made
     * while another is waiting on the backend shares that answer instead of asking twice,
     * as when sign-in and the activity's resume both refresh on a cold start.
     */
    suspend fun refresh(): Access = reload(joinInFlight = true)

    /**
     * [joinInFlight] false is for after a purchase was verified: a request already on its way
     * may predate the purchase, so a new one is made once that has finished.
     */
    private suspend fun reload(joinInFlight: Boolean): Access {
        val uid = sessionStore.current()?.uid ?: return Access.Unknown
        val load = synchronized(statusLock) {
            val running = statusRequest?.takeIf { it.uid == uid && it.load.isActive }
            if (running != null && joinInFlight) {
                running.load
            } else {
                // In the repository's scope, so one caller leaving doesn't fail the others.
                val load = scope.async(start = CoroutineStart.LAZY) {
                    running?.load?.join()
                    loadStatus(uid)
                }
                statusRequest = StatusRequest(uid, load)
                load
            }
        }
        // Started out here, so nothing it sets off runs while the lock is held.
        load.start()
        load.await()
        return _access.value
    }

    private suspend fun loadStatus(uid: String) {
        try {
            val status = billingService.status()
            // Not for an account that signed out, or changed, while the backend was answering.
            if (sessionStore.current()?.uid == uid) apply(status)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Offline or a server error: keep what we had.
        }
    }

    /**
     * On launch and on resume: refresh, and if the trial has ended, quietly
     * re-check this device's Play purchases in case a renewal was missed.
     */
    suspend fun refreshOnLaunch() {
        if (refresh() is Access.Free) {
            runCatchingCancellable { restore() }
        }
    }

    /** Sends a completed store purchase to the backend, then reloads access. */
    suspend fun recordPurchase(purchase: StorePurchase): Access {
        billingService.verifyPlay(PlayVerifyRequest(purchase.token, purchase.productId))
        return reload(joinInFlight = false)
    }

    /**
     * Restore purchases: verifies every active subscription the store account
     * owns. Returns true when the account ends up subscribed.
     */
    suspend fun restore(): Boolean {
        var unchecked: Exception? = null
        for (purchase in storeBilling.ownedPurchases()) {
            try {
                billingService.verifyPlay(PlayVerifyRequest(purchase.token, purchase.productId))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                // One bad purchase (e.g. owned by another account) shouldn't stop the rest.
                if (error.isTransient()) unchecked = error
            }
        }
        val subscribed = reload(joinInFlight = false) is Access.Subscribed
        // A purchase the backend never got to look at isn't "nothing to restore".
        if (!subscribed) unchecked?.let { throw it }
        return subscribed
    }

    /** The server answered 403 "Subscription required": show the paywall now, then confirm. */
    fun requireSubscription() {
        _access.value = Access.Free
        scope.launch { refresh() }
    }

    /** An Ada reply reported the credits left after it. */
    fun updateChatCredits(credits: ChatCreditsDto?) {
        if (credits != null) _chatCredits.value = ChatCredits.from(credits)
    }

    /** The server answered 402: this month's Ada credits are spent. */
    fun markChatCreditsSpent() {
        _chatCredits.value = _chatCredits.value?.copy(remaining = 0)
    }

    fun openPaywall() {
        paywallRequested.value = true
    }

    fun closePaywall() {
        paywallRequested.value = false
    }

    fun accountId(): String = sessionStore.current()?.uid.orEmpty()

    private fun apply(status: BillingStatusDto) {
        val access = when (status.access) {
            "subscribed" -> Access.Subscribed(status.subscription?.productId, status.subscription?.expiresAt)
            "trial" -> Access.Trial(status.trialDaysLeft)
            "free" -> Access.Free
            else -> Access.Unknown
        }
        _access.value = access
        if (access is Access.Subscribed) paywallRequested.value = false
        if (status.products.isNotEmpty()) products = status.products
        _chatCredits.value = ChatCredits.from(status.chatCredits)
        sessionStore.updateAccess(status.access)
    }

    private fun accessFor(cached: String?): Access = when (cached) {
        "free" -> Access.Free
        "subscribed" -> Access.Subscribed(null, null)
        "trial" -> Access.Trial(0)
        else -> Access.Unknown
    }

    companion object {
        val DEFAULT_PRODUCTS = listOf("mixology_premium_monthly", "mixology_premium_yearly")
    }
}

/** True when the backend couldn't be reached or broke, rather than answering no. */
fun Throwable.isTransient(): Boolean =
    this is IOException || (this is HttpException && code() >= 500)

/** Days before the paywall, once the trial is close enough to its end to say so; null otherwise. */
fun trialEndingDays(access: Access): Int? =
    (access as? Access.Trial)?.daysLeft?.takeIf { it in 1..TRIAL_WARNING_DAYS }

/** How many days before the trial ends Home starts counting down. */
const val TRIAL_WARNING_DAYS = 3
