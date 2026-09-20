package com.kaiwa.chat

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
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

        binding.buttonBack.setOnClickListener { finish() }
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
     * The green SEND key tests the connection. Up is claimed too, but only when the field
     * in focus has nowhere left to move its caret: an `EditText` holds the arrow keys for
     * as long as it can, so without this the Back button would be unreachable from the form
     * - and leaving a multi-line system prompt without its caret keys would be worse.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_CALL) {
                testConnection()
                return true
            }
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP && caretIsAtTheTop()) {
                binding.buttonBack.requestFocus()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /** True when Up belongs to the screen rather than to the caret. */
    private fun caretIsAtTheTop(): Boolean {
        val field = currentFocus as? EditText ?: return false
        val multiLine = field.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0
        return !multiLine || field.selectionStart <= 0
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
