package com.halstar.practice

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class ShuatiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
    }
}
