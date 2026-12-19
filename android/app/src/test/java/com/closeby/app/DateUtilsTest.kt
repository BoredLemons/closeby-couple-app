package com.closeby.app

import com.closeby.app.data.model.Milestone
import com.closeby.app.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DateUtilsTest {

    @Test
    fun daysTogetherClampsNegativeToZero() {
        assertEquals(216L, DateUtils.daysTogether(startEpochDay = 100L, todayEpochDay = 316L))
        assertEquals(0L, DateUtils.daysTogether(startEpochDay = 500L, todayEpochDay = 316L))
    }

    @Test
    fun nextUpcomingMilestoneSelectsClosestFutureDate() {
        val list = listOf(
            Milestone(id = "past", title = "Past", targetEpochDay = 90L),
            Milestone(id = "later", title = "Later", targetEpochDay = 200L),
            Milestone(id = "next", title = "Next", targetEpochDay = 110L)
        )
        assertEquals("next", DateUtils.nextUpcomingMilestone(list, todayEpochDay = 100L)?.id)
    }

    @Test
    fun nextUpcomingMilestoneReturnsNullForEmptyList() {
        assertNull(DateUtils.nextUpcomingMilestone(emptyList(), todayEpochDay = 100L))
    }

    @Test
    fun sortMilestonesPutsUpcomingBeforePast() {
        val list = listOf(
            Milestone(id = "past_old", title = "Old", targetEpochDay = 10L),
            Milestone(id = "up_far", title = "Far", targetEpochDay = 150L),
            Milestone(id = "past_recent", title = "Recent", targetEpochDay = 95L),
            Milestone(id = "up_near", title = "Near", targetEpochDay = 105L)
        )
        val sortedIds = DateUtils.sortMilestones(list, todayEpochDay = 100L).map { it.id }
        assertEquals(listOf("up_near", "up_far", "past_recent", "past_old"), sortedIds)
    }
}
