package com.sysknife.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sysknife.app.domain.AppSettingsStore
import com.sysknife.app.domain.HostRepository
import com.sysknife.app.ui.WorkspaceViewModel
import com.sysknife.app.ui.theme.SysKnifeTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val settingsStore = AppSettingsStore(this)
    val hostRepository = HostRepository(this)

    enableEdgeToEdge()
    setContent {
      val workspace: WorkspaceViewModel = viewModel()
      var settings by remember { mutableStateOf(settingsStore.load()) }
      var savedHosts by remember { mutableStateOf(hostRepository.loadHosts()) }

      SysKnifeTheme(themeMode = settings.themeMode) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          MainNavigation(
            workspace = workspace,
            settings = settings,
            savedHosts = savedHosts,
            onUpdateSettings = { updated ->
              settings = updated
              settingsStore.save(updated)
            },
            onSaveHost = { host ->
              savedHosts = hostRepository.upsert(host)
            },
            onDeleteHost = { id ->
              savedHosts = hostRepository.delete(id)
            },
            onToggleFavoriteHost = { id ->
              savedHosts = hostRepository.toggleFavorite(id)
            },
          )
        }
      }
    }
  }
}
