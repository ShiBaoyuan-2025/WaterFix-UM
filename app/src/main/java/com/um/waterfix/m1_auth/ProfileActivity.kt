package com.um.waterfix.m1_auth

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
import kotlinx.coroutines.launch

class ProfileActivity : AppCompatActivity() {

    private val repo = UserRepository()

    private lateinit var nameEdit: EditText
    private lateinit var emailText: TextView
    private lateinit var roleText: TextView
    private lateinit var saveButton: Button
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        nameEdit = findViewById(R.id.editName)
        emailText = findViewById(R.id.textEmail)
        roleText = findViewById(R.id.textRole)
        saveButton = findViewById(R.id.buttonSave)
        progress = findViewById(R.id.progressBar)

        saveButton.setOnClickListener { saveName() }
        loadProfile()
    }

    private fun loadProfile() {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val profile = repo.getCurrentProfile()
                if (profile == null) {
                    Toast.makeText(this@ProfileActivity, R.string.profile_load_failed, Toast.LENGTH_LONG).show()
                    finish()
                    return@launch
                }
                nameEdit.setText(profile.name)
                emailText.text = profile.email
                roleText.text = profile.role
            } catch (e: Exception) {
                Toast.makeText(this@ProfileActivity, "Load profile failed: ${e.message}", Toast.LENGTH_LONG).show()
                finish()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun saveName() {
        val newName = nameEdit.text.toString().trim()

        if (newName.isEmpty()) {
            Toast.makeText(this, R.string.error_name_empty, Toast.LENGTH_SHORT).show()
            return
        }
        if (newName.length > 80) {
            Toast.makeText(this, R.string.error_name_too_long, Toast.LENGTH_SHORT).show()
            return
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                repo.updateName(newName)
                Toast.makeText(this@ProfileActivity, R.string.profile_saved, Toast.LENGTH_SHORT).show()
                finish()   // home screen refreshes in onResume
            } catch (e: Exception) {
                Toast.makeText(this@ProfileActivity, "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        saveButton.isEnabled = !loading
    }
}