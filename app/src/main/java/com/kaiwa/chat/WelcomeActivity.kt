package com.kaiwa.chat

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.kaiwa.chat.databinding.ActivityWelcomeBinding

/**
 * The first screen a new install shows: a greeting, and the way to import a config file.
 *
 * It exists because the app used to open straight onto Settings, which is the wrong first
 * impression on a keypad-only handset. The whole point of the config import is that the
 * API key never has to be typed, so the file picker is what should be offered first.
 * Settings is still one button down, for a key typed in by hand.
 *
 * [MainActivity] starts this only while [Prefs.isConfigured] is false, and this finishes
 * as soon as it becomes true, so the screen is gone for good once setup is done.
 */
class WelcomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWelcomeBinding
    private lateinit var prefs: Prefs

    /** Set only when Settings was opened from here, so a return can carry straight on. */
    private var returningFromSettings = false

    /**
     * The system file picker, registered during construction as the result API requires.
     *
     * Every MIME type is accepted rather than only "application/json": a config named
     * .txt, or saved with no extension, would otherwise be greyed out and unselectable,
     * which is a dead end when the picker has to be driven with four arrow keys.
     */
    private val pickConfig =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) {
                Toast.makeText(this, R.string.import_cancelled, Toast.LENGTH_SHORT).show()
            } else {
                ConfigImporter.rememberDocument(this, uri, prefs)
                showReport(ConfigImporter.importFromUri(this, uri, prefs))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWelcomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Prefs(this)
        binding.buttonReimport.visibility =
            if (prefs.lastConfigUri.isBlank()) View.GONE else View.VISIBLE

        binding.buttonImport.setOnClickListener { pickConfig.launch(arrayOf("*/*")) }
        binding.buttonReimport.setOnClickListener { reimportLast() }
        binding.buttonSettings.setOnClickListener {
            // A key typed by hand is setup too, so coming back may be the last step.
            returningFromSettings = true
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (returningFromSettings) {
            returningFromSettings = false
            if (prefs.isConfigured) startChatting()
        }
    }

    private fun reimportLast() {
        val stored = prefs.lastConfigUri
        if (stored.isBlank()) {
            pickConfig.launch(arrayOf("*/*"))
            return
        }
        showReport(ConfigImporter.importFromUri(this, Uri.parse(stored), prefs))
    }

    /**
     * The same report the chat screen shows, and the only place the app moves on from:
     * an import that worked can be seen to have worked before the chat opens.
     */
    private fun showReport(report: ConfigImporter.Report) {
        AlertDialog.Builder(this)
            .setTitle(report.title)
            .setMessage(report.message)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                if (prefs.isConfigured) startChatting() else showStillUnconfigured()
            }
            .show()
    }

    /**
     * A file can be perfectly valid and still leave no key - one that only names a model,
     * or one that unset the key with null. Say so, rather than looping back to the same
     * screen with no explanation of why nothing happened.
     */
    private fun showStillUnconfigured() {
        binding.textWelcomeStatus.text = getString(R.string.welcome_still_unconfigured)
        binding.textWelcomeStatus.visibility = View.VISIBLE
        binding.buttonReimport.visibility = View.VISIBLE
    }

    /** Hands over to the chat screen and gets out of the back stack while doing it. */
    private fun startChatting() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
