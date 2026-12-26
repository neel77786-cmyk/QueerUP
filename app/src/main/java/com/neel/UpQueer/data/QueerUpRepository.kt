package com.neel.UpQueer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.neel.UpQueer.R
import com.neel.UpQueer.util.ChatCrypto
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

private val Context.queerUpDataStore: DataStore<Preferences> by preferencesDataStore(name = "queerup_prefs")

class QueerUpRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context? = null,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        appContext = context.applicationContext
    )

    private val themePrefKey = stringPreferencesKey("theme_mode")
    private val unitPrefKey = stringPreferencesKey("unit_system")
    private val bwUnlockedUntilKey = longPreferencesKey("bw_unlocked_until_ms")

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- Local Instant Preferences (Theme / Unit fallback before Firestore hydrates) ---

    fun observeCachedThemeMode(): Flow<ThemeMode> {
        val ctx = appContext ?: return flow { emit(ThemeMode.DARK) }
        return ctx.queerUpDataStore.data.map { prefs ->
            ThemeMode.fromWire(prefs[themePrefKey])
        }
    }

    suspend fun cacheThemeMode(mode: ThemeMode) {
        appContext?.queerUpDataStore?.edit { it[themePrefKey] = mode.wire }
    }

    suspend fun cacheUnitSystem(unit: UnitSystem) {
        appContext?.queerUpDataStore?.edit { it[unitPrefKey] = unit.wire }
    }

    fun observeBwUnlockedUntilMs(): Flow<Long> {
        val ctx = appContext ?: return flow { emit(0L) }
        return ctx.queerUpDataStore.data.map { prefs ->
            prefs[bwUnlockedUntilKey] ?: 0L
        }
    }

    suspend fun unlockBwThemeFor7Days(): Long {
        val untilMs = System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L
        appContext?.queerUpDataStore?.edit { it[bwUnlockedUntilKey] = untilMs }
        return untilMs
    }

    suspend fun clearBwThemeUnlock() {
        appContext?.queerUpDataStore?.edit { it[bwUnlockedUntilKey] = 0L }
    }

    fun getReadChatTimestamp(uid: String, peerUid: String): Long {
        val ctx = appContext ?: return 0L
        return ctx.getSharedPreferences("queerup_read_chats_$uid", Context.MODE_PRIVATE)
            .getLong(peerUid, 0L)
    }

    fun getNotifiedChatTimestamp(uid: String, roomId: String): Long {
        val ctx = appContext ?: return 0L
        return ctx.getSharedPreferences("queerup_notified_chats_$uid", Context.MODE_PRIVATE)
            .getLong(roomId, 0L)
    }

    fun saveNotifiedChatTimestamp(uid: String, roomId: String, tsMs: Long) {
        val ctx = appContext ?: return
        ctx.getSharedPreferences("queerup_notified_chats_$uid", Context.MODE_PRIVATE)
            .edit().putLong(roomId, tsMs).apply()
    }

    // --- Firestore Real-Time Streams ---

    fun observeMyProfile(userId: String): Flow<DiscoveryProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "profiles/$uid"
        emitAll(
            db.collection("profiles").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DiscoveryProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeDiscoverableProfiles(): Flow<List<DiscoveryProfile>> = flow {
        val uid = requireUserId()
        val path = "profiles"
        emitAll(
            db.collection("profiles")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DiscoveryProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserSettings(userId: String): Flow<UserAccountSettings?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserAccountSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeSecretPhotos(userId: String): Flow<List<SecretPhoto>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/secret_photos"
        emitAll(
            db.collection("users").document(uid).collection("secret_photos")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SecretPhoto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { photo ->
                        photo.copy(imageData = ChatCrypto.decrypt("secret_$uid", photo.imageData))
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeSentTaps(userId: String): Flow<List<TapRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "taps"
        emitAll(
            db.collection("taps")
                .whereEqualTo("fromUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TapRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeIncomingTaps(userId: String): Flow<List<TapRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "taps"
        emitAll(
            db.collection("taps")
                .whereEqualTo("toUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TapRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeChatRooms(userId: String): Flow<List<ChatRoom>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.lastUpdated?.toDate()?.time ?: System.currentTimeMillis() }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeChatMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        require(chatId.isNotBlank()) { "Chat ID required" }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            ChatMessage::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let { msg ->
                            msg.copy(
                                id = doc.id,
                                isPending = doc.metadata.hasPendingWrites(),
                                text = ChatCrypto.decrypt(chatId, msg.text),
                                imageData = msg.imageData?.let { ChatCrypto.decrypt(chatId, it) },
                                locationDetail = msg.locationDetail?.let { ChatCrypto.decrypt(chatId, it) }
                            )
                        }
                    }.sortedBy {
                        val ts = it.createdAt
                        (ts?.seconds ?: 0L) * 1_000_000_000L + (ts?.nanoseconds ?: 0)
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    // --- Profile Mutations ---

    suspend fun updateAvatarBase64(avatarBase64: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        return try {
            require(avatarBase64.isNotBlank() && avatarBase64.length <= 300_000) { "Photo too large (max 300KB)." }
            db.collection("profiles").document(uid)
                .update(
                    mapOf(
                        "avatarBase64" to avatarBase64,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateShowDistance(showDistance: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        return try {
            db.collection("profiles").document(uid)
                .update(
                    mapOf(
                        "showDistance" to showDistance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveProfile(
        displayName: String,
        age: Int,
        bio: String,
        lookingFor: String,
        playRole: String,
        online: Boolean,
        discoverable: Boolean,
        avatarBase64: String? = null,
        location: LocationCoords? = null,
        userIdTag: String? = null,
        height: String = "",
        bodyType: String = "",
        gender: String = "",
        relationshipStatus: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val docPath = "profiles/$uid"
        return try {
            val cleanName = displayName.trim().take(24)
            require(cleanName.isNotEmpty()) { "Display name is required." }
            require(age in 18..99) { "You must be 18 or older." }
            val cleanBio = bio.trim().take(160)
            val safeLookingFor = if (lookingFor in QueerUpConstants.LOOKING_FOR_OPTIONS) lookingFor else "Dates"
            val safePlayRole = if (playRole in QueerUpConstants.PLAY_ROLE_OPTIONS) playRole else ""
            val cleanCustomTag = userIdTag?.trim()?.take(24)?.takeIf { it.length in 4..24 }
            val safeTag = cleanCustomTag ?: generateUserTag(uid)
            val initials = buildInitials(cleanName)
            val gradientIdx = abs(uid.hashCode()) % 7

            val docRef = db.collection("profiles").document(uid)
            val existingSnap = docRef.get().await()

            if (!existingSnap.exists()) {
                ensureUserSettingsInitialized(uid)
                val settingsSnap = db.collection("users").document(uid).get().await()
                val alreadyVerified = settingsSnap.getBoolean("emailVerified") == true ||
                    auth.currentUser?.isEmailVerified == true
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "userIdTag" to safeTag,
                    "displayName" to cleanName,
                    "age" to age.toLong(),
                    "bio" to cleanBio,
                    "lookingFor" to safeLookingFor,
                    "playRole" to safePlayRole,
                    "height" to height.trim().take(20),
                    "bodyType" to bodyType.trim().take(24),
                    "gender" to gender.trim().take(24),
                    "relationshipStatus" to relationshipStatus.trim().take(30),
                    "initials" to initials,
                    "gradientIndex" to gradientIdx.toLong(),
                    "online" to online,
                    "discoverable" to discoverable,
                    "emailVerified" to alreadyVerified,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!avatarBase64.isNullOrBlank() && avatarBase64.length <= 300_000) {
                    createMap["avatarBase64"] = avatarBase64
                }
                if (location != null) {
                    createMap["latitude"] = location.latitude
                    createMap["longitude"] = location.longitude
                }
                docRef.set(createMap).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "age" to age.toLong(),
                    "bio" to cleanBio,
                    "lookingFor" to safeLookingFor,
                    "playRole" to safePlayRole,
                    "height" to height.trim().take(20),
                    "bodyType" to bodyType.trim().take(24),
                    "gender" to gender.trim().take(24),
                    "relationshipStatus" to relationshipStatus.trim().take(30),
                    "initials" to initials,
                    "height" to height.trim().take(20),
                    "bodyType" to bodyType.trim().take(24),
                    "gender" to gender.trim().take(24),
                    "relationshipStatus" to relationshipStatus.trim().take(30),
                    "online" to online,
                    "discoverable" to discoverable,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanCustomTag != null) {
                    updateMap["userIdTag"] = cleanCustomTag
                }
                if (!avatarBase64.isNullOrBlank() && avatarBase64.length <= 300_000) {
                    updateMap["avatarBase64"] = avatarBase64
                }
                if (location != null) {
                    updateMap["latitude"] = location.latitude
                    updateMap["longitude"] = location.longitude
                }
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePresenceAndLocation(online: Boolean, location: LocationCoords?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val docPath = "profiles/$uid"
        return try {
            val docRef = db.collection("profiles").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val updateMap = mutableMapOf<String, Any>(
                "online" to online,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (location != null) {
                updateMap["latitude"] = location.latitude
                updateMap["longitude"] = location.longitude
            }
            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- User Settings, PIN & Hidden Users ---

    private suspend fun ensureUserSettingsInitialized(uid: String) {
        val ref = db.collection("users").document(uid)
        val snap = ref.get().await()
        if (!snap.exists()) {
            val user = auth.currentUser
            val verified = user?.isEmailVerified == true
            val email = user?.email?.trim()?.lowercase()?.take(120)
            val initPayload = buildMap<String, Any> {
                put("userId", uid)
                put("unitSystem", "km")
                put("themeMode", "dark")
                put("hiddenUserIds", emptyList<String>())
                if (verified && !email.isNullOrBlank()) {
                    put("emailVerified", true)
                    put("verifiedEmail", email)
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(initPayload).await()
        }
    }

    suspend fun updateSettings(
        unitSystem: UnitSystem? = null,
        themeMode: ThemeMode? = null,
        secretPin: String? = null,
        hiddenUserIds: List<String>? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val docPath = "users/$uid"
        return try {
            ensureUserSettingsInitialized(uid)
            val updateMap = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (unitSystem != null) {
                updateMap["unitSystem"] = unitSystem.wire
                cacheUnitSystem(unitSystem)
            }
            if (themeMode != null) {
                updateMap["themeMode"] = themeMode.wire
                cacheThemeMode(themeMode)
            }
            if (secretPin != null) {
                require(secretPin.matches(Regex("^[0-9]{4}$"))) { "PIN must be 4 digits." }
                updateMap["secretPin"] = secretPin
            }
            if (hiddenUserIds != null) {
                updateMap["hiddenUserIds"] = hiddenUserIds.distinct().take(200)
            }
            db.collection("users").document(uid).update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Firebase Email Verification ---

    suspend fun sendOrSyncEmailVerification(): Result<Boolean> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val uid = user.uid
        val docPath = "users/$uid"
        return try {
            user.reload().await()
            ensureUserSettingsInitialized(uid)
            val refreshedUser = auth.currentUser ?: user
            if (refreshedUser.isEmailVerified) {
                persistVerifiedEmail(uid, refreshedUser.email)
                Result.success(true)
            } else {
                refreshedUser.sendEmailVerification().await()
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is FirebaseFirestoreException) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun checkEmailVerificationStatus(): Result<Boolean> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val uid = user.uid
        val docPath = "users/$uid"
        return try {
            user.reload().await()
            ensureUserSettingsInitialized(uid)
            val refreshedUser = auth.currentUser ?: user
            if (refreshedUser.isEmailVerified) {
                persistVerifiedEmail(uid, refreshedUser.email)
                Result.success(true)
            } else {
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is FirebaseFirestoreException) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    private suspend fun persistVerifiedEmail(uid: String, rawEmail: String?) {
        val cleanEmail = rawEmail?.trim()?.lowercase()?.take(120).orEmpty()
        val userRef = db.collection("users").document(uid)
        val profileRef = db.collection("profiles").document(uid)
        val profileExists = profileRef.get().await().exists()
        val batch = db.batch()
        val userUpdates = buildMap<String, Any> {
            put("emailVerified", true)
            if (cleanEmail.isNotBlank()) put("verifiedEmail", cleanEmail)
            put("updatedAt", FieldValue.serverTimestamp())
        }
        batch.update(userRef, userUpdates)
        if (profileExists) {
            batch.update(
                profileRef,
                mapOf(
                    "emailVerified" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    // --- Secret Space Photos ---

    suspend fun addSecretPhoto(imageDataBase64: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val docRef = db.collection("users").document(uid).collection("secret_photos").document()
        return try {
            val encryptedImageData = ChatCrypto.encrypt("secret_$uid", imageDataBase64)
            require(encryptedImageData.length in 10..500_000) { "Image size exceeds private vault limit." }
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "imageData" to encryptedImageData,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSecretPhoto(photoId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val docPath = "users/$uid/secret_photos/$photoId"
        return try {
            require(photoId.isNotBlank()) { "Photo ID required" }
            db.collection("users").document(uid).collection("secret_photos").document(photoId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Taps ---

    suspend fun toggleTap(targetUid: String, myDisplayName: String, currentlyTapped: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val tapId = "${uid}_${targetUid}"
        val docRef = db.collection("taps").document(tapId)
        return try {
            require(targetUid.isNotBlank() && targetUid != uid) { "Invalid tap target." }
            if (currentlyTapped) {
                docRef.delete().await()
            } else {
                try {
                    val existing = docRef.get().await()
                    if (existing.exists()) docRef.delete().await()
                } catch (_: Exception) {}
                val safeName = myDisplayName.trim().ifEmpty { "Member" }.take(24)
                docRef.set(
                    mapOf(
                        "fromUid" to uid,
                        "fromName" to safeName,
                        "toUid" to targetUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlyTapped) OperationType.DELETE else OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordProfileView(targetUid: String, myDisplayName: String) {
        val uid = auth.currentUser?.uid ?: return
        if (targetUid.isBlank() || targetUid == uid) return
        val tapId = "${uid}_${targetUid}"
        val docRef = db.collection("taps").document(tapId)
        try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = "${myDisplayName.trim().ifEmpty { "Member" }.take(18)}|VIEW"
                docRef.set(
                    mapOf(
                        "fromUid" to uid,
                        "fromName" to safeName,
                        "toUid" to targetUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (_: Exception) {}
    }

    suspend fun clearTapsOrViews(isViewTab: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        return try {
            val sentSnap = db.collection("taps").whereEqualTo("fromUid", uid).get().await()
            val incomingSnap = db.collection("taps").whereEqualTo("toUid", uid).get().await()
            val allDocs = (sentSnap.documents + incomingSnap.documents).distinctBy { it.id }

            var batch = db.batch()
            var count = 0
            for (doc in allDocs) {
                val fromName = doc.getString("fromName") ?: ""
                val isViewDoc = fromName.endsWith("|VIEW")
                if (isViewDoc == isViewTab) {
                    batch.delete(doc.reference)
                    count++
                    if (count % 400 == 0) {
                        batch.commit().await()
                        batch = db.batch()
                    }
                }
            }
            if (count % 400 != 0 && count > 0) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "taps")
            Result.failure(e)
        }
    }

    // --- Direct Chat Atomic WriteBatch ---

    suspend fun saveQuickGallery(images: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        return try {
            ensureUserSettingsInitialized(uid)
            val encryptedImages = images.take(12).map { ChatCrypto.encrypt("quick_gallery_$uid", it) }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "quickGalleryImages" to encryptedImages,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun hardDeleteMessage(chatId: String, messageId: String) {
        try {
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .delete()
                .await()
        } catch (_: Exception) {}
    }

    suspend fun deleteMessageForEveryone(recipientUid: String, messageId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val chatId = getChatRoomId(uid, recipientUid)
        return try {
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "msgType" to "text",
                        "text" to "__DELETED__",
                        "imageData" to FieldValue.delete(),
                        "locationDetail" to FieldValue.delete()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markMessagesRead(chatId: String, messageIds: List<String>) {
        if (chatId.isBlank() || messageIds.isEmpty()) return
        try {
            val batch = db.batch()
            val msgsRef = db.collection("chats").document(chatId).collection("messages")
            messageIds.take(50).forEach { msgId ->
                if (msgId.isNotBlank()) {
                    batch.update(
                        msgsRef.document(msgId),
                        mapOf(
                            "deliveredAt" to FieldValue.serverTimestamp(),
                            "readAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
        } catch (_: Exception) {}
    }

    suspend fun markRoomMessagesDelivered(chatId: String, myUid: String) {
        if (chatId.isBlank() || myUid.isBlank()) return
        try {
            val msgsRef = db.collection("chats").document(chatId).collection("messages")
            val snap = msgsRef.whereEqualTo("recipientUid", myUid).limit(20).get().await()
            val undelivered = snap.documents.filter { it.getTimestamp("deliveredAt") == null }
            if (undelivered.isEmpty()) return
            val batch = db.batch()
            undelivered.forEach { doc ->
                batch.update(doc.reference, "deliveredAt", FieldValue.serverTimestamp())
            }
            batch.commit().await()
        } catch (_: Exception) {}
    }

    suspend fun sendMessage(
        recipientUid: String,
        msgType: String,
        text: String,
        imageData: String? = null,
        locationDetail: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val chatId = getChatRoomId(uid, recipientUid)
        val chatRef = db.collection("chats").document(chatId)
        val msgRef = chatRef.collection("messages").document()
        return try {
            require(recipientUid.isNotBlank() && recipientUid != uid) { "Invalid recipient." }
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            require(msgType in listOf("text", "photo", "location")) { "Unsupported message type." }
            if (imageData != null) require(imageData.length <= 500_000) { "Photo too large." }
            if (locationDetail != null) require(locationDetail.length <= 200) { "Location text too long." }

            val participants = listOf(uid, recipientUid).sorted()
            val previewText = when {
                imageData?.startsWith("WEBRTC_") == true -> "📹 Video Call"
                cleanText.startsWith("CALL_INVITE|") ||
                    cleanText.startsWith("CALL_ACCEPT|") ||
                    cleanText.startsWith("CALL_REJECT|") ||
                    cleanText.startsWith("CALL_END|") -> cleanText.take(120)
                cleanText.startsWith("ALBUM_VIEW_REQ|") -> "🔑 Album Request"
                cleanText.startsWith("ALBUM_VIEW_ALLOW|") -> "🔓 Album Unlocked"
                msgType == "photo" -> "📷 Photo"
                msgType == "location" -> "📍 Location"
                cleanText.startsWith("> ") && cleanText.contains("\n") ->
                    cleanText.substringAfter("\n").trim().replace("\n", " ").take(120)
                else -> cleanText.replace("\n", " ").take(120)
            }

            val existingSnap = try {
                chatRef.get(com.google.firebase.firestore.Source.CACHE).await()
            } catch (_: Exception) {
                null
            }
            val existingCreatedAt = if (existingSnap != null && existingSnap.exists()) {
                existingSnap.getTimestamp("createdAt")
            } else null

            val mergedParticipantNames = buildMap<String, String> {
                val cachedMap = existingSnap?.get("participantNames") as? Map<*, *>
                cachedMap?.forEach { (k, v) ->
                    if (k is String && v is String && v.isNotBlank()) put(k, v)
                }
                val myCachedName = try {
                    db.collection("profiles").document(uid).get(com.google.firebase.firestore.Source.CACHE).await()
                        .getString("displayName")?.takeIf { it.isNotBlank() }
                } catch (_: Exception) { null } ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                if (!myCachedName.isNullOrBlank()) put(uid, myCachedName)

                val peerCachedName = try {
                    db.collection("profiles").document(recipientUid).get(com.google.firebase.firestore.Source.CACHE).await()
                        .getString("displayName")?.takeIf { it.isNotBlank() }
                } catch (_: Exception) { null }
                if (!peerCachedName.isNullOrBlank()) put(recipientUid, peerCachedName)
            }

            val batch = db.batch()
            batch.set(
                chatRef,
                buildMap<String, Any> {
                    put("participants", participants)
                    put("lastMessage", previewText)
                    put("lastSenderUid", uid)
                    if (mergedParticipantNames.isNotEmpty()) put("participantNames", mergedParticipantNames)
                    put("createdAt", existingCreatedAt ?: FieldValue.serverTimestamp())
                    put("lastUpdated", FieldValue.serverTimestamp())
                }
            )

            val encryptedText = ChatCrypto.encrypt(chatId, cleanText)
            val encryptedImageData = imageData?.let { ChatCrypto.encrypt(chatId, it) }
            val encryptedLocationDetail = locationDetail?.let { ChatCrypto.encrypt(chatId, it) }

            val msgPayload = buildMap<String, Any> {
                put("participants", participants)
                put("senderUid", uid)
                put("recipientUid", recipientUid)
                put("msgType", msgType)
                put("text", encryptedText)
                if (encryptedImageData != null) put("imageData", encryptedImageData)
                if (encryptedLocationDetail != null) put("locationDetail", encryptedLocationDetail)
                put("createdAt", FieldValue.serverTimestamp())
            }

            batch.set(msgRef, msgPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    // --- Block, Report & Admin Moderation ---

    suspend fun blockUser(targetUid: String, updatedHiddenList: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        if (targetUid.isBlank() || targetUid == uid) {
            return Result.failure(IllegalArgumentException("Cannot block yourself."))
        }
        val blockId = "${uid}_${targetUid}"
        val blockRef = db.collection("blocks").document(blockId)
        return try {
            blockRef.set(
                mapOf(
                    "blockerUid" to uid,
                    "blockedUid" to targetUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            updateSettings(hiddenUserIds = updatedHiddenList)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, blockRef.path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String, updatedHiddenList: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        if (targetUid.isBlank() || targetUid == uid) {
            return Result.failure(IllegalArgumentException("Invalid user."))
        }
        val blockId = "${uid}_${targetUid}"
        val blockRef = db.collection("blocks").document(blockId)
        return try {
            try {
                blockRef.delete().await()
            } catch (_: Exception) {}
            updateSettings(hiddenUserIds = updatedHiddenList)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, blockRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        reportedProfile: DiscoveryProfile,
        reason: ReportReason,
        optionalDescription: String
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val targetUid = reportedProfile.userId
        if (targetUid.isBlank() || targetUid == uid) {
            return Result.failure(IllegalArgumentException("You cannot report yourself."))
        }
        val reportRef = db.collection("reports").document()
        val reportId = reportRef.id
        return try {
            val snapshot = mapOf(
                "userId" to reportedProfile.userId,
                "userIdTag" to reportedProfile.userIdTag,
                "displayName" to reportedProfile.displayName,
                "age" to reportedProfile.age,
                "bio" to reportedProfile.bio.take(160),
                "lookingFor" to reportedProfile.lookingFor,
                "playRole" to reportedProfile.playRole,
                "emailVerified" to reportedProfile.emailVerified,
                "moderationStatus" to reportedProfile.moderationStatus
            )
            val payload = mapOf(
                "reportId" to reportId,
                "reporterUserId" to uid,
                "reportedUserId" to targetUid,
                "reportReason" to reason.label,
                "optionalDescription" to optionalDescription.trim().take(1000),
                "reportedProfileSnapshot" to snapshot,
                "createdAt" to FieldValue.serverTimestamp(),
                "status" to "pending",
                "adminAction" to "none",
                "adminNotes" to ""
            )
            reportRef.set(payload).await()
            Result.success(reportId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, reportRef.path)
            Result.failure(e)
        }
    }

    fun observeIsAdmin(
        userId: String,
        forceTokenRefresh: Boolean = false
    ): Flow<Boolean> = flow {
        val user = auth.currentUser
        if (user == null || user.uid != userId) {
            emit(false)
            return@flow
        }
        val dbId = appContext?.getString(R.string.firestore_database_id) ?: "unknown"
        val tokenClaim = try {
            val claim = user.getIdToken(forceTokenRefresh).await().claims["admin"] == true
            if (claim || forceTokenRefresh) {
                claim
            } else {
                // Force refresh once in case an admin custom claim was assigned during an active session.
                user.getIdToken(true).await().claims["admin"] == true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w(
                "QueerUpRepo",
                "observeIsAdmin token check failed db=$dbId uid=${user.uid}: ${e.message}",
                e
            )
            false
        }
        if (tokenClaim) {
            android.util.Log.i("QueerUpRepo", "observeIsAdmin granted via token claim uid=${user.uid}")
            emit(true)
            return@flow
        }
        var foundInServer = false
        try {
            val adminDoc = db.collection("admin").document(user.uid)
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            val adminsDoc = if (!adminDoc.exists()) {
                db.collection("admins").document(user.uid)
                    .get(com.google.firebase.firestore.Source.SERVER)
                    .await()
            } else null
            foundInServer = adminDoc.exists() || (adminsDoc?.exists() == true)
            android.util.Log.i(
                "QueerUpRepo",
                "observeIsAdmin server check db=$dbId uid=${user.uid} exists=$foundInServer"
            )
            emit(foundInServer)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w(
                "QueerUpRepo",
                "observeIsAdmin server check failed db=$dbId uid=${user.uid}: ${e.message}",
                e
            )
        }
        val targetCollection = try {
            val check = db.collection("admin").document(user.uid).get().await()
            if (check.exists()) "admin" else "admins"
        } catch (_: Exception) {
            "admin"
        }
        emitAll(
            db.collection(targetCollection).document(user.uid)
                .snapshots()
                .map { it.exists() }
                .catch { e ->
                    if (e is CancellationException) throw e
                    android.util.Log.w(
                        "QueerUpRepo",
                        "observeIsAdmin snapshot failed db=$dbId uid=${user.uid}: ${e.message}",
                        e
                    )
                    emit(foundInServer)
                }
        )
    }

    fun observeAdminReports(): Flow<List<UserReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            @Suppress("UNCHECKED_CAST")
                            val snapMap = doc.get("reportedProfileSnapshot") as? Map<String, Any?> ?: emptyMap()
                            UserReport(
                                id = doc.id,
                                reportId = doc.getString("reportId") ?: doc.id,
                                reporterUserId = doc.getString("reporterUserId") ?: "",
                                reportedUserId = doc.getString("reportedUserId") ?: "",
                                reportReason = doc.getString("reportReason") ?: "",
                                optionalDescription = doc.getString("optionalDescription") ?: "",
                                reportedProfileSnapshot = snapMap,
                                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                                status = doc.getString("status") ?: "pending",
                                adminAction = doc.getString("adminAction") ?: "none",
                                adminNotes = doc.getString("adminNotes") ?: "",
                                reviewedAt = doc.getTimestamp("reviewedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                                reviewedBy = doc.getString("reviewedBy") ?: ""
                            )
                        } catch (e: Exception) {
                            android.util.Log.w(
                                "QueerUpRepo",
                                "Failed to parse report doc=${doc.id}: ${e.message}",
                                e
                            )
                            null
                        }
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun updateReportModeration(
        reportId: String,
        status: String,
        adminAction: String,
        adminNotes: String,
        reportedUserId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val reportRef = db.collection("reports").document(reportId)
        return try {
            val batch = db.batch()
            batch.update(
                reportRef,
                mapOf(
                    "status" to status,
                    "adminAction" to adminAction,
                    "adminNotes" to adminNotes.trim().take(1000),
                    "reviewedAt" to FieldValue.serverTimestamp(),
                    "reviewedBy" to uid
                )
            )
            if ((adminAction == "suspended" || adminAction == "banned") && !reportedUserId.isNullOrBlank()) {
                val profileRef = db.collection("profiles").document(reportedUserId)
                batch.update(
                    profileRef,
                    mapOf(
                        "moderationStatus" to adminAction,
                        "discoverable" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if (adminAction == "none" && status == "resolved" && !reportedUserId.isNullOrBlank()) {
                // Keep profile active unless explicitly suspended/banned
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reportRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMyAccount(): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        val uid = user.uid
        return try {
            // 1. Delete owner-only secret_photos subcollection docs
            val photosSnap = db.collection("users").document(uid).collection("secret_photos").get().await()
            if (!photosSnap.isEmpty) {
                val batch = db.batch()
                photosSnap.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            // 2. Delete public profile and private user settings docs
            db.collection("profiles").document(uid).delete().await()
            db.collection("users").document(uid).delete().await()
            // 3. Delete Firebase Auth account (may require recent login)
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException("For security, please log out and log back in before deleting your account.")
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
