package com.dashmap.app.debug

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import com.dashmap.app.aa.PhoneTouch
import com.dashmap.app.video.PhonePreview

/**
 * Debug builds only: Android Auto's whole picture on the phone, to be touched. For what only Google Maps' own menu on the car screen can change
 * (its satellite map), which the dash, with no touch, cannot reach. Needs a projection running ([BenchDashActivity]'s will do).
 */
class TouchMapActivity : Activity() {
    @SuppressLint("ClickableViewAccessibility") // the touches are for Android Auto, not for this view
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val view = SurfaceView(this)
        view.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) = Unit
            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = PhonePreview.show(holder.surface, width, height)
            override fun surfaceDestroyed(holder: SurfaceHolder) = PhonePreview.hide()
        })
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> PhoneTouch.Action.DOWN
                MotionEvent.ACTION_MOVE -> PhoneTouch.Action.MOVE
                MotionEvent.ACTION_UP -> PhoneTouch.Action.UP
                MotionEvent.ACTION_CANCEL -> PhoneTouch.Action.CANCEL
                else -> null
            }?.let { PhonePreview.touch(PhoneTouch(it, event.x, event.y)) }
            true
        }
        setContentView(view)
    }
}
