package com.um.waterfix.m1_auth

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.um.waterfix.R
import com.um.waterfix.data.UserRepository
import com.um.waterfix.model.User
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private val repo = UserRepository()

    private lateinit var nameEdit: EditText
    private lateinit var emailEdit: EditText
    private lateinit var passwordEdit: EditText
    private lateinit var roleGroup: RadioGroup
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        nameEdit = findViewById(R.id.editName)
        emailEdit = findViewById(R.id.editEmail)
        passwordEdit = findViewById(R.id.editPassword)
        roleGroup = findViewById(R.id.roleGroup)
        progress = findViewById(R.id.progressBar)

        findViewById<Button>(R.id.buttonRegister).setOnClickListener { attemptRegister() }
    }

    private fun attemptRegister() {
        val name = nameEdit.text.toString().trim()
        val email = emailEdit.text.toString().trim()
        val password = passwordEdit.text.toString()

        if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, R.string.error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }
        if (password.length < 6) {
            Toast.makeText(this, R.string.error_password_short, Toast.LENGTH_SHORT).show()
            return
        }

        val role = when (roleGroup.checkedRadioButtonId) {
            R.id.radioStaff -> User.ROLE_STAFF
            R.id.radioJpphb -> User.ROLE_JPPHB
            R.id.radioAdmin -> User.ROLE_ADMIN
            else -> User.ROLE_STUDENT
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                repo.register(email, password, name, role)
                Toast.makeText(this@RegisterActivity, R.string.register_success, Toast.LENGTH_SHORT).show()
                finish()
            } catch (e: Exception) {
                Toast.makeText(this@RegisterActivity, "Register failed: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        findViewById<Button>(R.id.buttonRegister).isEnabled = !loading
    }
}
