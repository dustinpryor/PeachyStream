package com.peachystream.iptv.data.remote

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.PushbackReader

/**
 * Memory-constant, lenient streaming JSON array-of-objects parser built specifically for
 * large Xtream Codes API responses (10k–150k+ streams, 50–150 MB JSON payloads).
 *
 * - Uses ~16 KB RAM regardless of payload size (never loads the JSON body into a String or DOM).
 * - Handles UTF-8 BOMs, whitespace, empty `{}` objects instead of `[]`, mixed value types
 *   (strings, numbers, booleans, nulls), and safely skips nested arrays/objects without allocating them.
 */
object StreamingJsonArrayParser {

    fun parseObjectArray(
        inputStream: InputStream,
        onObject: (Map<String, String>) -> Unit
    ) {
        val reader = PushbackReader(BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 16 * 1024), 4)
        skipWhitespaceAndBom(reader)
        val first = reader.read()
        if (first == -1) return

        val fields = HashMap<String, String>(24)
        when (first) {
            '['.code -> parseArrayBody(reader, fields, onObject)
            '{'.code -> parseAssociativeObjectBody(reader, fields, onObject)
            else -> return
        }
    }

    /**
     * Streams a top-level JSON object and extracts ONLY the flat fields of a named nested object
     * (e.g. `"user_info"` in Xtream `player_api.php`), stopping immediately once found so huge
     * responses (such as panels that dump `available_channels` or megabytes of extra keys) use
     * ~16 KB RAM and can never cause OutOfMemoryError.
     *
     * Returns `null` if the payload is not a JSON object or does not contain [targetKey].
     */
    fun extractNamedFlatObject(
        inputStream: InputStream,
        targetKey: String
    ): Map<String, String>? {
        val reader = PushbackReader(BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 16 * 1024), 4)
        skipWhitespaceAndBom(reader)
        val first = reader.read()
        if (first != '{'.code) return null

        while (true) {
            skipWhitespace(reader)
            val ch = reader.read()
            if (ch == -1 || ch == '}'.code) return null
            if (ch == ','.code) continue
            if (ch != '"'.code) return null

            val key = readString(reader)
            skipWhitespace(reader)
            val colon = reader.read()
            if (colon != ':'.code) return null
            skipWhitespace(reader)
            val valStart = reader.read()
            if (valStart == -1) return null

            if (key == targetKey && valStart == '{'.code) {
                val out = HashMap<String, String>(24)
                readFlatObject(reader, out)
                return out
            } else {
                when (valStart) {
                    '"'.code -> skipString(reader)
                    '{'.code -> skipComposite(reader, '{'.code, '}'.code)
                    '['.code -> skipComposite(reader, '['.code, ']'.code)
                    else -> {
                        reader.unread(valStart)
                        readPrimitiveToken(reader)
                    }
                }
            }
        }
    }

    private fun parseArrayBody(
        reader: PushbackReader,
        fields: HashMap<String, String>,
        onObject: (Map<String, String>) -> Unit
    ) {
        while (true) {
            skipWhitespace(reader)
            val ch = reader.read()
            if (ch == -1 || ch == ']'.code) break
            if (ch == ','.code) continue
            if (ch == '{'.code) {
                fields.clear()
                readFlatObject(reader, fields)
                onObject(fields)
            } else {
                // Unexpected token in array; skip it safely
                reader.unread(ch)
                skipValue(reader)
            }
        }
    }

    /**
     * Handles PHP json_encode() associative objects such as:
     * - `{}` (empty -> 0 items)
     * - `{"0": {"series_id": 1, ...}, "2": {"series_id": 3, ...}}` (non-sequential PHP keys)
     * - `{"series": [{"series_id": 1, ...}]}` (wrapped array)
     * - `{"error": "..."}` (scalar values skipped -> 0 items)
     */
    private fun parseAssociativeObjectBody(
        reader: PushbackReader,
        fields: HashMap<String, String>,
        onObject: (Map<String, String>) -> Unit
    ) {
        while (true) {
            skipWhitespace(reader)
            val ch = reader.read()
            if (ch == -1 || ch == '}'.code) break
            if (ch == ','.code) continue
            if (ch != '"'.code) {
                skipUntilObjectEnd(reader)
                break
            }
            readString(reader) // outer key (e.g. "0", "123", "series")
            skipWhitespace(reader)
            val colon = reader.read()
            if (colon != ':'.code) {
                skipUntilObjectEnd(reader)
                break
            }
            skipWhitespace(reader)
            val valStart = reader.read()
            if (valStart == -1) break
            when (valStart) {
                '{'.code -> {
                    fields.clear()
                    readFlatObject(reader, fields)
                    if (fields.isNotEmpty()) {
                        onObject(fields)
                    }
                }
                '['.code -> parseArrayBody(reader, fields, onObject)
                else -> {
                    reader.unread(valStart)
                    skipValue(reader)
                }
            }
        }
    }

    private fun readFlatObject(reader: PushbackReader, out: MutableMap<String, String>) {
        while (true) {
            skipWhitespace(reader)
            val ch = reader.read()
            if (ch == -1 || ch == '}'.code) return
            if (ch == ','.code) continue
            if (ch != '"'.code) {
                // Malformed key; bail to end of object
                skipUntilObjectEnd(reader)
                return
            }
            val key = readString(reader)
            skipWhitespace(reader)
            val colon = reader.read()
            if (colon != ':'.code) {
                skipUntilObjectEnd(reader)
                return
            }
            skipWhitespace(reader)
            val next = reader.read()
            if (next == -1) return
            when (next) {
                '"'.code -> out[key] = readString(reader)
                '{'.code -> skipComposite(reader, '{'.code, '}'.code)
                '['.code -> {
                    val firstScalar = readFirstArrayScalarAndSkipRest(reader)
                    if (!firstScalar.isNullOrBlank()) {
                        out["${key}_first"] = firstScalar
                    }
                }
                else -> {
                    reader.unread(next)
                    val token = readPrimitiveToken(reader)
                    if (!token.equals("null", ignoreCase = true) && token.isNotEmpty()) {
                        out[key] = token
                    }
                }
            }
        }
    }

    /**
     * Reads the first scalar element of a JSON array (e.g. `"category_ids": [52, 99]` -> `"52"`)
     * and skips the rest of the array without allocating collections.
     */
    private fun readFirstArrayScalarAndSkipRest(reader: PushbackReader): String? {
        skipWhitespace(reader)
        val first = reader.read()
        if (first == -1 || first == ']'.code) return null

        val result: String? = when (first) {
            '"'.code -> readString(reader)
            '{'.code -> {
                skipComposite(reader, '{'.code, '}'.code)
                null
            }
            '['.code -> {
                skipComposite(reader, '['.code, ']'.code)
                null
            }
            else -> {
                reader.unread(first)
                val token = readPrimitiveToken(reader)
                if (token.equals("null", ignoreCase = true) || token.isEmpty()) null else token
            }
        }

        // Skip remaining items until matching closing ']'
        skipComposite(reader, '['.code, ']'.code)
        return result
    }

    private fun skipValue(reader: PushbackReader) {
        skipWhitespace(reader)
        val ch = reader.read()
        if (ch == -1) return
        when (ch) {
            '"'.code -> skipString(reader)
            '{'.code -> skipComposite(reader, '{'.code, '}'.code)
            '['.code -> skipComposite(reader, '['.code, ']'.code)
            else -> {
                reader.unread(ch)
                readPrimitiveToken(reader)
            }
        }
    }

    private fun skipComposite(reader: PushbackReader, openChar: Int, closeChar: Int) {
        var depth = 1
        while (depth > 0) {
            val ch = reader.read()
            if (ch == -1) return
            when (ch) {
                '"'.code -> skipString(reader)
                openChar -> depth++
                closeChar -> depth--
            }
        }
    }

    private fun skipUntilObjectEnd(reader: PushbackReader) {
        skipComposite(reader, '{'.code, '}'.code)
    }

    private const val MAX_STRING_FIELD_CHARS = 64 * 1024

    private fun readString(reader: PushbackReader): String {
        val sb = StringBuilder(32)
        while (true) {
            val ch = reader.read()
            if (ch == -1 || ch == '"'.code) break
            if (ch == '\\'.code) {
                val esc = reader.read()
                if (esc == -1) break
                val decoded: Char? = when (esc) {
                    '"'.code -> '"'
                    '\\'.code -> '\\'
                    '/'.code -> '/'
                    'b'.code -> '\b'
                    'f'.code -> '\u000C'
                    'n'.code -> '\n'
                    'r'.code -> '\r'
                    't'.code -> '\t'
                    'u'.code -> {
                        val hex = CharArray(4)
                        var ok = true
                        for (i in 0 until 4) {
                            val h = reader.read()
                            if (h == -1) {
                                ok = false
                                break
                            }
                            hex[i] = h.toChar()
                        }
                        if (ok) {
                            String(hex).toIntOrNull(16)?.toChar()
                        } else {
                            null
                        }
                    }
                    else -> esc.toChar()
                }
                if (decoded != null && sb.length < MAX_STRING_FIELD_CHARS) {
                    sb.append(decoded)
                }
            } else if (sb.length < MAX_STRING_FIELD_CHARS) {
                sb.append(ch.toChar())
            }
        }
        return sb.toString()
    }

    private fun skipString(reader: PushbackReader) {
        while (true) {
            val ch = reader.read()
            if (ch == -1 || ch == '"'.code) break
            if (ch == '\\'.code) {
                if (reader.read() == -1) break
            }
        }
    }

    private fun readPrimitiveToken(reader: PushbackReader): String {
        val sb = StringBuilder(16)
        while (true) {
            val ch = reader.read()
            if (ch == -1) break
            if (ch == ','.code || ch == '}'.code || ch == ']'.code || ch <= ' '.code) {
                reader.unread(ch)
                break
            }
            sb.append(ch.toChar())
        }
        return sb.toString()
    }

    private fun skipWhitespaceAndBom(reader: PushbackReader) {
        while (true) {
            val ch = reader.read()
            if (ch == -1) return
            if (ch == 0xFEFF || ch <= ' '.code) continue
            reader.unread(ch)
            return
        }
    }

    private fun skipWhitespace(reader: PushbackReader) {
        while (true) {
            val ch = reader.read()
            if (ch == -1) return
            if (ch > ' '.code) {
                reader.unread(ch)
                return
            }
        }
    }
}
