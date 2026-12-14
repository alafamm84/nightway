package com.example.game.render

import android.content.Context
import android.opengl.GLSurfaceView

class NightwayGLSurfaceView(
    context: Context,
    renderer: NightwayRenderer,
) : GLSurfaceView(context) {

    init {
        setEGLContextClientVersion(3)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}
