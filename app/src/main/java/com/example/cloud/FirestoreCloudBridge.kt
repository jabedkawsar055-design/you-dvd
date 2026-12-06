package com.example.cloud

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.*
import com.example.model.YouDvdAnimationSettingsState
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class CloudHealthSnapshot(
    val firebaseAppInitialized: Boolean,
    val authSignedIn: Boolean,
    val authUid: String,
    val authEmail: String,
    val firestoreConnected: Boolean,
    val firestoreDatabaseId: String,
    val firestoreMessageBn: String,
    val appCheckActive: Boolean,
    val aiLogicReady: Boolean,
    val storageBucketName: String,
    val storageStatusBn: String,
    val cloudFunctionsStatusBn: String,
    val lastSyncedAtMs: Long,
    val syncedDocsCount: Int
)

/**
 * Cloud Firestore bridge targeting strictly the single provisioned database ID
 * from `res/values/firebase_applet_config.xml`.
 * Every write uses explicit whitelisted Maps (no @DocumentId keys, no null values)
 * with `FieldValue.serverTimestamp()` matching `/firestore.rules` 1:1.
 */
class FirestoreCloudBridge(private val context: Context) {

    private val resolvedDatabaseId: String by lazy {
        val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
        if (resId != 0) context.getString(resId) else ""
    }

