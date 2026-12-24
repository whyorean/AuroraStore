/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.providers

import android.content.Context
import android.util.Log
import com.aurora.Constants
import com.aurora.extensions.runCatchingCancellable
import com.aurora.gplayapi.android.AndroidLogger
import com.aurora.gplayapi.device.DeviceProfile
import com.aurora.gplayapi.net.HttpEngine
import com.aurora.gplayapi.session.AuthenticatedSession
import com.aurora.gplayapi.session.SessionFactory
import com.aurora.gplayapi.session.TokenType
import com.aurora.store.AuroraApp
import com.aurora.store.BuildConfig.APPLICATION_ID
import com.aurora.store.BuildConfig.VERSION_CODE
import com.aurora.store.BuildConfig.VERSION_NAME
import com.aurora.store.R
import com.aurora.store.data.AccountRepository
import com.aurora.store.data.model.AccountType
import com.aurora.store.data.model.Auth
import com.aurora.store.data.room.AuroraDatabase
import com.aurora.store.data.room.account.Account
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_AUTH_DATA
import com.aurora.store.util.Preferences.PREFERENCE_DISPENSER_URLS
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Headers.Companion.toHeaders
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

@Singleton
class AuthProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
    private val spoofProvider: SpoofProvider,
    private val okHttpClient: OkHttpClient,
    private val httpEngine: HttpEngine,
    private val accountRepository: AccountRepository,
    private val tokenProvider: GoogleAccountTokenProvider,
    private val database: AuroraDatabase
) {
    private val sessionFactory = SessionFactory(httpEngine, AndroidLogger)

    @Volatile
    private var cachedDefault: Account? = null

    private val _sessionRejections = MutableStateFlow(0)
    val sessionRejections = _sessionRejections.asStateFlow()

    @Volatile
    private var lastSessionRejectionAt = 0L

    @Volatile
    private var previousSessionRejectionAt = 0L

    @Volatile
    private var cachedAuthData: AuthenticatedSession? = null

    @Volatile
    private var cacheWarm = false

    /**
     * Completed by the [init] collector's first emission, or when that collector fails, so
     * [currentSession] can tell "not loaded yet" from "no account".
     */
    private val firstLoad = CompletableDeferred<Unit>()

    init {
        AuroraApp.scope.launch {
            try {
                sealCredentialsOnce()
                importLegacyAccountIfNeeded()
                accountRepository.defaultAccount.collect { account ->
                    cachedDefault = account
                    cachedAuthData = decodeAuthData(account)
                    cacheWarm = true
                    firstLoad.complete(Unit)
                }
            } finally {
                firstLoad.complete(Unit)
            }
        }
    }

    /** Default account's session (or `null`). Served from the cache when warm (see [init]). */
    val authData: AuthenticatedSession?
        get() = if (cacheWarm) cachedAuthData else decodeAuthData(defaultAccountSnapshot())

    /** Whether the default account is anonymous. Served from the cache when warm (see [init]). */
    val isAnonymous: Boolean
        get() = defaultAccountSnapshot()?.isAnonymous ?: true

    /**
     * The default account mapped onto a v4 [AuthenticatedSession], for gplayapi v4's
     * [com.aurora.gplayapi.session.AuthSessionSource] contract - resolved several times per API
     * call and documented there as needing to be cheap: no disk, no network, on every
     * invocation. Reads only the [init] collector's cache, suspending until its first emission:
     * `null` means the default account has no usable session, which
     * [com.aurora.gplayapi.session.DefaultPlaySessions] answers by minting an anonymous one.
     * Answering `null` while the cache is still loading would mint one on every cold start that
     * reaches Play before the account database does, such as a deep link into app details.
     */
    internal suspend fun currentSession(): AuthenticatedSession? {
        firstLoad.await()
        return cachedAuthData
    }

    /**
     * The default account: from the in-memory cache when warm, otherwise a one-off blocking query
     * that also runs the legacy import. The cache is kept current by the [init] collector, so the
     * blocking path only runs on the very first read before the first Flow emission.
     */
    private fun defaultAccountSnapshot(): Account? = if (cacheWarm) {
        cachedDefault
    } else {
        runBlocking {
            importLegacyAccountIfNeeded()
            accountRepository.getDefault()
        }
    }

    /**
     * Decodes [Account.authDataJson] as a v4 [AuthenticatedSession].
     *
     * A session persisted before this migration is v3 `AuthData` JSON, a different shape v4
     * cannot read - caught here rather than propagated, and treated the same as "no session":
     * [AuthViewModel]'s existing invalid-session path already re-mints from the plain
     * email/token this class keeps redundantly ([AccountProvider]'s prefs mirror for the
     * default account, [Account.aasToken]/[Account.authToken] for every other one via
     * [refresh]), so this is a one-time, automatic re-login on first use after upgrading,
     * never a hard failure.
     */
    private fun decodeAuthData(account: Account?): AuthenticatedSession? =
        account?.authDataJson?.takeIf { it.isNotBlank() }?.let {
            try {
                json.decodeFromString<AuthenticatedSession>(it)
            } catch (exception: SerializationException) {
                // Not the exception itself: its message quotes the JSON, tokens included
                Log.e(
                    TAG,
                    "Stored session for ${account.id} is not a valid v4 session; treating as " +
                        "signed out (${exception.javaClass.simpleName})"
                )
                null
            }
        }

    fun recordSessionRejection() {
        previousSessionRejectionAt = lastSessionRejectionAt
        lastSessionRejectionAt = System.currentTimeMillis()
        _sessionRejections.update { it + 1 }
    }

    fun clearSessionRejections() {
        previousSessionRejectionAt = 0L
        lastSessionRejectionAt = 0L
    }

    val wasSessionRejected: Boolean
        get() = lastSessionRejectionAt != 0L

    val isSessionRepeatedlyRejected: Boolean
        get() = previousSessionRejectionAt != 0L &&
            lastSessionRejectionAt - previousSessionRejectionAt < SESSION_REJECTION_WINDOW_MS &&
            System.currentTimeMillis() - lastSessionRejectionAt < SESSION_REJECTION_WINDOW_MS

    /**
     * Checks whether saved session is valid or not
     * @throws IOException when Play can't be reached, instead of reporting the session invalid
     */
    suspend fun isSavedAuthDataValid(): Boolean {
        val session = authData ?: return false
        if (!matchesActiveSpoof(session.device, session.locale)) return false
        return sessionFactory.validate(session)
    }

    /**
     * Whether a session built under [device]/[locale] matches the device configuration and
     * locale active right now.
     *
     * Play picks the split APKs it serves from the device configuration uploaded when the
     * session was created, so a session built under a different device keeps getting that
     * device's splits however the spoof is set afterwards. Such a session has to be rebuilt
     * before it is used. Compares the whole [DeviceProfile.fingerprint] rather than a
     * handful of hand-picked keys, which is stricter and, unlike v3's field-by-field
     * comparison, also catches a difference in a custom-imported config that those specific
     * keys never looked at.
     */
    fun matchesActiveSpoof(device: DeviceProfile?, locale: Locale): Boolean {
        device ?: return false
        return locale == spoofProvider.locale &&
            device.fingerprint == spoofProvider.deviceProfile().fingerprint
    }

    /**
     * Builds an [AuthenticatedSession] for login using personal Google account
     * @param email E-mail ID
     * @param token AAS or Auth token
     * @param tokenType Type of the token, one from [TokenType]
     * @return Result encapsulating [AuthenticatedSession] or exception
     */
    suspend fun buildGoogleAuthData(
        email: String,
        token: String,
        tokenType: TokenType
    ): Result<AuthenticatedSession> {
        return withContext(Dispatchers.IO) {
            try {
                val session = sessionFactory.authenticate(
                    email = email,
                    token = token,
                    tokenType = tokenType,
                    device = spoofProvider.deviceProfile(),
                    locale = spoofProvider.locale
                )
                return@withContext Result.success(sessionFactory.accepted(session))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to generate Session", exception)
                return@withContext Result.failure(exception)
            }
        }
    }

    /**
     * Builds an [AuthenticatedSession] for login using one of the dispensers
     * @return Result encapsulating [AuthenticatedSession] or exception
     */
    suspend fun buildAnonymousAuthData(): Result<AuthenticatedSession> {
        return withContext(Dispatchers.IO) {
            try {
                val urls = Preferences.getStringSet(context, PREFERENCE_DISPENSER_URLS)
                if (urls.isEmpty()) {
                    throw DispenserException(context.getString(R.string.no_dispensers_available))
                }
                val properties =
                    json.encodeToString(spoofProvider.appliedDeviceProperties).toByteArray()
                val body = requestFromDispensers(urls.shuffled()) { url ->
                    postToDispenser(url, properties).also {
                        if (!it.isSuccessful) Log.w(TAG, "Dispenser $url answered ${it.code}")
                    }
                }.use { response ->
                    if (!response.isSuccessful) throwError(response, context)
                    response.body.string()
                }

                val auth = try {
                    json.decodeFromString<Auth>(body)
                } catch (exception: SerializationException) {
                    // Not chained: its message quotes the body, which can hold a token, and a
                    // captive portal's page is no use to the user either
                    throw DispenserException(context.getString(R.string.dispenser_bad_response))
                }
                val session = sessionFactory.authenticate(
                    email = auth.email,
                    token = auth.auth,
                    tokenType = TokenType.AUTH,
                    device = spoofProvider.deviceProfile(),
                    locale = spoofProvider.locale
                ).copy(isDispensed = true)
                return@withContext Result.success(sessionFactory.accepted(session))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to generate AuthData", exception)
                return@withContext Result.failure(exception)
            }
        }
    }

    @Throws(IOException::class)
    private fun postToDispenser(url: String, body: ByteArray): Response {
        val headers = mapOf(
            "User-Agent" to "${APPLICATION_ID}-${VERSION_NAME}-${VERSION_CODE}"
        ).toHeaders()
        val request = Request(
            url = url.toHttpUrl(),
            headers = headers,
            method = "POST",
            body = body.toRequestBody("application/json".toMediaType())
        )
        return okHttpClient.newCall(request).execute()
    }

    /**
     * Returns the [AuthenticatedSession] for the given [accountId], or null if not found / not
     * yet cached.
     */
    suspend fun getAuthData(accountId: String): AuthenticatedSession? =
        decodeAuthData(accountRepository.getById(accountId))

    /**
     * The gplayapi v4 session for [accountId], refreshed first when it is missing, was built
     * under a device spoof that is no longer active, or is no longer accepted by Play. Play
     * serves the split APKs of whatever device a session was created under, so a stale session
     * quietly delivers another device's splits rather than failing.
     *
     * Refuses rather than falling back to another account: this exists for an app bound to a
     * specific account, and resolving that app as the default account would acquire it under an
     * identity the user did not pick.
     *
     * Unlike [currentSession] this is deliberately *not* cheap - it can hit the database, the
     * network and a token mint - so it belongs on a per-download path, never behind
     * `AuthSessionSource.current`.
     *
     * @throws IllegalStateException when the account cannot produce a usable session
     */
    suspend fun sessionFor(accountId: String): AuthenticatedSession = exclusiveRefresh {
        // Checked under the lock: a refresh that finished while this waited counts
        val stored = getAuthData(accountId)
            ?.takeIf { matchesActiveSpoof(it.device, it.locale) }
        if (stored != null && sessionFactory.validate(stored)) return@exclusiveRefresh stored

        refreshUnlocked(accountId, interactive = false).getOrElse { error ->
            throw IllegalStateException(
                "Could not refresh session for account $accountId; re-authentication required",
                error
            )
        }
    }

    private val refreshLock = Mutex()

    /**
     * Runs [block] with no other refresh in between, else concurrent callers each re-mint the
     * same account and the last write wins. Check the session inside [block]. Not reentrant:
     * [block] must not call [refresh], [setDefaultAccount] or [sessionFor].
     */
    suspend fun <T> exclusiveRefresh(block: suspend () -> T): T = refreshLock.withLock { block() }

    /**
     * Rebuilds and persists [accountId]'s session. An [interactive] refresh, one the user asked
     * for, lets a device (microG) account show any consent screen it needs; a background one
     * fails instead.
     */
    suspend fun refresh(
        accountId: String,
        interactive: Boolean = false
    ): Result<AuthenticatedSession> = exclusiveRefresh { refreshUnlocked(accountId, interactive) }

    private suspend fun refreshUnlocked(
        accountId: String,
        interactive: Boolean
    ): Result<AuthenticatedSession> {
        val account = accountRepository.getById(accountId)
            ?: return Result.failure(IllegalStateException("No account $accountId"))
        return runCatchingCancellable {
            val authData = when (account.type) {
                AccountType.ANONYMOUS -> buildAnonymousAuthData().getOrThrow()
                AccountType.GOOGLE -> when (account.tokenType) {
                    TokenType.AAS -> {
                        val aasToken = account.aasToken
                            ?: throw IllegalStateException(
                                "AAS account ${account.id} has no aasToken"
                            )
                        buildGoogleAuthData(account.email, aasToken, TokenType.AAS)
                            .getOrThrow()
                    }
                    TokenType.AUTH -> {
                        val token = tokenProvider.fetchAuthToken(
                            account.email,
                            account.authToken,
                            interactive
                        )
                        buildGoogleAuthData(account.email, token, TokenType.AUTH).getOrThrow()
                    }
                }
            }
            // Read again: the mint can take a while, and the row read before it would put back
            // whatever changed meanwhile, such as which account is the default
            val current = accountRepository.getById(accountId) ?: account
            accountRepository.upsertAccount(
                current.copy(
                    email = authData.email,
                    authDataJson = json.encodeToString(authData),
                    displayName = authData.userProfile?.name ?: current.displayName,
                    profilePicUrl = authData.userProfile?.artwork?.url ?: current.profilePicUrl,
                    // Stored as persistAccount does. The next refresh of a device (microG)
                    // account hands this token to AccountManager to invalidate; the old one
                    // would leave AccountManager serving its cached, expired token.
                    aasToken = authData.aasToken?.ifBlank { null } ?: current.aasToken,
                    authToken = authData.authToken.ifBlank { null } ?: current.authToken
                )
            )
            authData
        }
    }

    /** Refreshes the target account, then marks it default. Leaves the old default if it fails. */
    suspend fun setDefaultAccount(accountId: String): Result<Unit> = exclusiveRefresh {
        refreshUnlocked(accountId, interactive = true).map {
            accountRepository.setDefault(accountId)
            syncDefaultToPrefs()
        }
    }

    /**
     * Mirrors the current DB default account into the legacy single-account prefs. The login gate
     * (`AccountProvider.isLoggedIn`) and the session-refresh paths still read those prefs, so this
     * must be called after every change of *which* account is the default (login, set-default,
     * account removal) to keep them in sync with the DB. Clears the prefs when no default remains.
     */
    suspend fun syncDefaultToPrefs() {
        val account = accountRepository.getDefault()
        if (account == null) {
            AccountProvider.logout(context)
            return
        }
        val token = account.aasToken ?: account.authToken.orEmpty()
        AccountProvider.login(context, account.email, token, account.tokenType, account.type)
        account.authDataJson?.let { Preferences.putString(context, PREFERENCE_AUTH_DATA, it) }
        Preferences.putBoolean(
            context,
            Preferences.PREFERENCE_AUTH_VIA_MICROG,
            account.authViaMicroG
        )
    }

    /**
     * Persists [authData] for the given account into the account table so the DB-backed
     * [authData] stays current. Upserts the row (id derived from type+email) and, when
     * [makeDefault] is true, marks it the default.
     */
    suspend fun persistAccount(
        authData: AuthenticatedSession,
        accountType: AccountType,
        authViaMicroG: Boolean,
        makeDefault: Boolean = true
    ) {
        val tokenType = if (authData.aasToken.isNullOrBlank()) TokenType.AUTH else TokenType.AAS
        val account = Account(
            id = Account.idFor(accountType, authData.email),
            type = accountType,
            email = authData.email,
            displayName = authData.userProfile?.name,
            profilePicUrl = authData.userProfile?.artwork?.url,
            aasToken = authData.aasToken?.ifBlank { null },
            authToken = authData.authToken.ifBlank { null },
            tokenType = tokenType,
            authViaMicroG = authViaMicroG,
            authDataJson = json.encodeToString(authData),
            isDefault = false
        )
        accountRepository.upsertAccount(account)
        if (makeDefault) {
            accountRepository.setDefault(account.id)
            syncDefaultToPrefs()
        }
    }

    /**
     * Full sign-out: removes every account from the DB and clears the legacy single-account
     * prefs. Used by the auth-failure / reset paths so a stale account row can't linger as the
     * DB is now the source of truth. Uses `runBlocking` (see [authData]); call sparingly.
     */
    fun logout() = runBlocking {
        // Prefs before and after: with the accounts gone and ACCOUNT_SIGNED_IN still set, the
        // legacy import could bring the account back, and a mirror of the default account
        // (syncDefaultToPrefs) meanwhile could set the prefs again
        AccountProvider.logout(context)
        accountRepository.getAll().forEach { accountRepository.removeAccount(it.id) }
        AccountProvider.logout(context)
    }

    suspend fun removeFailedAccount(accountType: AccountType, email: String) {
        accountRepository.removeAccount(Account.idFor(accountType, email))
        if (accountRepository.getAll().isEmpty()) {
            removeAuthData(context)
            AccountProvider.logout(context)
        }
    }

    /**
     * Saves given [AuthenticatedSession]
     */
    fun saveAuthData(authData: AuthenticatedSession) {
        Preferences.putString(context, PREFERENCE_AUTH_DATA, json.encodeToString(authData))
    }

    /**
     * Removes saved session
     */
    fun removeAuthData(context: Context) {
        Preferences.remove(context, PREFERENCE_AUTH_DATA)
    }

    /**
     * Seals credentials older versions stored as plain text, then purges the old copies: an
     * updated row lingers in freed pages and the WAL, and would still travel in a backup.
     * Marked done only once every credential is sealed and the purge completed.
     */
    private suspend fun sealCredentialsOnce() {
        // Cheap and idempotent, so at every start: a key added to the sealed set later (the
        // proxy URL) is then picked up by devices that already finished the one-off purge.
        val prefsSealed = Preferences.sealStoredSecrets(context)
        if (Preferences.getBoolean(context, PREFERENCE_CREDENTIALS_SEALED, false)) return

        // Both run, so that one failing does not skip the other
        val databaseSealed = accountRepository.sealStoredCredentials()
        if (!prefsSealed || !databaseSealed) {
            Log.w(TAG, "Some credentials could not be sealed, will retry at the next start")
            return
        }

        val purged = withContext(Dispatchers.IO) {
            runCatching {
                val db = database.openHelper.writableDatabase
                db.execSQL("VACUUM")
                // Moves the rewritten pages into the main file and empties the log. It cannot
                // while another connection is reading, which Room's observers do briefly.
                repeat(CHECKPOINT_ATTEMPTS) { attempt ->
                    val busy = db.query("PRAGMA wal_checkpoint(TRUNCATE)").use {
                        it.moveToFirst() && it.getInt(0) != 0
                    }
                    Log.i(TAG, "Checkpoint attempt ${attempt + 1}: busy=$busy")
                    if (!busy) return@runCatching true
                    delay(CHECKPOINT_RETRY_MS)
                }
                Log.w(TAG, "The database log could not be truncated, will retry at the next start")
                false
            }.onFailure { Log.w(TAG, "Failed to purge old credentials from the database", it) }
                .getOrDefault(false)
        }
        if (purged) Preferences.putBooleanNow(context, PREFERENCE_CREDENTIALS_SEALED, true)
    }

    private suspend fun importLegacyAccountIfNeeded() {
        if (accountRepository.getAll().isNotEmpty()) return
        if (!Preferences.getBoolean(context, Constants.ACCOUNT_SIGNED_IN, false)) return

        val type = if (Preferences.getString(context, Constants.ACCOUNT_TYPE) == "GOOGLE") {
            AccountType.GOOGLE
        } else {
            AccountType.ANONYMOUS
        }
        val email = Preferences.getString(context, Constants.ACCOUNT_EMAIL_PLAIN)
        val aas = Preferences.getString(context, Constants.ACCOUNT_AAS_PLAIN).ifBlank { null }
        val auth = Preferences.getString(context, Constants.ACCOUNT_AUTH_PLAIN).ifBlank { null }
        val rawAuth = Preferences.getString(context, PREFERENCE_AUTH_DATA).ifBlank { null }

        accountRepository.upsertAccount(
            Account(
                id = Account.idFor(type, email),
                type = type,
                email = email.ifBlank { "anonymous@aurora" },
                aasToken = aas,
                authToken = auth,
                tokenType = if (aas != null) TokenType.AAS else TokenType.AUTH,
                authViaMicroG = Preferences.getBoolean(
                    context,
                    Preferences.PREFERENCE_AUTH_VIA_MICROG,
                    false
                ),
                authDataJson = rawAuth,
                isDefault = true
            )
        )
    }

    @Throws(DispenserException::class)
    private fun throwError(response: Response, context: Context): Nothing {
        // Not the status line's reason phrase: it's the server's English, or empty over HTTP/2
        throw DispenserException(
            when (response.code) {
                400 -> context.getString(R.string.bad_request)
                403 -> context.getString(R.string.access_denied_using_vpn)
                404 -> context.getString(R.string.server_unreachable)
                429 -> context.getString(R.string.login_rate_limited)
                503 -> context.getString(R.string.server_maintenance)
                else -> context.getString(R.string.failed_generating_session, response.code)
            }
        )
    }

    companion object {
        private const val PREFERENCE_CREDENTIALS_SEALED = "PREFERENCE_CREDENTIALS_SEALED"
        private const val CHECKPOINT_ATTEMPTS = 10
        private const val CHECKPOINT_RETRY_MS = 300L
        private const val TAG = "AuthProvider"

        const val SESSION_REJECTION_WINDOW_MS = 60_000L
    }
}
