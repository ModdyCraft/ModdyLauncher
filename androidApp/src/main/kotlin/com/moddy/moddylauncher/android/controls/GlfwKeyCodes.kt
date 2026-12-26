package com.moddy.moddylauncher.android.controls

import android.view.KeyEvent

/**
 * Standard GLFW 3 keycodes and mouse button constants expected by LWJGL 3 / Minecraft Java Edition.
 */
object GlfwKeyCodes {
    const val ACTION_RELEASE = 0
    const val ACTION_PRESS = 1
    const val ACTION_REPEAT = 2

    const val MOUSE_BUTTON_LEFT = 0
    const val MOUSE_BUTTON_RIGHT = 1
    const val MOUSE_BUTTON_MIDDLE = 2

    const val KEY_SPACE = 32
    const val KEY_0 = 48
    const val KEY_1 = 49
    const val KEY_2 = 50
    const val KEY_3 = 51
    const val KEY_4 = 52
    const val KEY_5 = 53
    const val KEY_6 = 54
    const val KEY_7 = 55
    const val KEY_8 = 56
    const val KEY_9 = 57

    const val KEY_A = 65
    const val KEY_B = 66
    const val KEY_C = 67
    const val KEY_D = 68
    const val KEY_E = 69
    const val KEY_F = 70
    const val KEY_G = 71
    const val KEY_H = 72
    const val KEY_I = 73
    const val KEY_J = 74
    const val KEY_K = 75
    const val KEY_L = 76
    const val KEY_M = 77
    const val KEY_N = 78
    const val KEY_O = 79
    const val KEY_P = 80
    const val KEY_Q = 81
    const val KEY_R = 82
    const val KEY_S = 83
    const val KEY_T = 84
    const val KEY_U = 85
    const val KEY_V = 86
    const val KEY_W = 87
    const val KEY_X = 88
    const val KEY_Y = 89
    const val KEY_Z = 90

    const val KEY_ESCAPE = 256
    const val KEY_ENTER = 257
    const val KEY_TAB = 258
    const val KEY_BACKSPACE = 259
    const val KEY_RIGHT = 262
    const val KEY_LEFT = 263
    const val KEY_DOWN = 264
    const val KEY_UP = 265

    const val KEY_F1 = 290
    const val KEY_F2 = 291
    const val KEY_F3 = 292
    const val KEY_F4 = 293
    const val KEY_F5 = 294
    const val KEY_F11 = 300

    const val KEY_LEFT_SHIFT = 340
    const val KEY_LEFT_CONTROL = 341
    const val KEY_LEFT_ALT = 342
    const val KEY_RIGHT_SHIFT = 344
    const val KEY_RIGHT_CONTROL = 345

    fun hotbarKey(slotIndexZeroBased: Int): Int =
        KEY_1 + slotIndexZeroBased.coerceIn(0, 8)

    fun keyLabel(glfwKey: Int): String = when (glfwKey) {
        KEY_W -> "W"
        KEY_A -> "A"
        KEY_S -> "S"
        KEY_D -> "D"
        KEY_SPACE -> "SPACE"
        KEY_LEFT_SHIFT -> "SHIFT"
        KEY_LEFT_CONTROL -> "CTRL"
        KEY_Q -> "Q"
        KEY_E -> "E"
        KEY_T -> "T"
        KEY_F3 -> "F3"
        KEY_F5 -> "F5"
        KEY_ESCAPE -> "ESC"
        in KEY_1..KEY_9 -> "${glfwKey - KEY_0}"
        else -> "KEY($glfwKey)"
    }

    /**
     * Maps physical/Bluetooth Android KeyEvent codes to GLFW 3 keycodes.
     * Returns -1 for unmapped keys.
     */
    fun fromAndroidKeyCode(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_SPACE -> KEY_SPACE
        KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BACK -> KEY_ESCAPE
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> KEY_ENTER
        KeyEvent.KEYCODE_TAB -> KEY_TAB
        KeyEvent.KEYCODE_DEL -> KEY_BACKSPACE
        KeyEvent.KEYCODE_SHIFT_LEFT -> KEY_LEFT_SHIFT
        KeyEvent.KEYCODE_SHIFT_RIGHT -> KEY_RIGHT_SHIFT
        KeyEvent.KEYCODE_CTRL_LEFT -> KEY_LEFT_CONTROL
        KeyEvent.KEYCODE_CTRL_RIGHT -> KEY_RIGHT_CONTROL
        KeyEvent.KEYCODE_ALT_LEFT -> KEY_LEFT_ALT
        KeyEvent.KEYCODE_DPAD_UP -> KEY_UP
        KeyEvent.KEYCODE_DPAD_DOWN -> KEY_DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> KEY_LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> KEY_RIGHT
        KeyEvent.KEYCODE_F1 -> KEY_F1
        KeyEvent.KEYCODE_F2 -> KEY_F2
        KeyEvent.KEYCODE_F3 -> KEY_F3
        KeyEvent.KEYCODE_F4 -> KEY_F4
        KeyEvent.KEYCODE_F5 -> KEY_F5
        KeyEvent.KEYCODE_F11 -> KEY_F11
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> KEY_0 + (keyCode - KeyEvent.KEYCODE_0)
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> KEY_A + (keyCode - KeyEvent.KEYCODE_A)
        else -> -1
    }
}
