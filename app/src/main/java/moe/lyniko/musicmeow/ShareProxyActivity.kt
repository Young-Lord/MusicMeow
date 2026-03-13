package moe.lyniko.musicmeow

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import moe.lyniko.musicmeow.compose.ShareProxyWorker

class ShareProxyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShareProxyWorker.handleIntent(applicationContext, intent)
        finish()
    }
}
