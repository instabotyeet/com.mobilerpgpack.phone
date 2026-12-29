package com.mobilerpgpack.phone.launcher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Makes PBR maps and their GLDEFS entries for the images inside zip / pk3 files. The maps are guessed
 * from the colours and the file name, one image at a time, so the number of images has no limit.
 */
internal object PbrGenerator {

    data class Options(val relief: Float = 1f, val displacement: Boolean = true)

    /** [reused]: maps taken from the pack itself instead of being made. */
    data class Result(val file: File?, val made: Int, val skipped: Int, val failed: Int, val reused: Int = 0)

    private const val SUFFIX = "_pbr.pk3"
    private const val MAX_SIDE = 512
    private val images = setOf("png", "jpg", "jpeg")
    // not textures ("hires" is: HD packs keep their replacements there)
    private val otherFolders = setOf("materials", "sprites", "graphics", "brightmaps", "models", "skins", "shaders")

    // maps a pack already has, told by the end of the file name or by the folder
    private val mapNames = mapOf(
        "n" to "n", "nm" to "n", "nrm" to "n", "norm" to "n", "normal" to "n", "normals" to "n", "normalmap" to "n", "normalmaps" to "n",
        "m" to "m", "metal" to "m", "metallic" to "m", "metalness" to "m",
        "r" to "r", "rough" to "r", "roughness" to "r",
        "ao" to "a", "occlusion" to "a",
        "h" to "d", "height" to "d", "heightmap" to "d", "heightmaps" to "d", "disp" to "d", "displacement" to "d",
        "b" to "b", "bright" to "b", "brightmap" to "b", "brightmaps" to "b", "glow" to "b", "emissive" to "b",
        // specular maps are recognised so that they are not taken for textures; PBR has no use for them
        "s" to "s", "spec" to "s", "specular" to "s"
    )
    private val suffix = Regex("""^(.+?)[_-]([A-Za-z]+)$""")

    private class Image(val zip: File, val entry: String)
    private val definition = Regex("""(?im)^\s*material\s+(?:(?:texture|flat|sprite)\s+)?"?([^"\s{]+)"?""")

    private class Kind(val metallic: Float, val roughness: Float, val pattern: Regex)

    // the first that matches the name wins
    private val kinds = listOf(
        Kind(0.1f, 0.12f, Regex("NUKAGE|WATER|BLOOD|LAVA|SLIME|SLUDGE|LIQUID")),
        Kind(0.0f, 0.65f, Regex("WOOD|PANEL|CRATE")),
        Kind(0.0f, 0.88f, Regex("STONE|ROCK|BRICK|BRIK|BRK|MARB|ASH|CEMENT|CONCRETE|DIRT|SAND|GRASS|MUD|SKIN|FLESH")),
        Kind(0.85f, 0.38f, Regex("METAL|STEEL|IRON|CHROME|SHAWN|SUPPORT|SILVER|PIPE|GRATE|VENT|RUST|BRONZE")),
        Kind(0.45f, 0.48f, Regex("TEK|TECH|COMP|DOOR|STARG|STARTAN|STARBR|LITE|LIGHT|SW[12]|BIGDOOR"))
    )
    private val plain = Kind(0.05f, 0.7f, Regex(""))

    private class Source(val zip: File, val entry: String, val name: String, val flat: Boolean)

    fun isGenerated(path: String) = path.endsWith(SUFFIX, ignoreCase = true)

    /** Copies the made pk3, or only its gldefs.txt, to where the user chose. */
    fun export(file: File, gldefsOnly: Boolean, out: java.io.OutputStream) {
        if (!gldefsOnly) file.inputStream().use { it.copyTo(out) }
        else ZipFile(file).use { zip -> zip.getInputStream(zip.getEntry("gldefs.txt")).use { it.copyTo(out) } }
    }

    /** [existing]: files whose GLDEFS already define materials; those textures are left alone. */
    fun generate(
        sources: List<File>,
        existing: List<File>,
        options: Options,
        progress: (done: Int, total: Int, name: String) -> Unit
    ): Result {
        val defined = HashSet<String>()
        (sources + existing).distinct().filterNot { isGenerated(it.name) }.forEach { collectDefined(it, defined) }

        var skipped = 0
        val found = LinkedHashMap<String, Source>()
        val existingMaps = HashMap<String, MutableMap<String, Image>>()
        val entries = ArrayList<Pair<File, String>>()
        sources.filterNot { isGenerated(it.name) }.forEach { file ->
            runCatching {
                ZipFile(file).use { zip ->
                    zip.entries().iterator().asSequence()
                        .filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in images }
                        .forEach { entries += file to it.name }
                }
            }
        }
        fun baseOf(entry: String) = entry.replace('\\', '/').substringAfterLast('/').substringBeforeLast('.')
        val bases = entries.mapTo(HashSet()) { baseOf(it.second).uppercase() }

