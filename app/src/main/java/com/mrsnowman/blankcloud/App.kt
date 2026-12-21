package com.mrsnowman.blankcloud

import android.app.Application
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.link.PcLink
import com.mrsnowman.blankcloud.player.Local
import com.mrsnowman.blankcloud.player.Player

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Local.init(this)
        Player.init(this)
        PcLink.init(this)
        com.mrsnowman.blankcloud.player.Recs.init(this)
        com.mrsnowman.blankcloud.widget.Widgets.init(this)
    }
}
