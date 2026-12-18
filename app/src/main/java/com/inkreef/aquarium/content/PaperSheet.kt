package com.inkreef.aquarium.content

import android.graphics.*
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/** Regions keep normalized model strokes and an independent transform back to the sheet. */
internal class PaperPiece(val ink:List<Mark>,val x:Float,val z:Float,val scale:Float){
    val subject by lazy { LocalRecognizer.classify(ink,paper=true) }
    fun localX(boardX:Float)=(boardX-x)/scale
    fun localZ(boardZ:Float)=(boardZ-z)/scale
    private val silhouette by lazy {
        val w=FishArt.W;val h=FishArt.H
        val raster=FishArt.raster(ink)
        val pixels=IntArray(w*h)
        raster.getPixels(pixels,0,w,0,0,w,h);raster.recycle()
        val outside=BooleanArray(w*h)
        val queue=ArrayDeque<Int>()
        fun visit(i:Int){if(!outside[i] && pixels[i]==0){outside[i]=true;queue.add(i)}}
        for(i in 0 until w){visit(i);visit((h-1)*w+i)}
        for(i in 0 until h){visit(i*w);visit(i*w+w-1)}
        while(queue.isNotEmpty()){
            val i=queue.removeFirst()
            if(i%w>0)visit(i-1)
            if(i%w<w-1)visit(i+1)
            if(i>=w)visit(i-w)
            if(i<w*(h-1))visit(i+w)
        }
        BooleanArray(w*h){!outside[it]}
    }
    fun contains(boardX:Float,boardZ:Float):Boolean {
        val u=((localX(boardX)/.48f+.5f)*(FishArt.W-1)).roundToInt()
        val v=((localZ(boardZ)/.30f+.5f)*(FishArt.H-1)).roundToInt()
        return u in 0 until FishArt.W && v in 0 until FishArt.H && silhouette[v*FishArt.W+u]
    }
    fun json()=JSONObject().put("ink",JSONArray(ink.map{it.json()})).put("x",x.toDouble())
        .put("z",z.toDouble()).put("scale",scale.toDouble())
}

internal class PaperSheet(val pieces:List<PaperPiece>,val photo:Bitmap?){
    fun json():String{
        val obj=JSONObject().put("pieces",JSONArray(pieces.map{it.json()}))
        photo?.let {
            val bytes=ByteArrayOutputStream()
            check(it.compress(Bitmap.CompressFormat.JPEG,92,bytes))
            obj.put("photo",Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP))
        }
        return obj.toString()
    }
    companion object{
        fun metersPerPixel(w:Int,h:Int)=minOf(.46f/w,.28f/h)
        fun parse(s:String):PaperSheet{
            val obj=JSONObject(s);val rows=obj.getJSONArray("pieces")
            val pieces=(0 until rows.length()).map{i->
                val p=rows.getJSONObject(i)
                PaperPiece(marks(p.getJSONArray("ink")),p.getDouble("x").toFloat(),
                    p.getDouble("z").toFloat(),p.getDouble("scale").toFloat())
            }
            val photo=if(obj.has("photo")){
                val bytes=Base64.decode(obj.getString("photo"),Base64.DEFAULT)
                requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
            }else null
            return PaperSheet(pieces,photo)
        }
    }
}

