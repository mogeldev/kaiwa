package com.kaiwa.chat

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.kaiwa.chat.databinding.ActivitySettingsBinding

/**
 * Settings for the API connection.
 *
 * "Test connection" calls GET /models: it validates the key, reports the models the
 * key can actually use, and (on this SoftBank handset) triggers the network consent
 * dialog the first time the app touches the network.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: Prefs
    private val main = Handler(Looper.getMainLooper())
    private var testing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Prefs(this)
        binding.editApiKey.setText(prefs.apiKey)
        binding.editBaseUrl.setText(prefs.baseUrl)
        binding.editModel.setText(prefs.model)
        binding.editSystemPrompt.setText(prefs.systemPrompt)

        binding.buttonTest.setOnClickListener { testConnection() }
        binding.buttonSave.setOnClickListener {
            persistFields()
            finish()
        }
    }

    /** Also save when leaving via Back, so a typed key is never silently lost. */
    override fun onPause() {
        super.onPause()
        persistFields()
    }

    /**
     * The TT9 IME eats D-pad presses while a text field is focused, so the green
     * SEND key is the reliable way to reach "Test connection". Fields are saved to
     * prefs first, and onPause() saves them on the way out too.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_CALL) {
            testConnection()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun persistFields() {
        prefs.apiKey = binding.editApiKey.text.toString()
        prefs.baseUrl = binding.editBaseUrl.text.toString().ifBlank { Prefs.DEFAULT_BASE_URL }
        prefs.model = binding.editModel.text.toString().ifBlank { Prefs.DEFAULT_MODEL }
        prefs.systemPrompt = binding.editSystemPrompt.text.toString()
    }

    private fun testConnection() {
        if (testing) return
        persistFields()

        if (prefs.apiKey.isBlank()) {
            showStatus(getString(R.string.need_api_key))
            return
        }

        testing = true
        binding.buttonTest.isEnabled = false
        showStatus(getString(R.string.testing))

        val currentPrefs = prefs
        Thread {
            val result = ApiClient.listModels(currentPrefs)
            main.post {
                showStatus(
                    when (result) {
                        is ApiClient.Result.Success -> result.content
                        is ApiClient.Result.Failure -> getString(R.string.test_failed, result.message)
                    }
                )
                testing = false
                binding.buttonTest.isEnabled = true
            }
        }.start()
    }

    private fun showStatus(text: String) {
        binding.textStatus.text = text
        binding.textStatus.visibility = View.VISIBLE
    }
}
