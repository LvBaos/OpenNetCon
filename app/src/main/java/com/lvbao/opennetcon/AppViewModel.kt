package com.lvbao.opennetcon

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lvbao.opennetcon.net.LanDevice
import com.lvbao.opennetcon.net.Net
import com.lvbao.opennetcon.net.NetInfo
import com.lvbao.opennetcon.net.NetScanner
import com.lvbao.opennetcon.net.PublicInfo
import com.lvbao.opennetcon.net.WifiDetails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val _wifi = MutableStateFlow<WifiDetails?>(null)
    val wifi: StateFlow<WifiDetails?> = _wifi.asStateFlow()

    private val _publicInfo = MutableStateFlow<PublicInfo?>(null)
    val publicInfo: StateFlow<PublicInfo?> = _publicInfo.asStateFlow()

    private val _devices = MutableStateFlow<List<LanDevice>>(emptyList())
    val devices: StateFlow<List<LanDevice>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private var scanJob: Job? = null

    fun refreshNetwork() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _wifi.value = withContext(Dispatchers.IO) { NetInfo.wifi(ctx) }
            _publicInfo.value = withContext(Dispatchers.IO) { NetInfo.publicInfo() }
        }
    }

    fun startScan() {
        if (_scanning.value) return
        val ctx = getApplication<Application>()
        scanJob = viewModelScope.launch {
            _scanning.value = true
            _progress.value = 0f
            _devices.value = emptyList()
            try {
                val w = withContext(Dispatchers.IO) { NetInfo.wifi(ctx) }
                _wifi.value = w
                if (!w.isWifi || !Net.isIpv4(w.ip)) return@launch
                val result = NetScanner.scanNetwork(
                    hosts = Net.hosts(w.ip, w.prefix),
                    selfIp = w.ip,
                    gateway = w.gateway,
                    onProgress = { _progress.value = it },
                    onDevice = { d -> _devices.update { list -> (list + d).sortedBy { Net.sortKey(it.ip) } } }
                )
                _devices.value = result
            } finally {
                _scanning.value = false
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
    }
}
