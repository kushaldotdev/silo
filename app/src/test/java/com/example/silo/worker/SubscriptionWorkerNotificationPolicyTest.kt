package com.example.silo.worker

import com.example.silo.data.local.entity.SubscriptionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionWorkerNotificationPolicyTest {

    private fun subscription(id: Long, autoDownload: Boolean) = SubscriptionEntity(
        id = id,
        sourceType = "channel",
        sourceId = "UC$id",
        name = "Channel $id",
        autoDownload = autoDownload
    )

    @Test
    fun `scan notifications are suppressed when no subscription has autoDownload enabled`() {
        val subscriptions = listOf(
            subscription(1L, autoDownload = false),
            subscription(2L, autoDownload = false)
        )

        assertFalse(SubscriptionWorker.shouldShowScanNotifications(subscriptions))
        assertFalse(
            SubscriptionWorker.shouldShowSummaryNotification(
                hasAutoDownload = false,
                newVideosCount = 5,
                queuedDownloadsCount = 0
            )
        )
    }

    @Test
    fun `scan notifications are shown when at least one subscription has autoDownload enabled`() {
        val subscriptions = listOf(
            subscription(1L, autoDownload = false),
            subscription(2L, autoDownload = true)
        )

        assertTrue(SubscriptionWorker.shouldShowScanNotifications(subscriptions))
        assertTrue(
            SubscriptionWorker.shouldShowSummaryNotification(
                hasAutoDownload = true,
                newVideosCount = 3,
                queuedDownloadsCount = 0
            )
        )
        assertTrue(
            SubscriptionWorker.shouldShowSummaryNotification(
                hasAutoDownload = true,
                newVideosCount = 0,
                queuedDownloadsCount = 1
            )
        )
    }

    @Test
    fun `subscriptionsToScan skips subscriptions with autoDownload disabled`() {
        val disabled = subscription(1L, autoDownload = false)
        val enabled = subscription(2L, autoDownload = true)

        assertEquals(emptyList<SubscriptionEntity>(), SubscriptionWorker.subscriptionsToScan(listOf(disabled)))
        assertEquals(listOf(enabled), SubscriptionWorker.subscriptionsToScan(listOf(disabled, enabled)))
    }

    @Test
    fun `summary notification is suppressed when autoDownload is enabled but nothing new was found`() {
        assertFalse(
            SubscriptionWorker.shouldShowSummaryNotification(
                hasAutoDownload = true,
                newVideosCount = 0,
                queuedDownloadsCount = 0
            )
        )
    }
}
