package com.bookvoice.documentreader

import android.content.Context

object AppContext {
    lateinit var context: Context
    val isInitialized: Boolean get() = ::context.isInitialized
}