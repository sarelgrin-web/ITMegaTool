package com.sysknife.app.ui.components

import com.sysknife.app.ChmodRoute
import com.sysknife.app.DashboardRoute
import com.sysknife.app.RemoteConsoleRoute
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {
  @Test
  fun usesQuarterSplitOnFoldablesAndTabletsInLandscape() {
    // Unfolded foldable landscape (e.g. Pixel Fold / Galaxy Z Fold)
    assertTrue(AdaptiveLayoutRules.useQuarterSplitLayout(widthDp = 840, heightDp = 670))
    // 10-inch tablet landscape
    assertTrue(AdaptiveLayoutRules.useQuarterSplitLayout(widthDp = 1280, heightDp = 800))
    // Threshold boundary (600dp wide landscape)
    assertTrue(AdaptiveLayoutRules.useQuarterSplitLayout(widthDp = 600, heightDp = 500))
  }

  @Test
  fun keepsPhoneUiOnPhonesAndPortraitOrientations() {
    // Standard phone portrait
    assertFalse(AdaptiveLayoutRules.useQuarterSplitLayout(widthDp = 412, heightDp = 915))
    // Compact phone landscape (< 600dp width)
    assertFalse(AdaptiveLayoutRules.useQuarterSplitLayout(widthDp = 580, heightDp = 360))
    // Tablet / foldable in portrait (height >= width)
    assertFalse(AdaptiveLayoutRules.useQuarterSplitLayout(widthDp = 800, heightDp = 1280))
    assertFalse(AdaptiveLayoutRules.useQuarterSplitLayout(widthDp = 680, heightDp = 680))
  }

  @Test
  fun identifiesTopLevelVsDrillDownRoutes() {
    assertTrue(AdaptiveLayoutRules.isTopLevelSection(DashboardRoute))
    assertTrue(AdaptiveLayoutRules.isTopLevelSection(ChmodRoute))
    assertFalse(AdaptiveLayoutRules.isTopLevelSection(RemoteConsoleRoute(protocolName = "SSH", host = "10.0.0.1", port = 22)))
  }
}
