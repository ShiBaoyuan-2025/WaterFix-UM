package com.um.waterfix.m5_admin

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.um.waterfix.R
import com.um.waterfix.core.Constants
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReportAdapter(
    private val onItemClick: (WaterReport) -> Unit
) : ListAdapter<WaterReport, ReportAdapter.ReportViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_report, parent, false)
        return ReportViewHolder(view, onItemClick)
    }

    override fun onBindViewHolder(holder: ReportViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ReportViewHolder(
        itemView: View,
        private val onItemClick: (WaterReport) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val textTitle: TextView = itemView.findViewById(R.id.textReportTitle)
        private val textStatus: TextView = itemView.findViewById(R.id.textReportStatus)
        private val textMeta: TextView = itemView.findViewById(R.id.textReportMeta)
        private val textAssignee: TextView = itemView.findViewById(R.id.textReportAssignee)
        private val textPriority: TextView = itemView.findViewById(R.id.textReportPriority)
        private val textDate: TextView = itemView.findViewById(R.id.textReportDate)

        fun bind(report: WaterReport) {
            textTitle.text = report.title.ifBlank { "Untitled Report" }
            textMeta.text = "${report.category} • ${report.locationName.ifBlank { "UM Campus" }}"
            textAssignee.text = if (report.assignedTo.isNotBlank()) {
                "Assigned: ${report.assignedTo}"
            } else {
                "Unassigned"
            }
            textPriority.text = "${report.severity.ifBlank { Constants.SEVERITY_MEDIUM }} Severity"
            textDate.text = formatDate(report.createdAt)

            textStatus.text = report.status
            textStatus.background = makePillDrawable(statusColor(report.status))
            textPriority.setTextColor(severityColor(report.severity))

            itemView.setOnClickListener { onItemClick(report) }
        }

        private fun formatDate(millis: Long): String {
            if (millis <= 0L) return ""
            val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
            return formatter.format(Date(millis))
        }

        private fun statusColor(status: String): Int = when (status) {
            WaterReport.STATUS_PENDING -> Color.parseColor("#E65100")
            WaterReport.STATUS_IN_PROGRESS -> Color.parseColor("#1565C0")
            WaterReport.STATUS_RESOLVED -> Color.parseColor("#2E7D32")
            else -> Color.parseColor("#616161")
        }

        private fun severityColor(severity: String): Int = when (severity) {
            Constants.SEVERITY_CRITICAL -> Color.parseColor("#6A1B9A")
            Constants.SEVERITY_HIGH -> Color.parseColor("#C62828")
            Constants.SEVERITY_MEDIUM -> Color.parseColor("#EF6C00")
            Constants.SEVERITY_LOW -> Color.parseColor("#2E7D32")
            else -> Color.parseColor("#616161")
        }

        private fun makePillDrawable(color: Int): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 24f
                setColor(color)
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<WaterReport>() {
        override fun areItemsTheSame(oldItem: WaterReport, newItem: WaterReport): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: WaterReport, newItem: WaterReport): Boolean =
            oldItem == newItem
    }
}
