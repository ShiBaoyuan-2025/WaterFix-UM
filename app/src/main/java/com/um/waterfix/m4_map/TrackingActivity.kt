package com.um.waterfix.m4_map

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import coil.load
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.um.waterfix.R
import com.um.waterfix.data.UserRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

class TrackingActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val userRepo = UserRepository()
    private var lastStatus: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tracking)

        val reportId = intent.getStringExtra("REPORT_ID") ?: return finish()

        val ivPhoto = findViewById<ImageView>(R.id.ivReportPhoto)
        val tvCategory = findViewById<TextView>(R.id.tvCategory)
        val tvStatus = findViewById<TextView>(R.id.tvStatusBadge)
        val tvMeta = findViewById<TextView>(R.id.tvMeta)
        val tvDesc = findViewById<TextView>(R.id.tvDescription)
        val staffControls = findViewById<LinearLayout>(R.id.layoutStaffControls)

        // 默认隐藏按钮，查到是管理员或 JPPHB 才显示
        staffControls.visibility = View.GONE
        lifecycleScope.launch {
            val role = userRepo.getCurrentProfile()?.role ?: "student"
            if (role == "jpphb" || role == "admin") {
                staffControls.visibility = View.VISIBLE
            }
        }

        db.collection("reports").document(reportId).addSnapshotListener { doc, _ ->
            if (doc == null || !doc.exists()) return@addSnapshotListener

            val category = doc.getString("category") ?: "Water Facility Issue"
            val status = doc.getString("status") ?: "Pending"
            val severity = doc.getString("severity") ?: "Normal"
            val desc = doc.getString("description") ?: "No description provided."
            val imageUrl = doc.getString("imageUrl")
            val time = doc.getTimestamp("timestamp")?.toDate()?.let {
                SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(it)
            } ?: "Unknown time"

            tvCategory.text = category
            tvStatus.text = status
            tvStatus.setBackgroundColor(
                when (status) {
                    "Resolved" -> Color.parseColor("#2E7D32")
                    "In Progress" -> Color.parseColor("#F57C00")
                    else -> Color.parseColor("#C62828")
                }
            )
            tvMeta.text = "Severity: $severity  |  Reported: $time"
            tvDesc.text = desc
            if (!imageUrl.isNullOrEmpty()) ivPhoto.load(imageUrl)

            // 状态变化时弹顶部通知
            if (lastStatus != null && lastStatus != status) {
                NotificationHelper.showStatusUpdate(this, category, status)
            }
            lastStatus = status
        }

        findViewById<Button>(R.id.btnPending).setOnClickListener { updateStatus(reportId, "Pending") }
        findViewById<Button>(R.id.btnInProgress).setOnClickListener { updateStatus(reportId, "In Progress") }
        findViewById<Button>(R.id.btnResolved).setOnClickListener { updateStatus(reportId, "Resolved") }
    }

    private fun updateStatus(reportId: String, newStatus: String) {
        val now = System.currentTimeMillis()
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "updatedAt" to now
        )
        if (newStatus == "Resolved") {
            updates["resolvedAt"] = now
        } else {
            // Moving a resolved report back to Pending/In Progress must clear the
            // resolution time so repair-duration statistics stay correct.
            updates["resolvedAt"] = FieldValue.delete()
        }
        db.collection("reports").document(reportId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(this, "Status updated to $newStatus", Toast.LENGTH_SHORT).show()
            }
    }
}
