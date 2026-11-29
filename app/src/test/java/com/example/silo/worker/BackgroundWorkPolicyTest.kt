package com.example.silo.worker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BackgroundWorkPolicyTest {

    @Test
    fun notificationIdsAreDistinctAcrossWorkers() {
        val ids = listOf(
            BulkDownloadPreparationWorker.NOTIFICATION_ID,
            BulkDownloadPreparationWorker.READY_NOTIFICATION_ID,
            BulkDownloadPreparationWorker.FAILED_NOTIFICATION_ID,
            UpdateDownloadWorker.NOTIFICATION_ID,
            UpdateCheckWorker.NOTIFICATION_ID,
            UpdateDownloadWorker.COMPLETE_NOTIFICATION_ID,
            UpdateDownloadWorker.ERROR_NOTIFICATION_ID,
            SubscriptionWorker.NOTIFICATION_ID,
            SubscriptionWorker.SUMMARY_NOTIFICATION_ID,
            SyncWorker.NOTIFICATION_ID,
            LibraryDeleteWorker.NOTIFICATION_ID,
            LibraryDeleteWorker.COMPLETE_NOTIFICATION_ID,
            LibraryDeleteWorker.ERROR_NOTIFICATION_ID,
            SubscriptionNormalizationWorker.NOTIFICATION_ID
        )
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun workSchedulerUniqueNamesAreDistinct() {
        val names = listOf(
            WorkScheduler.BULK_DOWNLOAD_PREP_WORK_NAME,
            WorkScheduler.UPDATE_DOWNLOAD_WORK_NAME,
            WorkScheduler.UPDATE_CHECK_WORK_NAME,
            WorkScheduler.ONE_TIME_SYNC_WORK_NAME,
            WorkScheduler.LIBRARY_DELETE_WORK_NAME,
            WorkScheduler.SUBSCRIPTION_NORMALIZATION_WORK_NAME
        )
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun workerChannelsMatchExpectedNames() {
        assertEquals("subscriptions", SubscriptionWorker.CHANNEL_ID)
        assertEquals("subscriptions", SubscriptionNormalizationWorker.CHANNEL_ID)
        assertEquals("sync", SyncWorker.CHANNEL_ID)
        assertEquals("library_operations", LibraryDeleteWorker.CHANNEL_ID)
        assertNotEquals(SyncWorker.CHANNEL_ID, LibraryDeleteWorker.CHANNEL_ID)
    }
}
