package com.um.waterfix.m5_admin

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.um.waterfix.R

/**
 * Displays status (PieChart) and category (BarChart) statistics using MPAndroidChart.
 */
class StatisticsFragment : Fragment() {

    private var pieChartStatus: PieChart? = null
    private var barChartCategory: BarChart? = null
    private var textResolutionRate: TextView? = null
    private var textAvgRepairTime: TextView? = null
    private var textEmptyStats: TextView? = null
    private var latestReports: List<WaterReport> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_statistics, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        pieChartStatus = view.findViewById(R.id.pieChartStatus)
        barChartCategory = view.findViewById(R.id.barChartCategory)
        textResolutionRate = view.findViewById(R.id.textResolutionRate)
        textAvgRepairTime = view.findViewById(R.id.textAvgRepairTime)
        textEmptyStats = view.findViewById(R.id.textEmptyStats)

        setupPieChart()
        setupBarChart()
        renderCharts(latestReports)
    }

    fun updateData(reports: List<WaterReport>) {
        latestReports = reports
        if (view != null) {
            renderCharts(reports)
        }
    }

    private fun setupPieChart() {
        pieChartStatus?.apply {
            description.isEnabled = false
            isDrawHoleEnabled = true
            holeRadius = 45f
            transparentCircleRadius = 50f
            setEntryLabelColor(Color.WHITE)
            setEntryLabelTextSize(11f)
            legend.isEnabled = true
        }
    }

    private fun setupBarChart() {
        barChartCategory?.apply {
            description.isEnabled = false
            setFitBars(true)
            axisRight.isEnabled = false
            axisLeft.apply {
                axisMinimum = 0f
                granularity = 1f
            }
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                granularity = 1f
                setDrawGridLines(false)
                labelRotationAngle = -20f
            }
            legend.isEnabled = false
        }
    }

    private fun renderCharts(reports: List<WaterReport>) {
        val emptyView = textEmptyStats ?: return
        val pie = pieChartStatus ?: return
        val bar = barChartCategory ?: return
        val rateView = textResolutionRate ?: return

        if (reports.isEmpty()) {
            emptyView.visibility = View.VISIBLE
            pie.visibility = View.GONE
            bar.visibility = View.GONE
            rateView.text = "Resolution rate: 0%"
            textAvgRepairTime?.text = "Average repair time: —"
            return
        }

        emptyView.visibility = View.GONE
        pie.visibility = View.VISIBLE
        bar.visibility = View.VISIBLE

        val pending = reports.count { it.status == WaterReport.STATUS_PENDING }
        val inProgress = reports.count { it.status == WaterReport.STATUS_IN_PROGRESS }
        val resolved = reports.count { it.status == WaterReport.STATUS_RESOLVED }

        val rate = (resolved * 100) / reports.size
        rateView.text = "Resolution rate: $rate% ($resolved of ${reports.size} resolved)"

        // FR 5.2: periodic statistics — average time from report creation to resolution.
        val repairDurations = reports
            .filter { it.status == WaterReport.STATUS_RESOLVED && it.resolvedAt != null && it.createdAt > 0L }
            .map { (it.resolvedAt!! - it.createdAt).coerceAtLeast(0L) }
        textAvgRepairTime?.text = if (repairDurations.isEmpty()) {
            "Average repair time: — (no resolved reports with timestamps)"
        } else {
            val avgMs = repairDurations.average().toLong()
            "Average repair time: ${formatDuration(avgMs)} (${repairDurations.size} resolved)"
        }

        val pieEntries = mutableListOf<PieEntry>()
        val pieColors = mutableListOf<Int>()
        if (pending > 0) {
            pieEntries.add(PieEntry(pending.toFloat(), WaterReport.STATUS_PENDING))
            pieColors.add(Color.parseColor("#E65100"))
        }
        if (inProgress > 0) {
            pieEntries.add(PieEntry(inProgress.toFloat(), WaterReport.STATUS_IN_PROGRESS))
            pieColors.add(Color.parseColor("#1565C0"))
        }
        if (resolved > 0) {
            pieEntries.add(PieEntry(resolved.toFloat(), WaterReport.STATUS_RESOLVED))
            pieColors.add(Color.parseColor("#2E7D32"))
        }

        val pieDataSet = PieDataSet(pieEntries, "").apply {
            colors = pieColors
            valueTextColor = Color.WHITE
            valueTextSize = 12f
            valueFormatter = intValueFormatter
        }
        pie.data = PieData(pieDataSet)
        pie.invalidate()

        val categoryCounts = reports.groupingBy {
            it.category.ifBlank { WaterReport.CATEGORY_OTHER }
        }.eachCount().entries.sortedByDescending { it.value }

        val barEntries = categoryCounts.mapIndexed { index, entry ->
            BarEntry(index.toFloat(), entry.value.toFloat())
        }
        val labels = categoryCounts.map { it.key }

        val barDataSet = BarDataSet(barEntries, "Reports").apply {
            color = Color.parseColor("#0277BD")
            valueTextSize = 11f
            valueFormatter = intValueFormatter
        }
        bar.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
        bar.data = BarData(barDataSet).apply { barWidth = 0.6f }
        bar.invalidate()
    }

    private fun formatDuration(millis: Long): String {
        val minutes = millis / 60_000.0
        return when {
            minutes >= 60.0 -> String.format(java.util.Locale.getDefault(), "%.1f h", minutes / 60.0)
            minutes >= 1.0 -> String.format(java.util.Locale.getDefault(), "%.0f min", minutes)
            else -> "${millis / 1000}s"
        }
    }

    private val intValueFormatter = object : ValueFormatter() {
        override fun getFormattedValue(value: Float): String = value.toInt().toString()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        pieChartStatus = null
        barChartCategory = null
        textResolutionRate = null
        textAvgRepairTime = null
        textEmptyStats = null
    }
}
