package com.lightwars.ar

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.lightwars.ar.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var pendingHost: Boolean? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            val host = pendingHost ?: return@registerForActivityResult
            pendingHost = null
            if (result.values.all { it }) startGame(host)
            else Toast.makeText(this, R.string.permissions_denied, Toast.LENGTH_LONG).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        binding.nameInput.setText(prefs.getString(KEY_NAME, ""))

        binding.hostButton.setOnClickListener { requestAndStart(host = true) }
        binding.joinButton.setOnClickListener { requestAndStart(host = false) }
    }

    private fun requestAndStart(host: Boolean) {
        if (Permissions.allGranted(this)) {
            startGame(host)
        } else {
            pendingHost = host
            permissionLauncher.launch(Permissions.required())
        }
    }

    private fun startGame(host: Boolean) {
        val name = Message.sanitize(binding.nameInput.text?.toString().orEmpty())
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_NAME, name).apply()
        startActivity(
            Intent(this, GameActivity::class.java)
                .putExtra(GameActivity.EXTRA_HOST, host)
                .putExtra(GameActivity.EXTRA_NAME, name)
        )
    }

    companion object {
        private const val PREFS = "lightwars"
        private const val KEY_NAME = "player_name"
    }
}
