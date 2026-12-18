package com.inkreef.aquarium.content

import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

/** Small, intersecting running waves. Height is in world coordinates so adjacent clipped faces
 * stay welded. UV displacements vanish at the corresponding mirrored tile boundaries. */
internal object WaterCycle {
    const val FRAMES=18
    const val MAX_VERTICES=2600
    fun phase(i:Int)=(i%FRAMES)*(6.2831855f/FRAMES)
    fun height(x:Float,z:Float,t:Float)=.013f*sin(2.9f*x+1.35f*z-t)+.008f*sin(2.44f*z-1.8f*x-2*t)
    fun refract(uv:Float,slope:Float):Float{
        return (uv+uv*(1-uv)*.079f*slope).coerceIn(0f,1f)
    }
}

/** One entity, one unlit texture. Populate the bounded mesh cache over time, not during room load. */
internal class LagoonSwell(private val shape:ReefGeometry,private val target:ModelComponent) {
    private val frames=mutableListOf<MeshResource>()
    private var previous=-1
    private var nextBake=0f
    private fun sample(frame:Int):MeshResource {
        val time=WaterCycle.phase(frame)
        val g=ReefGeometry()
        for(i in shape.points.indices) {
            val p=shape.points[i];val pair=shape.uv[i]
            val x=p.x;val z=p.z
            val a=cos(2.9f*x+1.35f*z-time)
            val b=cos(2.44f*z-1.8f*x-2*time)
            g.vertex(Vector3(x,p.y+WaterCycle.height(x,z,time),z),
                WaterCycle.refract(pair.x,.74f*a-.26f*b),WaterCycle.refract(pair.y,.41f*a+.59f*b))
        }
        g.indices.addAll(shape.indices)
        return g.mesh("lagoon-swell-"+frame)
    }
    fun update(time:Float){
        if(shape.points.size>WaterCycle.MAX_VERTICES)return
        if(frames.size<WaterCycle.FRAMES){
            if(time<nextBake)return
            frames+=sample(frames.size)
            nextBake=time+.065f
            if(frames.size<WaterCycle.FRAMES)return
        }
        val frame=(time*9).toInt()%WaterCycle.FRAMES
        if(previous!=frame){
            target.mesh=frames[frame]
            previous=frame
        }
    }
    fun close(){frames.forEach{it.close()};frames.clear()}
}
