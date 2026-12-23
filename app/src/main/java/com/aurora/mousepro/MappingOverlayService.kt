package com.aurora.mousepro

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

class MappingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var editorView: EditorView
    private lateinit var params: WindowManager.LayoutParams

    override fun onCreate() {
        super.onCreate()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val windowType = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        editorView = EditorView()
        windowManager.addView(editorView, params)
    }

    override fun onDestroy() {
        if (::editorView.isInitialized) {
            windowManager.removeView(editorView)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private data class Control(
        var type: String,
        var x: Float,
        var y: Float,
        var label: String
    )

    private inner class EditorView : View(this@MappingOverlayService) {

        private val controls = mutableListOf<Control>()
        private var selected = -1
        private var activeTool = "TOUCH"
        private var dragging = false
        private var lastX = 0f
        private var lastY = 0f

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        private val dark = Color.rgb(19, 22, 31)
        private val panel = Color.rgb(29, 34, 47)
        private val blue = Color.rgb(65, 130, 255)
        private val white = Color.WHITE
        private val muted = Color.rgb(155, 165, 185)

        private val toolbar = RectF()
        private val toolsPanel = RectF()
        private val propertyPanel = RectF()
        private val saveButton = RectF()
        private val closeButton = RectF()
        private val deleteButton = RectF()

        init {
            loadControls()
        }

        private fun rounded(
            canvas: Canvas,
            rect: RectF,
            color: Int,
            radius: Float = 16f
        ) {
            paint.color = color
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        private fun text(
            canvas: Canvas,
            value: String,
            x: Float,
            y: Float,
            size: Float,
            color: Int = white,
            bold: Boolean = false
        ) {
            paint.color = color
            paint.textSize = size
            paint.typeface = if (bold) {
                Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            } else {
                Typeface.DEFAULT
            }
            canvas.drawText(value, x, y, paint)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val w = width.toFloat()
            val h = height.toFloat()

            toolbar.set(18f, 18f, w - 18f, 82f)
            toolsPanel.set(18f, 100f, 150f, h - 110f)
            propertyPanel.set(w - 230f, h - 110f, w - 18f, h - 18f)
            saveButton.set(w - 170f, 30f, w - 100f, 70f)
            closeButton.set(w - 88f, 30f, w - 30f, 70f)
            deleteButton.set(w - 210f, h - 75f, w - 38f, h - 35f)

            rounded(canvas, toolbar, dark, 18f)
            text(canvas, "AURORA", 38f, 57f, 22f, white, true)
            text(canvas, "MOUSEPRO  /  MAPPING EDITOR", 145f, 55f, 12f, muted)

            rounded(canvas, saveButton, blue, 12f)
            text(canvas, "SAVE", saveButton.left + 17f, 56f, 13f, white, true)

            rounded(canvas, closeButton, panel, 12f)
            text(canvas, "X", closeButton.left + 22f, 56f, 18f, white, true)

            rounded(canvas, toolsPanel, dark, 16f)
            text(canvas, "TOOLS", 37f, 130f, 12f, muted, true)

            val tools = listOf("TOUCH", "HOLD", "JOYSTICK", "CAMERA", "KEY")

            tools.forEachIndexed { index, tool ->
                val top = 150f + index * 65f
                val rect = RectF(27f, top, 141f, top + 49f)
                rounded(
                    canvas,
                    rect,
                    if (activeTool == tool) blue else panel,
                    11f
                )
                text(canvas, tool, 39f, top + 30f, 11f, white, true)
            }

            controls.forEachIndexed { index, control ->
                val cx = control.x * w
                val cy = control.y * h
                val rect = RectF(cx - 37f, cy - 25f, cx + 37f, cy + 25f)

                rounded(
                    canvas,
                    rect,
                    if (index == selected) blue else dark,
                    13f
                )

                paint.color = if (index == selected) white else blue
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2f
                canvas.drawRoundRect(rect, 13f, 13f, paint)
                paint.style = Paint.Style.FILL

                text(
                    canvas,
                    control.label,
                    rect.left + 9f,
                    rect.centerY() + 5f,
                    12f,
                    white,
                    true
                )
            }

            rounded(canvas, propertyPanel, dark, 15f)
            text(canvas, "CONTROL PROPERTIES", propertyPanel.left + 16f,
                propertyPanel.top + 27f, 12f, muted, true)

            if (selected >= 0 && selected < controls.size) {
                val control = controls[selected]
                text(
                    canvas,
                    "TYPE: ${control.type}",
                    propertyPanel.left + 16f,
                    propertyPanel.top + 52f,
                    12f
                )
                text(
                    canvas,
                    "POSITION: ${(control.x * 100).toInt()}% / ${(control.y * 100).toInt()}%",
                    propertyPanel.left + 16f,
                    propertyPanel.top + 72f,
                    11f,
                    muted
                )

                rounded(canvas, deleteButton, Color.rgb(180, 55, 65), 9f)
                text(canvas, "DELETE SELECTED CONTROL",
                    deleteButton.left + 15f, deleteButton.centerY() + 5f,
                    11f, white, true)
            } else {
                text(
                    canvas,
                    "Select or add a control",
                    propertyPanel.left + 16f,
                    propertyPanel.top + 57f,
                    12f,
                    muted
                )
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val w = width.toFloat()
            val h = height.toFloat()

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.x
                    lastY = event.y
                    dragging = false

                    if (closeButton.contains(event.x, event.y)) {
                        stopSelf()
                        return true
                    }

                    if (saveButton.contains(event.x, event.y)) {
                        saveControls()
                        Toast.makeText(
                            this@MappingOverlayService,
                            "Layout tersimpan",
                            Toast.LENGTH_SHORT
                        ).show()
                        return true
                    }

                    val tools = listOf("TOUCH", "HOLD", "JOYSTICK", "CAMERA", "KEY")
                    tools.forEachIndexed { index, tool ->
                        val top = 150f + index * 65f
                        if (RectF(27f, top, 141f, top + 49f)
                                .contains(event.x, event.y)
                        ) {
                            activeTool = tool
                            invalidate()
                            return true
                        }
                    }

                    if (selected >= 0 && deleteButton.contains(event.x, event.y)) {
                        if (selected < controls.size) {
                            controls.removeAt(selected)
                        }
                        selected = -1
                        invalidate()
                        return true
                    }

                    selected = controls.indexOfLast { control ->
                        val cx = control.x * w
                        val cy = control.y * h
                        RectF(
                            cx - 45f, cy - 35f,
                            cx + 45f, cy + 35f
                        ).contains(event.x, event.y)
                    }

                    if (selected >= 0) {
                        dragging = true
                    } else if (
                        !toolbar.contains(event.x, event.y) &&
                        !toolsPanel.contains(event.x, event.y) &&
                        !propertyPanel.contains(event.x, event.y)
                    ) {
                        val label = when (activeTool) {
                            "JOYSTICK" -> "WASD"
                            "CAMERA" -> "CAM"
                            "HOLD" -> "HOLD"
                            "KEY" -> "KEY"
                            else -> "TAP"
                        }

                        controls.add(
                            Control(
                                activeTool,
                                (event.x / w).coerceIn(0.05f, 0.95f),
                                (event.y / h).coerceIn(0.08f, 0.92f),
                                label
                            )
                        )
                        selected = controls.lastIndex
                    }

                    invalidate()
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (dragging && selected in controls.indices) {
                        val control = controls[selected]
                        control.x = (event.x / w).coerceIn(0.05f, 0.95f)
                        control.y = (event.y / h).coerceIn(0.08f, 0.92f)
                        invalidate()
                    }
                    return true
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    return true
                }
            }

            return true
        }

        private fun saveControls() {
            val array = JSONArray()

            controls.forEach { control ->
                array.put(
                    JSONObject().apply {
                        put("type", control.type)
                        put("x", control.x.toDouble())
                        put("y", control.y.toDouble())
                        put("label", control.label)
                    }
                )
            }

            getSharedPreferences("aurora_mapping", MODE_PRIVATE)
                .edit()
                .putString("controls", array.toString())
                .apply()
        }

        private fun loadControls() {
            val saved = getSharedPreferences(
                "aurora_mapping",
                MODE_PRIVATE
            ).getString("controls", null) ?: return

            try {
                val array = JSONArray(saved)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    controls.add(
                        Control(
                            item.getString("type"),
                            item.getDouble("x").toFloat(),
                            item.getDouble("y").toFloat(),
                            item.getString("label")
                        )
                    )
                }
            } catch (_: Exception) {
                controls.clear()
            }
        }
    }
}
