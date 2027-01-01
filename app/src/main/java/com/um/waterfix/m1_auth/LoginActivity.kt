package com.um.waterfix.m1_auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.um.waterfix.R
import com.um.waterfix.data.UserRepository
import com.um.waterfix.m1_auth.RoleRouterActivity
import kotlinx.coroutines.launch
import android.util.Patterns
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException

class LoginActivity : AppCompatActivity() {

    private val repo = UserRepository()

    private lateinit var emailEdit: EditText
    private lateinit var passwordEdit: EditText
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        emailEdit = findViewById(R.id.editEmail)
        passwordEdit = findViewById(R.id.editPassword)
        progress = findViewById(R.id.progressBar)

        findViewById<Button>(R.id.buttonLogin).setOnClickListener { attemptLogin() }
        findViewById<Button>(R.id.buttonGoRegister).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        findViewById<TextView>(R.id.textForgotPassword).setOnClickListener {
            showForgotPasswordDialog()
        }

        if (repo.isLoggedIn()) {
            startActivity(Intent(this, RoleRouterActivity::class.java))
            finish()
            return
        }
    }

    private fun attemptLogin() {
        val email = emailEdit.text.toString().trim()
        val password = passwordEdit.text.toString()

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, R.string.error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                repo.login(email, password)
                startActivity(Intent(this@LoginActivity, RoleRouterActivity::class.java))
                finish()
            } catch (e: Exception) {
                Toast.makeText(this@LoginActivity, "Login failed: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun showForgotPasswordDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.reset_hint)
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(emailEdit.text.toString().trim())   // prefill from the login form
        }
        val container = FrameLayout(this).apply {
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
            addView(input)
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.reset_title)
            .setView(container)
            .setPositiveButton(R.string.reset_send) { _, _ ->
                sendReset(input.text.toString().trim())
            }
            .setNegativeButton(R.string.reset_cancel, null)
            .show()
    }

    private fun sendReset(email: String) {
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, R.string.error_email_invalid, Toast.LENGTH_SHORT).show()
            return
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                repo.sendPasswordReset(email)
                Toast.makeText(this@LoginActivity, R.string.reset_sent, Toast.LENGTH_LONG).show()
            } catch (e: FirebaseAuthInvalidUserException) {
                Toast.makeText(this@LoginActivity, R.string.error_email_not_found, Toast.LENGTH_LONG).show()
            } catch (e: FirebaseAuthInvalidCredentialsException) {
                Toast.makeText(this@LoginActivity, R.string.error_email_invalid, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this@LoginActivity, "Reset failed: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        findViewById<Button>(R.id.buttonLogin).isEnabled = !loading
    }
}
