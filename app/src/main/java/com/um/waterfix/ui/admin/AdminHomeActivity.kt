package com.um.waterfix.ui.admin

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

/** Placeholder JPPHB/admin dashboard. M5 admin module will be built here later. */
class AdminHomeActivity : AppCompatActivity() {

    private val repo = UserRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        lifecycleScope.launch {
            val profile = repo.getCurrentProfile()
            findViewById<TextView>(R.id.textWelcome).text =
                getString(R.string.welcome, profile?.name ?: "Admin", profile?.role ?: "admin")
        }

        findViewById<TextView>(R.id.textModuleHint).text =
            getString(R.string.admin_placeholder)
        findViewById<Button>(R.id.buttonLogout).setOnClickListener {
            repo.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}
