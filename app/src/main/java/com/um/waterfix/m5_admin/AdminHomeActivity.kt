package com.um.waterfix.m5_admin

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.ChipGroup
import com.google.android.material.tabs.TabLayout
import com.google.firebase.firestore.ListenerRegistration
import com.um.waterfix.R
import com.um.waterfix.core.Constants
import com.um.waterfix.data.UserRepository
import com.um.waterfix.m1_auth.LoginActivity
import com.um.waterfix.m4_map.MapActivity
import kotlinx.coroutines.launch

/**
 * JPPHB / Admin maintenance dashboard (M5).
 */
class AdminHomeActivity : AppCompatActivity() {

    private val userRepo = UserRepository()
    private val reportRepo = AdminReportRepository()
    private var listenerRegistration: ListenerRegistration? = null

    private lateinit var reportAdapter: ReportAdapter
    private val statsFragment = StatisticsFragment()

    private var allReports: List<WaterReport> = emptyList()
    private var selectedStatusFilter: String = FILTER_ALL
    private var searchQuery: String = ""
    private var sortByLocation: Boolean = false

    private lateinit var textTotalCount: TextView
    private lateinit var textPendingCount: TextView
    private lateinit var textInProgressCount: TextView
    private lateinit var textResolvedCount: TextView
    private lateinit var layoutReportsTab: LinearLayout
    private lateinit var containerStats: FrameLayout
    private lateinit var textEmptyReports: TextView
    private lateinit var buttonSeedData: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_home)
        supportActionBar?.hide()

        bindViews()
        setupHeader()
        setupTabs()
        setupRecyclerAndFilters()
        startListeningReports()
    }

    private fun bindViews() {
        textTotalCount = findViewById(R.id.textTotalCount)
        textPendingCount = findViewById(R.id.textPendingCount)
        textInProgressCount = findViewById(R.id.textInProgressCount)
        textResolvedCount = findViewById(R.id.textResolvedCount)
        layoutReportsTab = findViewById(R.id.layoutReportsTab)
        containerStats = findViewById(R.id.containerStats)
        textEmptyReports = findViewById(R.id.textEmptyReports)
        buttonSeedData = findViewById(R.id.buttonSeedData)
    }

    private fun setupHeader() {
        lifecycleScope.launch {
            val profile = userRepo.getCurrentProfile()
            findViewById<TextView>(R.id.textWelcome).text =
                getString(R.string.welcome, profile?.name ?: "Admin", profile?.role ?: "admin")
        }

        findViewById<Button>(R.id.buttonLogout).setOnClickListener {
            userRepo.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        findViewById<Button>(R.id.buttonOpenMap).setOnClickListener {
            startActivity(Intent(this, MapActivity::class.java))
        }

        buttonSeedData.setOnClickListener {
            buttonSeedData.isEnabled = false
            lifecycleScope.launch {
                try {
                    reportRepo.seedSampleReports()
                    Toast.makeText(
                        this@AdminHomeActivity,
                        "Added 5 sample UM water reports",
                        Toast.LENGTH_SHORT
                    ).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        this@AdminHomeActivity,
                        "Could not add sample reports: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                } finally {
                    buttonSeedData.isEnabled = true
                }
            }
        }
    }

    private fun setupTabs() {
        supportFragmentManager.beginTransaction()
            .replace(R.id.containerStats, statsFragment)
            .commit()

        val tabLayout = findViewById<TabLayout>(R.id.tabLayoutAdmin)
        tabLayout.addTab(tabLayout.newTab().setText("Reports"))
        tabLayout.addTab(tabLayout.newTab().setText("Statistics"))

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                val showStats = tab.position == 1
                layoutReportsTab.visibility = if (showStats) View.GONE else View.VISIBLE
                containerStats.visibility = if (showStats) View.VISIBLE else View.GONE
                if (showStats) {
                    statsFragment.updateData(allReports)
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun setupRecyclerAndFilters() {
        reportAdapter = ReportAdapter { report -> showManageDialog(report) }
        val recycler = findViewById<RecyclerView>(R.id.recyclerReports)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = reportAdapter

        findViewById<EditText>(R.id.editSearchReports).doAfterTextChanged { text ->
            searchQuery = text?.toString().orEmpty().trim()
            applyFilters()
        }

        findViewById<ChipGroup>(R.id.chipGroupStatus).setOnCheckedStateChangeListener { _, checkedIds ->
            selectedStatusFilter = when (checkedIds.firstOrNull()) {
                R.id.chipPending -> WaterReport.STATUS_PENDING
                R.id.chipInProgress -> WaterReport.STATUS_IN_PROGRESS
                R.id.chipResolved -> WaterReport.STATUS_RESOLVED
                else -> FILTER_ALL
            }
            applyFilters()
        }

        findViewById<Button>(R.id.buttonSortReports).setOnClickListener {
            sortByLocation = !sortByLocation
            updateSortButtonLabel()
            applyFilters()
        }
        updateSortButtonLabel()
    }

    private fun updateSortButtonLabel() {
        findViewById<Button>(R.id.buttonSortReports).text =
            if (sortByLocation) "Sort: Location → Severity" else "Sort: Severity → Location"
    }

    private fun startListeningReports() {
        listenerRegistration?.remove()
        listenerRegistration = reportRepo.observeReports(
            onUpdate = { reports ->
                allReports = reports
                updateSummaryCards(reports)
                applyFilters()
                statsFragment.updateData(reports)
            },
            onError = { error ->
                Toast.makeText(
                    this,
                    "Error loading reports: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }

    private fun updateSummaryCards(reports: List<WaterReport>) {
        textTotalCount.text = reports.size.toString()
        textPendingCount.text = reports.count { it.status == WaterReport.STATUS_PENDING }.toString()
        textInProgressCount.text = reports.count { it.status == WaterReport.STATUS_IN_PROGRESS }.toString()
        textResolvedCount.text = reports.count { it.status == WaterReport.STATUS_RESOLVED }.toString()
        buttonSeedData.visibility = if (reports.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun applyFilters() {
        val filtered = allReports.filter { report ->
            val matchesStatus = selectedStatusFilter == FILTER_ALL ||
                report.status.equals(selectedStatusFilter, ignoreCase = true)

            val matchesQuery = searchQuery.isBlank() ||
                report.title.contains(searchQuery, ignoreCase = true) ||
                report.category.contains(searchQuery, ignoreCase = true) ||
                report.locationName.contains(searchQuery, ignoreCase = true) ||
                report.assignedTo.contains(searchQuery, ignoreCase = true)

            matchesStatus && matchesQuery
        }.sortedWith(
            // FR 5.1: reports can be ordered by severity and location.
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

        reportAdapter.submitList(filtered)
        textEmptyReports.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun severityRank(severity: String): Int = when (severity) {
        Constants.SEVERITY_CRITICAL -> 0
        Constants.SEVERITY_HIGH -> 1
        Constants.SEVERITY_MEDIUM -> 2
        Constants.SEVERITY_LOW -> 3
        else -> 4
    }

    private fun showManageDialog(report: WaterReport) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_manage_report, null)

        val textTitle = dialogView.findViewById<TextView>(R.id.dialogReportTitle)
        val textDetails = dialogView.findViewById<TextView>(R.id.dialogReportDetails)
        val buttonOpenMap = dialogView.findViewById<Button>(R.id.buttonOpenMap)
        val spinnerStatus = dialogView.findViewById<Spinner>(R.id.spinnerStatus)
        val spinnerPriority = dialogView.findViewById<Spinner>(R.id.spinnerPriority)
        val editAssignedTo = dialogView.findViewById<EditText>(R.id.editAssignedTo)
        val editAdminNotes = dialogView.findViewById<EditText>(R.id.editAdminNotes)

        textTitle.text = report.title.ifBlank { "Water Facility Report" }
        textDetails.text = buildString {
            append("Category: ${report.category}\n")
            append("Location: ${report.locationName.ifBlank { "Unknown" }}\n")
            append("Reported by: ${report.userName.ifBlank { report.userId }.ifBlank { "Anonymous" }}")
            append("\nSeverity: ${report.severity.ifBlank { Constants.SEVERITY_MEDIUM }}")
            if (report.description.isNotBlank()) {
                append("\nDetails: ${report.description}")
            }
        }

        if (report.latitude != 0.0 && report.longitude != 0.0) {
            buttonOpenMap.visibility = View.VISIBLE
            buttonOpenMap.setOnClickListener {
                val uri = Uri.parse(
                    "geo:${report.latitude},${report.longitude}?q=${report.latitude},${report.longitude}(${Uri.encode(report.locationName)})"
                )
                val mapIntent = Intent(Intent.ACTION_VIEW, uri)
                try {
                    startActivity(mapIntent)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.m5_no_maps_app, Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            buttonOpenMap.visibility = View.GONE
        }

        spinnerStatus.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            WaterReport.ALL_STATUSES
        )
        spinnerStatus.setSelection(
            WaterReport.ALL_STATUSES.indexOf(report.status).coerceAtLeast(0)
        )

        spinnerPriority.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            WaterReport.ALL_SEVERITIES
        )
        spinnerPriority.setSelection(
            WaterReport.ALL_SEVERITIES.indexOf(report.severity).coerceAtLeast(1)
        )

        editAssignedTo.setText(report.assignedTo)
        editAdminNotes.setText(report.adminNotes)

        AlertDialog.Builder(this)
            .setTitle("Manage Report")
            .setView(dialogView)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val newStatus = spinnerStatus.selectedItem.toString()
                val newSeverity = spinnerPriority.selectedItem.toString()
                val newAssignee = editAssignedTo.text.toString()
                val newNotes = editAdminNotes.text.toString()

                lifecycleScope.launch {
                    try {
                        reportRepo.updateReport(
                            reportId = report.id,
                            status = newStatus,
                            severity = newSeverity,
                            assignedTo = newAssignee,
                            adminNotes = newNotes
                        )
                        Toast.makeText(
                            this@AdminHomeActivity,
                            "Report updated",
                            Toast.LENGTH_SHORT
                        ).show()
                    } catch (e: Exception) {
                        Toast.makeText(
                            this@AdminHomeActivity,
                            "Update failed: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            .show()
    }

    override fun onDestroy() {
        listenerRegistration?.remove()
        super.onDestroy()
    }

    companion object {
        private const val FILTER_ALL = "All"
    }
}
