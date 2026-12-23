package com.aurora.mousepro

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

class MappingOverlayService : Service() {

    private lateinit var windowManager: WindowManager

    private var editorView: LinearLayout? = null
    private var editorParams: WindowManager.LayoutParams? = null

    private val mappingViews = mutableListOf<TextView>()
    private val mappingParams = mutableMapOf<TextView, WindowManager.LayoutParams>()

    private var selectedView: TextView? = null
    private var selectedType = "TOUCH"
    private var mappingCounter = 0

    private val green = Color.rgb(66, 233, 139)
    private val dark = Color.rgb(15, 28, 21)

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (editorView == null) {
            showEditor()
            loadMappings()
        }
        return START_NOT_STICKY
    }

    private fun createBackground(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.argb(240, 15, 28, 21))
            cornerRadius = 20f
            setStroke(2, green)
        }
    }

    private fun createText(
        value: String,
        size: Float = 14f
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(12, 10, 12, 10)
        }
    }

    private fun createButton(
        value: String,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = value
            setTextColor(Color.WHITE)
            setOnClickListener { action() }
        }
    }

    private fun showEditor() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createBackground()
            setPadding(12, 8, 12, 8)
        }

        val title = createText("AURORA MAPPING EDITOR", 16f)
        title.setTextColor(green)
        panel.addView(title)

        makeDraggable(title)

        val typeTitle = createText("TIPE MAPPING", 12f)
        panel.addView(typeTitle)

        val types = listOf(
            "TOUCH",
            "HOLD",
            "JOYSTICK",
            "CAMERA",
            "KEY",
            "CUSTOM"
        )

        types.chunked(2).forEach { rowTypes ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            rowTypes.forEach { type ->
                val button = createButton(type) {
                    selectedType = type
                    Toast.makeText(
                        this,
                        "Tipe dipilih: $type",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                row.addView(
                    button,
                    LinearLayout.LayoutParams(0, 55, 1f)
                )
            }

            panel.addView(row)
        }

        panel.addView(
            createButton("TAMBAH MAPPING") {
                addMapping()
            }
        )

        panel.addView(
            createButton("HAPUS MAPPING TERPILIH") {
                deleteSelected()
            }
        )

        panel.addView(
            createButton("SIMPAN") {
                saveMappings()
            }
        )

        panel.addView(
            createButton("TUTUP EDITOR") {
                stopSelf()
            }
        )

        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            }

        val params = WindowManager.LayoutParams(
            340,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20
            y = 80
        }

        windowManager.addView(panel, params)

        editorView = panel
        editorParams = params
    }

    private fun makeDraggable(view: View) {
        val params = editorParams ?: return

        view.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(
                v: View,
                event: MotionEvent
            ): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX +
                            (event.rawX - touchX).toInt()
                        params.y = startY +
                            (event.rawY - touchY).toInt()

                        editorView?.let {
                            windowManager.updateViewLayout(it, params)
                        }
                        return true
                    }
                }
                return true
            }
        })
    }

    private fun addMapping() {
        mappingCounter++

        val label = when (selectedType) {
            "JOYSTICK" -> "WASD"
            "CAMERA" -> "CAM"
            "CUSTOM" -> "CUSTOM"
            else -> selectedType
        }

        val mapping = createText(label).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(190, 10, 20, 15))
                cornerRadius = 50f
                setStroke(3, green)
            }

            setOnClickListener {
                selectedView = this
                setTextColor(green)

                Toast.makeText(
                    this@MappingOverlayService,
                    "Mapping dipilih: $label",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 420 + (mappingCounter * 15)
            y = 250 + (mappingCounter * 15)
        }

        makeMappingDraggable(mapping, params)

        windowManager.addView(mapping, params)

        mappingViews.add(mapping)
        mappingParams[mapping] = params
        selectedView = mapping
    }

    private fun makeMappingDraggable(
        view: TextView,
        params: WindowManager.LayoutParams
    ) {
        view.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var moved = false

            override fun onTouch(
                v: View,
                event: MotionEvent
            ): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        moved = false
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()

                        if (kotlin.math.abs(dx) > 5 ||
                            kotlin.math.abs(dy) > 5
                        ) {
                            moved = true
                        }

                        params.x = startX + dx
                        params.y = startY + dy

                        windowManager.updateViewLayout(view, params)
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            selectedView = view
                            view.setTextColor(green)
                        }
                        return true
                    }
                }
                return true
            }
        })
    }

    private fun deleteSelected() {
        val selected = selectedView ?: run {
            Toast.makeText(
                this,
                "Pilih mapping terlebih dahulu",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (selected.isAttachedToWindow) {
            windowManager.removeView(selected)
        }

        mappingViews.remove(selected)
        mappingParams.remove(selected)
        selectedView = null
    }

    private fun saveMappings() {
        val array = JSONArray()

        mappingViews.forEach { view ->
            val params = mappingParams[view] ?: return@forEach

            val item = JSONObject().apply {
                put("label", view.text.toString())
                put("x", params.x)
                put("y", params.y)
            }

            array.put(item)
        }

        getSharedPreferences(
            "aurora_mapping",
            MODE_PRIVATE
        ).edit()
            .putString("mappings", array.toString())
            .apply()

        Toast.makeText(
            this,
            "Mapping berhasil disimpan",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun loadMappings() {
        val saved = getSharedPreferences(
            "aurora_mapping",
            MODE_PRIVATE
        ).getString("mappings", null) ?: return

        try {
            val array = JSONArray(saved)

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                val label = item.getString("label")
                val x = item.getInt("x")
                val y = item.getInt("y")

                createSavedMapping(label, x, y)
            }
        } catch (error: Exception) {
            android.util.Log.e(
                "AuroraMapping",
                "Gagal memuat mapping",
                error
            )
        }
    }

    private fun createSavedMapping(
        label: String,
        x: Int,
        y: Int
    ) {
        val mapping = createText(label).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(190, 10, 20, 15))
                cornerRadius = 50f
                setStroke(3, green)
            }
        }

        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }

        makeMappingDraggable(mapping, params)
        windowManager.addView(mapping, params)

        mappingViews.add(mapping)
        mappingParams[mapping] = params
    }

    override fun onDestroy() {
        mappingViews.forEach { view ->
            if (view.isAttachedToWindow) {
                windowManager.removeView(view)
            }
        }

        mappingViews.clear()
        mappingParams.clear()

        editorView?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }

        editorView = null
        editorParams = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
