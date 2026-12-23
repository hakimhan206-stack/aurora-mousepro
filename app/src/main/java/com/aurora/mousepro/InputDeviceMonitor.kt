package com.aurora.mousepro

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice

data class InputDeviceStatus(
    val mouseConnected: Boolean,
    val keyboardConnected: Boolean,
    val mouseNames: List<String>,
    val keyboardNames: List<String>
)

object InputDeviceMonitor {

    fun detect(context: Context): InputDeviceStatus {
        val manager = context.getSystemService(
            Context.INPUT_SERVICE
        ) as InputManager

        val devices = manager.inputDeviceIds
            .mapNotNull { id ->
                manager.getInputDevice(id)
            }
            .filter { device ->
                isPhysicalExternal(device)
            }

        val mice = devices.filter { device ->
            device.supportsSource(InputDevice.SOURCE_MOUSE) ||
            device.supportsSource(InputDevice.SOURCE_MOUSE_RELATIVE)
        }

        val keyboards = devices.filter { device ->
            device.supportsSource(InputDevice.SOURCE_KEYBOARD)
        }

        return InputDeviceStatus(
            mouseConnected = mice.isNotEmpty(),
            keyboardConnected = keyboards.isNotEmpty(),
            mouseNames = mice.map { it.name },
            keyboardNames = keyboards.map { it.name }
        )
    }

    private fun isPhysicalExternal(
        device: InputDevice
    ): Boolean {
        if (device.isVirtual) return false

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            device.isExternal
        } else {
            false
        }
    }
}
