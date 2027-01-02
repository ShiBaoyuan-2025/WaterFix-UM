package com.um.waterfix

import com.um.waterfix.core.Constants
import com.um.waterfix.m5_admin.WaterReport
import com.um.waterfix.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Section4UnitTest {

    // Mirrors the M1 email-to-role rule (RegisterActivity currently hardcodes ROLE_STUDENT)
    private fun getRoleFromEmail(email: String): String {
        val clean = email.trim().lowercase()
        return if (clean.endsWith("@siswa.um.edu.my")) {
            User.ROLE_STUDENT
        } else if (clean.endsWith("@um.edu.my")) {
            User.ROLE_STAFF
        } else {
            User.ROLE_STUDENT
        }
    }

    // Mirrors StatisticsFragment.filterByPeriod()
    private fun filterByPeriod(reports: List<WaterReport>, periodDays: Int?): List<WaterReport> {
        if (periodDays == null) return reports
        val cutoff = System.currentTimeMillis() - periodDays * 24L * 60L * 60L * 1000L
        return reports.filter { it.createdAt >= cutoff }
    }

    // Mirrors AdminHomeActivity.severityRank()
    private fun severityRank(severity: String): Int = when (severity) {
        Constants.SEVERITY_CRITICAL -> 0
        Constants.SEVERITY_HIGH -> 1
        Constants.SEVERITY_MEDIUM -> 2
        Constants.SEVERITY_LOW -> 3
        else -> 4
    }

    // Mirrors AdminHomeActivity.applyFilters() sorting
    private fun sortReports(reports: List<WaterReport>, sortByLocation: Boolean): List<WaterReport> {
        return reports.sortedWith(
            if (sortByLocation) {
                compareBy<WaterReport> { it.locationName.ifBlank { "zzzz" }.lowercase() }
                    .thenBy { severityRank(it.severity) }
                    .thenByDescending { it.createdAt }
            } else {
                compareBy<WaterReport> { severityRank(it.severity) }
                    .thenBy { it.locationName.ifBlank { "zzzz" }.lowercase() }
                    .thenByDescending { it.createdAt }
            }
        )
    }

    @Test
    fun m1_siswaEmailReturnsStudentRole() {
        assertEquals(User.ROLE_STUDENT, getRoleFromEmail("ali@siswa.um.edu.my"))
    }

    @Test
    fun m1_umEmailReturnsStaffRole() {
        assertEquals(User.ROLE_STAFF, getRoleFromEmail("staff@um.edu.my"))
    }

    @Test
    fun m5_statsFilteringBy7Days30DaysAndAllTime() {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L

        val reports = listOf(
            WaterReport(id = "r1", createdAt = now - 2 * dayMs),
            WaterReport(id = "r2", createdAt = now - 15 * dayMs),
            WaterReport(id = "r3", createdAt = now - 60 * dayMs)
        )

        val last7Days = filterByPeriod(reports, 7)
        val last30Days = filterByPeriod(reports, 30)
        val allTime = filterByPeriod(reports, null)

        assertEquals(1, last7Days.size)
        assertTrue(last7Days.any { it.id == "r1" })

        assertEquals(2, last30Days.size)
        assertTrue(last30Days.any { it.id == "r2" })

        assertEquals(3, allTime.size)
    }

    @Test
    fun m5_sortBySeverityThenLocation() {
        val reports = listOf(
            WaterReport(id = "low", severity = Constants.SEVERITY_LOW, locationName = "Block A"),
            WaterReport(id = "highB", severity = Constants.SEVERITY_HIGH, locationName = "Block B"),
            WaterReport(id = "critical", severity = Constants.SEVERITY_CRITICAL, locationName = "Block C"),
            WaterReport(id = "highA", severity = Constants.SEVERITY_HIGH, locationName = "Block A")
        )

        val sorted = sortReports(reports, sortByLocation = false)

        assertEquals("critical", sorted[0].id)
        assertEquals("highA", sorted[1].id)
        assertEquals("highB", sorted[2].id)
        assertEquals("low", sorted[3].id)
    }

    @Test
    fun m5_sortByLocationThenSeverity() {
        val reports = listOf(
            WaterReport(id = "bHigh", severity = Constants.SEVERITY_HIGH, locationName = "Block B"),
            WaterReport(id = "aLow", severity = Constants.SEVERITY_LOW, locationName = "Block A"),
            WaterReport(id = "aCritical", severity = Constants.SEVERITY_CRITICAL, locationName = "Block A")
        )

        val sorted = sortReports(reports, sortByLocation = true)

        assertEquals("aCritical", sorted[0].id)
        assertEquals("aLow", sorted[1].id)
        assertEquals("bHigh", sorted[2].id)
    }
}
