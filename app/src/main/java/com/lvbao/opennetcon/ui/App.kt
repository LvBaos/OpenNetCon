package com.lvbao.opennetcon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lvbao.opennetcon.AppViewModel

sealed interface Route {
    data class Device(val ip: String) : Route
    data class Ping(val host: String = "") : Route
    data class Trace(val host: String = "") : Route
    data class Ports(val host: String = "") : Route
    data class Wol(val mac: String = "") : Route
    data object Wifi : Route
    data object Speed : Route
    data object Security : Route
    data object Camera : Route
}

@Composable
fun OpenNetConApp(vm: AppViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var stack by remember { mutableStateOf(listOf<Route>()) }
    val push: (Route) -> Unit = { r -> stack = stack + r }
    val pop: () -> Unit = { stack = stack.dropLast(1) }

    BackHandler(enabled = stack.isNotEmpty()) { pop() }

    val top = stack.lastOrNull()
    if (top != null) {
        when (top) {
            is Route.Device -> DeviceScreen(vm, top.ip, pop, push)
            is Route.Ping -> PingScreen(vm, top.host, pop)
            is Route.Trace -> TraceScreen(vm, top.host, pop)
            is Route.Ports -> PortsScreen(vm, top.host, pop)
            is Route.Wol -> WolScreen(vm, top.mac, pop)
            is Route.Wifi -> WifiScreen(vm, pop)
            is Route.Speed -> SpeedScreen(pop)
            is Route.Security -> SecurityScreen(vm, pop)
            is Route.Camera -> CameraScreen(vm, pop)
        }
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0, onClick = { tab = 0 },
                        icon = { Icon(Icons.Filled.Wifi, contentDescription = null) },
                        label = { Text("Tổng quan") }
                    )
                    NavigationBarItem(
                        selected = tab == 1, onClick = { tab = 1 },
                        icon = { Icon(Icons.Filled.Build, contentDescription = null) },
                        label = { Text("Công cụ") }
                    )
                    NavigationBarItem(
                        selected = tab == 2, onClick = { tab = 2 },
                        icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                        label = { Text("Giới thiệu") }
                    )
                }
            }
        ) { pad ->
            when (tab) {
                0 -> OverviewScreen(vm, pad) { ip -> push(Route.Device(ip)) }
                1 -> ToolsScreen(pad, onScan = { tab = 0; vm.startScan() }, push = push)
                else -> AboutScreen(pad)
            }
        }
    }
}