        entries.forEach entry@{ (file, entry) ->
            val path = entry.replace('\\', '/')
            val folders = path.lowercase().split('/').dropLast(1)
            val base = baseOf(path)

            // a map in a folder of its kind, or named after a texture of the pack: BRICK_n goes with BRICK
            val folderKind = folders.asReversed().firstNotNullOfOrNull { if (it.length > 2) mapNames[it] else null }
            val match = suffix.find(base)
            val suffixKind = match?.let { mapNames[it.groupValues[2].lowercase()] }
                ?.takeIf { match.groupValues[2].length > 5 || match.groupValues[1].uppercase() in bases }
            if (folderKind != null || suffixKind != null) {
                val owner = if (suffixKind != null) match!!.groupValues[1] else base
                existingMaps.getOrPut(owner.uppercase()) { HashMap() }[suffixKind ?: folderKind!!] = Image(file, entry)
                return@entry
            }

            if (folders.any { it in otherFolders }) return@entry
            // HD replacements go by the name of what they replace; long names need their whole path
            val name = if (base.length <= 8 || folders.isEmpty() || "hires" in folders) base.uppercase() else path
            if (name.uppercase() in defined) skipped++
            else found[name.uppercase()] = Source(file, entry, name, "flats" in folders)
        }
        if (found.isEmpty()) return Result(null, 0, skipped, 0)

        val folder = File(LauncherFiles.directory, "mods").apply { mkdirs() }
        val target = File(folder, sources.first().nameWithoutExtension + SUFFIX)
        val temp = File(folder, target.name + ".tmp")
        val gldefs = StringBuilder()
        var made = 0
        var failed = 0
        var reused = 0

