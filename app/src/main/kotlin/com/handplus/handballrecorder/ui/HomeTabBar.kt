package com.handplus.handballrecorder.ui

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import com.handplus.handballrecorder.R
import com.handplus.handballrecorder.Routes

/** 画面の下のタブ。 */
enum class HomeTab(val route: String, val title: String, @DrawableRes val icon: Int) {
    MATCHES(Routes.LIST, "試合", R.drawable.ic_tab_matches),
    TEAMS(Routes.TEAMS, "チーム", R.drawable.ic_tab_teams),
}

/** 画面の下のタブの帯。タブの先の画面だけが出し、試合やチームを開いた先では出さない。 */
@Composable
fun HomeTabBar(selected: HomeTab, onSelect: (HomeTab) -> Unit) {
    NavigationBar {
        HomeTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = { Text(tab.title) },
            )
        }
    }
}
