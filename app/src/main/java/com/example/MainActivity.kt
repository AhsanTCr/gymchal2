package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.hooks.rememberThemeController
import com.example.navigation.ApexPulseAppNavHost
import com.example.remote.DeveloperControlStore
import com.example.remote.StudioAccentPreset
import com.example.ui.theme.ApexPulseTheme
import com.example.ui.theme.AppThemeMode
import com.example.utils.AppMediaConfig
import com.example.utils.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

data class ChatDeepLink(
    val roomId: String,
    val partnerUid: String?,
    val partnerName: String?,
    val isDirect: Boolean
)

class MainActivity : ComponentActivity() {

    private val pendingChatDeepLink = MutableStateFlow<ChatDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppMediaConfig.install(applicationContext)
        lifecycleScope.launch(Dispatchers.IO) {
            AppMediaConfig.pruneRuntimeMediaCaches(applicationContext)
        }
        parseChatDeepLink(intent)

        setContent {
            val (themeMode, setThemeMode) = rememberThemeController(AppThemeMode.LIGHT)
            val studioState by DeveloperControlStore.state.collectAsStateWithLifecycle()
            val effectiveRemote = studioState.effectiveConfig
            val accentOverrideHex = when (
                val preset = StudioAccentPreset.entries
                    .firstOrNull { it.name == effectiveRemote.themeAccentPreset }
                    ?: StudioAccentPreset.DEFAULT
            ) {
                StudioAccentPreset.DEFAULT -> null
                StudioAccentPreset.CUSTOM -> effectiveRemote.customAccentHex.takeIf { it.isNotBlank() }
                else -> preset.hex.takeIf { it.isNotBlank() }
            }
            val deepLink by pendingChatDeepLink.collectAsStateWithLifecycle()

            ApexPulseTheme(
                themeMode = themeMode,
                accentOverrideHex = accentOverrideHex
            ) {
                ApexPulseAppNavHost(
                    currentThemeMode = themeMode,
                    onChangeThemeMode = setThemeMode,
                    pendingChatDeepLink = deepLink,
                    onConsumeChatDeepLink = { pendingChatDeepLink.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseChatDeepLink(intent)
    }

    private fun parseChatDeepLink(intent: Intent?) {
        val roomId = intent?.getStringExtra(NotificationHelper.EXTRA_CHAT_ROOM_ID)?.trim()
        if (roomId.isNullOrBlank()) return
        val partnerUid = intent.getStringExtra(NotificationHelper.EXTRA_CHAT_PARTNER_UID)?.trim()
        val partnerName = intent.getStringExtra(NotificationHelper.EXTRA_CHAT_PARTNER_NAME)?.trim()
        val isDirect = intent.getBooleanExtra(NotificationHelper.EXTRA_CHAT_IS_DIRECT, false)
        pendingChatDeepLink.value = ChatDeepLink(
            roomId = roomId,
            partnerUid = partnerUid,
            partnerName = partnerName,
            isDirect = isDirect
        )
        intent.removeExtra(NotificationHelper.EXTRA_CHAT_ROOM_ID)
        intent.removeExtra(NotificationHelper.EXTRA_CHAT_PARTNER_UID)
        intent.removeExtra(NotificationHelper.EXTRA_CHAT_PARTNER_NAME)
        intent.removeExtra(NotificationHelper.EXTRA_CHAT_IS_DIRECT)
    }
}

