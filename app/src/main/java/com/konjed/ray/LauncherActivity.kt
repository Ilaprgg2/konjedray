package com.konjed.ray

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * What the home screen icon opens. It shows nothing: it opens [MainActivity] in a window of its own and closes.
 *
 * Why: the icon is one of several launcher entries (one per color, see ui/theme/AppIcon.kt). Android closes
 * every window that was opened through an entry when that entry is switched off — so changing the theme or
 * icon used to close the app, and with the app gone the launcher dropped the home screen icon too.
 * MainActivity's window now never belongs to an entry, so switching them can't touch it.
 */
class LauncherActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }
}
