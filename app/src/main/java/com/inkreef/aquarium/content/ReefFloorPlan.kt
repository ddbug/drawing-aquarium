package com.inkreef.aquarium.content

import com.pico.spatial.core.math.Vector3
import kotlin.math.*
import kotlin.random.Random

/** Project planting sites onto the union of the tracked triangles, including concave and disjoint floors. */
internal class ReefFloorPlan(val triangles:List<List<Vector3>>, station:Vector3=Vector3.ZERO,
    private val available:(Vector3,Float)->Boolean={_,_->true}, populate:Boolean=true) {
    val sites=mutableListOf<Pair<Int,Vector3>>()
    val vents=mutableListOf<Vector3>()
    val span:Float
    val area:Float

    fun height(x:Float,z:Float):Float? {
        for((a,b,c) in triangles){
            val d=(b.z-c.z)*(a.x-c.x)+(c.x-b.x)*(a.z-c.z)
            if(abs(d)<.00001f)continue
            val u=((b.z-c.z)*(x-c.x)+(c.x-b.x)*(z-c.z))/d
            val v=((c.z-a.z)*(x-c.x)+(a.x-c.x)*(z-c.z))/d
            if(u>=0 && v>=0 && u+v<=1)return u*a.y+v*b.y+(1-u-v)*c.y
        }
        return null
    }
    fun fits(p:Vector3,radius:Float)= available(p,radius) && (0 until 12).all {
        val a=(it*PI/6).toFloat()
        val y=height(p.x+radius*cos(a),p.z+radius*sin(a))
        y!=null && abs(y-p.y)<.18f
    }
    init {
        val all=triangles.flatten()
        span=if(all.isEmpty())0f else max(all.maxOf{it.x}-all.minOf{it.x},all.maxOf{it.z}-all.minOf{it.z})
        area=triangles.sumOf{(a,b,c)->(.5*abs((b.x-a.x)*(c.z-a.z)-(c.x-a.x)*(b.z-a.z))) }.toFloat()
        if(populate && all.isNotEmpty()){
            val left=all.minOf{it.x};val right=all.maxOf{it.x};val front=all.minOf{it.z};val back=all.maxOf{it.z}
            val spacing=max(.52f,sqrt(max(.01f,(right-left)*(back-front))/64f))
            for(ix in floor(left/spacing).toInt()..floor(right/spacing).toInt()){
                for(iz in floor(front/spacing).toInt()..floor(back/spacing).toInt()){
                    val seed=ix*73856093 xor (iz*19349663);val random=Random(seed)
                    val x=(ix+.16f+random.nextFloat()*.68f)*spacing
                    val z=(iz+.16f+random.nextFloat()*.68f)*spacing
                    val y=height(x,z) ?: continue
                    sites+=seed to Vector3(x,y,z)
                }
            }
            val centers=triangles.map{(a,b,c)->Vector3((a.x+b.x+c.x)/3,(a.y+b.y+c.y)/3,(a.z+b.z+c.z)/3)}
            // The first vent is visible from the drawing station when that part of the scanned floor exists.
            val candidates=(sites.map{it.second}+centers).filter{fits(it,.26f)}.sortedWith(compareBy({it.x},{it.z}))
            val wanted=ceil(area/7f).toInt().coerceIn(1,5)
            // Start away from the very edge. Repeated farthest-point selection separates the remaining vents.
            candidates.minByOrNull{(it.x-station.x).pow(2)+(it.z-station.z).pow(2)}?.let{vents+=it}
            while(vents.size in 1 until wanted){
                fun clearance(p:Vector3)=vents.minOf{q->(q.x-p.x).pow(2)+(q.z-p.z).pow(2)}
                val best=candidates.maxByOrNull(::clearance) ?: break
                if(clearance(best)<1.65f*1.65f)break
                vents+=best
            }
        }
    }
}
