package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.*
import com.example.data.repository.TuboxRepository
import com.example.live.*
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.model.ChannelType
import com.example.model.ContentType
import com.example.ui.screens.MultiGuestLiveDashboardScreen
import com.example.ui.screens.OwnerLiveGovernanceScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CompleteLiveSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var prefs: UserPreferencesDataStore
    private lateinit var repo: TuboxRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = UserPreferencesDataStore(context)
        repo = TuboxRepository(
            dao = db.tuboxDao(),
            prefs = prefs,
            aiKeyStore = AiSecureKeyStore(context),
            appContext = context
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    private suspend fun seedUserAndChannel(
        userId: String,
        channelId: String?,
        name: String,
        isAppOwner: Boolean = false,
        isAdmin: Boolean = false,
        approvedLiveStatus: String? = null
    ): Pair<UserEntity, ChannelEntity?> {
        val dao = db.tuboxDao()
        val user = UserEntity(
            id = userId,
            displayName = name,
            email = "$userId@youdvd.app",
            isAdmin = isAdmin,
            isAppOwner = isAppOwner,
            authProvider = "TEST"
        )
        dao.upsertUser(user)
        val channel = if (channelId != null) {
            val ch = ChannelEntity(
                id = channelId,
                ownerUserId = userId,
                name = "$name Channel",
                handle = "@$channelId",
                phone = "+8801700001111",
                email = "$channelId@youdvd.app",
                category = "Tech",
                channelType = ChannelType.CREATOR,
                isApproved = true
            )
            dao.upsertChannel(ch)
            if (approvedLiveStatus != null) {
                dao.upsertChannelLivePermission(
                    ChannelLivePermissionEntity(
                        channelId = ch.id,
                        ownerUserId = userId,
                        channelName = ch.name,
                        status = approvedLiveStatus
                    )
                )
            }
            ch
        } else null
        return user to channel
    }

    @Test
    fun role_matrix_enforces_chairman_admin_moderator_host_guest_and_viewer_boundaries() {
        val gov = LiveGovernanceConfigEntity(
            id = 1,
            adminPermissionControlEnabled = true,
            moderatorPermissionControlEnabled = true,
            docImageVideoSharingEnabled = true,
            docEditingPermissionEnabled = true,
            micControlEnabled = true,
            liveChatModerationEnabled = true
        )

        // Chairman can do governance + stop any live
        assertTrue(CompleteLivePermissionMatrix.isAllowed(LiveGovernanceRole.CHAIRMAN_OWNER, LiveGovernanceAction.APPROVE_REVOKE_CHANNEL_LIVE, gov))
        assertTrue(CompleteLivePermissionMatrix.isAllowed(LiveGovernanceRole.CHAIRMAN_OWNER, LiveGovernanceAction.CONFIGURE_OWNER_LIVE_POLICY, gov))
        assertTrue(CompleteLivePermissionMatrix.isAllowed(LiveGovernanceRole.CHAIRMAN_OWNER, LiveGovernanceAction.STOP_ANY_LIVE_ADMIN, gov))

        // Admin without STOP_ANY_LIVE delegated permission cannot stop live; with it, can stop
        assertFalse(
            CompleteLivePermissionMatrix.isAllowed(
                LiveGovernanceRole.ADMIN_MEMBER,
                LiveGovernanceAction.STOP_ANY_LIVE_ADMIN,
                gov,
                delegated = setOf(LiveDelegatedPermission.MODERATE_CHAT)
            )
        )
        assertTrue(
            CompleteLivePermissionMatrix.isAllowed(
                LiveGovernanceRole.ADMIN_MEMBER,
                LiveGovernanceAction.STOP_ANY_LIVE_ADMIN,
                gov,
                delegated = setOf(LiveDelegatedPermission.STOP_ANY_LIVE)
            )
        )

        // Moderator cannot configure Chairman policy or approve channels
        assertFalse(
            CompleteLivePermissionMatrix.isAllowed(
                LiveGovernanceRole.LIVE_MODERATOR,
                LiveGovernanceAction.APPROVE_REVOKE_CHANNEL_LIVE,
                gov,
                delegated = LiveDelegatedPermission.entries.toSet()
            )
        )
        assertTrue(
            CompleteLivePermissionMatrix.isAllowed(
                LiveGovernanceRole.LIVE_MODERATOR,
                LiveGovernanceAction.MODERATE_LIVE_REPORTS_CHAT,
                gov,
                delegated = setOf(LiveDelegatedPermission.MODERATE_CHAT)
            )
        )

        // Guest can control own mic, cannot invite/remove other guests or annotate unless editable
        assertTrue(CompleteLivePermissionMatrix.isAllowed(LiveGovernanceRole.GUEST_MEMBER, LiveGovernanceAction.CONTROL_OWN_MIC, gov, isSelfTarget = true))
        assertFalse(CompleteLivePermissionMatrix.isAllowed(LiveGovernanceRole.GUEST_MEMBER, LiveGovernanceAction.CONTROL_OTHER_MIC, gov, isSelfTarget = false))
        assertFalse(CompleteLivePermissionMatrix.isAllowed(LiveGovernanceRole.GUEST_MEMBER, LiveGovernanceAction.ANNOTATE_SHARED_MEDIA, gov, isEditableParticipant = false))
        assertTrue(CompleteLivePermissionMatrix.isAllowed(LiveGovernanceRole.GUEST_MEMBER, LiveGovernanceAction.ANNOTATE_SHARED_MEDIA, gov, isEditableParticipant = true))

        // Viewer cannot moderate, share media, or annotate
        assertFalse(CompleteLivePermissionMatrix.isAllowed(LiveGovernanceRole.VIEWER, LiveGovernanceAction.SHARE_DOC_IMAGE_VIDEO, gov))
        assertFalse(CompleteLivePermissionMatrix.isAllowed(LiveGovernanceRole.VIEWER, LiveGovernanceAction.MODERATE_LIVE_REPORTS_CHAT, gov))
    }

    @Test
    fun chairman_channel_live_approval_revocation_suspension_and_admin_stop_enforce_and_audit() = runTest {
        val (chairman, _) = seedUserAndChannel("u_chairman", null, "Chairman", isAppOwner = true)
        val (creator, creatorChannel) = seedUserAndChannel("u_creator", "ch_c1", "Creator One")
        requireNotNull(creatorChannel)

        // Enable strict explicit approval requirement by Chairman
        val govRes = repo.ownerUpdateLiveGovernanceConfig(
            actingUserId = chairman.id,
            config = LiveGovernanceConfigEntity(id = 1, requireExplicitChannelLiveApproval = true, maxGuestsLimit = 10)
        )
        assertTrue(govRes.isSuccess)

        // Non-chairman trying to update governance is rejected
        val unauthorizedGov = repo.ownerUpdateLiveGovernanceConfig(creator.id, LiveGovernanceConfigEntity(id = 1))
        assertTrue(unauthorizedGov.isFailure)

        // Creator tries to go live before approval -> fails with PENDING message
        val reqRes = repo.requestChannelLiveApproval(creator.id, creatorChannel.id, "Please approve tech live")
        assertTrue(reqRes.isSuccess)
        val blockedStart = repo.startSingleOrMultiLiveBroadcast(creator.id, "Blocked Start", "Tech", 4)
        assertTrue(blockedStart.isFailure)

        // Chairman approves -> Creator can start live
        assertTrue(repo.ownerSetChannelLivePermission(chairman.id, creatorChannel.id, ChannelLiveStatus.APPROVED, "Verified").isSuccess)
        val liveRes = repo.startSingleOrMultiLiveBroadcast(creator.id, "Approved Live", "Tech", 4)
        assertTrue(liveRes.isSuccess)
        val activeBroadcast = liveRes.getOrThrow()

        // Admin stops active live with delegated permission -> live becomes inactive & audit log created
        val (adminUser, _) = seedUserAndChannel("u_admin", null, "Admin One", isAdmin = true)
        assertTrue(
            repo.ownerAssignLiveRole(
                actingUserId = chairman.id,
                targetUserId = adminUser.id,
                role = LiveGovernanceRole.ADMIN_MEMBER,
                permissions = setOf(LiveDelegatedPermission.STOP_ANY_LIVE, LiveDelegatedPermission.MODERATE_CHAT)
            ).isSuccess
        )
        val stopRes = repo.adminStopLiveBroadcast(adminUser.id, activeBroadcast.id, "Policy check")
        assertTrue(stopRes.isSuccess)
        assertFalse(db.tuboxDao().getLiveBroadcastById(activeBroadcast.id)!!.isActive)

        // Revoking & suspending channel blocks future starts cleanly
        assertTrue(repo.ownerSetChannelLivePermission(chairman.id, creatorChannel.id, ChannelLiveStatus.REVOKED, "Violation").isSuccess)
        assertTrue(repo.startSingleOrMultiLiveBroadcast(creator.id, "After Revoke", "Tech", 1).isFailure)
        assertTrue(repo.ownerSetChannelLivePermission(chairman.id, creatorChannel.id, ChannelLiveStatus.SUSPENDED, "Temp hold").isSuccess)
        assertTrue(repo.startSingleOrMultiLiveBroadcast(creator.id, "After Suspend", "Tech", 1).isFailure)

        val audits = db.tuboxDao().observeChannelLivePermissionAudits().first()
        assertTrue(audits.any { it.channelId == creatorChannel.id && it.action == "REQUEST" })
        assertTrue(audits.any { it.channelId == creatorChannel.id && it.action == "APPROVE" })
        assertTrue(audits.any { it.channelId == creatorChannel.id && it.action == "ADMIN_STOP_LIVE" })
        assertTrue(audits.any { it.channelId == creatorChannel.id && it.action == "REVOKE" })
        assertTrue(audits.any { it.channelId == creatorChannel.id && it.action == "SUSPEND" })
    }

    @Test
    fun pre_live_settings_carry_over_and_failed_recording_upload_recovers_on_retry() = runTest {
        val (_, hostCh) = seedUserAndChannel("u_host", "ch_host", "Host", approvedLiveStatus = ChannelLiveStatus.APPROVED.code)
        requireNotNull(hostCh)

        val preSettings = LivePreSettingsEntity(
            channelId = hostCh.id,
            ownerUserId = "u_host",
            thumbnailUri = "content://thumb/live_cover.png",
            title = "AI & Education Summit",
            description = "Deep dive into digital learning across Bangladesh",
            hashtags = "#YOUDVD #EdTech",
            tags = "edtech,bangladesh,live",
            category = "Education",
            cameraTested = true,
            micTested = true,
            voiceLanguageCode = "bn-BD",
            maxParticipants = 6,
            liveChatEnabled = true,
            autoPublishAfterLive = true
        )
        assertTrue(repo.saveChannelLivePreSettings("u_host", preSettings).isSuccess)

        // Start live omitting metadata so saved pre-settings carry over automatically
        val live = repo.startSingleOrMultiLiveBroadcast(
            ownerUserId = "u_host",
            title = "",
            category = "",
            maxParticipants = 6,
            localRecordingUri = "FAIL_UPLOAD"
        ).getOrThrow()
        assertEquals("AI & Education Summit", live.title)
        assertEquals("Education", live.category)
        assertEquals("content://thumb/live_cover.png", live.thumbnailUri)

        // End live with simulated failure -> creates FAILED_RETRY publish job and no published replay yet
        val failedEnd = repo.endLiveBroadcast(live.id, "u_host", saveAsVideo = true, simulateUploadFailure = true)
        assertTrue(failedEnd.isSuccess)
        assertNull(failedEnd.getOrNull())

        val failedJob = db.tuboxDao().getLiveRecordingPublishJobByBroadcastSync(live.id)
        assertNotNull(failedJob)
        assertEquals(LiveRecordingPublishStatus.FAILED_RETRY.code, failedJob!!.status)

        // Retry failed upload -> publishes replay VideoEntity with full pre-live metadata
        val retryRes = repo.retryFailedRecordingPublish("u_host", failedJob.id)
        assertTrue(retryRes.isSuccess)
        val publishedJob = retryRes.getOrThrow()
        assertEquals(LiveRecordingPublishStatus.PUBLISHED.code, publishedJob.status)
        assertTrue(publishedJob.publishedVideoId.isNotBlank())

        val replayVideo = db.tuboxDao().getVideoById(publishedJob.publishedVideoId)
        assertNotNull(replayVideo)
        assertEquals("AI & Education Summit", replayVideo!!.title)
        assertEquals("Education", replayVideo.category)
        assertEquals("content://thumb/live_cover.png", replayVideo.thumbnailUri)
        assertTrue(replayVideo.tags.contains("edtech"))
        assertTrue(replayVideo.isLiveRecording)
    }

    @Test
    fun joint_live_publishes_to_guest_channel_only_after_explicit_channel_consent() = runTest {
        seedUserAndChannel("u_host_j", "ch_host_j", "Host J", approvedLiveStatus = ChannelLiveStatus.APPROVED.code)
        seedUserAndChannel("u_guest1", "ch_guest1", "Guest Consent", approvedLiveStatus = ChannelLiveStatus.APPROVED.code)
        seedUserAndChannel("u_guest2", "ch_guest2", "Guest Pending", approvedLiveStatus = ChannelLiveStatus.APPROVED.code)

        val live = repo.startSingleOrMultiLiveBroadcast(
            ownerUserId = "u_host_j",
            title = "Joint Creator Panel",
            category = "Tech",
            maxParticipants = 5,
            invitedChannelIds = listOf("ch_guest1", "ch_guest2")
        ).getOrThrow()

        val invites = db.tuboxDao().getLiveInvitationsForBroadcastSync(live.id)
        val inv1 = invites.first { it.invitedChannelId == "ch_guest1" }
        val inv2 = invites.first { it.invitedChannelId == "ch_guest2" }
        assertTrue(repo.respondToLiveInvitation(inv1.id, "u_guest1", accept = true).isSuccess)
        assertTrue(repo.respondToLiveInvitation(inv2.id, "u_guest2", accept = true).isSuccess)

        // Only guest1 grants publish consent before live ends; guest2 stays PENDING
        assertTrue(repo.respondJointPublishConsent("u_guest1", live.id, "ch_guest1", approve = true).isSuccess)

        val endRes = repo.endLiveBroadcast(live.id, "u_host_j", saveAsVideo = true)
        assertTrue(endRes.isSuccess)
        val allVideos = db.tuboxDao().observeAllVideos().first()
        assertTrue(allVideos.any { it.channelId == "ch_host_j" && it.title == "Joint Creator Panel" })
        assertTrue(allVideos.any { it.channelId == "ch_guest1" && it.title == "Joint Creator Panel" })
        assertFalse(allVideos.any { it.channelId == "ch_guest2" && it.title == "Joint Creator Panel" })

        // Guest2 explicitly approves afterwards -> Replay is now distributed to Guest2's channel too
        val consentAfter = repo.respondJointPublishConsent("u_guest2", live.id, "ch_guest2", approve = true)
        assertTrue(consentAfter.isSuccess)
        val afterVideos = db.tuboxDao().observeAllVideos().first()
        assertTrue(afterVideos.any { it.channelId == "ch_guest2" && it.title == "Joint Creator Panel" })
    }

    @Test
    fun chairman_max_guests_limit_caps_1_to_10_room_capacity_and_invitations() = runTest {
        val (chairman, _) = seedUserAndChannel("u_chair_cap", null, "Chairman", isAppOwner = true)
        seedUserAndChannel("u_host_cap", "ch_host_cap", "Host Cap")
        (1..5).forEach { idx -> seedUserAndChannel("u_g$idx", "ch_g$idx", "Guest $idx") }

        assertTrue(
            repo.ownerUpdateLiveGovernanceConfig(
                chairman.id,
                LiveGovernanceConfigEntity(id = 1, maxGuestsLimit = 4)
            ).isSuccess
        )

        val started = repo.startSingleOrMultiLiveBroadcast(
            ownerUserId = "u_host_cap",
            title = "Capped Room",
            category = "Talk",
            maxParticipants = 10, // requested 10, capped to 4 by Chairman
            invitedChannelIds = listOf("ch_g1", "ch_g2", "ch_g3")
        ).getOrThrow()
        assertEquals(4, started.maxParticipants)

        // Trying to invite a 4th guest when maxParticipants = 4 (max 3 guests) fails
        val overInvite = repo.inviteChannelsToLive(started.id, "u_host_cap", listOf("ch_g4"))
        assertTrue(overInvite.isFailure)
    }

    @Test
    fun shared_media_annotations_undo_redo_erase_clear_and_edit_permissions_work() = runTest {
        seedUserAndChannel("u_host_m", "ch_host_m", "Host Media")
        seedUserAndChannel("u_guest_m", "ch_guest_m", "Guest Media")

        val live = repo.startSingleOrMultiLiveBroadcast(
            ownerUserId = "u_host_m",
            title = "Doc Presentation",
            category = "Education",
            maxParticipants = 4,
            invitedChannelIds = listOf("ch_guest_m")
        ).getOrThrow()
        val inv = db.tuboxDao().getLiveInvitationsForBroadcastSync(live.id).first()
        assertTrue(repo.respondToLiveInvitation(inv.id, "u_guest_m", accept = true).isSuccess)
        val guestParticipant = db.tuboxDao().getLiveParticipantsSync(live.id).first { it.channelId == "ch_guest_m" }

        // Host shares a 12-page PDF document
        val media = repo.startSharedMedia(
            actingUserId = "u_host_m",
            broadcastId = live.id,
            mediaType = LiveSharedMediaType.DOCUMENT,
            title = "Digital_Learning_Deck.pdf",
            fileUri = "content://docs/deck.pdf",
            mimeType = "application/pdf",
            totalPages = 12
        ).getOrThrow()
        assertEquals(LiveSharedMediaType.DOCUMENT.code, media.mediaType)
        assertEquals(12, media.totalPages)

        // Update viewport page and zoom
        val zoomed = repo.updateSharedMediaViewport("u_host_m", live.id, currentPage = 3, zoomScale = 1.5f).getOrThrow()
        assertEquals(3, zoomed.currentPage)
        assertEquals(1.5f, zoomed.zoomScale, 0.01f)

        // Guest without edit permission CANNOT annotate
        val penStroke = LiveAnnotationItem(
            id = "ann_1",
            pageNumber = 3,
            tool = LiveAnnotationTool.PEN,
            colorHex = 0xFFEF4444,
            strokeWidthDp = 5f,
            points = listOf(LiveAnnotationPoint(0.2f, 0.2f), LiveAnnotationPoint(0.5f, 0.4f))
        )
        assertTrue(repo.addSharedMediaAnnotation("u_guest_m", live.id, penStroke).isFailure)

        // Host grants guest edit permission -> guest annotates, undoes, redoes, erases, clears
        assertTrue(repo.updateSharedMediaEditableParticipants("u_host_m", live.id, listOf(guestParticipant.id)).isSuccess)
        assertTrue(repo.addSharedMediaAnnotation("u_guest_m", live.id, penStroke).isSuccess)

        val circleAnn = LiveAnnotationItem(
            id = "ann_2",
            pageNumber = 3,
            tool = LiveAnnotationTool.CIRCLE,
            colorHex = 0xFF2563EB,
            strokeWidthDp = 4f,
            points = listOf(LiveAnnotationPoint(0.6f, 0.6f), LiveAnnotationPoint(0.8f, 0.8f))
        )
        assertTrue(repo.addSharedMediaAnnotation("u_host_m", live.id, circleAnn).isSuccess)
        assertEquals(2, LiveAnnotationCodec.decode(db.tuboxDao().getLiveSharedMediaSync(live.id)!!.annotationsJson).size)

        // Undo removes last annotation; Redo restores it
        val afterUndo = repo.undoOrRedoSharedMediaAnnotation("u_host_m", live.id, isUndo = true).getOrThrow()
        assertEquals(1, LiveAnnotationCodec.decode(afterUndo.annotationsJson).size)
        val afterRedo = repo.undoOrRedoSharedMediaAnnotation("u_host_m", live.id, isUndo = false).getOrThrow()
        assertEquals(2, LiveAnnotationCodec.decode(afterRedo.annotationsJson).size)

        // Eraser deletes nearby stroke
        val eraser = LiveAnnotationItem(
            id = "er_1",
            pageNumber = 3,
            tool = LiveAnnotationTool.ERASER,
            colorHex = 0xFF000000,
            strokeWidthDp = 8f,
            points = listOf(LiveAnnotationPoint(0.2f, 0.2f))
        )
        val afterErase = repo.addSharedMediaAnnotation("u_host_m", live.id, eraser).getOrThrow()
        assertEquals(1, LiveAnnotationCodec.decode(afterErase.annotationsJson).size)

        // Clear removes all remaining annotations, Stop closes shared media
        val cleared = repo.clearSharedMediaAnnotations("u_host_m", live.id).getOrThrow()
        assertTrue(LiveAnnotationCodec.decode(cleared.annotationsJson).isEmpty())
        val stopped = repo.stopSharedMedia("u_host_m", live.id).getOrThrow()
        assertFalse(stopped.isActive)
        assertEquals(LiveSharedMediaType.NONE.code, stopped.mediaType)
    }

    @Test
    fun live_chat_moderation_report_block_delete_and_voice_language_catalog_work() = runTest {
        seedUserAndChannel("u_host_c", "ch_host_c", "Host Chat")
        val (viewer, _) = seedUserAndChannel("u_viewer_c", null, "Viewer Chat")

        val live = repo.startSingleOrMultiLiveBroadcast("u_host_c", "Q&A Session", "Talk", 4).getOrThrow()
        assertTrue(repo.sendLiveChat(live.id, viewer.id, "দারুণ আলোচনা হচ্ছে!").isSuccess)

        val visibleChats = repo.observeLiveChat(live.id).first()
        assertEquals(1, visibleChats.size)
        val chatId = visibleChats.first().id

        // Viewer reports chat message
        assertTrue(repo.liveEngine.reportLiveChatMessage("u_host_c", chatId, "Spam link").isSuccess)
        assertEquals(1, db.tuboxDao().getLiveChatByIdSync(chatId)!!.reportedCount)

        // Host deletes chat -> hidden from observeLiveChat query (isDeleted = 0 filter)
        assertTrue(repo.liveEngine.moderateDeleteLiveChatMessage("u_host_c", live.id, chatId).isSuccess)
        assertTrue(repo.observeLiveChat(live.id).first().isEmpty())

        // Blocking viewer prevents sending new chat; unblocking restores chat ability
        assertTrue(repo.liveEngine.moderateBlockChatUser("u_host_c", live.id, viewer.id, viewer.displayName, "Spam").isSuccess)
        assertTrue(repo.sendLiveChat(live.id, viewer.id, "Blocked msg").isFailure)
        assertTrue(repo.liveEngine.unblockChatUser("u_host_c", live.id, viewer.id).isSuccess)
        assertTrue(repo.sendLiveChat(live.id, viewer.id, "Unblocked msg").isSuccess)

        // Host turning off chatEnabled gate blocks new messages
        assertTrue(repo.updateLiveRoomRuntimeFlags(live.id, "u_host_c", chatEnabled = false).isSuccess)
        assertTrue(repo.sendLiveChat(live.id, viewer.id, "Chat turned off").isFailure)

        // Multi-language voice input catalog supports bn-BD and en-US
        assertTrue(LiveVoiceLanguageCatalog.supported.any { it.bcp47Code == "bn-BD" })
        assertTrue(LiveVoiceLanguageCatalog.supported.any { it.bcp47Code == "en-US" })
    }

    @Test
    fun room_migration_31_to_32_creates_all_9_live_governance_and_media_tables() {
        val dbName = "migration_31_32_verify_${System.nanoTime()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(31) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE `live_broadcasts` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `channelId` TEXT NOT NULL,
                                `channelName` TEXT NOT NULL,
                                `title` TEXT NOT NULL,
                                `category` TEXT NOT NULL,
                                `isActive` INTEGER NOT NULL,
                                `viewerCount` INTEGER NOT NULL,
                                `peakViewers` INTEGER NOT NULL,
                                `startedAt` INTEGER NOT NULL,
                                `endedAt` INTEGER,
                                `savedVideoId` TEXT,
                                `liveMode` TEXT NOT NULL,
                                `maxParticipants` INTEGER NOT NULL,
                                `hostUserId` TEXT NOT NULL,
                                `participantChannelIdsCsv` TEXT NOT NULL,
                                `sfuRoomToken` TEXT NOT NULL,
                                `screenSharingParticipantId` TEXT NOT NULL,
                                `recordingEnabled` INTEGER NOT NULL,
                                `recordingStatus` TEXT NOT NULL,
                                `resolutionLabel` TEXT NOT NULL,
                                `bitrateKbps` INTEGER NOT NULL,
                                `isApprovedForHomeFeed` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE `live_chat` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `broadcastId` TEXT NOT NULL,
                                `senderUserId` TEXT NOT NULL,
                                `senderName` TEXT NOT NULL,
                                `text` TEXT NOT NULL,
                                `timestamp` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val sdb = helper.writableDatabase
            TuboxDatabase.MIGRATION_31_32.migrate(sdb)

            val expectedTables = listOf(
                "live_governance_config",
                "channel_live_permissions",
                "channel_live_permission_audits",
                "live_role_assignments",
                "live_pre_settings",
                "live_shared_media",
                "live_chat_moderation",
                "live_recording_publish_jobs",
                "live_joint_publish_consents"
            )
            expectedTables.forEach { table ->
                sdb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'").use { cursor ->
                    assertTrue("Missing table after MIGRATION_31_32: $table", cursor.moveToFirst())
                }
            }
            sdb.query("PRAGMA table_info(`live_broadcasts`)").use { c ->
                val cols = buildList { while (c.moveToNext()) add(c.getString(1)) }
                assertTrue(cols.contains("thumbnailUri"))
                assertTrue(cols.contains("chatEnabled"))
                assertTrue(cols.contains("voiceInputEnabled"))
                assertTrue(cols.contains("autoUploadEnabled"))
            }
            sdb.query("PRAGMA table_info(`live_chat`)").use { c ->
                val cols = buildList { while (c.moveToNext()) add(c.getString(1)) }
                assertTrue(cols.contains("isDeleted"))
                assertTrue(cols.contains("reportedCount"))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun multi_guest_live_and_owner_governance_ui_render_responsively_on_phone_and_tablet() = runTest {
        val dao = db.tuboxDao()
        val (chairman, ch) = seedUserAndChannel("u_ui_chair", "ch_ui_chair", "Chairman UI", isAppOwner = true)
        requireNotNull(ch)
        prefs.setCurrentUserId(chairman.id)
        repo.startSingleOrMultiLiveBroadcast(chairman.id, "UI Verification Live", "Tech", 10).getOrThrow()

        val app = context.applicationContext as Application
        val vm = TuboxViewModel(app)
        composeRule.setContent {
            TuboxTheme {
                CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                    Box(modifier = Modifier.width(390.dp)) {
                        MultiGuestLiveDashboardScreen(vm = vm, strings = TuboxStrings.forLanguage(AppLanguage.BENGALI))
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("multi_guest_live_root").assertIsDisplayed()
        composeRule.onNodeWithTag("live_purple_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("multi_guest_live_root").performScrollToNode(hasTestTag("live_controls_right_card"))
        composeRule.onNodeWithTag("live_controls_right_card").assertIsDisplayed()
        composeRule.onNodeWithTag("multi_guest_live_root").performScrollToNode(hasTestTag("live_chat_panel"))
        composeRule.onNodeWithTag("live_chat_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("multi_guest_live_root").performScrollToNode(hasTestTag("live_bottom_status_bar"))
        composeRule.onNodeWithTag("live_bottom_status_bar").assertIsDisplayed()
    }

    @Test
    fun owner_live_governance_screen_renders_controls_on_tablet_width() {
        val app = context.applicationContext as Application
        val vm = TuboxViewModel(app)
        composeRule.setContent {
            TuboxTheme {
                CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                    Box(modifier = Modifier.width(1000.dp)) {
                        OwnerLiveGovernanceScreen(vm = vm, isBn = true)
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_live_governance_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_live_max_guests_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_live_governance_screen").performScrollToNode(hasTestTag("owner_assign_live_role_btn"))
        composeRule.onNodeWithTag("owner_assign_live_role_btn").assertIsDisplayed()
    }
}
