package com.inkreef.aquarium.content

import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Vector3
import kotlin.math.*
import kotlin.random.Random

/** Each vent is a single animated mesh sharing a 24-frame particle cycle and one soft highlight texture. */
internal class BubbleVents(private val root:Entity,texture:TextureResource) {
    private val mat=UnlitMaterial.create(BlendingMode.ADD).apply {
        toGlobal();setCullingMode(MaterialCullingMode.NONE);setDepthTest(true);setDepthWrite(false)
        setBaseColorTexture(texture)
    }
    private val frames=List(24){frame->
        val g=ReefGeometry()
        val random=Random(725)
        repeat(16){i->
            val phase=(frame/24f+ i/16f)%1f
            val seed=random.nextFloat()*6.28f
            val spread=.05f+.13f*phase
            val x=spread*sin(seed+phase*2.6f)+.037f*sin(phase*10f+seed)
            val z=spread*cos(seed+phase*4.3f)
            val y=.015f+phase*phase*.46f+phase*.53f
            val radius=(.014f+.024f*random.nextFloat())*(.65f+.75f*phase)*
                (phase/.08f).coerceIn(0f,1f)*((1-phase)/.12f).coerceIn(0f,1f)
            // Two tilted crossed cards keep the glints visible from the side and overhead.
            for(k in 0..1){
                val a=seed+k*1.57f
                val rx=radius*cos(a);val rz=radius*sin(a)
                val ux=-rz*.45f;val uz=rx*.45f
                val first=g.points.size
                for((side,up) in listOf(-1 to -1,1 to -1,1 to 1,-1 to 1))
                    g.vertex(Vector3(x+side*rx+up*ux,y+up*radius/1.9f,z+side*rz+up*uz),(1+side)*.5f,(1+up)*.5f)
                g.tri(first,first+1,first+2);g.tri(first,first+2,first+3)
            }
        }
        g.mesh("rising-bubbles-"+frame)
    }
    private val emitters=mutableListOf<Pair<Entity,ModelComponent>>()
    private var locations=emptyList<Vector3>()
    private var last=-1
    private var ceiling=2.8f
    fun place(sites:List<Vector3>){
        if(sites==locations)return
        for((e,_) in emitters)e.destroy()
        emitters.clear();locations=sites.toList()
        for((i,p) in sites.withIndex()){
            val e=ModelEntity(frames[(i*7)%24],mat)
            root.addChild(e);e.move(p.x,p.y+.012f,p.z)
            e.pose.setEulerAngles(com.pico.spatial.core.math.EulerAngles(0f,i*83f,0f))
            emitters+=e to e.components[ModelComponent::class.java]!!
        }
        resize();last=-1
    }
    fun top(y:Float){ceiling=y;resize()}
    private fun resize(){
        for((i,pair) in emitters.withIndex()){
            val height=(ceiling-locations[i].y-.10f).coerceIn(.25f,2.15f)
            pair.first.pose.setScaleVector(Vector3(1f,height,1f))
        }
    }
    fun tick(t:Float){
        val next=(t*10).toInt()%24
        if(next==last)return
        last=next
        for((i,pair) in emitters.withIndex())pair.second.mesh=frames[(next+i*7)%24]
    }
    fun close(){place(emptyList());frames.forEach{it.close()};mat.close()}
}
