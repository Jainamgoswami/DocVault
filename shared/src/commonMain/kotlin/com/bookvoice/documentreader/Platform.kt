package com.bookvoice.documentreader

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform