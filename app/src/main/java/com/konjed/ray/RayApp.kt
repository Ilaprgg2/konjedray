package com.konjed.ray

import android.app.Application
import com.konjed.ray.data.Repository
import com.konjed.ray.ui.theme.ThemePrefs

class RayApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repository.init(this)
        ThemePrefs.init(this)
        com.konjed.ray.data.Usage.init(this)
        com.konjed.ray.ui.I18n.init(this)
        com.konjed.ray.core.Core.init(this)
        com.konjed.ray.service.AutoUpdate.schedule(this)
    }
}
