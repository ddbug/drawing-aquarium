package com.inkreef.aquarium

import java.io.File
import android.graphics.BitmapFactory
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Check both launcher paths. PICO OS prefers the layered resources to android:icon. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconTest {
    private val main = File("src/main")
    private val res = main.resolve("res")
    private fun png(name: String, side: Int = 1024): IntArray {
        val bitmap = requireNotNull(BitmapFactory.decodeFile(res.resolve("$name.png").path)) { name }
        assertEquals(side, bitmap.width)
        assertEquals(side, bitmap.height)
        return IntArray(side * side).also {
            bitmap.getPixels(it, 0, side, 0, 0, side, side)
            bitmap.recycle()
        }
    }
    private fun xml(path: String) =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(main.resolve(path))
    private val layerNames = listOf("icon_3d_layer_1", "icon_3d_layer_0")
    private val sdfNames = listOf("icon_3d_sdf_1", "icon_3d_sdf_0")

    @Test fun manifestAndDepthListsUseTheSameFrontToBackOrder() {
        val manifest = xml("AndroidManifest.xml")
        val app = manifest.getElementsByTagName("application").item(0) as Element
        for (key in listOf("android:icon", "android:roundIcon")) {
            assertEquals("@mipmap/ic_spatial_launcher", app.getAttribute(key))
        }
        val meta = app.getElementsByTagName("meta-data")
        val refs = (0 until meta.length).associate {
            val tag = meta.item(it) as Element
            tag.getAttribute("android:name") to tag.getAttribute("android:resource")
        }
        val arrays = xml("res/values/drawables_3d.xml").getElementsByTagName("array")
        val lists = (0 until arrays.length).associate {
            val a = arrays.item(it) as Element
            val items = a.getElementsByTagName("item")
            "@array/" + a.getAttribute("name") to
                (0 until items.length).map { i -> items.item(i).textContent.trim() }
        }
        assertEquals(layerNames.map { "@drawable/$it" }, lists[refs.getValue("icon.3d.list")])
        assertEquals(sdfNames.map { "@drawable/$it" }, lists[refs.getValue("icon.sdf.list")])
    }

    @Test fun spatialLayersReproduceTheStoreArtInsideTheCircularMask() {
        val shop = png("drawable/ic_launcher_foreground")
        val (front, base) = layerNames.map { png("drawable/$it") }
        val (frontSdf, baseSdf) = sdfNames.map { png("drawable/$it") }

        var foregroundArea = 0
        var mismatches = 0
        var invalidAlpha = 0
        var badContour = 0
        for (y in 0 until 1024) for (x in 0 until 1024) {
            val dx = 2 * x + 1 - 1024
            val dy = 2 * y + 1 - 1024
            val inside = dx * dx + dy * dy <= 1024 * 1024
            val f = front[1024 * y + x]
            val b = base[1024 * y + x]
            val fa = f ushr 24
            val ba = b ushr 24
            if (fa == 255) foregroundArea++
            if ((fa != 0 && fa != 255) || ba != (if (inside) 255 else 0) || fa > ba) invalidAlpha++
            if (inside && (if (fa == 255) f else b) != shop[1024 * y + x]) mismatches++
            if ((frontSdf[1024 * y + x] ushr 24 > 0) != (fa > 0) ||
                (baseSdf[1024 * y + x] ushr 24 > 0) != (ba > 0)) badContour++
        }
        assertTrue("Foreground must be a distinct layer", foregroundArea in 1..823591)
        assertEquals("Non-binary or out-of-mask pixels", 0, invalidAlpha)
        assertEquals("Spatial icon differs from the store art", 0, mismatches)
        assertEquals("SDF and layer alpha differ", 0, badContour)
    }

    @Test fun flatLauncherMatchesTheSameArtwork() {
        val shop = png("drawable/ic_launcher_foreground")
        val launcher = png("mipmap-xxxhdpi/ic_spatial_launcher", 192)
        var sum = 0L
        for (y in 0 until 192) for (x in 0 until 192) {
            val ref = shop[((2 * y + 1) * 1024 / 384) * 1024 + (2 * x + 1) * 1024 / 384]
            val pixel = launcher[192 * y + x]
            for (bit in 0..16 step 8) {
                sum += kotlin.math.abs(((ref ushr bit) and 255) - ((pixel ushr bit) and 255))
            }
        }
        assertTrue("The fallback icon and the spatial artwork diverged", sum / (192.0 * 192 * 3) < 15)
    }
}
