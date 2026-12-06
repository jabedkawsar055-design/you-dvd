package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.*
import com.example.data.repository.TuboxRepository
import com.example.inactive.*
import com.example.localization.InactiveChannelLocalization
import com.example.model.ContentType
import com.example.model.WithdrawalStatus
import com.example.ui.screens.OwnerInactiveChannelsScreen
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
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.ServerSocket
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InactiveChannelManagementTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var prefs: UserPreferencesDataStore
    private lateinit var repo: TuboxRepository
    private val createdTempFiles = mutableListOf<File>()

    private class FakeCloudServerAdapter(
        override val providerKey: String = "FAKE_ONLINE_SERVER",
        var online: Boolean = true
    ) : InactiveChannelCloudServerAdapter {
        var policySyncCalls = 0
        val dispatchedLogIds = mutableListOf<String>()
        val auditIds = mutableListOf<String>()

        override suspend fun syncPolicyAndReport(
            policy: InactiveChannelPolicyEntity,
            metrics: InactiveDashboardMetrics,
            snapshots: List<ChannelInactivitySnapshot>
        ): ServerDispatchResult {
            policySyncCalls++
            return if (online) {
                ServerDispatchResult(true, providerKey, true, "OK")
            } else {
                ServerDispatchResult(false, providerKey, false, "Offline simulated", retryable = true)
            }
        }

        override suspend fun dispatchMessageRecord(log: InactiveChannelMessageLogEntity): ServerDispatchResult {
            dispatchedLogIds += log.id
            return if (online) {
                ServerDispatchResult(true, providerKey, true, "Delivered")
            } else {
                ServerDispatchResult(false, providerKey, false, "Mail relay offline", retryable = true)
            }
        }

        override suspend fun recordDeletionAudit(audit: DeletedChannelAuditEntity): ServerDispatchResult {
            auditIds += audit.id
            return if (online) {
                ServerDispatchResult(true, providerKey, true, "Audit saved")
            } else {
                ServerDispatchResult(false, providerKey, false, "Audit sync offline", retryable = true)
            }
        }
    }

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
        createdTempFiles.forEach { runCatching { it.delete() } }
        db.close()
    }

    private suspend fun seedTestOwnerAndCreator(
        uid: String,
        channelId: String,
        name: String,
        email: String,
        lastActiveMs: Long,
        balanceBdt: Double = 0.0
    ): Pair<UserEntity, ChannelEntity> {
        val dao = db.tuboxDao()
        val u = UserEntity(id = uid, displayName = "$name Owner", email = email, authProvider = "TEST")
        dao.upsertUser(u)
        val ch = ChannelEntity(
            id = channelId,
            ownerUserId = uid,
            name = name,
            handle = "@${channelId}",
            phone = "+8801700009999",
            email = email,
            category = "Tech",
            channelType = com.example.model.ChannelType.CREATOR,
            createdAt = lastActiveMs,
            lastOwnerActivityAtMs = lastActiveMs,
            balanceBdt = balanceBdt
        )
        dao.upsertChannel(ch)
        return u to ch
    }

    @Test
    fun exact_duration_and_editable_tier_classification_work_accurately() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val now = 1_800_000_000_000L
        val dayMs = 86_400_000L

        seedTestOwnerAndCreator("u_t1", "ch_t1", "Test 6m", "t1@test.local", now - 200L * dayMs)
        seedTestOwnerAndCreator("u_t2", "ch_t2", "Test 1y", "t2@test.local", now - 400L * dayMs)
        seedTestOwnerAndCreator("u_t3", "ch_t3", "Test 18m", "t3@test.local", now - 600L * dayMs)
        seedTestOwnerAndCreator("u_t4", "ch_t4", "Test 2y", "t4@test.local", now - 760L * dayMs)

        val fakeAdapter = FakeCloudServerAdapter(online = true)
        val metrics = repo.ownerRunInactiveChannelSweep(owner.id, nowMsOverride = now, serverAdapterOverride = fakeAdapter).getOrThrow()

        assertEquals(4, metrics.totalChannels)
        assertEquals(4, metrics.inactiveChannels)
        assertEquals(1, metrics.tier1WarningCount)
        assertEquals(1, metrics.tier2ObservationCount)
        assertEquals(1, metrics.tier3FinalWarningCount)
        assertEquals(2, metrics.oneToTwoYearsCount)
        assertEquals(1, metrics.twoYearsCompletedCount)

        val d = InactiveChannelEngine.computeExactInactivityDuration(now - 760L * dayMs, now)
        assertTrue(d.years >= 2)
        assertEquals(760, d.totalDays)

        // Dynamic policy threshold edit: lower tier4MinDays to 500 -> ch_t3 promotes to TIER_4_REVIEW
        val currentPolicy = db.tuboxDao().getInactiveChannelPolicySync() ?: InactiveChannelPolicyEntity(id = 1)
        repo.ownerUpdateInactiveChannelPolicy(
            owner.id,
            currentPolicy.copy(tier1MinDays = 100, tier2MinDays = 250, tier3MinDays = 420, tier4MinDays = 500)
        ).getOrThrow()
        val updatedMetrics = repo.ownerRunInactiveChannelSweep(owner.id, nowMsOverride = now, serverAdapterOverride = fakeAdapter).getOrThrow()
        assertEquals(2, updatedMetrics.twoYearsCompletedCount)
    }

    @Test
    fun daily_sweep_prevents_duplicate_tier_notifications_and_tracks_delivery() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val now = 1_800_000_000_000L
        val dayMs = 86_400_000L

        seedTestOwnerAndCreator("u_dup1", "ch_dup1", "Dup Warning Ch", "dup1@test.local", now - 210L * dayMs)
        seedTestOwnerAndCreator("u_bad", "ch_bad", "Missing Email Ch", "", now - 210L * dayMs)

        val fakeAdapter = FakeCloudServerAdapter(online = true)
        repo.ownerRunInactiveChannelSweep(owner.id, nowMsOverride = now, serverAdapterOverride = fakeAdapter).getOrThrow()
        val logsAfterFirstRun = db.tuboxDao().getInactiveChannelMessageLogsSync()
        assertEquals(2, logsAfterFirstRun.size)
        assertEquals(1, logsAfterFirstRun.count { it.deliveryStatus == "DELIVERED" })
        assertEquals(1, logsAfterFirstRun.count { it.deliveryStatus == "FAILED" })

        // Re-run sweep: must NOT send duplicate notifications for same tier
        repo.ownerRunInactiveChannelSweep(owner.id, nowMsOverride = now + 3_600_000L, serverAdapterOverride = fakeAdapter).getOrThrow()
        val logsAfterSecondRun = db.tuboxDao().getInactiveChannelMessageLogsSync()
        assertEquals(2, logsAfterSecondRun.size)

        // Manual bulk send test
        repo.ownerSendInactiveChannelMessage(
            actingUserId = owner.id,
            channelIds = listOf("ch_dup1"),
            messageType = "FINAL_NOTICE",
            languageCode = "bn",
            subject = "চূড়ান্ত নোটিশ",
            body = "লগইন করুন",
            sendViaAppNotification = true,
            sendViaEmail = true,
            serverAdapterOverride = fakeAdapter
        ).getOrThrow()
        val userNotifs = db.tuboxDao().observeUserNotifications("u_dup1").first()
        assertTrue(userNotifs.any { it.title == "চূড়ান্ত নোটিশ" })
    }

    @Test
    fun popular_video_protection_and_safe_deletion_with_login_reactivation_work() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val fakeAdapter = FakeCloudServerAdapter(online = true)

        // 1. Test auto-reactivation on login prevents deletion
        seedTestOwnerAndCreator("u_react", "ch_react", "Reactivate Test", "react@test.local", now - 780L * dayMs)
        repo.ownerRunInactiveChannelSweep(owner.id, nowMsOverride = now, serverAdapterOverride = fakeAdapter).getOrThrow()
        assertEquals(InactivityTierCode.TIER_4_REVIEW, db.tuboxDao().getChannelById("ch_react")?.inactivityTier)

        repo.signInWithGoogleProfile("React Owner", "react@test.local").getOrThrow()
        val reactivated = db.tuboxDao().getChannelById("ch_react")!!
        assertEquals(InactivityTierCode.REACTIVATED, reactivated.inactivityTier)
        assertTrue(reactivated.lastOwnerActivityAtMs > now - 10_000L)

        // 2. Test popular video preservation & safe deletion
        seedTestOwnerAndCreator("u_del", "ch_del", "Old Delete Test", "del@test.local", now - 800L * dayMs, balanceBdt = 500.0)
        val tempNonPopularFile = File(context.cacheDir, "test_inactive_non_pop.mp4").apply {
            writeBytes(ByteArray(2048))
            createdTempFiles += this
        }
        val popularVid = VideoEntity(
            id = "vid_pop_test",
            channelId = "ch_del",
            title = "Viral Test Hit",
            description = "Very popular",
            contentType = ContentType.LONG,
            category = "Music",
            mediaUri = "https://example.com/viral.mp4",
            fileSizeMb = 450.0,
            views = 25_000L,
            watchTimeSeconds = 500_000L
        )
        val nonPopularVid = VideoEntity(
            id = "vid_nonpop_test",
            channelId = "ch_del",
            title = "Low View Test Clip",
            description = "Unpopular",
            contentType = ContentType.LONG,
            category = "Vlogs",
            mediaUri = tempNonPopularFile.absolutePath,
            fileSizeMb = 120.0,
            views = 5L,
            watchTimeSeconds = 30L
        )
        db.tuboxDao().upsertVideo(popularVid)
        db.tuboxDao().upsertVideo(nonPopularVid)

        // Run sweep: marks popular protected & sends 2y notice
        repo.ownerRunInactiveChannelSweep(owner.id, nowMsOverride = now, serverAdapterOverride = fakeAdapter).getOrThrow()
        assertTrue(db.tuboxDao().getVideoById("vid_pop_test")!!.isPopularProtected)

        // Suspend keeping popular videos
        val suspendAssessment = repo.ownerSuspendChannelKeepPopularVideos(owner.id, "ch_del").getOrThrow()
        assertEquals(1, suspendAssessment.popularVideos.size)
        assertEquals(1, suspendAssessment.nonPopularVideos.size)

        // Permanent delete blocked while grace period not elapsed & balance > 0
        val earlyDeleteAttempt = repo.ownerPermanentlyDeleteInactiveChannel(owner.id, "ch_del", nowMs = now, serverAdapterOverride = fakeAdapter)
        assertTrue(earlyDeleteAttempt.isFailure)

        // Advance past 30-day grace, still blocked by 500 BDT balance
        val afterGraceMs = now + 35L * dayMs
        val balanceBlockAttempt = repo.ownerPermanentlyDeleteInactiveChannel(owner.id, "ch_del", nowMs = afterGraceMs, serverAdapterOverride = fakeAdapter)
        assertTrue(balanceBlockAttempt.isFailure)

        // Settle balance -> safe permanent delete succeeds, deletes only non-popular file & row, preserves popular video!
        db.tuboxDao().deductChannelBalance("ch_del", 500.0)
        val audit = repo.ownerPermanentlyDeleteInactiveChannel(owner.id, "ch_del", nowMs = afterGraceMs, serverAdapterOverride = fakeAdapter).getOrThrow()
        assertEquals(1, audit.deletedVideoCount)
        assertEquals(1, audit.preservedPopularVideoCount)
        assertEquals(120.0, audit.freedStorageMb, 0.1)
        assertTrue(audit.backupSnapshotJson.contains("vid_pop_test"))
        assertFalse(tempNonPopularFile.exists())
        assertNull(db.tuboxDao().getVideoById("vid_nonpop_test"))
        assertNotNull(db.tuboxDao().getVideoById("vid_pop_test"))
        assertEquals(InactivityTierCode.DELETED, db.tuboxDao().getChannelById("ch_del")?.inactivityTier)
    }

    @Test
    fun offline_job_queue_retries_cleanly_and_portable_rest_adapter_dispatches_http_post() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val now = 1_800_000_000_000L
        seedTestOwnerAndCreator("u_off", "ch_off", "Offline Ch", "off@test.local", now - 220L * 86_400_000L)

        // 1. Offline run queues FAILED_RETRYABLE jobs
        val offlineAdapter = FakeCloudServerAdapter(online = false)
        repo.ownerRunInactiveChannelSweep(owner.id, nowMsOverride = now, serverAdapterOverride = offlineAdapter).getOrThrow()
        val queued = db.tuboxDao().getInactiveChannelJobsSync()
        assertTrue(queued.any { it.status == "FAILED_RETRYABLE" })
        assertTrue(db.tuboxDao().getInactiveChannelMessageLogsSync().any { it.deliveryStatus == "PENDING_RETRY" })

        // 2. Retry when server recovers -> COMPLETED without duplicating
        offlineAdapter.online = true
        val recovered = repo.ownerRetryPendingInactiveJobs(owner.id, serverAdapterOverride = offlineAdapter).getOrThrow()
        assertTrue(recovered >= 1)
        assertTrue(db.tuboxDao().getInactiveChannelJobsSync().all { it.status == "COMPLETED" })
        assertTrue(db.tuboxDao().getInactiveChannelMessageLogsSync().all { it.deliveryStatus == "DELIVERED" })

        // 3. Test portable RestWebhookCloudServerAdapter with real local ServerSocket HTTP server
        var receivedJsonBody = ""
        val serverSocket = ServerSocket(0)
        val port = serverSocket.localPort
        val serverThread = thread {
            runCatching {
                serverSocket.accept().use { client ->
                    val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                    var line: String?
                    var contentLength = 0
                    while (reader.readLine().also { line = it } != null && line!!.isNotEmpty()) {
                        if (line!!.lowercase().startsWith("content-length:")) {
                            contentLength = line!!.substringAfter(":").trim().toIntOrNull() ?: 0
                        }
                    }
                    val buf = CharArray(contentLength)
                    reader.read(buf, 0, contentLength)
                    receivedJsonBody = String(buf)
                    val resp = "HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\n{}"
                    client.getOutputStream().write(resp.toByteArray())
                    client.getOutputStream().flush()
                }
            }
            runCatching { serverSocket.close() }
        }
        val restAdapter = RestWebhookCloudServerAdapter("GOOGLE_CLOUD_RUN_REST", "http://127.0.0.1:$port/webhook")
        val policy = db.tuboxDao().getInactiveChannelPolicySync() ?: InactiveChannelPolicyEntity(id = 1)
        val snap = InactiveChannelEngine.buildChannelSnapshot(
            channel = db.tuboxDao().getChannelById("ch_off")!!,
            ownerUser = db.tuboxDao().getUserById("u_off"),
            channelVideos = emptyList(),
            pendingWithdrawalCount = 0,
            policy = policy,
            nowMs = now
        )
        val restRes = restAdapter.syncPolicyAndReport(
            policy = policy,
            metrics = InactiveChannelEngine.buildDashboardMetrics(listOf(snap), policy, 0),
            snapshots = listOf(snap)
        )
        serverThread.join(2000)
        assertTrue("REST server should succeed: ${restRes.message}", restRes.success)
        assertTrue(receivedJsonBody.contains("INACTIVE_CHANNEL_DAILY_SCAN"))
        assertTrue(receivedJsonBody.contains("ch_off"))
    }

    @Test
    fun strict_owner_rbac_blocks_admin_and_regular_users() = runTest {
        val admin = repo.signInAsDemoAdmin()
        val creator = repo.signInWithGoogleProfile("Creator", "creator_rbac@test.local").getOrThrow()

        assertTrue(repo.ownerRunInactiveChannelSweep(admin.id).isFailure)
        assertTrue(repo.ownerUpdateInactiveChannelPolicy(admin.id, InactiveChannelPolicyEntity()).isFailure)
        assertTrue(repo.ownerSendInactiveChannelMessage(admin.id, listOf("ch_1"), "WARNING", "bn", "Sub", "Body").isFailure)
        assertTrue(repo.ownerSuspendChannelKeepPopularVideos(admin.id, "ch_1").isFailure)
        assertTrue(repo.ownerPermanentlyDeleteInactiveChannel(admin.id, "ch_1").isFailure)

        assertTrue(repo.ownerRunInactiveChannelSweep(creator.id).isFailure)
    }

    @Test
    fun migration_29_to_30_preserves_channels_videos_and_adds_inactive_tables() {
        val dbName = "migration_29_30_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(29) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE `channels` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `ownerUserId` TEXT NOT NULL,
                                `name` TEXT NOT NULL,
                                `handle` TEXT NOT NULL,
                                `phone` TEXT NOT NULL,
                                `email` TEXT NOT NULL,
                                `category` TEXT NOT NULL,
                                `channelType` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `linksCsv` TEXT NOT NULL,
                                `location` TEXT NOT NULL,
                                `featuredVideoId` TEXT NOT NULL,
                                `businessCollabBox` TEXT NOT NULL,
                                `businessContactEmail` TEXT NOT NULL,
                                `avatarUri` TEXT NOT NULL,
                                `bannerUri` TEXT NOT NULL,
                                `isApproved` INTEGER NOT NULL,
                                `isVerified` INTEGER NOT NULL,
                                `verificationStatus` TEXT NOT NULL,
                                `nidNumber` TEXT NOT NULL,
                                `nidFrontImageUri` TEXT NOT NULL,
                                `nidBackImageUri` TEXT NOT NULL,
                                `selfieImageUri` TEXT NOT NULL,
                                `subscriberCount` INTEGER NOT NULL,
                                `monetizationStatus` TEXT NOT NULL,
                                `monetizationAppliedAt` INTEGER,
                                `balanceBdt` REAL NOT NULL,
                                `totalEarningsBdt` REAL NOT NULL,
                                `createdAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE `videos` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `channelId` TEXT NOT NULL,
                                `title` TEXT NOT NULL,
                                `tagline` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `contentType` TEXT NOT NULL,
                                `category` TEXT NOT NULL,
                                `tags` TEXT NOT NULL,
                                `mediaUri` TEXT NOT NULL,
                                `thumbnailUri` TEXT NOT NULL,
                                `posterUri` TEXT NOT NULL,
                                `releaseDate` TEXT NOT NULL,
                                `aspectRatio` TEXT NOT NULL,
                                `fileSizeMb` REAL NOT NULL,
                                `durationSeconds` INTEGER NOT NULL,
                                `trimStartSeconds` INTEGER NOT NULL,
                                `trimEndSeconds` INTEGER NOT NULL,
                                `filterPreset` TEXT NOT NULL,
                                `muteAudio` INTEGER NOT NULL,
                                `audienceType` TEXT NOT NULL,
                                `isAiGenerated` INTEGER NOT NULL,
                                `publishStatus` TEXT NOT NULL,
                                `scheduledPublishAt` INTEGER,
                                `playlistId` TEXT NOT NULL,
                                `videoLanguage` TEXT NOT NULL,
                                `recordingLocation` TEXT NOT NULL,
                                `hasPaidPromotion` INTEGER NOT NULL,
                                `commentPolicy` TEXT NOT NULL,
                                `allowRemix` INTEGER NOT NULL,
                                `isPremiere` INTEGER NOT NULL,
                                `views` INTEGER NOT NULL,
                                `likes` INTEGER NOT NULL,
                                `shares` INTEGER NOT NULL,
                                `watchTimeSeconds` INTEGER NOT NULL,
                                `completedViews` INTEGER NOT NULL,
                                `earningsBdt` REAL NOT NULL,
                                `isApproved` INTEGER NOT NULL,
                                `isCopyrightFlagged` INTEGER NOT NULL,
                                `isLiveRecording` INTEGER NOT NULL,
                                `isHd` INTEGER NOT NULL,
                                `hasSubtitles` INTEGER NOT NULL,
                                `cameraToolsUsedCsv` TEXT NOT NULL,
                                `format` TEXT NOT NULL,
                                `resolutionLabel` TEXT NOT NULL,
                                `isDisabled` INTEGER NOT NULL,
                                `isArchived` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            "INSERT INTO `channels` VALUES ('ch_mig', 'u_mig', 'Legacy Ch', '@legacy', '+8801', 'l@t.com', 'Tech', 'CREATOR', '', '', 'Bangladesh', '', '', '', '', '', 1, 0, 'NOT_SUBMITTED', '', '', '', '', 10, 'NOT_APPLIED', NULL, 0.0, 0.0, 1700000000000)"
                        )
                        db.execSQL(
                            "INSERT INTO `videos` VALUES ('v_mig', 'ch_mig', 'Legacy Vid', '', '', 'LONG', 'Tech', '', 'https://x.mp4', '', '', '', '16:9', 20.0, 60, 0, 0, 'ORIGINAL', 0, 'GENERAL', 0, 'PUBLISHED', NULL, '', 'English', '', 0, 'ALLOW_ALL', 1, 0, 100, 10, 1, 500, 5, 0.0, 1, 0, 0, 1, 0, '', 'mp4', '1080p', 0, 0, 1700000000000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                }).build()
        )
        val sqlite = helper.writableDatabase
        TuboxDatabase.MIGRATION_29_30.migrate(sqlite)

        val chCursor = sqlite.query("SELECT lastOwnerActivityAtMs, inactivityTier FROM channels WHERE id = 'ch_mig'")
        assertTrue(chCursor.moveToFirst())
        assertEquals(1700000000000L, chCursor.getLong(0))
        assertEquals("ACTIVE", chCursor.getString(1))
        chCursor.close()

        val tableCursor = sqlite.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('inactive_channel_policies','inactive_channel_message_logs','inactive_channel_job_queue','deleted_channel_audits')")
        assertEquals(4, tableCursor.count)
        tableCursor.close()
        sqlite.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun inactive_channels_screen_renders_mockup_and_switches_bn_en_live() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        var isBnState by mutableStateOf(true)

        composeRule.setContent {
            TuboxTheme {
                OwnerInactiveChannelsScreen(vm = vm, isBn = isBnState)
            }
        }

        composeRule.onNodeWithTag("owner_inactive_channels_screen").assertIsDisplayed()
        composeRule.onNodeWithText("নিষ্ক্রিয় চ্যানেল ব্যবস্থাপনা").assertIsDisplayed()
        composeRule.onNodeWithTag("inactive_stat_total_channels").assertIsDisplayed()

        composeRule.onNodeWithTag("inactive_main_lazy_column")
            .performScrollToNode(hasTestTag("inactive_bulk_send_all_btn"))
        composeRule.onNodeWithTag("inactive_bulk_send_all_btn").assertIsDisplayed()

        composeRule.onNodeWithTag("inactive_main_lazy_column")
            .performScrollToNode(hasTestTag("inactive_send_now_btn"))
        composeRule.onNodeWithTag("inactive_send_now_btn").assertIsDisplayed()

        // Scroll back to header and switch live to English
        composeRule.onNodeWithTag("inactive_main_lazy_column").performScrollToIndex(0)
        isBnState = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Inactive Channel Management").assertIsDisplayed()
    }
}
