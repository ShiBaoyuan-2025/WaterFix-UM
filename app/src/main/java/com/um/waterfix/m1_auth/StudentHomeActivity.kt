package com.um.waterfix.m1_auth

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.um.waterfix.R
import com.um.waterfix.data.UserRepository
import com.um.waterfix.m2_report.ReportFormActivity
import com.um.waterfix.m4_map.MapActivity
import com.um.waterfix.m4_map.MyReportsActivity
import kotlinx.coroutines.launch

/** Student/staff home with entry points to M2 fault reporting and the campus map. */
class StudentHomeActivity : AppCompatActivity() {

    private val repo = UserRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        findViewById<TextView>(R.id.textModuleHint).text =
            getString(R.string.student_placeholder)

        findViewById<Button>(R.id.buttonReportFault).setOnClickListener {
            startActivity(Intent(this, ReportFormActivity::class.java))
        }

        findViewById<Button>(R.id.buttonOpenMap).setOnClickListener {
            startActivity(Intent(this, MapActivity::class.java))
        }

        findViewById<Button>(R.id.buttonMyReports).setOnClickListener {
            startActivity(Intent(this, MyReportsActivity::class.java))
        }

        findViewById<Button>(R.id.buttonProfile).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        findViewById<Button>(R.id.buttonLogout).setOnClickListener {
            repo.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    // Reload the welcome text every time we return, so a name edit shows up.
    override fun onResume() {
        super.onResume()
        loadWelcome()
    }

    private fun loadWelcome() {
        lifecycleScope.launch {
            try {
                val profile = repo.getCurrentProfile()
                findViewById<TextView>(R.id.textWelcome).text =
                    getString(R.string.welcome, profile?.name ?: "User", profile?.role ?: "student")
            } catch (e: Exception) {
                // keep the previous text if loading fails (e.g. offline)
            }
        }
    }
}