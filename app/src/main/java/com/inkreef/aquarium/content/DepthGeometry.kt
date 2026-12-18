package com.inkreef.aquarium.content

import com.pico.spatial.core.math.Vector3
import kotlin.math.*

/** Weld neighboring samples for a depth-only proxy. Retains all nondegenerate triangle regions. */
internal class DepthGeometry(val points:List<Vector3>,val indices:List<Int>){
    fun budget(limit:Int):DepthGeometry{
        if(indices.size<=limit*3 || points.isEmpty())return this
        val x0=points.minOf{it.x};val y0=points.minOf{it.y};val z0=points.minOf{it.z}
        val span=maxOf(points.maxOf{it.x}-x0,points.maxOf{it.y}-y0,points.maxOf{it.z}-z0)
        var cell=max(.004f,span/96)
        repeat(20){
            val lookup=HashMap<Long,Int>()
            val groups=ArrayList<FloatArray>()
            val map=IntArray(points.size){-1}
            for(i in indices){
                if(map[i]>=0)continue
                val p=points[i]
                val x=floor((p.x-x0)/cell).toLong()
                val y=floor((p.y-y0)/cell).toLong()
                val z=floor((p.z-z0)/cell).toLong()
                val id=lookup.getOrPut((x shl 40) or (y shl 20) or z){groups.add(FloatArray(4));groups.lastIndex}
                val sums=groups[id];sums[0]+=p.x;sums[1]+=p.y;sums[2]+=p.z;sums[3]++
                map[i]=id
            }
            val compact=ArrayList<Int>(indices.size)
            val seen=HashSet<Long>()
            for(i in indices.indices step 3){
                val a=map[indices[i]];val b=map[indices[i+1]];val c=map[indices[i+2]]
                if(a==b || b==c || a==c)continue
                val lo=minOf(a,b,c);val hi=maxOf(a,b,c);val mid=a+b+c-lo-hi
                if(!seen.add((lo.toLong() shl 42) or (mid.toLong() shl 21) or hi.toLong()))continue
                compact.add(a);compact.add(b);compact.add(c)
            }
            if(compact.size<=limit*3 && compact.isNotEmpty()){
                return DepthGeometry(groups.map{v->Vector3(v[0]/v[3],v[1]/v[3],v[2]/v[3])},compact)
            }
            if(compact.isEmpty())return this
            cell*=1.4f
        }
        return this
    }
}
