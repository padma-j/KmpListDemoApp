package com.padma.kmplistdemoapp

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
