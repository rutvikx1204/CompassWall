package com.example.compasswall

import android.content.Context
import android.graphics.*
import android.hardware.*
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import kotlin.math.*

class CompassWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = CompassEngine()

    inner class CompassEngine : Engine(), SensorEventListener {
        private val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        private val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var target = 0f
        private var shown = 0f

        private val bg = Paint().apply { color = Color.parseColor("#0B0F14") }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A3441"); style = Paint.Style.STROKE; strokeWidth = 6f
        }
        private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8FA3B8"); strokeWidth = 3f
        }
        private val tickBig = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; strokeWidth = 6f
        }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
        }
        private val north = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF3B30"); textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
        }
        private val needle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF3B30"); style = Paint.Style.FILL
        }
        private val runner = object : Runnable {
            override fun run() { draw(); if (visible) handler.postDelayed(this, 16) }
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            if (v) {
                sm.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME)
                handler.post(runner)
            } else {
                sm.unregisterListener(this)
                handler.removeCallbacks(runner)
            }
        }

        override fun onSurfaceDestroyed(h: SurfaceHolder) {
            visible = false
            sm.unregisterListener(this)
            handler.removeCallbacks(runner)
            super.onSurfaceDestroyed(h)
        }

        override fun onSensorChanged(e: SensorEvent) {
            val r = FloatArray(9); val r2 = FloatArray(9); val o = FloatArray(3)
            SensorManager.getRotationMatrixFromVector(r, e.values)
            SensorManager.remapCoordinateSystem(r, SensorManager.AXIS_X, SensorManager.AXIS_Z, r2)
            SensorManager.getOrientation(r2, o)
            target = (Math.toDegrees(o[0].toDouble()).toFloat() + 360f) % 360f
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) {}

        private fun draw() {
            val holder = surfaceHolder
            val c = holder.lockCanvas() ?: return
            try {
                var d = target - shown
                while (d > 180) d -= 360
                while (d < -180) d += 360
                shown = (shown + d * 0.15f + 360f) % 360f

                val w = c.width.toFloat(); val h = c.height.toFloat()
                c.drawRect(0f, 0f, w, h, bg)
                val cx = w / 2f; val cy = h * 0.45f
                val R = min(w, h) * 0.38f

                c.drawCircle(cx, cy, R, ring)

                c.save()
                c.rotate(-shown, cx, cy)
                for (deg in 0 until 360 step 10) {
                    val big = deg % 90 == 0
                    c.save(); c.rotate(deg.toFloat(), cx, cy)
                    c.drawLine(cx, cy - R, cx, cy - R + if (big) 50f else if (deg % 30 == 0) 35f else 20f,
                        if (big) tickBig else tick)
                    c.restore()
                }
                txt.textSize = R * 0.2f; north.textSize = R * 0.2f
                val labels = listOf("N" to 0, "E" to 90, "S" to 180, "W" to 270)
                for ((l, deg) in labels) {
                    c.save(); c.rotate(deg.toFloat(), cx, cy)
                    c.drawText(l, cx, cy - R + R * 0.38f, if (deg == 0) north else txt)
                    c.restore()
                }
                c.restore()

                val p = Path().apply {
                    moveTo(cx, cy - R - 30f); lineTo(cx - 18f, cy - R + 10f); lineTo(cx + 18f, cy - R + 10f); close()
                }
                c.drawPath(p, needle)

                val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
                val dir = dirs[((shown + 22.5f) / 45f).toInt() % 8]
                txt.textSize = R * 0.45f
                c.drawText("${shown.roundToInt() % 360}°", cx, cy + R * 0.15f, txt)
                txt.textSize = R * 0.22f
                c.drawText(dir, cx, cy + R * 0.45f, txt)
            } finally {
                holder.unlockCanvasAndPost(c)
            }
        }
    }
}
