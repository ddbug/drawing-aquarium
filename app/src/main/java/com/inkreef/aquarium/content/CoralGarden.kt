package com.inkreef.aquarium.content

import com.pico.spatial.core.math.Vector3
import kotlin.math.*
import kotlin.random.Random

/** Low-poly fans and broad ribbon kelp. Instances are merged into the room's existing reef draw. */
internal object CoralGarden {
    const val FOOTPRINT=.54f
    const val REEF_BUDGET=16000

    fun sites(plan:ReefFloorPlan):List<Pair<Vector3,Float>>{
        val chosen=mutableListOf<Pair<Vector3,Float>>()
        // Search the scanned free floor on both sides. A small room can fit one bed or none.
        for(side in listOf(-1,1)){
            val goalX=side*1.02f;val goalZ=-1.76f
            val candidates=buildList {
                for(i in -2..4)for(j in -4..3){
                    val x=goalX+i*.23f*side;val z=goalZ+j*.23f
                    val y=plan.height(x,z) ?: continue
                    add(Vector3(x,y,z))
                }
            }.sortedBy{(it.x-goalX).pow(2)+(it.z-goalZ).pow(2)}
            for(scale in listOf(1f,.76f)){
                val place=candidates.firstOrNull{p->
                    plan.fits(p,FOOTPRINT*scale) && chosen.none{(q,r)->hypot(p.x-q.x,p.z-q.z)<FOOTPRINT*(r+scale)}
                } ?: continue
                chosen+=place to scale
                break
            }
        }
        return chosen
    }
    private fun ReefGeometry.v(x:Float,y:Float,z:Float,mat:Int,u:Float,v:Float)=
        vertex(Vector3(x,y,z),(mat+.04f+.92f*u)/8f,.04f+.92f*v.coerceIn(0f,1f))
    private fun ReefGeometry.quad(a:Int,b:Int,c:Int,d:Int){tri(a,b,c);tri(a,c,d)}
    private fun ReefGeometry.branch(x:Float,y:Float,z:Float,dx:Float,dy:Float,dz:Float,
                                    radius:Float,taper:Float,mat:Int,base:Float,tip:Float,cap:Boolean){
        val inv=1/hypot(dx,dy)
        val n=6
        val first=points.size
        for(side in 0..n){
            val a=side*6.2831855f/n
            val rx=cos(a)*dy*inv;val ry=-cos(a)*dx*inv;val rz=sin(a)
            v(x+rx*radius,y+ry*radius,z+rz*radius,mat,side.toFloat()/n,base)
            v(x+dx+rx*taper,y+dy+ry*taper,z+dz+rz*taper,mat,side.toFloat()/n,tip)
            val k=first+side*2
            if(side>0)quad(k-2,k-1,k+1,k)
        }
        if(cap){
            val peak=v(x+dx+dx*inv*taper*.74f,y+dy+dy*inv*taper*.74f,z+dz,mat,.34f,tip)
            for(j in 0 until n)tri(first+2*j+1,first+2*j+3,peak)
        }
    }

    private fun ReefGeometry.fan(random:Random,x:Float,z:Float,s:Float,m:Int,wide:Boolean){
        for(i in (if(wide)-2..2 else -1..1)){
            val angle=(if(wide).43f else .65f)*i
            val h=s*(.39f+.09f*random.nextFloat())
            val dx=h*sin(angle);val dy=h*cos(angle);val dz=(random.nextFloat()-.5f)*s*.16f
            val xx=x+dx*.51f;val yy=.075f*s+dy*.49f;val zz=z+dz*.42f
            val tx=dx*.38f+.017f*s;val ty=dy*.56f;val tz=dz*.58f
            branch(x,.016f,z,dx*.54f,yy,dz*.42f,.032f*s,.023f*s,m,.07f,.54f,false)
            branch(xx,yy-.012f*s,zz,tx,ty,tz,.024f*s,.0135f*s,m,.43f,.97f,true)
            for(k in 0..2){
                val side=if((k+i) and 1==0)1 else -1
                val f=.11f+k*.295f
                val bx=xx+tx*f;val by=yy+ty*f-.012f*s;val bz=zz+tz*f
                val w=(.054f+.045f*random.nextFloat())*s*side
                val vy=(.038f+.044f*random.nextFloat())*s
                val dep=(random.nextFloat()-.5f)*s*.094f
                branch(bx,by,bz,w,vy,dep,.016f*s,.012f*s,m,.48f+f*.3f,.82f,false)
                branch(bx+w,by+vy-.007f*s,bz+dep,w*.15f,vy*.94f,dep*.3f,.013f*s,.0095f*s,m,.7f,1f,true)
            }
        }
    }

    private fun ReefGeometry.kelp(random:Random,x:Float,z:Float,dir:Int,k:Int){
        val mat=when(k%4){0->7;1->1;else->0}
        val h=.17f+random.nextFloat()*.32f;val bend=(.07f+.086f*random.nextFloat())*dir
        val a=random.nextFloat()*6.2831855f
        val r=.031f+random.nextFloat()*.026f
        var last=-1
        for(j in 0..6){
            val f=j/6f;val width=r*(.10f+.90f*sin(f*3.1415927f))*(1+.14f*cos(j*2.6f))
            val cx=x+bend*f+.027f*sin(a+6.6f*f);val cz=z+.057f*f*sin(a)
            val start=points.size
            for(i in -1..1){
                val across=width*i
                v(cx+across*cos(a*.48f+f),.022f+h*f,cz+across*sin(a*.48f+f)+(if(i==0).014f else 0f),
                    mat,(i+1)*.5f,f+(if(i==0).15f else 0f))
            }
            if(last>=0)for(i in 0..1)quad(last+i,last+i+1,start+i+1,start+i)
            last=start
        }
    }
    private fun ReefGeometry.pebble(x:Float,z:Float,r:Float){
        var last=-1
        for((j,k) in listOf(1f,.92f,.60f,.03f).withIndex()){
            val first=points.size
            for(i in 0..8){
                val a=i*.7853982f
                v(x+cos(a)*k*r,r*j*.27f,z+sin(a)*k*r*.82f,2,i*.125f,j*.3f)
                if(last>=0 && i>0)quad(last+i-1,last+i,first+i,first+i-1)
            }
            last=first
        }
    }
    fun build(side:Int)=ReefGeometry().apply {
        val r=Random(851+side)
        fan(r,-.064f*side,-.021f,1f,5,true)
        fan(r,.139f*side,.112f,.62f,6,false)
        for(k in 0..13){
            val dir=if(k<9)side else -side
            kelp(r,dir*(.089f+r.nextFloat()*.15f),-.057f+r.nextFloat()*.17f,dir,k)
        }
        for(k in -2..2)pebble(k*.096f,.127f+.055f*cos(k*1.9f),.086f+.064f*r.nextFloat())
    }
}
