package com.inkreef.aquarium.content

import android.graphics.Bitmap
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

/** One atlas and a single mesh for all sixteen raised wax wells. Only the two rings move. */
internal class PaintTray(board:Entity,initial:Int) {
    private val colors=palette+listOf(
        0xff0c375d,0xff0366a8,0xff20ccde,0xfffff5cf,0xffffffff,0xffffbb40,0xff80f2f2,0xff448cb3,0xffe1fbff
    ).map{it.toInt()}
    private val atlas=makeAtlas()
    private val mat=UnlitMaterial.create().apply {
        toGlobal();setCullingMode(MaterialCullingMode.NONE);setBaseColorTexture(atlas)
    }
    private val pieces=mutableListOf<MeshResource>()
    private val stand=Entity().also{board.addChild(it)}
    private val body=part(stand,"azure-16-paints",trayMesh())
    private val selected=part(stand,"paint-selected",ring(true))
    private val hover=part(stand,"paint-hover",ring(false))
    private var active=-1
    private var focus=-1
    private var showing=true
    private var pop=0f
    private fun part(parent:Entity,name:String,g:ReefGeometry):ModelEntity{
        val mesh=g.mesh(name);pieces+=mesh
        return ModelEntity(mesh,mat).also{parent.addChild(it)}
    }
    init{
        part(board,"azure-paper-edge",paperFrame())
        hover.enabled=false
        choose(initial)
    }

    // U,V are fixed in each wax well, including the moulded edge and the soft white catchlight.
    private fun makeAtlas():TextureResource{
        val n=80;val w=n*5
        val rgba=IntArray(w*w)
        for(i in colors.indices){
            val c=colors[i]
            for(j in 0 until n)for(k in 0 until n){
                val x=(k-39.5f)/36f;val y=(j-39.5f)/36f
                val d=hypot(x,y)
                val rim=((d-.62f)*2.6f).coerceIn(0f,1f)
                val shadow=if(i>=16)0f else ((x*.18f+y*.27f)*(.28f+rim)+rim*.18f).coerceIn(0f,.53f)
                val glint=exp(-((x+.31f).pow(2)/.077f+(y+.49f).pow(2)/.02f))
                val shine=if(i>=16)0f else (.66f*glint+.10f*(-x-y).coerceAtLeast(0f)+.12f*rim).coerceIn(0f,.88f)
                fun channel(n:Int):Int{
                    val b=(c ushr n and 255)*(1-shadow)
                    return (b+(255-b)*shine).roundToInt().coerceIn(0,255)
                }
                rgba[(i/5*n+j)*w+i%5*n+k]=0xff000000.toInt() or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
            }
        }
        val image=Bitmap.createBitmap(rgba,w,w,Bitmap.Config.ARGB_8888)
        return try{TextureResource.create(image).also{it.toGlobal()}}finally{image.recycle()}
    }
    private fun ReefGeometry.point(x:Float,y:Float,z:Float,c:Int,u:Float=0f,v:Float=0f):Int{
        return vertex(Vector3(x,y,z),(c%5+.5f+u*.45f)/5f,1-(c/5+.5f+v*.45f)/5f)
    }
    private fun ReefGeometry.join(a:Int,b:Int,n:Int){
        repeat(n){j-> val k=(j+1)%n;tri(a+j,b+j,a+k);tri(a+k,b+j,b+k)}
    }
    // Duplicate only the seam vertices. No triangle should interpolate between atlas cells.
    private fun ReefGeometry.flatRing(start:Int,n:Int,color:Int):Int{
        val first=points.size
        repeat(n){i->val p=points[start+i];point(p.x,p.y,p.z,color)}
        return first
    }
    private fun ReefGeometry.fill(start:Int,n:Int,middle:Int){
        repeat(n){i->tri(middle,start+(i+1)%n,start+i)}
    }
    private fun ReefGeometry.plate(cx:Float,cz:Float,hw:Float,hd:Float,r:Float,tilted:Boolean,levels:List<Triple<Float,Float,Int>>){
        var last=0
        for((index,entry) in levels.withIndex()){
            val (offset,height,c)=entry
            val start=points.size
            repeat(4){corner->
                val dx=(hw-r)*(if(corner==1 || corner==2)-1 else 1)
                val dz=(hd-r)*(if(corner>=2)-1 else 1)
                for(i in 0..6){
                    val a=(corner+i/6f)*1.5707964f
                    val x=cx+dx+(r-offset)*cos(a);val z=cz+dz+(r-offset)*sin(a)
                    point(x,height+if(tilted)Tray.top(z) else 0f,z,c)
                }
            }
            if(index==0 || index==levels.lastIndex)fill(start,28,point(cx,height+if(tilted)Tray.top(cz) else 0f,cz,c))
            if(index>0)join(flatRing(last,28,c),start,28)
            last=start
        }
    }

