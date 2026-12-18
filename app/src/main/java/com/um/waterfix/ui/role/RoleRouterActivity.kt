package com.um.waterfix.ui.role

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.um.waterfix.R
import com.um.waterfix.data.UserRepository
import com.um.waterfix.model.User
import com.um.waterfix.ui.admin.AdminHomeActivity
import com.um.waterfix.ui.student.StudentHomeActivity
import kotlinx.coroutines.launch

/**
 * Reads the role from Firestore and routes the user to the matching home screen.
 * Roles are trusted from Firestore, never from client input.
 */
class RoleRouterActivity : AppCompatActivity() {

    private val repo = UserRepository()
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_role_router)
        progress = findViewById(R.id.progressBar)

        lifecycleScope.launch {
            try {
                val profile = repo.getCurrentProfile()
                if (profile == null) {
                    Toast.makeText(this@RoleRouterActivity, "Profile not found", Toast.LENGTH_LONG).show()
                    repo.logout()
                    finish()
                    return@launch
                }
                routeByRole(profile)
            } catch (e: Exception) {
                Toast.makeText(this@RoleRouterActivity, "Load profile failed: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                progress.visibility = View.GONE
            }
        }
    }

    private fun routeByRole(user: User) {
        val target = when (user.role) {
            User.ROLE_JPPHB, User.ROLE_ADMIN -> AdminHomeActivity::class.java
            else -> StudentHomeActivity::class.java
        }
        startActivity(Intent(this, target))
        finish()
    }
}
