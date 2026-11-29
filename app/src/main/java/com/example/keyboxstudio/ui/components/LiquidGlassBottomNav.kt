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
import com.example.liquidglass.LiquidGlassTabBar
import java.lang.reflect.Proxy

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
                enableAdaptiveTint = true

                val inspectorTab = newTab().apply {
                    text = "Inspector"
                    setIcon(R.drawable.ic_tab_inspector)
                }
                val profilesTab = newTab().apply {
                    text = "Profiles"
                    setIcon(R.drawable.ic_tab_profiles)
                }
                addTab(inspectorTab)
                addTab(profilesTab)

                // Pasang listener tab secara aman sesuai versi rilis library
                val listenerMethod = javaClass.methods.firstOrNull {
                    it.name == "setOnTabSelectedListener" || it.name == "addOnTabSelectedListener"
                }
                if (listenerMethod != null && listenerMethod.parameterTypes.size == 1) {
                    val listenerType = listenerMethod.parameterTypes[0]
                    if (listenerType.isInterface) {
                        val proxy = Proxy.newProxyInstance(
                            listenerType.classLoader,
                            arrayOf(listenerType)
                        ) { _, method, args ->
                            if (method.name == "onTabSelected" && !args.isNullOrEmpty()) {
                                val firstArg = args[0]
                                val pos = when (firstArg) {
                                    is Int -> firstArg
                                    else -> runCatching {
                                        firstArg?.javaClass?.getMethod("getPosition")?.invoke(firstArg) as? Int
                                    }.getOrNull()
                                }
                                if (pos != null) onTabSelected(pos)
                            }
                            null
                        }
                        listenerMethod.invoke(this, proxy)
                    }
                }
            }
        },
        update = { tabBar ->
            if (tabBar.selectedTabPosition != selectedTab) {
                tabBar.getTabAt(selectedTab)?.let { tabBar.selectTab(it) }
            }
        }
    )
}
