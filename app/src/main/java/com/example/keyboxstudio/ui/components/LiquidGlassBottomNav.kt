package com.example.keyboxstudio.ui.components

import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.keyboxstudio.R
import com.qmdeve.liquidglass.widget.LiquidGlassTabBar

@Composable
fun LiquidGlassBottomNav(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .height(68.dp),
        factory = { context ->
            LiquidGlassTabBar(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setTabs(
                    listOf(
                        LiquidGlassTabBar.Tab("Inspector", R.drawable.ic_tab_inspector),
                        LiquidGlassTabBar.Tab("Profiles", R.drawable.ic_tab_profiles)
                    )
                )
                setOnTabSelectedListener { index ->
                    onTabSelected(index)
                }
            }
        },
        update = { tabBar ->
            if (tabBar.selectedTabPosition != selectedTab) {
                tabBar.selectTab(selectedTab)
            }
        }
    )
}