    private fun dbOrNull(): FirebaseFirestore? {
        if (resolvedDatabaseId.isBlank()) return null
        return runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseFirestore.getInstance(resolvedDatabaseId) else null
        }.getOrNull()
    }

    private val authOrNull: FirebaseAuth?
        get() = runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseAuth.getInstance() else null
        }.getOrNull()

    fun getDatabaseId(): String = resolvedDatabaseId.ifBlank { "UNPROVISIONED" }

    private fun safeFirestoreId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "doc_item" }.take(120)
    }

    suspend fun probeHealth(): CloudHealthSnapshot {
        val firebaseInitialized = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        val fbUser = runCatching { authOrNull?.currentUser }.getOrNull()
        val db = dbOrNull()
        var fsOk = false
        var fsMsgBn = if (db == null) {
            "Firebase Firestore কনফিগার করা হয়নি (লোকাল Room ডাটাবেজ সক্রিয়)"
        } else {
            "Firestore যাচাই করা হচ্ছে..."
        }

        if (db != null) {
            try {
                // Read public global platform_config doc (allowed by rules) to verify live connectivity
                db.collection("platform_config").document("global").get().await()
                fsOk = true
                fsMsgBn = "সংযুক্ত (Firestore DB: ${resolvedDatabaseId.takeLast(12)})"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Firestore health probe failed: ${e.message}")
                fsOk = false
                fsMsgBn = "সংযোগ সমস্যা: ${e.localizedMessage ?: "অফলাইন বা অনুমতি বাকি"}"
            }
        }

        val storageBucket = runCatching {
            val id = context.resources.getIdentifier("google_storage_bucket", "string", context.packageName)
            if (id != 0) context.getString(id) else "gen-lang-client-0406973368.firebasestorage.app"
        }.getOrDefault("")

        return CloudHealthSnapshot(
            firebaseAppInitialized = firebaseInitialized,
            authSignedIn = fbUser != null,
            authUid = fbUser?.uid.orEmpty(),
            authEmail = fbUser?.email.orEmpty(),
            firestoreConnected = fsOk,
            firestoreDatabaseId = resolvedDatabaseId,
            firestoreMessageBn = fsMsgBn,
            appCheckActive = firebaseInitialized,
            aiLogicReady = firebaseInitialized,
            storageBucketName = storageBucket,
            storageStatusBn = "REST ক্লায়েন্ট প্রস্তুত — Firebase Console থেকে Storage Rules ও Bucket চালু না করলে আপলোড HTTP 403/404 দেখাতে পারে।",
            cloudFunctionsStatusBn = "সোর্স কোড (/functions/index.ts) প্রস্তুত — Blaze প্ল্যান ও Firebase CLI ডিপ্লয় ছাড়া ক্লাউডে চলবে না (লোকাল+Firestore ইঞ্জিন সক্রিয়)।",
            lastSyncedAtMs = if (fsOk) System.currentTimeMillis() else 0L,
            syncedDocsCount = 0
        )
    }

    suspend fun syncUserProfile(user: UserEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUser = authOrNull?.currentUser ?: return Result.failure(IllegalStateException("Google Sign-In required for Firestore user sync."))
        val fbUid = fbUser.uid
        val role = when {
            user.isAppOwner && fbUser.email == "jabedkawsar055@gmail.com" -> "OWNER"
            user.isAdmin -> "ADMIN"
            else -> "USER"
        }
        val verifiedFlag = fbUser.isEmailVerified && user.emailVerified
        val googleIdValue = user.googleAccountId.ifBlank { fbUid }.take(128)
        val payload = mapOf(
            "userId" to fbUid,
            "displayName" to user.displayName.take(100).ifBlank { "YOU DVD User" },
            "email" to user.email.take(160),
            "phoneNumber" to user.phoneNumber.take(40),
            "avatarUri" to user.avatarUri.take(500),
            "googleAccountId" to googleIdValue,
            "emailVerified" to verifiedFlag,
            "authProvider" to user.authProvider.take(40),
            "role" to role,
            "isBlocked" to user.isBlocked,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            val docRef = db.collection("users").document(fbUid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val updateMap = mapOf(
                    "displayName" to user.displayName.take(100).ifBlank { "YOU DVD User" },
                    "email" to user.email.take(160),
                    "phoneNumber" to user.phoneNumber.take(40),
                    "avatarUri" to user.avatarUri.take(500),
                    "googleAccountId" to googleIdValue,
                    "emailVerified" to verifiedFlag,
                    "authProvider" to user.authProvider.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "syncUserProfile error: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun syncChannel(channel: ChannelEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(channel.id)
        val payload = mapOf(
            "channelId" to safeId,
            "ownerUserId" to fbUid,
            "name" to channel.name.take(100).ifBlank { "YOU DVD Channel" },
            "handle" to channel.handle.take(60),
            "category" to channel.category.take(80).ifBlank { "Entertainment" },
            "channelType" to channel.channelType.name,
            "description" to channel.description.take(1000),
            "location" to channel.location.take(80),
            "avatarUri" to channel.avatarUri.take(500),
            "bannerUri" to channel.bannerUri.take(500),
            "isApproved" to channel.isApproved,
            "isVerified" to false,
            "subscriberCount" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            val docRef = db.collection("channels").document(safeId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "name" to channel.name.take(100),
                        "handle" to channel.handle.take(60),
                        "category" to channel.category.take(80),
                        "description" to channel.description.take(1000),
                        "location" to channel.location.take(80),
                        "avatarUri" to channel.avatarUri.take(500),
                        "bannerUri" to channel.bannerUri.take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "syncChannel error: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun syncVideoAndIndex(video: VideoEntity, channelName: String, tokens: List<String>, hashtagsCsv: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeVidId = safeFirestoreId(video.id)
        val safeChId = safeFirestoreId(video.channelId)
        val isPublic = video.publishStatus.name == "PUBLISHED" && video.isApproved && !video.isCopyrightFlagged

        return try {
            val videoRef = db.collection("videos").document(safeVidId)
            val snap = videoRef.get().await()
            if (snap.exists()) {
                videoRef.update(
                    mapOf(
                        "title" to video.title.take(180).ifBlank { "Untitled Video" },
                        "description" to video.description.take(5000),
                        "category" to video.category.take(80).ifBlank { "Entertainment" },
                        "tagsCsv" to video.tags.take(500),
                        "hashtagsCsv" to hashtagsCsv.take(500),
                        "thumbnailUri" to video.thumbnailUri.take(800),
                        "publishStatus" to video.publishStatus.name,
                        "isHd" to video.isHd,
                        "hasSubtitles" to video.hasSubtitles,
                        "textOverlaySpec" to video.textOverlaySpec.take(300),
                        "cutSegmentSpec" to video.cutSegmentSpec.take(64),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                videoRef.set(
                    mapOf(
                        "channelId" to safeChId,
                        "ownerUserId" to fbUid,
                        "title" to video.title.take(180).ifBlank { "Untitled Video" },
                        "description" to video.description.take(5000),
                        "contentType" to video.contentType.name,
                        "category" to video.category.take(80).ifBlank { "Entertainment" },
                        "tagsCsv" to video.tags.take(500),
                        "hashtagsCsv" to hashtagsCsv.take(500),
                        "mediaUri" to video.mediaUri.take(800),
                        "thumbnailUri" to video.thumbnailUri.take(800),
                        "aspectRatio" to video.aspectRatio.take(20),
                        "durationSeconds" to video.durationSeconds.coerceAtLeast(0),
                        "trimStartSeconds" to video.trimStartSeconds.coerceAtLeast(0),
                        "trimEndSeconds" to video.trimEndSeconds.coerceAtLeast(0),
                        "filterPreset" to video.filterPreset.name,
                        "textOverlaySpec" to video.textOverlaySpec.take(300),
                        "cutSegmentSpec" to video.cutSegmentSpec.take(64),
                        "videoLanguage" to video.videoLanguage.take(40),
                        "publishStatus" to video.publishStatus.name,
                        "isApproved" to video.isApproved,
                        "isCopyrightFlagged" to video.isCopyrightFlagged,
                        "isHd" to video.isHd,
                        "hasSubtitles" to video.hasSubtitles,
                        "isLiveRecording" to video.isLiveRecording,
                        "views" to video.views.coerceAtLeast(0),
                        "likes" to video.likes.coerceAtLeast(0),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Mirror to cloud search_index collection
            val idxId = safeFirestoreId("video_${video.id}")
            val idxRef = db.collection("search_index").document(idxId)
            val idxPayload = mapOf(
                "entityType" to if (video.contentType.name == "SHORT") "SHORT" else "VIDEO",
                "entityId" to safeVidId,
                "ownerUserId" to fbUid,
                "channelId" to safeChId,
                "title" to video.title.take(200).ifBlank { "Untitled" },
                "description" to video.description.take(5000),
                "channelName" to channelName.take(120),
                "category" to video.category.take(80),
                "tagsCsv" to video.tags.take(500),
                "hashtagsCsv" to hashtagsCsv.take(500),
                "searchTokens" to tokens.take(60),
                "thumbnailUri" to video.thumbnailUri.take(800),
                "viewCount" to video.views.coerceAtLeast(0),
                "durationSeconds" to video.durationSeconds.coerceAtLeast(0),
                "isLive" to video.isLiveRecording,
                "isHd" to video.isHd,
                "hasSubtitles" to video.hasSubtitles,
                "isPubliclyVisible" to isPublic,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val idxSnap = idxRef.get().await()
            if (idxSnap.exists()) {
                idxRef.update(idxPayload - "createdAt").await()
            } else {
                idxRef.set(idxPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "syncVideoAndIndex error: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun deleteVideoAndIndex(videoId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("videos").document(safeFirestoreId(videoId)).delete().await()
            db.collection("search_index").document(safeFirestoreId("video_$videoId")).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncPlaylist(playlist: PlaylistEntity, ownerUserId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: ownerUserId.ifBlank { return Result.failure(IllegalStateException("Google Sign-In required")) }
        val safeId = safeFirestoreId(playlist.id)
        return try {
            val docRef = db.collection("playlists").document(safeId)
            val snap = docRef.get().await()
            val mutable = mapOf(
                "channelId" to safeFirestoreId(playlist.channelId),
                "ownerUserId" to fbUid,
                "title" to playlist.title.take(120).ifBlank { "Playlist" },
                "description" to playlist.description.take(1000),
                "visibility" to playlist.visibility.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(mutable).await()
            } else {
                docRef.set(mutable + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncCommunityPost(post: CommunityPostEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(post.id)
        return try {
            val docRef = db.collection("community_posts").document(safeId)
            val snap = docRef.get().await()
            val mutable = mapOf(
                "channelId" to safeFirestoreId(post.channelId),
                "authorUserId" to fbUid,
                "text" to post.text.take(2000).ifBlank { "Post" },
                "imageUri" to post.imageUri.take(800),
                "pollOptionA" to post.pollOptionA.take(120),
                "pollOptionB" to post.pollOptionB.take(120),
                "votesA" to post.votesA.coerceAtLeast(0),
                "votesB" to post.votesB.coerceAtLeast(0),
                "likesCount" to post.likesCount.coerceAtLeast(0),
                "isApproved" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(mutable).await()
            } else {
                docRef.set(mutable + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncLiveBroadcast(broadcast: LiveBroadcastEntity, ownerUserId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: ownerUserId.ifBlank { return Result.failure(IllegalStateException("Google Sign-In required")) }
        val safeId = safeFirestoreId(broadcast.id)
        return try {
            val docRef = db.collection("live_broadcasts").document(safeId)
            val snap = docRef.get().await()
            val mutable = mapOf(
                "channelId" to safeFirestoreId(broadcast.channelId),
                "ownerUserId" to fbUid,
                "channelName" to broadcast.channelName.take(100).ifBlank { "Live Channel" },
                "title" to broadcast.title.take(180).ifBlank { "Live Stream" },
                "category" to broadcast.category.take(80).ifBlank { "Live" },
                "isActive" to broadcast.isActive,
                "viewerCount" to broadcast.viewerCount.coerceAtLeast(0),
                "peakViewers" to broadcast.peakViewers.coerceAtLeast(0),
                "liveMode" to broadcast.liveMode,
                "maxParticipants" to broadcast.maxParticipants,
                "participantChannelIdsCsv" to broadcast.participantChannelIdsCsv.take(1500),
                "sfuRoomToken" to broadcast.sfuRoomToken.take(120),
                "screenSharingParticipantId" to broadcast.screenSharingParticipantId.take(120),
                "recordingStatus" to broadcast.recordingStatus,
                "resolutionLabel" to broadcast.resolutionLabel,
                "bitrateKbps" to broadcast.bitrateKbps,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(mutable).await()
            } else {
                docRef.set(mutable + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncLiveParticipant(participant: LiveParticipantEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeBroadcastId = safeFirestoreId(participant.broadcastId)
        val safePartId = safeFirestoreId(participant.id)
        return try {
            db.collection("live_broadcasts")
                .document(safeBroadcastId)
                .collection("participants")
                .document(safePartId)
                .set(
                    mapOf(
                        "broadcastId" to participant.broadcastId,
                        "channelId" to participant.channelId,
                        "userId" to participant.userId,
                        "channelName" to participant.channelName.take(100),
                        "role" to participant.role,
                        "isMicOn" to participant.isMicOn,
                        "isCameraOn" to participant.isCameraOn,
                        "isScreenSharing" to participant.isScreenSharing,
                        "connectionStatus" to participant.connectionStatus,
                        "streamQualityLayer" to participant.streamQualityLayer,
                        "lastHeartbeatMs" to participant.lastHeartbeatMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncLiveInvitation(invitation: LiveInvitationEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("live_invitations").document(safeFirestoreId(invitation.id)).set(
                mapOf(
                    "broadcastId" to invitation.broadcastId,
                    "hostChannelId" to invitation.hostChannelId,
                    "hostChannelName" to invitation.hostChannelName,
                    "invitedChannelId" to invitation.invitedChannelId,
                    "invitedChannelOwnerUserId" to invitation.invitedChannelOwnerUserId,
                    "invitedChannelName" to invitation.invitedChannelName,
                    "status" to invitation.status,
                    "createdAtMs" to invitation.createdAtMs,
                    "respondedAtMs" to (invitation.respondedAtMs ?: 0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncLiveChatMessage(chat: LiveChatEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("live_broadcasts")
                .document(safeFirestoreId(chat.broadcastId))
                .collection("chat")
                .document(safeFirestoreId(chat.id))
                .set(
                    mapOf(
                        "senderUserId" to chat.senderUserId,
                        "senderName" to chat.senderName.take(100),
                        "text" to chat.text.take(500),
                        "timestamp" to chat.timestamp
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncLiveSignalingEvent(event: LiveSignalingMessageEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("live_broadcasts")
                .document(safeFirestoreId(event.broadcastId))
                .collection("signaling")
                .document(safeFirestoreId(event.id))
                .set(
                    mapOf(
                        "fromParticipantId" to event.fromParticipantId,
                        "toParticipantId" to event.toParticipantId,
                        "signalType" to event.signalType,
                        "payloadJson" to event.payloadJson.take(4000),
                        "createdAtMs" to event.createdAtMs
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncSearchIndexEntry(entry: SearchIndexEntryEntity, tokens: List<String>): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeDocId = safeFirestoreId(entry.docId)
        val safeEntityId = safeFirestoreId(entry.entityId)
        return try {
            val docRef = db.collection("search_index").document(safeDocId)
            val snap = docRef.get().await()
            val payload = mapOf(
                "entityType" to entry.entityType,
                "entityId" to safeEntityId,
                "ownerUserId" to fbUid,
                "channelId" to entry.channelId.take(128),
                "title" to entry.title.take(200).ifBlank { "Item" },
                "description" to entry.description.take(5000),
                "channelName" to entry.channelName.take(120),
                "category" to entry.category.take(80),
                "tagsCsv" to entry.tagsCsv.take(500),
                "hashtagsCsv" to entry.hashtagsCsv.take(500),
                "searchTokens" to tokens.take(60),
                "thumbnailUri" to entry.thumbnailUri.take(800),
                "viewCount" to entry.viewCount.coerceAtLeast(0),
                "durationSeconds" to entry.durationSeconds.coerceAtLeast(0),
                "isLive" to entry.isLive,
                "isHd" to entry.isHd,
                "hasSubtitles" to entry.hasSubtitles,
                "isPubliclyVisible" to entry.isPubliclyVisible,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(payload).await()
            } else {
                docRef.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncStory(story: StoryEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(story.id)
        return try {
            val docRef = db.collection("stories").document(safeId)
            val snap = docRef.get().await()
            val mutableFields = mapOf(
                "ownerUserId" to fbUid,
                "channelId" to safeFirestoreId(story.channelId),
                "channelName" to story.channelName.take(100),
                "avatarUri" to story.avatarUri.take(500),
                "storyType" to if (story.storyType == "PHOTO") "PHOTO" else "TEXT",
                "caption" to story.caption.take(300),
                "mediaUri" to story.mediaUri.take(800),
                "backgroundColorHex" to story.backgroundColorHex,
                "expiresAtMs" to story.expiresAtMs,
                "isPublic" to story.isPublic,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(mutableFields).await()
            } else {
                docRef.set(mutableFields + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("stories").document(safeFirestoreId(storyId)).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncHomePromoAd(ad: HomePromoAdEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(ad.id)
        return try {
            val docRef = db.collection("home_promotions").document(safeId)
            val snap = docRef.get().await()
            val baseMap = mapOf(
                "ownerUserId" to fbUid,
                "title" to ad.title.take(150),
                "description" to ad.description.take(600),
                "mediaUri" to ad.mediaUri.take(800),
                "mediaType" to ad.mediaType,
                "targetLink" to ad.targetLink.take(600),
                "ctaType" to ad.ctaType,
                "placementPosition" to ad.placementPosition,
                "isEnabled" to ad.isEnabled,
                "startAtMs" to ad.startAtMs,
                "endAtMs" to ad.endAtMs,
                "impressions" to ad.impressions,
                "clicks" to ad.clicks,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(baseMap).await()
            } else {
                docRef.set(baseMap + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteHomePromoAd(adId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("home_promotions").document(safeFirestoreId(adId)).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncPlatformConfig(cfg: PlatformConfigEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("platform_config").document("global").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "videoUploadsEnabled" to cfg.videoUploadsEnabled,
                    "shortsEnabled" to cfg.shortsEnabled,
                    "storyEnabled" to cfg.storyEnabled,
                    "liveStreamingEnabled" to cfg.liveStreamingEnabled,
                    "singleLiveEnabled" to cfg.singleLiveEnabled,
                    "multiGuestLiveEnabled" to cfg.multiGuestLiveEnabled,
                    "postEnabled" to cfg.postEnabled,
                    "searchEnabled" to cfg.searchEnabled,
                    "adsEnabled" to cfg.adsEnabled,
                    "cloudSyncEnabled" to cfg.cloudSyncEnabled,
                    "databaseEnabled" to cfg.databaseEnabled,
                    "searchEngineEnabled" to cfg.searchEngineEnabled,
                    "aiAssistantFeatureEnabled" to cfg.aiAssistantFeatureEnabled,
                    "homeDateBannerEnabled" to cfg.homeDateBannerEnabled,
                    "homeDateTextBn" to cfg.homeDateTextBn,
                    "homeDateTextEn" to cfg.homeDateTextEn,
                    "homeDateDisplayMode" to cfg.homeDateDisplayMode,
                    "homeDateAutoSwitchEnabled" to cfg.homeDateAutoSwitchEnabled,
                    "homeDateBnDurationSeconds" to cfg.homeDateBnDurationSeconds,
                    "homeDateEnDurationSeconds" to cfg.homeDateEnDurationSeconds,
                    "newsPromotionEnabled" to cfg.newsPromotionEnabled,
                    "homeLiveFeedEnabled" to cfg.homeLiveFeedEnabled,
                    "homeLiveFeedFrequency" to cfg.homeLiveFeedFrequency,
                    "homeLiveFeedMaxCards" to cfg.homeLiveFeedMaxCards,
                    "homeLiveFeedPlacementMode" to cfg.homeLiveFeedPlacementMode,
                    "homeLiveFeedApprovalRequired" to cfg.homeLiveFeedApprovalRequired,
                    "homeFeedArrangementEnabled" to cfg.homeFeedArrangementEnabled,
                    "homeFeedShortsCount" to cfg.homeFeedShortsCount,
                    "homeFeedLongsCount" to cfg.homeFeedLongsCount,
                    "homeFeedRepeatEnabled" to cfg.homeFeedRepeatEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncSearchConfig(cfg: SearchSystemConfigEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("search_config").document("global").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "masterSearchEnabled" to cfg.masterSearchEnabled,
                    "externalEngineMode" to cfg.externalEngineMode.take(40),
                    "indexedItemCount" to cfg.indexedItemCount,
                    "weightRelevance" to cfg.weightRelevance.toDouble(),
                    "weightPopularity" to cfg.weightPopularity.toDouble(),
                    "weightRecency" to cfg.weightRecency.toDouble(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logTelemetry(serviceName: String, operation: String, status: String, messageBn: String) {
        val db = dbOrNull() ?: return
        val fbUid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            val id = safeFirestoreId("log_${System.currentTimeMillis()}")
            db.collection("cloud_telemetry").document(id).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "serviceName" to serviceName.take(60),
                    "operation" to operation.take(80),
                    "status" to status.take(40),
                    "messageBn" to messageBn.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun syncAiActionLog(log: AiActionLogEntity) {
        val db = dbOrNull() ?: return
        val fbUid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            val safeId = safeFirestoreId("${log.id}_${log.status}")
            val docRef = db.collection("ai_action_logs").document(safeId)
            // ai_action_logs rules forbid updates; create immutable audit document once per status snapshot
            if (!docRef.get().await().exists()) {
                docRef.set(
                    mapOf(
                        "ownerUserId" to fbUid,
                        "logId" to log.id.take(120),
                        "commandPrompt" to log.commandPrompt.take(500),
                        "actionDomain" to log.actionDomain.take(80),
                        "actionType" to log.actionType.take(80),
                        "targetId" to log.targetId.take(128),
                        "targetName" to log.targetName.take(160),
                        "status" to log.status.take(40).ifBlank { "LOGGED" },
                        "summaryBn" to log.summaryBn.take(500),
                        "summaryEn" to log.summaryEn.take(500),
                        "issuesDetectedCount" to log.issuesDetectedCount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun syncPaymentSystemConfig(cfg: PaymentSystemConfigEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("payment_system_config").document("global").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "monthlyPayoutScheduleDay" to cfg.monthlyPayoutScheduleDay.name,
                    "minPayoutBdt" to cfg.minPayoutBdt,
                    "enabledIntlMethodsCsv" to cfg.enabledIntlMethodsCsv.take(400),
                    "intlApiConfiguredCsv" to cfg.intlApiConfiguredCsv.take(400),
                    "intlOwnerApprovedCsv" to cfg.intlOwnerApprovedCsv.take(400),
                    "ownerPaymentHelpNoteBn" to cfg.ownerPaymentHelpNoteBn.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncPaymentAccount(acc: PaymentAccountEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(acc.id)
        return try {
            val docRef = db.collection("creator_payment_accounts").document(safeId)
            val snap = docRef.get().await()
            val payload = mapOf(
                "ownerUserId" to fbUid,
                "channelId" to safeFirestoreId(acc.channelId),
                "providerId" to acc.providerId.take(64),
                "providerDisplayName" to acc.providerDisplayName.take(120),
                "accountTitle" to acc.accountTitle.take(120),
                "accountNumberOrIban" to acc.accountNumberOrIban.take(120),
                "region" to acc.region.take(16),
                "countryName" to acc.countryName.take(80),
                "verificationStatus" to acc.verificationStatus.name,
                "hasPendingChange" to acc.hasPendingChange,
                "pendingProviderId" to acc.pendingProviderId.take(64),
                "pendingAccountTitle" to acc.pendingAccountTitle.take(120),
                "pendingAccountNumberOrIban" to acc.pendingAccountNumberOrIban.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(payload).await()
            } else {
                docRef.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncCreatorPayout(payout: CreatorPayoutTransactionEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(payout.id)
        return try {
            val docRef = db.collection("creator_payout_transactions").document(safeId)
            val snap = docRef.get().await()
            val payload = mapOf(
                "creatorChannelId" to safeFirestoreId(payout.creatorChannelId),
                "ownerUserId" to payout.ownerUserId.ifBlank { fbUid },
                "billingMonthKey" to payout.billingMonthKey.take(16),
                "amountBdt" to payout.amountBdt,
                "methodDisplayName" to payout.methodDisplayName.take(120),
                "status" to payout.status.name,
                "transactionId" to payout.transactionId.take(120),
                "receiptImageUri" to payout.receiptImageUri.take(800),
                "receiptNote" to payout.receiptNote.take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(payload).await()
            } else {
                docRef.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncPaymentComplaint(cmp: PaymentComplaintEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(cmp.id)
        return try {
            val docRef = db.collection("payment_complaints").document(safeId)
            val snap = docRef.get().await()
            val payload = mapOf(
                "creatorChannelId" to safeFirestoreId(cmp.creatorChannelId),
                "ownerUserId" to fbUid,
                "billingMonthKey" to cmp.billingMonthKey.take(16),
                "subject" to cmp.subject.take(160),
                "details" to cmp.details.take(2000),
                "proofImageUri" to cmp.proofImageUri.take(800),
                "status" to cmp.status.name,
                "ownerReply" to cmp.ownerReply.take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(payload).await()
            } else {
                docRef.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncPaymentAuditLog(log: PaymentAuditLogEntity) {
        val db = dbOrNull() ?: return
        val fbUid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            val safeId = safeFirestoreId(log.id)
            db.collection("payment_audit_logs").document(safeId).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "channelId" to log.channelId.take(128),
                    "actorRole" to log.actorRole.take(40),
                    "actionType" to log.actionType.take(80),
                    "details" to log.details.take(500),
                    "status" to "LOGGED",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun syncAdCampaign(campaign: AdCampaignEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(campaign.id)
        return try {
            val docRef = db.collection("ad_campaigns").document(safeId)
            val payload = mapOf(
                "ownerUserId" to fbUid,
                "applicantUserId" to campaign.applicantUserId,
                "entityType" to campaign.entityType,
                "companyName" to campaign.companyName.take(160),
                "contactPersonName" to campaign.contactPersonName.take(120),
                "selectedCountryCode" to campaign.selectedCountryCode,
                "adTypeCode" to campaign.adTypeCode,
                "packageId" to campaign.packageId,
                "durationSeconds" to campaign.durationSeconds,
                "campaignDays" to campaign.campaignDays,
                "dailyMinutesLimit" to campaign.dailyMinutesLimit,
                "targetImpressions" to campaign.targetImpressions,
                "impressionsServed" to campaign.impressionsServed,
                "completedViews" to campaign.completedViews,
                "skipsCount" to campaign.skipsCount,
                "totalPriceBdt" to campaign.totalPriceBdt,
                "paymentCurrencyCode" to campaign.paymentCurrencyCode,
                "paymentVerified" to campaign.paymentVerified,
                "videoReviewedByOwner" to campaign.videoReviewedByOwner,
                "status" to campaign.status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAdCampaign(campaignId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("ad_campaigns").document(safeFirestoreId(campaignId)).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAdPackage(pkg: AdPackageEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(pkg.id)
        return try {
            db.collection("ad_packages").document(safeId).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "name" to pkg.name.take(120),
                    "adTypeCode" to pkg.adTypeCode,
                    "durationSeconds" to pkg.durationSeconds,
                    "isSkippable" to pkg.isSkippable,
                    "skipAfterSeconds" to pkg.skipAfterSeconds,
                    "dailyMinutesLimit" to pkg.dailyMinutesLimit,
                    "campaignDays" to pkg.campaignDays,
                    "targetImpressions" to pkg.targetImpressions,
                    "priceBdt" to pkg.priceBdt,
                    "extraChargePer1kBdt" to pkg.extraChargePer1kBdt,
                    "isEnabled" to pkg.isEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAdPackage(packageId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("ad_packages").document(safeFirestoreId(packageId)).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAdPlatformConfig(cfg: AdPlatformConfigEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("ad_platform_config").document("global").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "defaultSkipAfterSeconds" to cfg.defaultSkipAfterSeconds,
                    "nonSkippableMaxSeconds" to cfg.nonSkippableMaxSeconds,
                    "defaultDailyMinutesLimit" to cfg.defaultDailyMinutesLimit,
                    "defaultCampaignDays" to cfg.defaultCampaignDays,
                    "defaultTargetImpressions" to cfg.defaultTargetImpressions,
                    "defaultBasePriceBdt" to cfg.defaultBasePriceBdt,
                    "extraImpressionChargePer1kBdt" to cfg.extraImpressionChargePer1kBdt,
                    "enabledAdTypesCsv" to cfg.enabledAdTypesCsv,
                    "enabledCountriesCsv" to cfg.enabledCountriesCsv,
                    "placementHomePageEnabled" to cfg.placementHomePageEnabled,
                    "placementHomeOtherEnabled" to cfg.placementHomeOtherEnabled,
                    "placementPlayerBeforeEnabled" to cfg.placementPlayerBeforeEnabled,
                    "placementPlayerMidEnabled" to cfg.placementPlayerMidEnabled,
                    "placementPlayerAfterEnabled" to cfg.placementPlayerAfterEnabled,
                    "placementVideoFeedEnabled" to cfg.placementVideoFeedEnabled,
                    "placementLiveStreamEnabled" to cfg.placementLiveStreamEnabled,
                    "placementSearchResultsEnabled" to cfg.placementSearchResultsEnabled,
                    "placementCategoryPageEnabled" to cfg.placementCategoryPageEnabled,
                    "placementRelatedVideosEnabled" to cfg.placementRelatedVideosEnabled,
                    "placementSidebarEnabled" to cfg.placementSidebarEnabled,
                    "placementDeviceScope" to cfg.placementDeviceScope,
                    "adRotationEnabled" to cfg.adRotationEnabled,
                    "defaultVideoIntervalVideos" to cfg.defaultVideoIntervalVideos,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAdPublisher(publisher: AdPublisherEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(publisher.id)
        return try {
            db.collection("ad_publishers").document(safeId).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "name" to publisher.name.take(120),
                    "publisherType" to publisher.publisherType.take(40),
                    "contactName" to publisher.contactName.take(120),
                    "contactEmail" to publisher.contactEmail.take(160),
                    "contactPhone" to publisher.contactPhone.take(40),
                    "countryCode" to publisher.countryCode.take(16),
                    "networkOrGatewayId" to publisher.networkOrGatewayId.take(80),
                    "revenueSharePercent" to publisher.revenueSharePercent,
                    "status" to publisher.status.take(24),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAdPublisher(publisherId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("ad_publishers").document(safeFirestoreId(publisherId)).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncOwnerTimeFeatureConfig(config: OwnerTimeFeatureConfigEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("time_management_config").document("global").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "featureStatesCsv" to config.featureStatesCsv.take(2000),
                    "updatedByOwnerId" to config.updatedByOwnerId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncUserTimeProfile(profile: UserTimeManagementProfileEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeUid = safeFirestoreId(fbUid)
        return try {
            db.collection("user_time_profiles").document(safeUid).set(
                mapOf(
                    "userId" to fbUid,
                    "dailyWatchLimitMinutes" to profile.dailyWatchLimitMinutes,
                    "warningBeforeLimitMinutes" to profile.warningBeforeLimitMinutes,
                    "focusDefaultMinutes" to profile.focusDefaultMinutes,
                    "breakWorkIntervalMinutes" to profile.breakWorkIntervalMinutes,
                    "breakStudyIntervalMinutes" to profile.breakStudyIntervalMinutes,
                    "sleepBedtimeMinuteOfDay" to profile.sleepBedtimeMinuteOfDay,
                    "sleepWakeMinuteOfDay" to profile.sleepWakeMinuteOfDay,
                    "sleepReminderLeadMinutes" to profile.sleepReminderLeadMinutes,
                    "manualScheduleEnabled" to profile.manualScheduleEnabled,
                    "manualBlockedStartMinute" to profile.manualBlockedStartMinute,
                    "manualBlockedEndMinute" to profile.manualBlockedEndMinute,
                    "manualAllowedDaysCsv" to profile.manualAllowedDaysCsv.take(40),
                    "autoTimeManagementEnabled" to profile.autoTimeManagementEnabled,
                    "emergencyOverrideDurationMinutes" to profile.emergencyOverrideDurationMinutes,
                    "overrideExpiresAtMs" to profile.overrideExpiresAtMs,
                    "personalArchiveConsentEnabled" to profile.personalArchiveConsentEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncUserTimeItem(item: UserTimeManagementItemEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(item.id)
        return try {
            db.collection("user_time_items").document(safeId).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "featureKey" to item.featureKey.name,
                    "itemType" to item.itemType.name,
                    "title" to item.title.take(200),
                    "notes" to item.notes.take(1000),
                    "categoryOrSubject" to item.categoryOrSubject.take(120),
                    "goalScope" to item.goalScope.name,
                    "startMinuteOfDay" to item.startMinuteOfDay,
                    "endMinuteOfDay" to item.endMinuteOfDay,
                    "targetMinutes" to item.targetMinutes,
                    "dateKey" to item.dateKey.take(16),
                    "dateEpochDay" to item.dateEpochDay,
                    "daysOfWeekCsv" to item.daysOfWeekCsv.take(40),
                    "isCompleted" to item.isCompleted,
                    "isEnabled" to item.isEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUserTimeItem(itemId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("user_time_items").document(safeFirestoreId(itemId)).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncUserDailyTimeLog(log: UserDailyTimeLogEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId("${fbUid}_${log.dateKey}")
        return try {
            db.collection("user_time_daily_logs").document(safeId).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "dateKey" to log.dateKey.take(10),
                    "dateEpochDay" to log.dateEpochDay,
                    "videoWatchSeconds" to log.videoWatchSeconds,
                    "shortWatchSeconds" to log.shortWatchSeconds,
                    "longWatchSeconds" to log.longWatchSeconds,
                    "screenTimeSeconds" to log.screenTimeSeconds,
                    "focusMinutesCompleted" to log.focusMinutesCompleted,
                    "studyMinutesLogged" to log.studyMinutesLogged,
                    "workMinutesLogged" to log.workMinutesLogged,
                    "sleepMinutesLogged" to log.sleepMinutesLogged,
                    "breaksTaken" to log.breaksTaken,
                    "routinesCompleted" to log.routinesCompleted,
                    "goalsCompleted" to log.goalsCompleted,
                    "isArchived" to log.isArchived,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncUserFocusSession(session: UserFocusSessionEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("user_focus_sessions").document(safeFirestoreId(session.id)).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "dateKey" to session.dateKey.take(10),
                    "dateEpochDay" to session.dateEpochDay,
                    "plannedMinutes" to session.plannedMinutes,
                    "actualSeconds" to session.actualSeconds,
                    "completed" to session.completed,
                    "startedAtMs" to session.startedAtMs,
                    "endedAtMs" to session.endedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearUserTimeData(includeArchive: Boolean): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            val itemsSnap = db.collection("user_time_items")
                .whereEqualTo("ownerUserId", fbUid)
                .get()
                .await()
            itemsSnap.documents.forEach { it.reference.delete().await() }

            val focusSnap = db.collection("user_focus_sessions")
                .whereEqualTo("ownerUserId", fbUid)
                .get()
                .await()
            focusSnap.documents.forEach { it.reference.delete().await() }

            val logsSnap = db.collection("user_time_daily_logs")
                .whereEqualTo("ownerUserId", fbUid)
                .get()
                .await()
            logsSnap.documents.forEach { doc ->
                val archived = doc.getBoolean("isArchived") == true
                if (includeArchive || !archived) {
                    doc.reference.delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncNewsPromotion(news: NewsPromotionEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeId = safeFirestoreId(news.id)
        return try {
            db.collection("news_promotions").document(safeId).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "title" to news.title.take(220),
                    "details" to news.details.take(3000),
                    "category" to news.category.take(48),
                    "isEnabled" to news.isEnabled,
                    "createdAtMs" to news.createdAtMs,
                    "updatedAtMs" to news.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteNewsPromotion(newsId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("news_promotions").document(safeFirestoreId(newsId)).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    data class NewsCloudSnapshot(
        val activeItems: List<NewsPromotionEntity>,
        val removedIds: Set<String>
    )

    data class PlatformConfigRemotePatch(
        val newsPromotionEnabled: Boolean?,
        val homeDateBannerEnabled: Boolean?,
        val homeDateTextBn: String?,
        val homeDateTextEn: String?,
        val homeDateDisplayMode: String?,
        val homeDateAutoSwitchEnabled: Boolean?,
        val homeDateBnDurationSeconds: Int?,
        val homeDateEnDurationSeconds: Int?,
        val homeLiveFeedEnabled: Boolean?,
        val homeLiveFeedFrequency: Int?,
        val homeLiveFeedMaxCards: Int?,
        val homeLiveFeedPlacementMode: String?,
        val homeLiveFeedApprovalRequired: Boolean?,
        val homeFeedArrangementEnabled: Boolean? = null,
        val homeFeedShortsCount: Int? = null,
        val homeFeedLongsCount: Int? = null,
        val homeFeedRepeatEnabled: Boolean? = null
    )

    fun observePublicNewsPromotions(): Flow<NewsCloudSnapshot> = callbackFlow {
        val db = dbOrNull()
        if (db == null) {
            close()
            return@callbackFlow
        }
        val registration = db.collection("news_promotions")
            .whereEqualTo("isEnabled", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "news_promotions snapshot error: ${error.code} ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val removedIds = snapshot.documentChanges
                    .filter { it.type == DocumentChange.Type.REMOVED }
                    .map { it.document.id }
                    .toSet()
                val items = snapshot.documents.mapNotNull { doc ->
                    val title = doc.getString("title")?.trim().orEmpty()
                    if (title.isEmpty()) return@mapNotNull null
                    val estUpdatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
                    val createdMs = (doc.get("createdAtMs") as? Number)?.toLong() ?: estUpdatedTs ?: System.currentTimeMillis()
                    val updatedMs = (doc.get("updatedAtMs") as? Number)?.toLong() ?: estUpdatedTs ?: createdMs
                    NewsPromotionEntity(
                        id = doc.id,
                        title = title.take(220),
                        details = doc.getString("details")?.take(3000).orEmpty(),
                        category = doc.getString("category")?.ifBlank { "IMPORTANT_NOTICE" } ?: "IMPORTANT_NOTICE",
                        isEnabled = doc.getBoolean("isEnabled") ?: true,
                        createdByOwnerId = doc.getString("ownerUserId").orEmpty(),
                        createdAtMs = createdMs,
                        updatedAtMs = updatedMs
                    )
                }
                trySend(NewsCloudSnapshot(activeItems = items, removedIds = removedIds))
            }
        awaitClose { registration.remove() }
    }

    fun observeGlobalPlatformConfig(): Flow<PlatformConfigRemotePatch> = callbackFlow {
        val db = dbOrNull()
        if (db == null) {
            close()
            return@callbackFlow
        }
        val registration = db.collection("platform_config")
            .document("global")
            .addSnapshotListener { doc, error ->
                if (error != null) {
                    Log.w(TAG, "platform_config/global snapshot error: ${error.code} ${error.message}")
                    return@addSnapshotListener
                }
                if (doc == null || !doc.exists()) return@addSnapshotListener
                trySend(
                    PlatformConfigRemotePatch(
                        newsPromotionEnabled = doc.getBoolean("newsPromotionEnabled"),
                        homeDateBannerEnabled = doc.getBoolean("homeDateBannerEnabled"),
                        homeDateTextBn = doc.getString("homeDateTextBn"),
                        homeDateTextEn = doc.getString("homeDateTextEn"),
                        homeDateDisplayMode = doc.getString("homeDateDisplayMode"),
                        homeDateAutoSwitchEnabled = doc.getBoolean("homeDateAutoSwitchEnabled"),
                        homeDateBnDurationSeconds = (doc.get("homeDateBnDurationSeconds") as? Number)?.toInt(),
                        homeDateEnDurationSeconds = (doc.get("homeDateEnDurationSeconds") as? Number)?.toInt(),
                        homeLiveFeedEnabled = doc.getBoolean("homeLiveFeedEnabled"),
                        homeLiveFeedFrequency = (doc.get("homeLiveFeedFrequency") as? Number)?.toInt(),
                        homeLiveFeedMaxCards = (doc.get("homeLiveFeedMaxCards") as? Number)?.toInt(),
                        homeLiveFeedPlacementMode = doc.getString("homeLiveFeedPlacementMode"),
                        homeLiveFeedApprovalRequired = doc.getBoolean("homeLiveFeedApprovalRequired"),
                        homeFeedArrangementEnabled = doc.getBoolean("homeFeedArrangementEnabled"),
                        homeFeedShortsCount = (doc.get("homeFeedShortsCount") as? Number)?.toInt(),
                        homeFeedLongsCount = (doc.get("homeFeedLongsCount") as? Number)?.toInt(),
                        homeFeedRepeatEnabled = doc.getBoolean("homeFeedRepeatEnabled")
                    )
                )
            }
        awaitClose { registration.remove() }
    }

    suspend fun syncShortsSystemConfig(config: ShortsSystemConfigEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("shorts_system_config").document("global").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "masterEnabled" to config.masterEnabled,
                    "shortsSystemEnabled" to config.shortsSystemEnabled,
                    "shortsCameraEnabled" to config.shortsCameraEnabled,
                    "shortsUploadEnabled" to config.shortsUploadEnabled,
                    "shortsEditingEnabled" to config.shortsEditingEnabled,
                    "cameraEffectsEnabled" to config.cameraEffectsEnabled,
                    "videoFiltersEnabled" to config.videoFiltersEnabled,
                    "arEffectsEnabled" to config.arEffectsEnabled,
                    "beautyEffectsEnabled" to config.beautyEffectsEnabled,
                    "audioEffectsEnabled" to config.audioEffectsEnabled,
                    "backgroundRemoveEnabled" to config.backgroundRemoveEnabled,
                    "noiseRemovalEnabled" to config.noiseRemovalEnabled,
                    "shortsRecommendationEnabled" to config.shortsRecommendationEnabled,
                    "shortsViewerEnabled" to config.shortsViewerEnabled,
                    "fullScreenAdAfterShortsCount" to config.fullScreenAdAfterShortsCount,
                    "fullScreenAdDefaultDurationSec" to config.fullScreenAdDefaultDurationSec,
                    "fullScreenAdSkipAfterSec" to config.fullScreenAdSkipAfterSec,
                    "sameAdMaxRepeatPerSession" to config.sameAdMaxRepeatPerSession,
                    "maxAdsPerUserPerDay" to config.maxAdsPerUserPerDay,
                    "adShowStartHour" to config.adShowStartHour,
                    "adShowEndHour" to config.adShowEndHour,
                    "adAllowedCountriesCsv" to config.adAllowedCountriesCsv,
                    "adAllowedChannelMode" to config.adAllowedChannelMode,
                    "fmtFullScreenVideoAd" to config.fmtFullScreenVideoAd,
                    "fmtSkippableAd" to config.fmtSkippableAd,
                    "fmtNonSkippableAd" to config.fmtNonSkippableAd,
                    "fmtSponsoredShorts" to config.fmtSponsoredShorts,
                    "fmtOverlayAd" to config.fmtOverlayAd,
                    "fmtBottomBannerAd" to config.fmtBottomBannerAd,
                    "fmtProductAd" to config.fmtProductAd,
                    "fmtInteractiveAd" to config.fmtInteractiveAd,
                    "fmtAppInstallAd" to config.fmtAppInstallAd,
                    "fmtBrandPromotionAd" to config.fmtBrandPromotionAd,
                    "updatedAtMs" to config.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncShortsAdLibrary(ad: ShortsAdLibraryEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("shorts_ad_library").document(safeFirestoreId(ad.id)).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "name" to ad.name.take(180),
                    "advertiserName" to ad.advertiserName.take(180),
                    "videoUri" to ad.videoUri.take(1000),
                    "thumbnailUri" to ad.thumbnailUri.take(1000),
                    "category" to ad.category.take(80),
                    "durationSeconds" to ad.durationSeconds,
                    "skipAfterSeconds" to ad.skipAfterSeconds,
                    "adFormatCode" to ad.adFormatCode,
                    "targetCountriesCsv" to ad.targetCountriesCsv,
                    "targetChannelIdsCsv" to ad.targetChannelIdsCsv,
                    "startDateMs" to ad.startDateMs,
                    "endDateMs" to ad.endDateMs,
                    "status" to ad.status,
                    "ownerApproved" to ad.ownerApproved,
                    "isPaidAd" to ad.isPaidAd,
                    "paymentVerified" to ad.paymentVerified,
                    "copyrightVerified" to ad.copyrightVerified,
                    "policyVerified" to ad.policyVerified,
                    "impressionsCount" to ad.impressionsCount,
                    "skipsCount" to ad.skipsCount,
                    "clicksCount" to ad.clicksCount,
                    "completedViewsCount" to ad.completedViewsCount,
                    "updatedAtMs" to ad.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncShortsChannelAdAssignment(assignment: ShortsChannelAdAssignmentEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("shorts_channel_ad_assignments").document(safeFirestoreId(assignment.id)).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "adId" to assignment.adId,
                    "channelId" to assignment.channelId,
                    "channelNameSnapshot" to assignment.channelNameSnapshot,
                    "placementFormatCode" to assignment.placementFormatCode,
                    "frequencyAfterShorts" to assignment.frequencyAfterShorts,
                    "maxDailyShows" to assignment.maxDailyShows,
                    "startDateMs" to assignment.startDateMs,
                    "endDateMs" to assignment.endDateMs,
                    "status" to assignment.status,
                    "isEnabled" to assignment.isEnabled,
                    "updatedAtMs" to assignment.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncShortsAiRecommendation(rec: ShortsAiRecommendationEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("shorts_ai_recommendations").document(safeFirestoreId(rec.id)).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "adId" to rec.adId,
                    "targetChannelId" to rec.targetChannelId,
                    "recommendationType" to rec.recommendationType,
                    "status" to rec.status,
                    "reviewedByOwnerId" to rec.reviewedByOwnerId,
                    "createdAtMs" to rec.createdAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncShortsAuditLog(log: ShortsManagementAuditLogEntity) {
        val db = dbOrNull() ?: return
        val fbUid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            db.collection("shorts_management_audit_logs").document(safeFirestoreId(log.id)).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "actorUserId" to log.actorUserId,
                    "actorRole" to log.actorRole,
                    "sectionKey" to log.sectionKey,
                    "actionType" to log.actionType,
                    "targetId" to log.targetId,
                    "summaryEn" to log.summaryEn.take(300),
                    "timestampMs" to log.timestampMs,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun syncAnimationAndLogoConfig(settings: YouDvdAnimationSettingsState): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("platform_config").document("animation_and_logo").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "openingAnimationEnabled" to settings.openingAnimationEnabled,
                    "adminPanelAnimationEnabled" to settings.adminPanelAnimationEnabled,
                    "notificationAnimationEnabled" to settings.notificationAnimationEnabled,
                    "otherUiAnimationEnabled" to settings.otherUiAnimationEnabled,
                    "useDefaultAnimation" to settings.useDefaultAnimation,
                    "selectedAnimationKey" to settings.selectedAnimationKey,
                    "animationDurationMs" to settings.animationDurationMs,
                    "customAnimationsCsv" to settings.customAnimationsCsv.take(2000),
                    "customUploadedAnimationUri" to settings.customUploadedAnimationUri.take(1000),
                    "customUploadedAnimationType" to settings.customUploadedAnimationType,
                    "activeCustomLogoUri" to settings.activeCustomLogoUri.take(1000),
                    "previousCustomLogoUri" to settings.previousCustomLogoUri.take(1000),
                    "animTargetAppOpening" to settings.animTargetAppOpening,
                    "animTargetHomeHeaderLogo" to settings.animTargetHomeHeaderLogo,
                    "animTargetNotification" to settings.animTargetNotification,
                    "animTargetOwnerPanel" to settings.animTargetOwnerPanel,
                    "logoTargetHomeHeader" to settings.logoTargetHomeHeader,
                    "logoTargetOpeningAnimation" to settings.logoTargetOpeningAnimation,
                    "logoTargetOwnerPanel" to settings.logoTargetOwnerPanel,
                    "logoTargetStudioAndLive" to settings.logoTargetStudioAndLive,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncBrandAnimationSnapshot(snapshot: BrandAnimationSnapshotEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("brand_animation_snapshots").document(safeFirestoreId(snapshot.id)).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "actionLabel" to snapshot.actionLabel.take(120),
                    "openingAnimationEnabled" to snapshot.openingAnimationEnabled,
                    "adminPanelAnimationEnabled" to snapshot.adminPanelAnimationEnabled,
                    "notificationAnimationEnabled" to snapshot.notificationAnimationEnabled,
                    "otherUiAnimationEnabled" to snapshot.otherUiAnimationEnabled,
                    "useDefaultAnimation" to snapshot.useDefaultAnimation,
                    "selectedAnimationKey" to snapshot.selectedAnimationKey,
                    "animationDurationMs" to snapshot.animationDurationMs,
                    "customUploadedAnimationUri" to snapshot.customUploadedAnimationUri.take(1000),
                    "activeCustomLogoUri" to snapshot.activeCustomLogoUri.take(1000),
                    "createdAtMs" to snapshot.createdAtMs,
                    "createdAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncCountryAnimationEvent(event: CountryAnimationEventEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("country_animation_events").document(safeFirestoreId(event.id)).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "countryCode" to event.countryCode,
                    "countryNameEn" to event.countryNameEn,
                    "countryNameBn" to event.countryNameBn,
                    "eventName" to event.eventName.take(180),
                    "mediaUri" to event.mediaUri.take(1000),
                    "mediaType" to event.mediaType,
                    "eventLogoUri" to event.eventLogoUri.take(1000),
                    "eventLogoCloudUrl" to event.eventLogoCloudUrl.take(1000),
                    "cloudStorageUrl" to event.cloudStorageUrl.take(1000),
                    "startAtMs" to event.startAtMs,
                    "endAtMs" to event.endAtMs,
                    "isEnabled" to event.isEnabled,
                    "allowOtherCountries" to event.allowOtherCountries,
                    "updatedAtMs" to event.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCountryAnimationEvent(eventId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("country_animation_events").document(safeFirestoreId(eventId)).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncInactiveChannelSummary(
        policy: InactiveChannelPolicyEntity,
        metrics: com.example.inactive.InactiveDashboardMetrics,
        snapshots: List<com.example.inactive.ChannelInactivitySnapshot>
    ): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("platform_config").document("inactive_channel_policy").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "tier1MinDays" to policy.tier1MinDays,
                    "tier2MinDays" to policy.tier2MinDays,
                    "tier3MinDays" to policy.tier3MinDays,
                    "tier4MinDays" to policy.tier4MinDays,
                    "recoveryGraceDays" to policy.recoveryGraceDays,
                    "popularVideoMinViews" to policy.popularVideoMinViews,
                    "popularVideoMinWatchHours" to policy.popularVideoMinWatchHours,
                    "preservePopularVideosOnChannelClose" to policy.preservePopularVideosOnChannelClose,
                    "autoDailyScanEnabled" to policy.autoDailyScanEnabled,
                    "totalChannels" to metrics.totalChannels,
                    "inactiveChannels" to metrics.inactiveChannels,
                    "twoYearsCompletedCount" to metrics.twoYearsCompletedCount,
                    "totalChannelsDeleted" to metrics.deletedChannelsCount,
                    "totalStorageFreedMb" to metrics.totalStorageFreedMb,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            snapshots.take(20).forEach { snap ->
                val chId = safeFirestoreId(snap.channel.id)
                db.collection("inactive_channels_index").document(chId).set(
                    mapOf(
                        "channelId" to chId,
                        "channelName" to snap.channel.name.take(100),
                        "ownerUserId" to snap.channel.ownerUserId,
                        "tier" to snap.computedTier,
                        "inactiveDays" to snap.duration.totalDays,
                        "popularProtectedCount" to snap.popularProtectedCount,
                        "storageMb" to snap.totalStorageMb,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncInactiveMessageLog(log: InactiveChannelMessageLogEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("inactive_channel_messages").document(safeFirestoreId(log.id)).set(
                mapOf(
                    "channelId" to log.channelId,
                    "ownerUserId" to log.ownerUserId,
                    "ownerEmail" to log.ownerEmail,
                    "tierCode" to log.tierCode,
                    "messageType" to log.messageType,
                    "languageCode" to log.languageCode,
                    "subject" to log.subject.take(200),
                    "body" to log.body.take(4000),
                    "deliveryStatus" to log.deliveryStatus,
                    "isAutomated" to log.isAutomated,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncDeletedChannelAudit(audit: DeletedChannelAuditEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("deleted_channel_audits").document(safeFirestoreId(audit.id)).set(
                mapOf(
                    "channelId" to audit.channelId,
                    "channelName" to audit.channelName,
                    "ownerUserId" to audit.ownerUserId,
                    "deletedVideoCount" to audit.deletedVideoCount,
                    "preservedPopularVideoCount" to audit.preservedPopularVideoCount,
                    "freedStorageMb" to audit.freedStorageMb,
                    "backupSnapshotJson" to audit.backupSnapshotJson.take(15000),
                    "approvedByOwnerId" to audit.approvedByOwnerId,
                    "deletedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncStudioInboxMessage(msg: StudioInboxMessageEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("studio_inbox_messages").document(safeFirestoreId(msg.id)).set(
                mapOf(
                    "idempotencyKey" to msg.idempotencyKey,
                    "recipientOwnerUserId" to msg.recipientOwnerUserId,
                    "recipientChannelId" to msg.recipientChannelId,
                    "recipientEmail" to msg.recipientEmail,
                    "senderUserId" to msg.senderUserId,
                    "categoryBucket" to msg.categoryBucket,
                    "messageType" to msg.messageType,
                    "titleBn" to msg.titleBn.take(200),
                    "titleEn" to msg.titleEn.take(200),
                    "bodyBn" to msg.bodyBn.take(4000),
                    "bodyEn" to msg.bodyEn.take(4000),
                    "fixActionTarget" to msg.fixActionTarget,
                    "isRead" to msg.isRead,
                    "readAtMs" to msg.readAtMs,
                    "isImportant" to msg.isImportant,
                    "isArchived" to msg.isArchived,
                    "deliveryStatus" to msg.deliveryStatus,
                    "createdAtMs" to msg.createdAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncStudioInboxReadState(messageId: String, isRead: Boolean, readAtMs: Long): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("studio_inbox_messages").document(safeFirestoreId(messageId)).update(
                mapOf(
                    "isRead" to isRead,
                    "readAtMs" to readAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncLiveGovernanceConfig(cfg: LiveGovernanceConfigEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("platform_config").document("live_governance").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "liveStreamingEnabled" to cfg.liveStreamingEnabled,
                    "multiGuestLiveEnabled" to cfg.multiGuestLiveEnabled,
                    "maxGuestsLimit" to cfg.maxGuestsLimit,
                    "liveChatEnabled" to cfg.liveChatEnabled,
                    "voiceInputEnabled" to cfg.voiceInputEnabled,
                    "voiceLanguageEnabled" to cfg.voiceLanguageEnabled,
                    "defaultVoiceLanguageCode" to cfg.defaultVoiceLanguageCode,
                    "liveRecordingEnabled" to cfg.liveRecordingEnabled,
                    "autoUploadAfterLiveEnabled" to cfg.autoUploadAfterLiveEnabled,
                    "docImageVideoSharingEnabled" to cfg.docImageVideoSharingEnabled,
                    "documentSharingEnabled" to cfg.documentSharingEnabled,
                    "imageSharingEnabled" to cfg.imageSharingEnabled,
                    "videoSharingEnabled" to cfg.videoSharingEnabled,
                    "docEditingPermissionEnabled" to cfg.docEditingPermissionEnabled,
                    "micControlEnabled" to cfg.micControlEnabled,
                    "cameraControlEnabled" to cfg.cameraControlEnabled,
                    "channelPublishingPermissionEnabled" to cfg.channelPublishingPermissionEnabled,
                    "uploadRetryEnabled" to cfg.uploadRetryEnabled,
                    "liveChatModerationEnabled" to cfg.liveChatModerationEnabled,
                    "blockUserEnabled" to cfg.blockUserEnabled,
                    "reportControlEnabled" to cfg.reportControlEnabled,
                    "adultContentFilterEnabled" to cfg.adultContentFilterEnabled,
                    "channelApprovalEnabled" to cfg.channelApprovalEnabled,
                    "adminPermissionControlEnabled" to cfg.adminPermissionControlEnabled,
                    "moderatorPermissionControlEnabled" to cfg.moderatorPermissionControlEnabled,
                    "guestInvitationEnabled" to cfg.guestInvitationEnabled,
                    "liveBannerEnabled" to cfg.liveBannerEnabled,
                    "liveRecommendationEnabled" to cfg.liveRecommendationEnabled,
                    "featureStatesJson" to cfg.featureStatesJson.take(4000),
                    "lastStatusCheckedAtMs" to cfg.lastStatusCheckedAtMs,
                    "requireExplicitChannelLiveApproval" to cfg.requireExplicitChannelLiveApproval,
                    "updatedAtMs" to cfg.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncLiveFeatureChangeLog(log: LiveFeatureChangeLogEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("live_feature_change_logs").document(safeFirestoreId(log.id)).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "featureKey" to log.featureKey,
                    "featureTitleBn" to log.featureTitleBn.take(120),
                    "featureTitleEn" to log.featureTitleEn.take(120),
                    "previousState" to log.previousState,
                    "newState" to log.newState,
                    "actionType" to log.actionType,
                    "note" to log.note.take(500),
                    "changedAtMs" to log.changedAtMs,
                    "createdAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncChannelLivePermission(perm: ChannelLivePermissionEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("channel_live_permissions").document(safeFirestoreId(perm.channelId)).set(
                mapOf(
                    "channelId" to perm.channelId,
                    "ownerUserId" to perm.ownerUserId,
                    "channelName" to perm.channelName,
                    "status" to perm.status,
                    "approvedByOwnerId" to perm.approvedByOwnerId,
                    "reasonNote" to perm.reasonNote.take(500),
                    "updatedAtMs" to perm.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncLiveSharedMedia(media: LiveSharedMediaEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("live_shared_media").document(safeFirestoreId(media.broadcastId)).set(
                mapOf(
                    "broadcastId" to media.broadcastId,
                    "presenterParticipantId" to media.presenterParticipantId,
                    "presenterUserId" to media.presenterUserId,
                    "mediaType" to media.mediaType,
                    "title" to media.title.take(200),
                    "fileUri" to media.fileUri.take(1000),
                    "mimeType" to media.mimeType,
                    "currentPage" to media.currentPage,
                    "totalPages" to media.totalPages,
                    "zoomScale" to media.zoomScale,
                    "isPlaying" to media.isPlaying,
                    "playbackPositionMs" to media.playbackPositionMs,
                    "editableParticipantIdsCsv" to media.editableParticipantIdsCsv,
                    "annotationsJson" to media.annotationsJson.take(15000),
                    "isActive" to media.isActive,
                    "updatedAtMs" to media.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncLiveRecordingPublishJob(job: LiveRecordingPublishJobEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("live_recording_publish_jobs").document(safeFirestoreId(job.id)).set(
                mapOf(
                    "broadcastId" to job.broadcastId,
                    "channelId" to job.channelId,
                    "ownerUserId" to job.ownerUserId,
                    "title" to job.title.take(200),
                    "description" to job.description.take(2000),
                    "hashtags" to job.hashtags.take(300),
                    "tags" to job.tags.take(300),
                    "thumbnailUri" to job.thumbnailUri.take(1000),
                    "category" to job.category,
                    "status" to job.status,
                    "publishedVideoId" to job.publishedVideoId,
                    "errorMessage" to job.errorMessage.take(300),
                    "updatedAtMs" to job.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncMonetizationConfig(cfg: MonetizationConfigEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("monetization_config").document("global").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "subscribersEnabled" to cfg.subscribersEnabled,
                    "requiredSubscribers" to cfg.requiredSubscribers,
                    "longWatchTimeEnabled" to cfg.longWatchTimeEnabled,
                    "requiredLongWatchValue" to cfg.requiredLongWatchValue,
                    "longWatchUnit" to cfg.longWatchUnit,
                    "shortViewsEnabled" to cfg.shortViewsEnabled,
                    "requiredShortViews" to cfg.requiredShortViews,
                    "liveEligibilityEnabled" to cfg.liveEligibilityEnabled,
                    "requiredLiveDurationValue" to cfg.requiredLiveDurationValue,
                    "liveDurationUnit" to cfg.liveDurationUnit,
                    "liveMinViewersEnabled" to cfg.liveMinViewersEnabled,
                    "requiredLiveMinViewers" to cfg.requiredLiveMinViewers,
                    "liveMinBroadcastsEnabled" to cfg.liveMinBroadcastsEnabled,
                    "requiredLiveMinBroadcasts" to cfg.requiredLiveMinBroadcasts,
                    "timeWindowEnabled" to cfg.timeWindowEnabled,
                    "timeWindowValue" to cfg.timeWindowValue,
                    "timeWindowUnit" to cfg.timeWindowUnit,
                    "levelsEnabled" to cfg.levelsEnabled,
                    "requireManualOwnerApproval" to cfg.requireManualOwnerApproval,
                    "updatedAtMs" to cfg.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncMonetizationLevel(level: MonetizationLevelEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("monetization_levels").document(safeFirestoreId(level.id)).set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "nameBn" to level.nameBn.take(120),
                    "nameEn" to level.nameEn.take(120),
                    "benefitsBn" to level.benefitsBn.take(600),
                    "benefitsEn" to level.benefitsEn.take(600),
                    "sortOrder" to level.sortOrder,
                    "isEnabled" to level.isEnabled,
                    "subscribersEnabled" to level.subscribersEnabled,
                    "requiredSubscribers" to level.requiredSubscribers,
                    "longWatchTimeEnabled" to level.longWatchTimeEnabled,
                    "requiredLongWatchValue" to level.requiredLongWatchValue,
                    "longWatchUnit" to level.longWatchUnit,
                    "shortViewsEnabled" to level.shortViewsEnabled,
                    "requiredShortViews" to level.requiredShortViews,
                    "liveEligibilityEnabled" to level.liveEligibilityEnabled,
                    "requiredLiveDurationValue" to level.requiredLiveDurationValue,
                    "liveDurationUnit" to level.liveDurationUnit,
                    "liveMinViewersEnabled" to level.liveMinViewersEnabled,
                    "requiredLiveMinViewers" to level.requiredLiveMinViewers,
                    "revenueSharePercent" to level.revenueSharePercent,
                    "updatedAtMs" to level.updatedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMonetizationLevel(levelId: String): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("monetization_levels").document(safeFirestoreId(levelId)).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncMonetizationApplication(app: MonetizationApplicationEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("monetization_applications").document(safeFirestoreId(app.id)).set(
                mapOf(
                    "channelId" to safeFirestoreId(app.channelId),
                    "ownerUserId" to app.ownerUserId.ifBlank { fbUid },
                    "channelName" to app.channelName.take(120),
                    "appliedLevelId" to app.appliedLevelId,
                    "appliedLevelName" to app.appliedLevelName.take(120),
                    "subscribersSnapshot" to app.subscribersSnapshot,
                    "longWatchMinutesSnapshot" to app.longWatchMinutesSnapshot,
                    "shortValidViewsSnapshot" to app.shortValidViewsSnapshot,
                    "liveDurationMinutesSnapshot" to app.liveDurationMinutesSnapshot,
                    "liveMaxPeakViewersSnapshot" to app.liveMaxPeakViewersSnapshot,
                    "eligibilitySnapshotJson" to app.eligibilitySnapshotJson.take(2000),
                    "applicantNote" to app.applicantNote.take(600),
                    "status" to app.status,
                    "ownerReviewNote" to app.ownerReviewNote.take(600),
                    "reviewedByOwnerId" to app.reviewedByOwnerId,
                    "appliedAtMs" to app.appliedAtMs,
                    "reviewedAtMs" to app.reviewedAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAuthGovernanceConfig(cfg: AuthGovernanceConfigEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        val fbUid = authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        return try {
            db.collection("platform_config").document("auth_governance").set(
                mapOf(
                    "ownerUserId" to fbUid,
                    "mobileRegistrationEnabled" to cfg.mobileRegistrationEnabled,
                    "googleRegistrationEnabled" to cfg.googleRegistrationEnabled,
                    "internationalCountryCodeEnabled" to cfg.internationalCountryCodeEnabled,
                    "fiveDigitOtpRequired" to true,
                    "pinSecurityRequired" to true,
                    "pinRecoveryEnabled" to cfg.pinRecoveryEnabled,
                    "mobilePinLoginEnabled" to cfg.mobilePinLoginEnabled,
                    "googleLoginEnabled" to cfg.googleLoginEnabled,
                    "duplicatePreventionRequired" to true,
                    "registrationReportsLogsEnabled" to cfg.registrationReportsLogsEnabled,
                    "smsEnabled" to cfg.smsEnabled,
                    "smsProviderName" to cfg.smsProviderName.take(40),
                    "smsGatewayEndpoint" to cfg.smsGatewayEndpoint.take(300),
                    "smsGatewayVerified" to cfg.smsGatewayVerified,
                    "smsGatewayVerifiedAtMs" to cfg.smsGatewayVerifiedAtMs,
                    "smsSenderId" to cfg.smsSenderId.take(40),
                    "smsUnitCostUsd" to cfg.smsUnitCostUsd,
                    "whatsappEnabled" to cfg.whatsappEnabled,
                    "whatsappProviderName" to cfg.whatsappProviderName.take(40),
                    "whatsappBusinessEndpoint" to cfg.whatsappBusinessEndpoint.take(300),
                    "whatsappGatewayVerified" to cfg.whatsappGatewayVerified,
                    "whatsappGatewayVerifiedAtMs" to cfg.whatsappGatewayVerifiedAtMs,
                    "whatsappTemplateName" to cfg.whatsappTemplateName.take(80),
                    "whatsappTemplateBody" to cfg.whatsappTemplateBody.take(400),
                    "whatsappSupportedCountriesCsv" to cfg.whatsappSupportedCountriesCsv.take(400),
                    "whatsappUnitCostUsd" to cfg.whatsappUnitCostUsd,
                    "callEnabled" to cfg.voiceCallEnabled,
                    "callProviderName" to cfg.callProviderName.take(40),
                    "callGatewayEndpoint" to cfg.callGatewayEndpoint.take(300),
                    "callGatewayVerified" to cfg.callGatewayVerified,
                    "callGatewayVerifiedAtMs" to cfg.callGatewayVerifiedAtMs,
                    "voiceCodeScriptTemplate" to cfg.voiceCodeScriptTemplate.take(400),
                    "callSupportedCountriesCsv" to cfg.callSupportedCountriesCsv.take(400),
                    "callCooldownSeconds" to cfg.callCooldownSeconds.coerceIn(15, 300),
                    "callUnitCostUsd" to cfg.callUnitCostUsd,
                    "emailEnabled" to cfg.emailOtpEnabled,
                    "emailProviderName" to cfg.emailProviderName.take(40),
                    "emailGatewayEndpoint" to cfg.emailGatewayEndpoint.take(300),
                    "emailGatewayVerified" to cfg.emailGatewayVerified,
                    "emailGatewayVerifiedAtMs" to cfg.emailGatewayVerifiedAtMs,
                    "emailSubjectTemplate" to cfg.emailSubjectTemplate.take(120),
                    "emailBodyTemplate" to cfg.emailBodyTemplate.take(500),
                    "emailOtpExpiryMinutes" to cfg.emailOtpExpiryMinutes.coerceIn(1, 30),
                    "emailSupportedCountriesCsv" to cfg.emailSupportedCountriesCsv.take(400),
                    "emailUnitCostUsd" to cfg.emailUnitCostUsd,
                    "otpLength" to 5,
                    "otpExpiryMinutes" to cfg.otpExpiryMinutes.coerceIn(1, 30),
                    "resendCooldownSeconds" to cfg.resendCooldownSeconds.coerceIn(15, 300),
                    "dailyOtpLimitPerNumber" to cfg.dailyOtpLimitPerNumber.coerceIn(1, 100),
                    "requireOtpOnNewDeviceSignIn" to cfg.requireOtpOnNewDeviceSignIn,
                    "suspiciousAttemptThreshold" to cfg.suspiciousAttemptThreshold.coerceIn(1, 20),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAuthGovernanceConfig(): Flow<AuthGovernanceConfigEntity?> = callbackFlow {
        val db = dbOrNull()
        if (db == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = db.collection("platform_config").document("auth_governance")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || !snap.exists()) return@addSnapshotListener
                val mapped = AuthGovernanceConfigEntity(
                    id = 1,
                    mobileRegistrationEnabled = snap.getBoolean("mobileRegistrationEnabled") ?: true,
                    googleRegistrationEnabled = snap.getBoolean("googleRegistrationEnabled") ?: true,
                    internationalCountryCodeEnabled = snap.getBoolean("internationalCountryCodeEnabled") ?: false,
                    fiveDigitOtpRequired = true,
                    pinSecurityRequired = true,
                    pinRecoveryEnabled = snap.getBoolean("pinRecoveryEnabled") ?: true,
                    mobilePinLoginEnabled = snap.getBoolean("mobilePinLoginEnabled") ?: true,
                    googleLoginEnabled = snap.getBoolean("googleLoginEnabled") ?: true,
                    duplicatePreventionRequired = true,
                    registrationReportsLogsEnabled = snap.getBoolean("registrationReportsLogsEnabled") ?: false,
                    smsEnabled = snap.getBoolean("smsEnabled") ?: false,
                    smsProviderName = snap.getString("smsProviderName").orEmpty().ifBlank { "TWILIO" },
                    smsGatewayEndpoint = snap.getString("smsGatewayEndpoint").orEmpty(),
                    smsGatewayVerified = snap.getBoolean("smsGatewayVerified") ?: false,
                    smsGatewayVerifiedAtMs = snap.getLong("smsGatewayVerifiedAtMs") ?: 0L,
                    smsSenderId = snap.getString("smsSenderId").orEmpty().ifBlank { "YOU DVD" },
                    smsUnitCostUsd = snap.getDouble("smsUnitCostUsd") ?: 0.045,
                    whatsappEnabled = snap.getBoolean("whatsappEnabled") ?: false,
                    whatsappProviderName = snap.getString("whatsappProviderName").orEmpty().ifBlank { "WHATSAPP_CLOUD_API" },
                    whatsappBusinessEndpoint = snap.getString("whatsappBusinessEndpoint").orEmpty(),
                    whatsappGatewayVerified = snap.getBoolean("whatsappGatewayVerified") ?: false,
                    whatsappGatewayVerifiedAtMs = snap.getLong("whatsappGatewayVerifiedAtMs") ?: 0L,
                    whatsappTemplateName = snap.getString("whatsappTemplateName").orEmpty().ifBlank { "youdvd_otp_auth" },
                    whatsappTemplateBody = snap.getString("whatsappTemplateBody").orEmpty(),
                    whatsappSupportedCountriesCsv = snap.getString("whatsappSupportedCountriesCsv").orEmpty(),
                    whatsappUnitCostUsd = snap.getDouble("whatsappUnitCostUsd") ?: 0.015,
                    voiceCallEnabled = snap.getBoolean("callEnabled") ?: false,
                    callProviderName = snap.getString("callProviderName").orEmpty().ifBlank { "TWILIO_VOICE" },
                    callGatewayEndpoint = snap.getString("callGatewayEndpoint").orEmpty(),
                    callGatewayVerified = snap.getBoolean("callGatewayVerified") ?: false,
                    callGatewayVerifiedAtMs = snap.getLong("callGatewayVerifiedAtMs") ?: 0L,
                    voiceCodeScriptTemplate = snap.getString("voiceCodeScriptTemplate").orEmpty(),
                    callSupportedCountriesCsv = snap.getString("callSupportedCountriesCsv").orEmpty(),
                    callCooldownSeconds = (snap.getLong("callCooldownSeconds") ?: 90L).toInt(),
                    callUnitCostUsd = snap.getDouble("callUnitCostUsd") ?: 0.060,
                    emailOtpEnabled = snap.getBoolean("emailEnabled") ?: false,
                    emailProviderName = snap.getString("emailProviderName").orEmpty().ifBlank { "SMTP_RELAY_FUNCTION" },
                    emailGatewayEndpoint = snap.getString("emailGatewayEndpoint").orEmpty(),
                    emailGatewayVerified = snap.getBoolean("emailGatewayVerified") ?: false,
                    emailGatewayVerifiedAtMs = snap.getLong("emailGatewayVerifiedAtMs") ?: 0L,
                    emailSubjectTemplate = snap.getString("emailSubjectTemplate").orEmpty(),
                    emailBodyTemplate = snap.getString("emailBodyTemplate").orEmpty(),
                    emailOtpExpiryMinutes = (snap.getLong("emailOtpExpiryMinutes") ?: 6L).toInt(),
                    emailSupportedCountriesCsv = snap.getString("emailSupportedCountriesCsv").orEmpty().ifBlank { "ALL" },
                    emailUnitCostUsd = snap.getDouble("emailUnitCostUsd") ?: 0.002,
                    otpLength = 5,
                    otpExpiryMinutes = (snap.getLong("otpExpiryMinutes") ?: 6L).toInt(),
                    resendCooldownSeconds = (snap.getLong("resendCooldownSeconds") ?: 60L).toInt(),
                    dailyOtpLimitPerNumber = (snap.getLong("dailyOtpLimitPerNumber") ?: 10L).toInt(),
                    requireOtpOnNewDeviceSignIn = snap.getBoolean("requireOtpOnNewDeviceSignIn") ?: true,
                    suspiciousAttemptThreshold = (snap.getLong("suspiciousAttemptThreshold") ?: 2L).toInt(),
                    updatedAtMs = System.currentTimeMillis()
                )
                trySend(mapped)
            }
        awaitClose { listener.remove() }
    }

    suspend fun syncCountryAuthRule(rule: CountryAuthRuleEntity): Result<Unit> {
        val db = dbOrNull() ?: return Result.failure(IllegalStateException("Firebase Firestore not provisioned."))
        authOrNull?.currentUser?.uid ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val safeIso = safeFirestoreId(rule.countryIso.uppercase())
        return try {
            db.collection("auth_country_rules").document(safeIso).set(
                mapOf(
                    "countryIso" to rule.countryIso.uppercase().take(10),
                    "smsEnabled" to rule.smsEnabled,
                    "whatsappEnabled" to rule.whatsappEnabled,
                    "callEnabled" to rule.callEnabled,
                    "emailEnabled" to rule.emailEnabled,
                    "primaryChannel" to rule.primaryChannel.take(20),
                    "fallbackOrderCsv" to rule.fallbackOrderCsv.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAuthOtpDeliveryLog(log: AuthOtpDeliveryLogEntity) {
        val db = dbOrNull() ?: return
        authOrNull?.currentUser?.uid ?: return
        runCatching {
            val safeId = safeFirestoreId(log.logId)
            db.collection("auth_otp_delivery_logs").document(safeId).set(
                mapOf(
                    "channel" to log.channel,
                    "countryIso" to log.countryIso.take(10),
                    "targetMasked" to log.phoneOrTargetMasked.take(60),
                    "purpose" to log.purpose.take(40),
                    "status" to log.status.take(40),
                    "providerName" to log.providerName.take(60),
                    "providerRefId" to log.providerRefId.take(120),
                    "errorDetail" to log.errorDetail.take(240),
                    "estimatedCostUsd" to log.unitCostUsd.coerceAtLeast(0.0),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun syncTrustedAuthDevice(device: TrustedAuthDeviceEntity) {
        val db = dbOrNull() ?: return
        val fbUid = authOrNull?.currentUser?.uid ?: return
        runCatching {
            val safeId = safeFirestoreId("${fbUid}__${device.deviceId}")
            db.collection("trusted_auth_devices").document(safeId).set(
                mapOf(
                    "userId" to fbUid,
                    "deviceId" to device.deviceId.take(120),
                    "deviceLabel" to device.deviceLabel.take(100),
                    "isTrusted" to device.isTrusted,
                    "failedPinAttempts" to device.failedPinAttempts.coerceAtLeast(0),
                    "lastSignedInAtMs" to device.lastSignedInAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        }
    }

    suspend fun syncImmutableBaseline(baseline: ImmutableAccountChannelBaselineEntity) {
        val db = dbOrNull() ?: return
        authOrNull?.currentUser?.uid ?: return
        runCatching {
            val safeId = safeFirestoreId(baseline.baselineId)
            val docRef = db.collection("immutable_baselines").document(safeId)
            if (docRef.get().await().exists()) return
            docRef.set(
                mapOf(
                    "recordType" to baseline.recordType,
                    "userId" to baseline.userId.take(128),
                    "channelId" to baseline.channelId.take(128),
                    "fullName" to baseline.fullName.take(120),
                    "authProvider" to baseline.authProvider.take(60),
                    "countryDialCode" to baseline.countryDialCode.take(16),
                    "mobileNumber" to baseline.mobileNumber.take(40),
                    "email" to baseline.email.take(160),
                    "googleAccountId" to baseline.googleAccountId.take(128),
                    "channelName" to baseline.channelName.take(120),
                    "channelHandle" to baseline.channelHandle.take(80),
                    "countryName" to baseline.countryName.take(80),
                    "divisionOrState" to baseline.divisionOrState.take(80),
                    "cityOrDistrict" to baseline.cityOrDistrict.take(80),
                    "thanaOrArea" to baseline.thanaOrArea.take(80),
                    "villageOrStreet" to baseline.villageOrStreet.take(160),
                    "fullAddress" to baseline.fullAddress.take(300),
                    "verificationDocType" to baseline.verificationDocType.take(40),
                    "capturedAtMs" to baseline.capturedAtMs,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun syncOwnerActivityEvent(event: OwnerActivityEventEntity) {
        val db = dbOrNull() ?: return
        authOrNull?.currentUser?.uid ?: return
        runCatching {
            val safeId = safeFirestoreId(event.eventId)
            db.collection("owner_activity_events").document(safeId).set(
                mapOf(
                    "eventType" to event.eventType.take(40),
                    "userId" to event.userId.take(128),
                    "userName" to event.userName.take(120),
                    "channelId" to event.channelId.take(128),
                    "channelName" to event.channelName.take(120),
                    "deviceId" to event.deviceId.take(128),
                    "deviceLabel" to event.deviceLabel.take(120),
                    "countryName" to event.countryName.take(80),
                    "titleBn" to event.titleBn.take(200),
                    "titleEn" to event.titleEn.take(200),
                    "detailsBn" to event.detailsBn.take(400),
                    "detailsEn" to event.detailsEn.take(400),
                    "timestampMs" to event.timestampMs,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun syncDeviceSession(session: DeviceSessionEntity) {
        val db = dbOrNull() ?: return
        authOrNull?.currentUser?.uid ?: return
        runCatching {
            val safeId = safeFirestoreId(session.sessionId)
            db.collection("device_sessions").document(safeId).set(
                mapOf(
                    "deviceId" to session.deviceId.take(128),
                    "deviceType" to session.deviceType.take(40),
                    "deviceModel" to session.deviceModel.take(120),
                    "osVersion" to session.osVersion.take(60),
                    "userId" to session.userId.take(128),
                    "userName" to session.userName.take(120),
                    "channelId" to session.channelId.take(128),
                    "channelName" to session.channelName.take(120),
                    "lastSignInAtMs" to session.lastSignInAtMs,
                    "lastActiveAtMs" to session.lastActiveAtMs,
                    "isSessionActive" to session.isSessionActive,
                    "endedByOwnerAtMs" to session.endedByOwnerAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        }
    }

    suspend fun syncSavedActivityReport(report: SavedActivityReportEntity) {
        val db = dbOrNull() ?: return
        authOrNull?.currentUser?.uid ?: return
        runCatching {
            val safeId = safeFirestoreId(report.reportId)
            db.collection("saved_activity_reports").document(safeId).set(
                mapOf(
                    "rangeCode" to report.rangeCode,
                    "formatCode" to report.formatCode,
                    "languageCode" to report.languageCode,
                    "totalAccountsSnapshot" to report.totalAccountsSnapshot,
                    "activeAccountsSnapshot" to report.activeAccountsSnapshot,
                    "totalChannelsSnapshot" to report.totalChannelsSnapshot,
                    "verifiedChannelsSnapshot" to report.verifiedChannelsSnapshot,
                    "activeDevicesSnapshot" to report.activeDevicesSnapshot,
                    "newRegistrationsSnapshot" to report.newRegistrationsSnapshot,
                    "newChannelsSnapshot" to report.newChannelsSnapshot,
                    "totalSignInsSnapshot" to report.totalSignInsSnapshot,
                    "summaryTextBn" to report.summaryTextBn.take(500),
                    "summaryTextEn" to report.summaryTextEn.take(500),
                    "generatedByOwnerId" to report.generatedByOwnerId.take(128),
                    "createdAtMs" to report.createdAtMs,
                    "createdAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        }
    }

    companion object {
        private const val TAG = "FirestoreCloudBridge"
    }
}


