package com.kaiwa.chat

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.kaiwa.chat.databinding.ActivitySettingsBinding

/**
 * The Settings menu: the three things that are not chatting.
 *
 * A screen of its own rather than the popup menu it used to be, because a popup cannot be
 * driven by focus the way everything else here can - and because the config import is the
 * point of the app on a keypad, which is not second place in an overflow.
 *
 * Every row is an ordinary focusable view, so there is no key handling on this screen: the
 * framework's focus search walks the rows, and Up from the first one reaches the Back button.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    /**
     * The system file picker, registered during construction as the result API requires.
     *
     * Every MIME type is accepted rather than only "application/json": a config named .txt,
     * or saved with no extension, would otherwise be greyed out and unselectable - a dead end
     * when the picker has to be driven with four arrow keys.
     */
    private val pickConfig =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) {
                Toast.makeText(this, R.string.import_cancelled, Toast.LENGTH_SHORT).show()
            } else {
                showReport(ConfigImporter.importFromUri(this, uri, prefs))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        SystemBars.top(binding.headerBar)
        SystemBars.bottom(binding.root)

        prefs = Prefs(this)

        binding.buttonBack.setOnClickListener { finish() }
        binding.rowImport.setOnClickListener { pickConfig.launch(arrayOf("*/*")) }
        binding.rowApiSettings.setOnClickListener {
            startActivity(Intent(this, ApiSettingsActivity::class.java))
        }
        binding.rowAbout.setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }
    }

    /** What the import did, in the same dialog the welcome screen shows. */
    private fun showReport(report: ConfigImporter.Report) {
        AlertDialog.Builder(this)
            .setTitle(report.title)
            .setMessage(report.message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }
}
