package com.inkreef.aquarium.content

import android.graphics.*
import kotlin.math.*

object Crayon {
    private const val paper=0xfff3e7d2.toInt()
    private fun noise(x:Int,y:Int,seed:Int):Float {
        var n=x*374761393+y*668265263+seed*31
        n=(n xor (n ushr 13))*1274126177
        return ((n xor (n ushr 16)) and 65535)/65535f
    }
    fun wax(c:Int,lift:Float):Int {
        fun channel(s:Int):Int {
            val a=(c ushr s) and 255
            val b=(paper ushr s) and 255
            return (a+(b-a)*lift).roundToInt().coerceIn(0,255)
        }
        return Color.rgb(channel(16),channel(8),channel(0))
    }
    private val nibs=mutableMapOf<Int,Bitmap>()
    fun nib(ink:Int,variant:Int):Bitmap=nibs.getOrPut(ink*4+variant){
        val size=32
        val p=IntArray(size*size){i->
            val x=i%size;val y=i/size
            val grain=noise(x,y,variant)
            val r=hypot((x-15.5f)/16f,(y-15.5f)/14f)
            val light=noise(x/3,y,variant+91)
            if(r>.80f+.20f*grain || grain<.15f || (light>.88f && grain<.58f))0
            else if(ink==15 && r>.65f)0xffa3c0d8.toInt()
            else wax(inkColor(ink),.06f+.36f*light+(if(grain>.91f).45f else 0f))
        }
        Bitmap.createBitmap(p,size,size,Bitmap.Config.ARGB_8888)
    }
    const val SCALE=8
    fun texture(m:List<Mark>,pigment:IntArray,outside:BooleanArray):Bitmap{
        val w=FishArt.W*SCALE;val h=FishArt.H*SCALE
        val pixels=IntArray(w*h){i->
            val x=i%w;val y=i/w;val cell=(y/SCALE)*FishArt.W+x/SCALE
            if(outside[cell])0 else {
                val grain=noise(x,y,2)
                val striation=noise((x+y/2)/8,y-x/4,11)
                wax(pigment[cell],.34f+.29f*striation+.12f*grain+(if(grain<.10f).24f else 0f))
            }
        }
        val img=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        img.setPixels(pixels,0,w,0,0,w,h)
        val cv=Canvas(img);val paint=Paint(Paint.FILTER_BITMAP_FLAG)
        fun px(x:Float)=(x/.48f+.5f)*(FishArt.W-1)*SCALE+SCALE*.5f
        fun py(z:Float)=(z/.30f+.5f)*(FishArt.H-1)*SCALE+SCALE*.5f
        for((i,b) in m.withIndex()){
            val a=if(b.start || i==0)b else m[i-1]
            val count=max(1,ceil(hypot(b.x-a.x,b.z-a.z)/.0038f).toInt())
            for(s in 1..count){
                val t=s.toFloat()/count;val x=px(a.x+(b.x-a.x)*t);val y=py(a.z+(b.z-a.z)*t)
                val radius=5.4f
                cv.drawBitmap(nib(b.ink,(i+s-1)%4),null,RectF(x-radius,y-radius,x+radius,y+radius),paint)
            }
        }
        return img
    }
}