        ZipOutputStream(temp.outputStream().buffered()).use { out ->
            fun put(name: String, bytes: ByteArray) {
                out.putNextEntry(ZipEntry(name))
                out.write(bytes)
                out.closeEntry()
            }
            put("shaders/lfx_parallax.fp", SHADER.toByteArray())

            val open = HashMap<File, ZipFile>()
            fun read(file: File, entry: String): ByteArray {
                val zip = open.getOrPut(file) { ZipFile(file) }
                return zip.getInputStream(zip.getEntry(entry)).use { it.readBytes() }
            }
            try {
                found.values.forEach { source ->
                    progress(made + failed, found.size, source.name)
                    var taken = 0
                    val ok = runCatching {
                        val maps = makeMaps(read(source.zip, source.entry), source.name, options) ?: error("not an image")
                        val own = existingMaps[baseOf(source.entry).uppercase()].orEmpty()
                            .filterKeys { it != "s" && (it != "d" || options.displacement) }
                        val id = "m" + (made + failed)
                        val files = LinkedHashMap<String, String>()
                        (maps.keys + own.keys).forEach { map ->
                            val image = own[map]
                            val bytes = if (image != null) read(image.zip, image.entry) else maps.getValue(map)
                            val ext = image?.entry?.substringAfterLast('.')?.lowercase() ?: "png"
                            files[map] = "materials/lfxgen/${id}_$map.$ext"
                            put(files.getValue(map), bytes)
                        }
                        gldefs.append(block(source, files, options))
                        taken = own.size
                    }.isSuccess
                    if (ok) { made++; reused += taken } else failed++
                }
            } finally {
                open.values.forEach { runCatching { it.close() } }
            }
            put("gldefs.txt", gldefs.toString().toByteArray())
        }
        if (made == 0) {
            temp.delete()
            return Result(null, 0, skipped, failed)
        }
        target.delete()
        check(temp.renameTo(target)) { "Cannot write ${target.name}" }
        return Result(target, made, skipped, failed, reused)
    }

    private fun collectDefined(file: File, into: MutableSet<String>) {
        runCatching {
            ZipFile(file).use { zip ->
                zip.entries().iterator().asSequence()
                    .filter { !it.isDirectory && it.size < 4_000_000 }
                    .filter {
                        val name = it.name.substringAfterLast('/').lowercase()
                        name.startsWith("gldefs") || name.startsWith("doomdefs") || name.endsWith(".gl")
                    }
                    .forEach { entry ->
                        val text = zip.getInputStream(entry).use { it.readBytes().decodeToString() }
                        definition.findAll(text).forEach { into += it.groupValues[1].uppercase() }
                    }
            }
        }
    }

    private fun block(source: Source, maps: Map<String, String>, options: Options): String {
        return buildString {
            append("material ${if (source.flat) "flat" else "texture"} \"${source.name}\"\n{\n")
            if (options.displacement) {
                append("\tshader \"shaders/lfx_parallax.fp\"\n")
                append("\ttexture displacement \"${maps["d"]}\"\n")
            }
            append("\tnormal \"${maps["n"]}\"\n")
            append("\tmetallic \"${maps["m"]}\"\n")
            append("\troughness \"${maps["r"]}\"\n")
            append("\tao \"${maps["a"]}\"\n")
            maps["b"]?.let { append("\tbrightmap \"$it\"\n") }
            append("\tglossiness 100\n\tspecularlevel 25\n}\n\n")
        }
    }

    /** n: normal, m: metallic, r: roughness, a: ambient occlusion, d: height, b: brightmap. */
    private fun makeMaps(bytes: ByteArray, name: String, options: Options): Map<String, ByteArray>? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        bitmap.recycle()

        val lum = FloatArray(w * h) {
            val p = pixels[it]
            (0.299f * (p shr 16 and 255) + 0.587f * (p shr 8 and 255) + 0.114f * (p and 255)) / 255f
        }
        // height: the brightness, stretched over the full range
        val smooth = blur(lum, w, h, 1)
        val sorted = smooth.copyOf().also { it.sort() }
        val low = sorted[sorted.size / 50]
        val range = max(sorted[sorted.size - 1 - sorted.size / 50] - low, 0.15f)
        val height = FloatArray(w * h) { ((smooth[it] - low) / range).coerceIn(0f, 1f) }
        val wide = blur(height, w, h, max(2, min(w, h) / 24))

        val upper = name.substringAfterLast('/').uppercase()
        val kind = kinds.firstOrNull { it.pattern.containsMatchIn(upper) } ?: plain

        // textures tile, so the neighbours wrap around
        fun at(x: Int, y: Int) = height[(y + h) % h * w + (x + w) % w]
        val normal = IntArray(w * h)
        val strength = 1.2f * options.relief
        for (y in 0 until h) for (x in 0 until w) {
            val dx = (at(x + 1, y - 1) + 2 * at(x + 1, y) + at(x + 1, y + 1)
                    - at(x - 1, y - 1) - 2 * at(x - 1, y) - at(x - 1, y + 1)) * strength
            val dy = (at(x - 1, y + 1) + 2 * at(x, y + 1) + at(x + 1, y + 1)
                    - at(x - 1, y - 1) - 2 * at(x, y - 1) - at(x + 1, y - 1)) * strength
            val length = sqrt(dx * dx + dy * dy + 1f)
            // the engine flips green: it holds the slope towards the bottom of the image
            normal[y * w + x] = rgb(0.5f - 0.5f * dx / length, 0.5f + 0.5f * dy / length, 0.5f + 0.5f / length)
        }

        val maps = LinkedHashMap<String, ByteArray>()
        maps["n"] = png(normal, w, h)
        maps["m"] = png(IntArray(w * h) { gray(kind.metallic * (0.6f + 0.6f * lum[it])) }, w, h)
        maps["r"] = png(IntArray(w * h) { gray((kind.roughness + (0.5f - lum[it]) * 0.3f).coerceAtLeast(0.08f)) }, w, h)
        maps["a"] = png(IntArray(w * h) {
            gray((1f - max(0f, wide[it] - height[it]) * 1.4f * options.relief).coerceAtLeast(0.35f))
        }, w, h)
        if (options.displacement) maps["d"] = png(IntArray(w * h) { gray(1f - (1f - height[it]) * min(options.relief, 1.5f) / 1.5f) }, w, h)

        // brightmap: strong, bright colours, and the white of lamps where the name says it is one
        val lamp = Regex("LITE|LIGHT|LAMP|COMP|SCREEN").containsMatchIn(upper)
        var lit = 0
        val bright = IntArray(w * h) {
            val p = pixels[it]
            val r = p shr 16 and 255
            val g = p shr 8 and 255
            val b = p and 255
            val top = max(r, max(g, b))
            val glows = top > 190 && (top - min(r, min(g, b)) > top * 0.65f || lamp && lum[it] > 0.72f)
            if (glows) lit++
            if (glows) p or (0xff shl 24) else 0xff shl 24
        }
        if (lit > w * h / 500 && lit < w * h * 2 / 5) maps["b"] = png(bright, w, h)
        return maps
    }

    private fun blur(source: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val across = FloatArray(source.size)
        val result = FloatArray(source.size)
        val size = 2 * radius + 1
        for (y in 0 until h) {
            var sum = 0f
            for (i in -radius..radius) sum += source[y * w + Math.floorMod(i, w)]
            for (x in 0 until w) {
                across[y * w + x] = sum / size
                sum += source[y * w + (x + radius + 1) % w] - source[y * w + Math.floorMod(x - radius, w)]
            }
        }
        for (x in 0 until w) {
            var sum = 0f
            for (i in -radius..radius) sum += across[Math.floorMod(i, h) * w + x]
            for (y in 0 until h) {
                result[y * w + x] = sum / size
                sum += across[(y + radius + 1) % h * w + x] - across[Math.floorMod(y - radius, h) * w + x]
            }
        }
        return result
    }

    private fun rgb(r: Float, g: Float, b: Float): Int {
        fun byte(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        return (0xff shl 24) or (byte(r) shl 16) or (byte(g) shl 8) or byte(b)
    }

    private fun gray(v: Float) = rgb(v, v, v)

    private fun png(pixels: IntArray, w: Int, h: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    // parallax occlusion mapping: a short linear search and one interpolation, a dozen samples a pixel
    private val SHADER = """
mat3 GetTBN()
{
	vec3 n = normalize(vWorldNormal.xyz);
	vec3 dp1 = dFdx(pixelpos.xyz), dp2 = dFdy(pixelpos.xyz);
	vec2 duv1 = dFdx(vTexCoord.st), duv2 = dFdy(vTexCoord.st);
	vec3 dp2perp = cross(n, dp2), dp1perp = cross(dp1, n);
	vec3 t = dp2perp * duv1.x + dp1perp * duv2.x;
	vec3 b = dp2perp * duv1.y + dp1perp * duv2.y;
	float invmax = inversesqrt(max(dot(t, t), dot(b, b)));
	return mat3(t * invmax, b * invmax, n);
}

vec2 ParallaxCoords(mat3 tbn)
{
	vec3 view = normalize(uCameraPos.xyz - pixelpos.xyz);
	vec3 V = normalize(vec3(dot(view, tbn[0]), dot(view, tbn[1]), dot(view, tbn[2])));
	const int layers = 10;
	vec2 step = V.xy / max(abs(V.z), 0.35) * 0.04 / float(layers);
	vec2 uv = vTexCoord.st;
	float depth = 0.0;
	float here = 1.0 - textureLod(displacement, uv, 0.0).r;
	float before = here;
	for (int i = 0; i < layers && depth < here; i++)
	{
		before = here - depth;
		uv -= step;
		depth += 1.0 / float(layers);
		here = 1.0 - textureLod(displacement, uv, 0.0).r;
	}
	float after = here - depth;
	float weight = before - after > 0.0001 ? clamp(before / (before - after), 0.0, 1.0) : 1.0;
	return uv + step * (1.0 - weight);
}

Material ProcessMaterial()
{
	mat3 tbn = GetTBN();
	vec2 uv = ParallaxCoords(tbn);

	Material material;
	material.Base = getTexel(uv);
	material.Normal = normalize(vWorldNormal.xyz);
#if defined(NORMALMAP)
	vec3 map = texture(normaltexture, uv).xyz * 255.0 / 127.0 - 128.0 / 127.0;
	map.xy *= vec2(0.5, -0.5);
	material.Normal = normalize(tbn * map);
#endif
#if defined(SPECULAR)
	material.Specular = texture(speculartexture, uv).rgb;
	material.Glossiness = uSpecularMaterial.x;
	material.SpecularLevel = uSpecularMaterial.y;
#endif
#if defined(PBR)
	material.Metallic = texture(metallictexture, uv).r;
	material.Roughness = texture(roughnesstexture, uv).r;
	material.AO = texture(aotexture, uv).r;
#endif
#if defined(BRIGHTMAP)
	material.Bright = texture(brighttexture, uv);
#endif
	return material;
}
"""
}