    private fun paperFrame()=ReefGeometry().apply{
        plate(-.003f,0f,.268f,.181f,.034f,false,listOf(
            Triple(.007f,-.042f,16),Triple(.001f,-.037f,17),Triple(0f,-.031f,18),
            Triple(0f,-.023f,17),Triple(.002f,-.020f,22),Triple(.005f,-.018f,24),
            Triple(.007f,-.017f,18),Triple(.012f,-.0161f,17)))
        plate(0f,0f,.252f,.162f,.017f,false,listOf(
            Triple(.006f,-.016f,16),Triple(0f,-.012f,17),Triple(0f,-.005f,18),
            Triple(.002f,-.002f,22),Triple(.004f,-.001f,24),Triple(.008f,-.00055f,19)))
    }

    private fun ReefGeometry.circle(cx:Float,cz:Float,y:Float,r:Float,c:Int,n:Int,stationary:Boolean):Int{
        val first=points.size
        repeat(n){i->
            val a=6.2831855f*i/n;val u=cos(a);val v=sin(a)
            val z=cz+v*r
            point(cx+u*r,y+(if(stationary)Tray.top(z) else -v*r*Tray.TILT),z,c,u*r/.020f,v*r/.020f)
        }
        return first
    }
    private fun trayMesh()=ReefGeometry().apply{
        // The right-hand tool shelf retracts with the pigment wells during release and collection.
        plate(Tray.CX-.0025f,-.015f,.1225f,.166f,.038f,false,listOf(
            Triple(.007f,-.042f,16),Triple(.001f,-.037f,17),Triple(0f,-.031f,18),
            Triple(0f,-.023f,17),Triple(.002f,-.020f,22),Triple(.005f,-.018f,24),
            Triple(.007f,-.017f,18),Triple(.012f,-.0161f,17)))
        // Wedge under the back of the tilted tray.
        plate(Tray.CX,Tray.CZ,.105f,.104f,.025f,false,listOf(
            Triple(.005f,-.017f,16),Triple(.005f,-.014f,17)))
        fun support(x:Float,z:Float,y:Float)=point(x,y,z,17)
        val corners=listOf(-1 to -1,1 to -1,1 to 1,-1 to 1)
        val wedge=points.size
        for((i,j) in corners){
            val x=Tray.CX+i*.093f;val z=Tray.CZ+j*.09f
            support(x,z,-.015f)
        }
        for((i,j) in corners){
            val x=Tray.CX+i*.093f;val z=Tray.CZ+j*.09f
            support(x,z,Tray.top(z)-.028f)
        }
        join(wedge,wedge+4,4)
        // Front handle with three raised pearl studs.
        for(i in -1..1){
            val x=Tray.CX+i*.026f;val z=.113f
            val r=if(i==0).009f else .0052f
            val lower=circle(x,z,-.014f,r,if(i==0)21 else 22,14,false)
            val upper=circle(x,z,-.010f,r*.73f,if(i==0)21 else 22,14,false)
            join(lower,upper,14)
            fill(upper,14,point(x,-.008f,z,if(i==0)21 else 22))
        }
        plate(Tray.CX,Tray.CZ,.116f,.116f,.033f,true,listOf(
            Triple(.006f,-.035f,16),Triple(0f,-.029f,17),Triple(0f,-.022f,18),
            Triple(.001f,-.018f,22),Triple(.004f,-.016f,20),Triple(.006f,-.015f,24),
            Triple(.009f,-.0148f,18),Triple(.011f,-.0144f,24)))
        for((cell,c) in Tray.colors.withIndex()){
            val x=Tray.x(cell);val z=Tray.z(cell)
            val n=20
            val rim=circle(x,z,-.014f,.0235f,23,n,true)
            val base=circle(x,z,-.011f,.0218f,16,n,true)
            join(rim,flatRing(base,n,23),n)
            val lip=circle(x,z,-.011f,.020f,c,n,true)
            join(base,flatRing(lip,n,16),n)
            val mid=circle(x,z,-.005f,.019f,c,n,true)
            join(lip,mid,n)
            val dome=circle(x,z,-.0015f,.014f,c,n,true)
            join(mid,dome,n)
            fill(dome,n,point(x,Tray.top(z),z,c))
        }
    }
    private fun ring(solid:Boolean)=ReefGeometry().apply{
        val n=32
        val bottom=circle(0f,0f,-.011f,.0246f,16,n,false)
        val outer=circle(0f,0f,.0005f,.0244f,if(solid)21 else 18,n,false)
        val top=circle(0f,0f,.002f,.023f,if(solid)21 else 22,n,false)
        val inner=circle(0f,0f,.002f,.0206f,20,n,false)
        val inside=circle(0f,0f,-.005f,.0204f,20,n,false)
        join(flatRing(bottom,n,if(solid)21 else 18),outer,n)
        join(flatRing(outer,n,if(solid)21 else 22),top,n)
        join(flatRing(top,n,20),inner,n);join(inner,inside,n)
        if(solid){
            // A high contrast check stays legible for white paint and for players with colour-vision loss.
            val x=.0135f;val z=-.0135f;val y=.0055f-z*Tray.TILT
            val halo=circle(x,z,y,.0104f,20,20,false)
            fill(halo,20,point(x,y,z,20))
            val badge=circle(x,z,y+.0007f,.0092f,16,20,false)
            fill(badge,20,point(x,y+.0007f,z,16))
            fun stroke(x0:Float,z0:Float,x1:Float,z1:Float){
                val len=hypot(x1-x0,z1-z0)
                val dx=(z1-z0)*.00145f/len;val dz=(x0-x1)*.00145f/len
                fun tip(u:Float,v:Float)=point(x+u,y+.00145f-Tray.TILT*v,z+v,20)
                val a=tip(x0+dx,z0+dz);val b=tip(x1+dx,z1+dz)
                val c=tip(x1-dx,z1-dz);val d=tip(x0-dx,z0-dz)
                tri(a,b,c);tri(a,c,d)
            }
            stroke(-.0052f,-.0003f,-.0009f,.0039f)
            stroke(-.0023f,.0039f,.0053f,-.0045f)
        }
    }
    private fun place(e:Entity,cell:Int,offset:Float){
        val z=Tray.z(cell)
        e.move(Tray.x(cell),Tray.top(z)+offset,z)
    }
    fun choose(color:Int){
        active=Tray.colors.indexOf(color)
        pop=1f
        place(selected,active,0f)
    }
    fun update(visible:Boolean,cell:Int,dt:Float){
        if(showing!=visible){stand.enabled=visible;showing=visible}
        if(!visible)return
        val next=if(cell==active)-1 else cell
        if(next!=focus){
            focus=next;hover.enabled=next>=0
            if(next>=0)place(hover,next,0f)
        }
        if(pop>0f){
            pop=(pop-dt*3.5f).coerceAtLeast(0f)
            place(selected,active,.009f*sin(pop*3.1415927f))
        }
    }
    fun close(){pieces.forEach{it.close()};mat.close();atlas.close()}
}
