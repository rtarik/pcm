package io.github.rtarik.pcm

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform