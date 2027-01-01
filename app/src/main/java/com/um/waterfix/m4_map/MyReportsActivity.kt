package com.um.waterfix.m4_map

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.um.waterfix.R
import com.um.waterfix.data.ReportRepository
import com.um.waterfix.model.Report
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Student "My Reports" list: reports submitted by the signed-in user, newest first.
 * Tapping an entry opens the existing live tracking detail page.
 */
class MyReportsActivity : AppCompatActivity() {

    private val reportRepository = ReportRepository()
    private val adapter = MyReportsAdapter()

    private lateinit var emptyView: TextView
    private lateinit var progress: ProgressBar
    private lateinit var listView: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_my_reports)

        emptyView = findViewById(R.id.textMyReportsEmpty)
        progress = findViewById(R.id.progressMyReports)
        listView = findViewById(R.id.recyclerMyReports)

        listView.layoutManager = LinearLayoutManager(this)
        listView.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        loadReports()
    }

    private fun loadReports() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            showEmpty(getString(R.string.my_reports_empty))
            return
        }
        progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val reports = reportRepository.getReportsByUser(uid)
                adapter.submit(reports)
                if (reports.isEmpty()) {
                    showEmpty(getString(R.string.my_reports_empty))
                } else {
                    emptyView.visibility = View.GONE
                    listView.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                adapter.submit(emptyList())
                showEmpty(getString(R.string.my_reports_error))
            } finally {
                progress.visibility = View.GONE
            }
        }
    }

    private fun showEmpty(message: String) {
        emptyView.text = message
        emptyView.visibility = View.VISIBLE
        listView.visibility = View.GONE
    }

    private inner class MyReportsAdapter : RecyclerView.Adapter<MyReportsAdapter.ViewHolder>() {

        private var items: List<Report> = emptyList()

        fun submit(reports: List<Report>) {
            items = reports
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_my_report, parent, false)
            return ViewHolder(view)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(items[position])
        }

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            private val textTitle: TextView = view.findViewById(R.id.textMyReportTitle)
            private val textMeta: TextView = view.findViewById(R.id.textMyReportMeta)
            private val textDate: TextView = view.findViewById(R.id.textMyReportDate)

            fun bind(report: Report) {
                textTitle.text = report.title.ifBlank { report.category.ifBlank { "Water Facility Report" } }
                textMeta.text = "${report.category.ifBlank { "Water Issue" }} · ${report.severity} · ${report.status}"
                textMeta.setTextColor(
                    when (report.status) {
                        "Resolved" -> Color.parseColor("#2E7D32")
                        "In Progress" -> Color.parseColor("#F57C00")
                        else -> Color.parseColor("#C62828")
                    }
                )
                textDate.text = if (report.createdAt > 0L) {
                    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(report.createdAt))
                } else {
                    ""
                }
                itemView.setOnClickListener {
                    startActivity(
                        Intent(itemView.context, TrackingActivity::class.java)
                            .putExtra("REPORT_ID", report.id)
                    )
                }
            }
        }
    }
}
