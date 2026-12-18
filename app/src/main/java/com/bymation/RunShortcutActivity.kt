package com.bymation

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/** Unsichtbare Aktivität: startet einen Kurzbefehl direkt vom Startbildschirm. */
class RunShortcutActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as ByMationApp
        val shortcut = intent.getStringExtra(EXTRA_ID)?.let(app.automations::get)
        if (shortcut == null) {
            Toast.makeText(this, "Kurzbefehl nicht gefunden", Toast.LENGTH_SHORT).show()
        } else {
            app.engine.runNow(shortcut)
            Toast.makeText(this, "„${shortcut.name}“ wird ausgeführt", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    companion object {
        const val EXTRA_ID = "com.bymation.extra.SHORTCUT_ID"
    }
}
