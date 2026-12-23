package com.aurora.mousepro

import android.os.Build
import android.view.InputDevice

data class InputDeviceStatus(
    val mouseConnected: Boolean,
    val keyboardConnected: Boolean,
    val mouseNames: List<String>,
    val keyboardNames: List<String>
)

object InputDeviceMonitor {

    fun detect(): InputDeviceStatus {
        val mice = mutableListOf<String>()
        val keyboards = mutableListOf<String>()

        for (id in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(id) ?: continue

            if (device.isVirtual) continue

            if (Build.VERSION.SDK_INT < 29) continue
            if (!device.isExternal) continue

            val sources = device.sources

            if ((sources and InputDevice.SOURCE_MOUSE) ==
                InputDevice.SOURCE_MOUSE
            ) {
                mice.add(device.name)
            }

            if ((sources and InputDevice.SOURCE_KEYBOARD) ==
                InputDevice.SOURCE_KEYBOARD
            ) {
                keyboards.add(device.name)
            }
        }

        return InputDeviceStatus(
            mouseConnected = mice.isNotEmpty(),
            keyboardConnected = keyboards.isNotEmpty(),
            mouseNames = mice,
            keyboardNames = keyboards
        )
    }
}
