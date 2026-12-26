package io.github.ljlies.wakebridge

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * The event log. This screen and [ShareActivity] are laid out as in LjL's other apps: the design
 * is in LjL-Droid's docs/app-guidelines.md, "Sharing logs".
 */
class DiagnosticsActivity : AppCompatActivity() {
    private val listener = { runOnUiThread { refresh() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_diagnostics)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        findViewById<Button>(R.id.clear_log).setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.log_clear_ask)
                .setMessage(R.string.log_clear_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.log_clear) { _, _ ->
                    EventLog.clear(this)
                    refresh()
                }
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        Session.addListener(listener)
        refresh()
    }

    override fun onPause() {
        Session.removeListener(listener)
        super.onPause()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.diagnostics, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.share).isEnabled = EventLog.entries(this).isNotEmpty()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId != R.id.share) return super.onOptionsItemSelected(item)
        startActivity(Intent(this, ShareActivity::class.java))
        return true
    }

    /** Back to where it was opened from: Settings, or Setup and info. */
    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun refresh() {
        val log = EventLog.format(this)
        findViewById<TextView>(R.id.event_log).text = log
        findViewById<View>(R.id.event_log).isVisible = log.isNotEmpty()
        findViewById<View>(R.id.log_empty).isVisible = log.isEmpty()
        findViewById<Button>(R.id.clear_log).isEnabled = log.isNotEmpty()
        invalidateOptionsMenu()
    }
}
