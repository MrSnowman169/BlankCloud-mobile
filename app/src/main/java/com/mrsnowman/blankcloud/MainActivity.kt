package com.mrsnowman.blankcloud

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.ui.AppRoot
import com.mrsnowman.blankcloud.ui.Ui
import com.mrsnowman.blankcloud.ui.pairWith
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppRoot() }
        if (Build.VERSION.SDK_INT >= 33 && Store.s.setupDone && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            notif.launch(Manifest.permission.POST_NOTIFICATIONS)
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Debug builds take commands from adb, so the app can be driven without a camera or touches. */
    private fun handle(i: Intent?) {
        if (!BuildConfig.DEBUG || i == null) return
        i.getStringExtra("bc_lang")?.let { l -> Store.update { it.copy(lang = l) } }
        i.getStringExtra("bc_style")?.let { s -> Store.update { it.copy(style = s) } }
        i.getStringExtra("bc_theme")?.let { s -> Store.update { it.copy(theme = s) } }
        if (i.hasExtra("bc_setup")) Store.update { it.copy(setupDone = i.getBooleanExtra("bc_setup", true)) }
        if (i.hasExtra("bc_local")) Store.update { it.copy(localMode = i.getBooleanExtra("bc_local", false)) }
        if (i.hasExtra("bc_tab")) Ui.tab = i.getIntExtra("bc_tab", 0)
        if (i.hasExtra("bc_player")) Ui.player = i.getBooleanExtra("bc_player", true)
        i.getStringExtra("bc_page")?.let { Ui.setPage = it }
        i.getStringExtra("bc_viz")?.let { v -> Store.update { it.copy(viz = v) } }
        if (i.hasExtra("bc_live")) Store.update { it.copy(liveCover = i.getBooleanExtra("bc_live", false)) }
        i.getStringExtra("bc_ver")?.let { com.mrsnowman.blankcloud.net.Update.current = it }
        i.getStringExtra("bc_seen")?.let { v -> Store.update { it.copy(seenVersion = v) } }
        if (i.hasExtra("bc_snow")) Store.update { it.copy(snow = i.getBooleanExtra("bc_snow", false)) }
        if (i.hasExtra("bc_karaoke")) Ui.karaoke = i.getBooleanExtra("bc_karaoke", true)
        i.getStringExtra("bc_play")?.split("|")?.let { a -> // url|title|artist|cover
            com.mrsnowman.blankcloud.player.Player.play(listOf(com.mrsnowman.blankcloud.data.Track(url = a[0], title = a[1], artist = a[2], cover = a[3], source = "yt")), 0, "adb")
        }
        i.getStringExtra("bc_wstyle")?.let { v -> Store.update { it.copy(widgetStyle = v) } }
        i.getStringExtra("bc_code")?.let { code -> lifecycleScope.launch { if (pairWith(code)) { Store.update { it.copy(setupDone = true) }; Ui.tab = 2 } } }
    }
}
