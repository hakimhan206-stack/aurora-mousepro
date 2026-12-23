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

        val devices: List<InputDevice> =
            manager.inputDeviceIds.mapNotNull { id: Int ->
                manager.getInputDevice(id)
            }

        val externalDevices: List<InputDevice> =
            devices.filter { device: InputDevice ->
                !device.isVirtual &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                device.isExternal
            }

        val mice: List<InputDevice> =
            externalDevices.filter { device: InputDevice ->
                (device.sources and InputDevice.SOURCE_MOUSE) != 0 ||
                (device.sources and InputDevice.SOURCE_MOUSE_RELATIVE) != 0
            }

        val keyboards: List<InputDevice> =
            externalDevices.filter { device: InputDevice ->
                (device.sources and InputDevice.SOURCE_KEYBOARD) != 0
            }

        return InputDeviceStatus(
            mouseConnected = mice.isNotEmpty(),
            keyboardConnected = keyboards.isNotEmpty(),
            mouseNames = mice.map { device -> device.name },
            keyboardNames = keyboards.map { device -> device.name }
        )
    }
}
