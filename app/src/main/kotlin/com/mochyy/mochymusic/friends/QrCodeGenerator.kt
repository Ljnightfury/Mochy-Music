package com.mochyy.mochymusic.friends

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code generator (Byte mode, ECC Level L, Versions 1..6).
 * Handles invite codes up to 134 UTF-8 bytes with zero external dependencies.
 */
object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val blocks: Int,
        val alignmentCenters: IntArray,
    )

    // ECC Level L specs for Versions 1..6 (single block up to V5, 2 blocks for V6)
    private val specs = listOf(
        VersionSpec(1, 21, 19, 7, 1, intArrayOf()),
        VersionSpec(2, 25, 34, 10, 1, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, 1, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, 1, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, 1, intArrayOf(6, 30)),
        VersionSpec(6, 41, 136, 18, 2, intArrayOf(6, 34)),
    )

    fun createBitmap(text: String, pixelSize: Int = 512, fg: Int = Color.BLACK, bg: Int = Color.WHITE): Bitmap? {
        val matrix = encode(text) ?: return null
        val n = matrix.size
        val quiet = 4
        val totalModules = n + quiet * 2
        val scale = (pixelSize / totalModules).coerceAtLeast(1)
        val dim = totalModules * scale
        val pixels = IntArray(dim * dim) { bg }

        for (r in 0 until n) {
            for (c in 0 until n) {
                if (!matrix[r][c]) continue
                val startY = (r + quiet) * scale
                val startX = (c + quiet) * scale
                for (dy in 0 until scale) {
                    val rowOffset = (startY + dy) * dim + startX
                    for (dx in 0 until scale) {
                        pixels[rowOffset + dx] = fg
                    }
                }
            }
        }
        return Bitmap.createBitmap(pixels, dim, dim, Bitmap.Config.ARGB_8888)
    }

    fun encode(text: String): Array<BooleanArray>? {
        val data = text.toByteArray(Charsets.UTF_8)
        val spec = specs.firstOrNull { data.size + 2 <= it.dataCodewords } ?: return null

        val codewords = encodeDataCodewords(data, spec)
        val allCodewords = addErrorCorrection(codewords, spec)
        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val reserved = Array(n) { BooleanArray(n) }

        placeFinder(modules, reserved, 0, 0)
        placeFinder(modules, reserved, n - 7, 0)
        placeFinder(modules, reserved, 0, n - 7)
        placeTiming(modules, reserved, n)
        placeAlignment(modules, reserved, spec.alignmentCenters)
        reserveFormat(reserved, n)

        // Dark module
        modules[n - 8][8] = true
        reserved[n - 8][8] = true

        placeDataBits(modules, reserved, allCodewords, n)

        // Apply Mask 0: (row + col) % 2 == 0
        for (r in 0 until n) {
            for (c in 0 until n) {
                if (!reserved[r][c] && ((r + c) % 2 == 0)) {
                    modules[r][c] = !modules[r][c]
                }
            }
        }

        // Format info for ECC Level L (01) + Mask 0 (000) -> BCH masked = 0x77C4
        writeFormatBits(modules, n, 0x77C4)
        return modules
    }

    private fun encodeDataCodewords(data: ByteArray, spec: VersionSpec): IntArray {
        val bits = ArrayList<Int>(spec.dataCodewords * 8)
        fun push(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }
        push(0b0100, 4) // Byte mode
        push(data.size, 8) // Count indicator (8 bits for versions 1..9)
        data.forEach { b -> push(b.toInt() and 0xFF, 8) }

        val maxBits = spec.dataCodewords * 8
        val term = minOf(4, maxBits - bits.size)
        repeat(term) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val out = IntArray(spec.dataCodewords)
        val byteCount = bits.size / 8
        for (i in 0 until byteCount) {
            var v = 0
            for (j in 0 until 8) v = (v shl 1) or bits[i * 8 + j]
            out[i] = v
        }
        val pads = intArrayOf(0xEC, 0x11)
        var p = 0
        for (i in byteCount until spec.dataCodewords) {
            out[i] = pads[p % 2]
            p++
        }
        return out
    }

    private fun addErrorCorrection(data: IntArray, spec: VersionSpec): IntArray {
        val blockLen = spec.dataCodewords / spec.blocks
        val dataBlocks = Array(spec.blocks) { b ->
            data.copyOfRange(b * blockLen, (b + 1) * blockLen)
        }
        val gen = rsGenerator(spec.ecCodewordsPerBlock)
        val ecBlocks = Array(spec.blocks) { b -> rsRemainder(dataBlocks[b], gen) }

        val result = ArrayList<Int>(spec.dataCodewords + spec.blocks * spec.ecCodewordsPerBlock)
        for (i in 0 until blockLen) {
            for (b in 0 until spec.blocks) result.add(dataBlocks[b][i])
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (b in 0 until spec.blocks) result.add(ecBlocks[b][i])
        }
        return result.toIntArray()
    }

    private fun gfMul(a: Int, b: Int): Int {
        var x = a
        var y = b
        var res = 0
        for (i in 0 until 8) {
            if ((y and 1) != 0) res = res xor x
            val hi = x and 0x80
            x = (x shl 1) and 0xFF
            if (hi != 0) x = x xor 0x1D
            y = y ushr 1
        }
        return res
    }

    private fun rsGenerator(degree: Int): IntArray {
        var poly = IntArray(degree)
        poly[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                poly[j] = gfMul(poly[j], root)
                if (j + 1 < degree) poly[j] = poly[j] xor poly[j + 1]
            }
            root = gfMul(root, 2)
        }
        return poly
    }

    private fun rsRemainder(data: IntArray, gen: IntArray): IntArray {
        val rem = IntArray(gen.size)
        for (byte in data) {
            val factor = byte xor rem[0]
            System.arraycopy(rem, 1, rem, 0, rem.size - 1)
            rem[rem.size - 1] = 0
            for (j in gen.indices) {
                rem[j] = rem[j] xor gfMul(gen[j], factor)
            }
        }
        return rem
    }

    private fun placeFinder(m: Array<BooleanArray>, res: Array<BooleanArray>, top: Int, left: Int) {
        val n = m.size
        for (dr in -1..7) {
            for (dc in -1..7) {
                val r = top + dr
                val c = left + dc
                if (r !in 0 until n || c !in 0 until n) continue
                val inSquare = dr in 0..6 && dc in 0..6
                val isBorder = dr == 0 || dr == 6 || dc == 0 || dc == 6
                val isCenter = dr in 2..4 && dc in 2..4
                m[r][c] = inSquare && (isBorder || isCenter)
                res[r][c] = true
            }
        }
    }

    private fun placeTiming(m: Array<BooleanArray>, res: Array<BooleanArray>, n: Int) {
        for (i in 8 until n - 8) {
            val dark = (i % 2 == 0)
            m[6][i] = dark
            res[6][i] = true
            m[i][6] = dark
            res[i][6] = true
        }
    }

    private fun placeAlignment(m: Array<BooleanArray>, res: Array<BooleanArray>, centers: IntArray) {
        for (cy in centers) {
            for (cx in centers) {
                if (res[cy][cx]) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val r = cy + dr
                        val c = cx + dc
                        val maxAbs = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                        m[r][c] = (maxAbs == 0 || maxAbs == 2)
                        res[r][c] = true
                    }
                }
            }
        }
    }

    private fun reserveFormat(res: Array<BooleanArray>, n: Int) {
        for (i in 0..8) {
            if (i != 6) {
                res[8][i] = true
                res[i][8] = true
            }
        }
        for (i in n - 8 until n) {
            res[8][i] = true
            res[i][8] = true
        }
    }

    private fun placeDataBits(m: Array<BooleanArray>, res: Array<BooleanArray>, codewords: IntArray, n: Int) {
        val totalBits = codewords.size * 8
        var bitIdx = 0
        var col = n - 1
        var goingUp = true
        while (col > 0) {
            if (col == 6) col--
            val rows = if (goingUp) (n - 1 downTo 0) else (0 until n)
            for (r in rows) {
                for (dc in 0..1) {
                    val c = col - dc
                    if (res[r][c]) continue
                    val dark = if (bitIdx < totalBits) {
                        ((codewords[bitIdx ushr 3] ushr (7 - (bitIdx and 7))) and 1) == 1
                    } else false
                    m[r][c] = dark
                    bitIdx++
                }
            }
            col -= 2
            goingUp = !goingUp
        }
    }

    private fun writeFormatBits(m: Array<BooleanArray>, n: Int, formatBits: Int) {
        fun bit(i: Int): Boolean = ((formatBits ushr i) and 1) == 1
        // Around top-left finder
        for (i in 0..5) m[i][8] = bit(i)
        m[7][8] = bit(6)
        m[8][8] = bit(7)
        m[8][7] = bit(8)
        for (i in 9..14) m[8][14 - i] = bit(i)

        // Around bottom-left and top-right finders
        for (i in 0..7) m[8][n - 1 - i] = bit(i)
        for (i in 8..14) m[n - 15 + i][8] = bit(i)
    }
}
