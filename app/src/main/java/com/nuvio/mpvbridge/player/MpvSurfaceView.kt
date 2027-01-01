package com.nuvio.mpvbridge.player

import android.content.Context
import android.view.SurfaceHolder
import android.view.SurfaceView

class MpvSurfaceView(context: Context, private val controller: MpvController) : SurfaceView(context), SurfaceHolder.Callback {

    init {
        holder.addCallback(this)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        controller.onSurfaceCreated(holder.surface, width, height)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        controller.onSurfaceChanged(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        controller.onSurfaceDestroyed()
    }
}
