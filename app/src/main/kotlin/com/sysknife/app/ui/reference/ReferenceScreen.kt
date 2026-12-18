package com.sysknife.app.ui.reference

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sysknife.app.domain.ReferenceData
import com.sysknife.app.domain.ThemeMode
import com.sysknife.app.ui.components.SysCard
import com.sysknife.app.ui.components.ToolTopBar
import com.sysknife.app.ui.theme.MonoCodeStyle
import com.sysknife.app.ui.theme.SysKnifeTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReferenceScreen(
  showBackButton: Boolean = true,
  onBack: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf("All") }
  val categories = listOf("All", "Ports", "HTTP", "Wiring", "CIDR")

  val filtered =
    remember(query, selectedCategory) {
      ReferenceData.allItems.filter { item ->
        val catMatch = selectedCategory == "All" || item.category == selectedCategory
        val q = query.trim()
        val textMatch =
          q.isEmpty() ||
            item.code.contains(q, ignoreCase = true) ||
            item.title.contains(q, ignoreCase = true) ||
            item.detail.contains(q, ignoreCase = true)
        catMatch && textMatch
      }
    }

  Scaffold(
    containerColor = androidx.compose.ui.graphics.Color.Transparent,
    topBar = {
      ToolTopBar(
        title = "Offline Cheat Sheets",
        subtitle = "Ports • HTTP Codes • T568A/B • CIDR",
        showBackButton = showBackButton,
        onBack = onBack,
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Search port 443, 502, T568B, /26...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        categories.forEach { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = cat },
            label = { Text(cat) },
          )
        }
      }

      // Single column on phones, 2–3 columns in the 3/4 tablet/foldable landscape pane
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 260.dp),
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(filtered) { item ->
          SysCard {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = item.code,
                style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(68.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = item.title,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = item.detail,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun ReferenceScreenPreview() {
  SysKnifeTheme(themeMode = ThemeMode.LIGHT) {
    ReferenceScreen(onBack = {})
  }
}
