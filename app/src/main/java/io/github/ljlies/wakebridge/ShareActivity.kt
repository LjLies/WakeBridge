package io.github.ljlies.wakebridge

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

/**
 * Says what the event log tells about the user, and shares it as a file or as text. There is
 * nothing to leave out: without the sleep times the log would mean nothing.
 */
class ShareActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_share)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        findViewById<Button>(R.id.share_file).setOnClickListener { LogShare.shareFile(this, LogShare.text(this)) }
        findViewById<Button>(R.id.share_text).setOnClickListener { LogShare.shareText(this, LogShare.text(this)) }
    }

    /** Back to the Diagnostics screen as it was, instead of a new one. */
    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
