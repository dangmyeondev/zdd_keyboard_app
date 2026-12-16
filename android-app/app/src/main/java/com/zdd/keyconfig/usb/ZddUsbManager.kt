package com.zdd.keyconfig.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.zdd.keyconfig.protocol.KeyboardConfig
import com.zdd.keyconfig.protocol.ZddProtocolEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface UsbConnectionState {
    data object Disconnected : UsbConnectionState
    data class PermissionRequired(val deviceName: String) : UsbConnectionState
    data class Connected(
        val deviceName: String,
        val firmwareVersion: Int? = null,
        val serialOrPath: String = ""
    ) : UsbConnectionState

    data class Error(val message: String) : UsbConnectionState
}

data class FlashProgress(
    val currentStep: Int,
    val totalSteps: Int,
    val label: String
)

class ZddUsbManager(private val context: Context) {
    private val usbManager: UsbManager =
        context.getSystemService(Context.USB_SERVICE) as UsbManager

    private val ioMutex = Mutex()
    private var activeDevice: UsbDevice? = null
    private var registered = false

    private val _connectionState = MutableStateFlow<UsbConnectionState>(UsbConnectionState.Disconnected)
    val connectionState: StateFlow<UsbConnectionState> = _connectionState.asStateFlow()

    private val permissionAction = "${context.packageName}.USB_PERMISSION"

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                permissionAction -> {
                    val device = extractDevice(intent)
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (device != null && isTargetDevice(device)) {
                        if (granted) {
                            activeDevice = device
                            _connectionState.value = UsbConnectionState.Connected(
                                deviceName = buildDeviceTitle(device),
                                serialOrPath = device.deviceName
                            )
                        } else {
                            _connectionState.value = UsbConnectionState.PermissionRequired(buildDeviceTitle(device))
                        }
                    } else {
                        scanAndConnect(requestPermissionIfNeeded = false)
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    val device = extractDevice(intent)
                    if (device == null || isTargetDevice(device)) {
                        scanAndConnect(requestPermissionIfNeeded = true)
                    }
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device = extractDevice(intent)
                    if (device == null || isTargetDevice(device)) {
                        activeDevice = null
                        _connectionState.value = UsbConnectionState.Disconnected
                    }
                }
            }
        }
    }

    fun register() {
        if (registered) return
        ContextCompat.registerReceiver(
            context,
            usbReceiver,
            IntentFilter(permissionAction),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        ContextCompat.registerReceiver(
            context,
            usbReceiver,
            IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            },
            ContextCompat.RECEIVER_EXPORTED
        )
        registered = true
        scanAndConnect(requestPermissionIfNeeded = false)
    }

    fun unregister() {
        if (!registered) return
        runCatching { context.unregisterReceiver(usbReceiver) }
        registered = false
    }

    fun scanAndConnect(requestPermissionIfNeeded: Boolean = true) {
        val device = usbManager.deviceList.values.firstOrNull(::isTargetDevice)
        if (device == null) {
            activeDevice = null
            _connectionState.value = UsbConnectionState.Disconnected
            return
        }

        if (usbManager.hasPermission(device)) {
            activeDevice = device
            val prevVer = (_connectionState.value as? UsbConnectionState.Connected)?.firmwareVersion
            _connectionState.value = UsbConnectionState.Connected(
                deviceName = buildDeviceTitle(device),
                firmwareVersion = prevVer,
                serialOrPath = device.deviceName
            )
        } else {
            activeDevice = device
            _connectionState.value = UsbConnectionState.PermissionRequired(buildDeviceTitle(device))
            if (requestPermissionIfNeeded) {
                requestPermission(device)
            }
        }
    }

    fun requestPermission(device: UsbDevice? = activeDevice ?: usbManager.deviceList.values.firstOrNull(::isTargetDevice)) {
        if (device == null) {
            _connectionState.value = UsbConnectionState.Disconnected
            return
        }
        val explicitIntent = Intent(permissionAction).apply {
            setPackage(context.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getBroadcast(context, 0, explicitIntent, flags)
        usbManager.requestPermission(device, pi)
    }

    suspend fun pingAndReadVersion(): Result<Pair<Boolean, Int>> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            runWithVendorInterface { conn, epOut, epIn ->
                val pingResp = transferPacket(conn, epOut, epIn, ZddProtocolEncoder.encodePingFrame())
                val pingOk = ZddProtocolEncoder.isValidAck(pingResp, ZddProtocolEncoder.CMD_PING)
                val verResp = transferPacket(conn, epOut, epIn, ZddProtocolEncoder.encodeVersionFrame())
                val ver = ZddProtocolEncoder.parseFirmwareVersion(verResp)
                val current = _connectionState.value
                if (current is UsbConnectionState.Connected) {
                    _connectionState.value = current.copy(firmwareVersion = ver)
                }
                pingOk to ver
            }
        }
    }

    suspend fun setLed(enabled: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            runWithVendorInterface { conn, epOut, epIn ->
                val frame = ZddProtocolEncoder.encodeLedFrame(enabled)
                val resp = transferPacket(conn, epOut, epIn, frame)
                check(ZddProtocolEncoder.isValidAck(resp, ZddProtocolEncoder.CMD_SET_LED)) {
                    "LED 제어 응답(ACK) 확인 실패"
                }
            }
        }
    }

    suspend fun flashConfig(
        config: KeyboardConfig,
        onProgress: (FlashProgress) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val frames = runCatching { ZddProtocolEncoder.encodeConfigFrames(config) }
                .getOrElse { return@withLock Result.failure(it) }

            runWithVendorInterface { conn, epOut, epIn ->
                val total = frames.size
                frames.forEachIndexed { index, frame ->
                    val cmd = frame[0]
                    val cmdHex = "0x%02X".format(cmd.toInt() and 0xFF)
                    onProgress(FlashProgress(index + 1, total, "패킷 전송 중 ($cmdHex)"))
                    val resp = transferPacket(conn, epOut, epIn, frame)
                    check(ZddProtocolEncoder.isValidAck(resp, cmd)) {
                        "명령 $cmdHex ACK 검증 실패 (응답: ${resp.take(4).joinToString(" ") { "%02X".format(it) }})"
                    }
                }
            }
        }
    }

    private fun <T> runWithVendorInterface(
        block: (UsbDeviceConnection, UsbEndpoint, UsbEndpoint) -> T
    ): Result<T> {
        val device = activeDevice ?: usbManager.deviceList.values.firstOrNull(::isTargetDevice)
            ?: return Result.failure(IllegalStateException("연결된 5131:2019 키보드가 없습니다."))

        if (!usbManager.hasPermission(device)) {
            requestPermission(device)
            return Result.failure(IllegalStateException("USB 권한을 허용한 뒤 다시 시도하세요."))
        }

        val (usbInterface, epOut, epIn) = findVendorInterface(device)
            ?: return Result.failure(IllegalStateException("MI_01 설정 HID 인터페이스를 찾을 수 없습니다."))

        val connection = usbManager.openDevice(device)
            ?: return Result.failure(IllegalStateException("USB 장치를 열 수 없습니다."))

        return try {
            check(connection.claimInterface(usbInterface, true)) {
                "USB 설정 인터페이스 점유에 실패했습니다."
            }
            try {
                Result.success(block(connection, epOut, epIn))
            } finally {
                connection.releaseInterface(usbInterface)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            connection.close()
        }
    }

    private fun transferPacket(
        conn: UsbDeviceConnection,
        epOut: UsbEndpoint,
        epIn: UsbEndpoint,
        packet64: ByteArray
    ): ByteArray {
        val wrote = conn.bulkTransfer(epOut, packet64, packet64.size, 800)
        check(wrote == packet64.size) {
            "USB 패킷 전송 실패 (wrote=$wrote)"
        }
        val rx = ByteArray(ZddProtocolEncoder.PACKET_SIZE)
        val read = conn.bulkTransfer(epIn, rx, rx.size, 800)
        check(read >= 4) {
            "USB ACK 수신 타임아웃 (read=$read)"
        }
        return rx.copyOf(read)
    }

    private fun findVendorInterface(device: UsbDevice): Triple<UsbInterface, UsbEndpoint, UsbEndpoint>? {
        val candidates = mutableListOf<UsbInterface>()
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            if (intf.id == 1) {
                candidates.add(0, intf)
            } else if (intf.interfaceClass == UsbConstants.USB_CLASS_HID) {
                candidates.add(intf)
            }
        }
        for (intf in candidates) {
            var epOut: UsbEndpoint? = null
            var epIn: UsbEndpoint? = null
            for (e in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(e)
                if (ep.direction == UsbConstants.USB_DIR_OUT && ep.maxPacketSize >= 64) {
                    epOut = ep
                } else if (ep.direction == UsbConstants.USB_DIR_IN && ep.maxPacketSize >= 64) {
                    epIn = ep
                }
            }
            if (epOut != null && epIn != null) {
                return Triple(intf, epOut, epIn)
            }
        }
        return null
    }

    private fun isTargetDevice(device: UsbDevice): Boolean =
        device.vendorId == ZddProtocolEncoder.VID && device.productId == ZddProtocolEncoder.PID

    private fun buildDeviceTitle(device: UsbDevice): String {
        val product = device.productName?.takeIf { it.isNotBlank() } ?: "ZDD Custom Keyboard"
        return "$product (5131:2019)"
    }

    @Suppress("DEPRECATION")
    private fun extractDevice(intent: Intent): UsbDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }
    }
}
