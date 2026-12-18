package com.purpleglass.music.audio

import android.Manifest
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OutputDeviceKind {
    PHONE_SPEAKER,
    BLUETOOTH_HEADPHONES,
    BLUETOOTH_SPEAKER,
    WIRED_HEADPHONES
}

data class AudioOutputOption(
    val id: Int,
    val name: String,
    val subtitle: String,
    val kind: OutputDeviceKind,
    val isActive: Boolean,
    val deviceInfo: AudioDeviceInfo?
)

/**
 * Monitors all connected playback audio routes (Phone Speaker, Wired/USB headphones, and
 * connected Bluetooth headsets/TWS/speakers) and lets the user seamlessly route music playback
 * directly between any connected output device.
 */
class AudioOutputManager(
    private val context: Context
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val _selectedDeviceId = MutableStateFlow<Int?>(null)
    val selectedDeviceId: StateFlow<Int?> = _selectedDeviceId.asStateFlow()

    private val _outputs = MutableStateFlow<List<AudioOutputOption>>(emptyList())
    val outputs: StateFlow<List<AudioOutputOption>> = _outputs.asStateFlow()

    private val _isBluetoothConnected = MutableStateFlow(false)
    val isBluetoothConnected: StateFlow<Boolean> = _isBluetoothConnected.asStateFlow()

    private val _activeOutput = MutableStateFlow(
        AudioOutputOption(
            id = 0,
            name = "Phone Speaker",
            subtitle = "Built-in speaker",
            kind = OutputDeviceKind.PHONE_SPEAKER,
            isActive = true,
            deviceInfo = null
        )
    )
    val activeOutput: StateFlow<AudioOutputOption> = _activeOutput.asStateFlow()

    private var onRoutingChanged: ((AudioDeviceInfo?) -> Unit)? = null
    private var onBluetoothStateChanged: ((Boolean) -> Unit)? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            val removedIds = removedDevices?.map { it.id }?.toSet().orEmpty()
            val currentPin = _selectedDeviceId.value
            if (currentPin != null && removedIds.contains(currentPin)) {
                _selectedDeviceId.value = null
                onRoutingChanged?.invoke(null)
            }
            refreshDevices()
        }
    }

    init {
        refreshDevices()
        audioManager.registerAudioDeviceCallback(
            deviceCallback,
            Handler(Looper.getMainLooper())
        )
    }

    fun setRoutingListener(listener: (AudioDeviceInfo?) -> Unit) {
        onRoutingChanged = listener
        val pinnedId = _selectedDeviceId.value
        val targetInfo = pinnedId?.let { id -> _outputs.value.firstOrNull { it.id == id }?.deviceInfo }
        listener(targetInfo)
    }

    fun setBluetoothStateListener(listener: (Boolean) -> Unit) {
        onBluetoothStateChanged = listener
    }

    fun hasConnectedBluetoothDevice(): Boolean {
        val rawDevices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val connected = rawDevices.any { isBluetoothAudioType(it) }
        if (_isBluetoothConnected.value != connected) {
            _isBluetoothConnected.value = connected
        }
        return connected
    }

    private fun isBluetoothAudioType(info: AudioDeviceInfo): Boolean {
        return info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)) ||
            info.type == AudioDeviceInfo.TYPE_HEARING_AID
    }

    fun selectOutput(option: AudioOutputOption) {
        val currentList = _outputs.value
        if (currentList.none { it.id == option.id }) return
        _selectedDeviceId.value = option.id
        onRoutingChanged?.invoke(option.deviceInfo)
        refreshDevices()
    }

    fun refreshDevices() {
        val rawDevices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()

        val bondedBt = getBondedBluetoothDevices()

        val speakerInfo = rawDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        val wiredDevices = rawDevices.filter { info ->
            info.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                info.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                info.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                info.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
        val bluetoothDevices = rawDevices.filter { info ->
            isBluetoothAudioType(info)
        }.distinctBy { info ->
            val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.address else ""
            val name = info.productName?.toString().orEmpty()
            "$name|$addr"
        }

        val btConnected = bluetoothDevices.isNotEmpty()
        val prevBtConnected = _isBluetoothConnected.value
        _isBluetoothConnected.value = btConnected

        val candidates = mutableListOf<AudioOutputOption>()

        // Bluetooth devices first when connected
        for (bt in bluetoothDevices) {
            val label = bt.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "Bluetooth Audio"
            val kind = classifyBluetoothKind(bt, label, bondedBt)
            candidates.add(
                AudioOutputOption(
                    id = bt.id,
                    name = label,
                    subtitle = if (kind == OutputDeviceKind.BLUETOOTH_SPEAKER) "Bluetooth Speaker" else "Bluetooth Headphones",
                    kind = kind,
                    isActive = false,
                    deviceInfo = bt
                )
            )
        }

        // Wired headphones / USB-C DAC
        for (wired in wiredDevices.distinctBy { it.type }) {
            val label = wired.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() }
                ?: if (wired.type == AudioDeviceInfo.TYPE_USB_HEADSET || wired.type == AudioDeviceInfo.TYPE_USB_DEVICE) {
                    "USB Audio Headphones"
                } else {
                    "Wired Headphones"
                }
            candidates.add(
                AudioOutputOption(
                    id = wired.id,
                    name = label,
                    subtitle = "Wired Connection",
                    kind = OutputDeviceKind.WIRED_HEADPHONES,
                    isActive = false,
                    deviceInfo = wired
                )
            )
        }

        // Phone speaker always present
        val speakerId = speakerInfo?.id ?: -1
        candidates.add(
            AudioOutputOption(
                id = speakerId,
                name = "Phone Speaker",
                subtitle = "This phone",
                kind = OutputDeviceKind.PHONE_SPEAKER,
                isActive = false,
                deviceInfo = speakerInfo
            )
        )

        val pinnedId = _selectedDeviceId.value
        val activeCandidate = if (pinnedId != null && candidates.any { it.id == pinnedId }) {
            candidates.first { it.id == pinnedId }
        } else {
            // Default Android music output route: Bluetooth A2DP/BLE -> Wired -> Phone Speaker
            if (pinnedId != null && candidates.none { it.id == pinnedId }) {
                _selectedDeviceId.value = null
                onRoutingChanged?.invoke(null)
            }
            candidates.firstOrNull { it.kind == OutputDeviceKind.BLUETOOTH_HEADPHONES || it.kind == OutputDeviceKind.BLUETOOTH_SPEAKER }
                ?: candidates.firstOrNull { it.kind == OutputDeviceKind.WIRED_HEADPHONES }
                ?: candidates.last()
        }

        val finalOptions = candidates.map { opt ->
            opt.copy(isActive = opt.id == activeCandidate.id)
        }
        _outputs.value = finalOptions
        _activeOutput.value = activeCandidate.copy(isActive = true)
        if (prevBtConnected != btConnected) {
            onBluetoothStateChanged?.invoke(btConnected)
        }
    }

    @Suppress("MissingPermission")
    private fun getBondedBluetoothDevices(): Set<BluetoothDevice> {
        val canReadBt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED
        }
        if (!canReadBt) return emptySet()
        return runCatching { bluetoothManager?.adapter?.bondedDevices ?: emptySet() }
            .getOrDefault(emptySet())
    }

    @Suppress("MissingPermission")
    private fun classifyBluetoothKind(
        info: AudioDeviceInfo,
        label: String,
        bonded: Set<BluetoothDevice>
    ): OutputDeviceKind {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER) {
            return OutputDeviceKind.BLUETOOTH_SPEAKER
        }
        val infoAddr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.address else ""
        val matched = bonded.firstOrNull { dev ->
            (!infoAddr.isNullOrBlank() && dev.address.equals(infoAddr, ignoreCase = true)) ||
                runCatching { dev.name.equals(label, ignoreCase = true) }.getOrDefault(false)
        }
        val devClass = matched?.let { runCatching { it.bluetoothClass?.deviceClass }.getOrNull() }
        if (devClass != null) {
            when (devClass) {
                BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
                BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO,
                BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO,
                BluetoothClass.Device.AUDIO_VIDEO_VIDEO_DISPLAY_AND_LOUDSPEAKER ->
                    return OutputDeviceKind.BLUETOOTH_SPEAKER
                BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET,
                BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES,
                BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE ->
                    return OutputDeviceKind.BLUETOOTH_HEADPHONES
            }
        }
        val lower = label.lowercase()
        val speakerKeywords = listOf(
            "speaker", "soundbar", "boom", "jbl flip", "jbl charge", "jbl go", "jbl xtreme",
            "pill", "echo", "homepod", "sonos", "marshall", "bose soundlink", "tribit", "stone"
        )
        if (speakerKeywords.any { lower.contains(it) }) {
            return OutputDeviceKind.BLUETOOTH_SPEAKER
        }
        return OutputDeviceKind.BLUETOOTH_HEADPHONES
    }
}
