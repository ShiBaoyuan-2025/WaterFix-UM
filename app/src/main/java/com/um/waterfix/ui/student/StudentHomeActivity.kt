package com.um.waterfix.ui.student

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.um.waterfix.R
import com.um.waterfix.data.UserRepository
import com.um.waterfix.ui.auth.LoginActivity
import kotlinx.coroutines.launch

/** Placeholder student/staff home. M2 reporting module will be built here next. */
class StudentHomeActivity : AppCompatActivity() {

    private val repo = UserRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        lifecycleScope.launch {
            val profile = repo.getCurrentProfile()
            findViewById<TextView>(R.id.textWelcome).text =
                getString(R.string.welcome, profile?.name ?: "User", profile?.role ?: "student")
        }

        findViewById<TextView>(R.id.textModuleHint).text =
            getString(R.string.student_placeholder)
        findViewById<Button>(R.id.buttonLogout).setOnClickListener {
            repo.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}
