package com.mobilerpgpack.phone.launcher

/** Reads the crashed thread's call stack from Android's native crash record (tombstone.proto). */
internal object Tombstone {
    private class Field(val number: Int, val value: Long, val bytes: ByteArray?)

    /** The protobuf fields of one message. */
    private fun fields(data: ByteArray): List<Field> {
        var position = 0
        fun varint(): Long {
            var result = 0L
            var shift = 0
            while (true) {
                val byte = data[position++].toInt()
                result = result or ((byte and 0x7f).toLong() shl shift)
                if (byte and 0x80 == 0) return result
                shift += 7
            }
        }

        val result = ArrayList<Field>()
        while (position < data.size) {
            val key = varint()
            val number = (key shr 3).toInt()
            when ((key and 7).toInt()) {
                0 -> result += Field(number, varint(), null)
                1 -> position += 8
                2 -> {
                    val length = varint().toInt()
                    result += Field(number, 0, data.copyOfRange(position, position + length))
                    position += length
                }
                5 -> position += 4
                else -> return result
            }
        }
        return result
    }

    fun backtrace(data: ByteArray): String? {
        val root = fields(data)
        val crashedThread = root.firstOrNull { it.number == 6 }?.value
        // threads: map<thread id, Thread>
        val entry = root.filter { it.number == 16 }
            .map { fields(it.bytes!!) }
            .firstOrNull { pair -> pair.any { it.number == 1 && it.value == crashedThread } } ?: return null
        val thread = entry.firstOrNull { it.number == 2 }?.bytes ?: return null
        val frames = fields(thread).filter { it.number == 4 }.take(30).mapIndexed { index, frame ->
            val values = fields(frame.bytes!!)
            fun text(number: Int) = values.firstOrNull { it.number == number }?.bytes?.let { String(it) }.orEmpty()
            val address = values.firstOrNull { it.number == 1 }?.value ?: 0L
            "#$index ${text(6).substringAfterLast('/')} +0x${address.toString(16)} ${text(4)}"
        }
        return frames.joinToString("\n").ifEmpty { null }
    }
}
