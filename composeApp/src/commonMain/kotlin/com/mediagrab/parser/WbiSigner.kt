package com.mediagrab.parser

/**
 * Pure Kotlin WBI signing utility (RFC 1321 MD5 + Bilibili mixinKeyEncTab).
 */
object WbiSigner {
    private val mixinKeyEncTab = intArrayOf(
        46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35, 27, 43, 5, 49,
        33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13, 37, 48, 7, 16, 24, 55, 40, 61,
        26, 17, 0, 1, 60, 51, 30, 4, 22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36,
        20, 34, 44, 52
    )

    fun extractKeyFromUrl(url: String): String =
        url.substringAfterLast('/').substringBefore('.')

    fun getMixinKey(imgKey: String, subKey: String): String {
        val raw = imgKey + subKey
        val sb = StringBuilder(32)
        for (idx in mixinKeyEncTab) {
            if (idx < raw.length) {
                sb.append(raw[idx])
                if (sb.length == 32) break
            }
        }
        return sb.toString()
    }

    fun signParams(
        params: Map<String, String>,
        imgKey: String,
        subKey: String,
        wtsSeconds: Long
    ): Map<String, String> {
        val mixinKey = getMixinKey(imgKey, subKey)
        val filtered = params.toMutableMap().apply {
            put("wts", wtsSeconds.toString())
        }.mapValues { (_, v) ->
            v.filter { ch -> ch !in "!'()*" }
        }

        val sortedEntries = filtered.entries.sortedBy { it.key }
        val query = sortedEntries.joinToString("&") { (k, v) ->
            "${percentEncode(k)}=${percentEncode(v)}"
        }
        val wRid = md5Hex(query + mixinKey)

        val result = linkedMapOf<String, String>()
        sortedEntries.forEach { (k, v) -> result[k] = v }
        result["w_rid"] = wRid
        return result
    }

    private fun percentEncode(value: String): String {
        val bytes = value.encodeToByteArray()
        val sb = StringBuilder(bytes.size)
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            val unreserved = (c in 'A'.code..'Z'.code) ||
                (c in 'a'.code..'z'.code) ||
                (c in '0'.code..'9'.code) ||
                c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code
            if (unreserved) {
                sb.append(c.toChar())
            } else {
                sb.append('%')
                sb.append("0123456789ABCDEF"[c ushr 4])
                sb.append("0123456789ABCDEF"[c and 0x0F])
            }
        }
        return sb.toString()
    }

    fun md5Hex(input: String): String {
        val message = input.encodeToByteArray()
        val msgLenBytes = message.size
        val numBlocks = ((msgLenBytes + 8) ushr 6) + 1
        val totalLen = numBlocks shl 6
        val padded = ByteArray(totalLen)
        message.copyInto(padded)
        padded[msgLenBytes] = 0x80.toByte()

        val bitLen = msgLenBytes.toLong() * 8L
        for (i in 0 until 8) {
            padded[totalLen - 8 + i] = ((bitLen ushr (8 * i)) and 0xFFL).toByte()
        }

        var a = 0x67452301
        var b = 0xEFCDAB89.toInt()
        var c = 0x98BADCFE.toInt()
        var d = 0x10325476

        val shifts = intArrayOf(
            7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
            5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
            4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
            6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21
        )
        val tableT = IntArray(64) { i ->
            ((1L shl 32) * kotlin.math.abs(kotlin.math.sin((i + 1).toDouble()))).toLong().toInt()
        }

        val block = IntArray(16)
        for (i in 0 until numBlocks) {
            val offset = i shl 6
            for (j in 0 until 16) {
                val idx = offset + (j shl 2)
                block[j] = (padded[idx].toInt() and 0xFF) or
                    ((padded[idx + 1].toInt() and 0xFF) shl 8) or
                    ((padded[idx + 2].toInt() and 0xFF) shl 16) or
                    ((padded[idx + 3].toInt() and 0xFF) shl 24)
            }

            val origA = a
            val origB = b
            val origC = c
            val origD = d

            for (j in 0 until 64) {
                val div16 = j ushr 4
                val f: Int
                val bufferIndex: Int
                when (div16) {
                    0 -> {
                        f = (b and c) or (b.inv() and d)
                        bufferIndex = j
                    }
                    1 -> {
                        f = (b and d) or (c and d.inv())
                        bufferIndex = (j * 5 + 1) and 0x0F
                    }
                    2 -> {
                        f = b xor c xor d
                        bufferIndex = (j * 3 + 5) and 0x0F
                    }
                    else -> {
                        f = c xor (b or d.inv())
                        bufferIndex = (j * 7) and 0x0F
                    }
                }
                val temp = b + Integer.rotateLeft(a + f + block[bufferIndex] + tableT[j], shifts[j])
                a = d
                d = c
                c = b
                b = temp
            }

            a += origA
            b += origB
            c += origC
            d += origD
        }

        val digest = ByteArray(16)
        val words = intArrayOf(a, b, c, d)
        for (i in 0 until 4) {
            var n = words[i]
            for (j in 0 until 4) {
                digest[(i shl 2) + j] = (n and 0xFF).toByte()
                n = n ushr 8
            }
        }
        return digest.joinToString("") { byte ->
            val v = byte.toInt() and 0xFF
            "${"0123456789abcdef"[v ushr 4]}${"0123456789abcdef"[v and 0x0F]}"
        }
    }
}
