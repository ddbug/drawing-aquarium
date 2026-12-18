package com.inkreef.aquarium

import android.content.Context
import android.graphics.BitmapFactory
import com.inkreef.aquarium.content.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], application=android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FishRoundTripTest {
    @Test fun drawingSurvivesColdReloadAndCanSpawnTwice(){
        val ctx:Context=RuntimeEnvironment.getApplication()
        val store=ReefStore(ctx)
        val points=listOf(-.16f to -.05f,-.09f to -.025f,-.02f to -.075f,.09f to -.055f,.14f to 0f,.09f to .05f,-.03f to .07f,-.09f to .025f,-.16f to .055f,-.16f to -.05f)
        val ink=points.mapIndexed{i,p->Mark(p.first,p.second,0,i==0)} + listOf(Mark(.075f,-.018f,2,true),Mark(.08f,-.018f,2,false))
        FishArt.bake(ink,store.model("gold"),store.preview("gold"))
        val bytes=ByteBuffer.wrap(store.model("gold").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x46546c67,bytes.int);assertEquals(2,bytes.int);assertEquals(bytes.capacity(),bytes.int)
        val len=bytes.int;assertEquals(0x4e4f534a,bytes.int)
        val meta=JSONObject(String(ByteArray(len).also{bytes.get(it)}))
        assertEquals(2,meta.getJSONArray("skins").getJSONObject(0).getJSONArray("joints").length())
        assertEquals("Swim",meta.getJSONArray("animations").getJSONObject(0).getString("name"))
        assertTrue(meta.getJSONArray("accessors").getJSONObject(0).getInt("count")>100)
        val png=BitmapFactory.decodeFile(store.preview("gold").path)
        assertTrue((0 until png.width).any{x->(0 until png.height).any{y->png.getPixel(x,y)!=0}})
        store.saveArt("gold",ink);store.setRoom("reef");store.spawn("reef","gold",0f,1f,0f)
        val again=ReefStore(ctx);again.saveArt("gold",ink)
        assertEquals(ink,marks(again.works.getJSONObject("gold").getJSONArray("marks")))
        again.spawn("reef","gold",.1f,1f,0f)
        val saved=ReefStore(ctx);assertEquals(1,saved.works.length())
        val residents=saved.rooms.getJSONObject("reef").getJSONArray("residents")
        assertEquals(2,residents.length());assertNotEquals(residents.getJSONObject(0).getString("id"),residents.getJSONObject(1).getString("id"))
        System.getProperty("inkreef.export")?.let {path->val dir=File(path);dir.mkdirs()
            store.model("gold").copyTo(File(dir,"roundtrip-fish.glb"),true)
            store.preview("gold").copyTo(File(dir,"roundtrip-fish.png"),true)}
    }
}
