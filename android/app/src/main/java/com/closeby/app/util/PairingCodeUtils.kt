package com.closeby.app.util

import kotlin.random.Random

object PairingCodeUtils {
    fun generateCode(random: Random = Random.Default): String {
        return random.nextInt(100000, 1000000).toString()
    }

    fun normalize(input: String): String {
        return input.filter { it.isDigit() }.take(6)
    }

    fun isValidCode(input: String): Boolean {
        val normalized = input.trim()
        return normalized.length == 6 && normalized.all { it.isDigit() }
    }
}
