package com.inkreef.aquarium.content

import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Vector3
import kotlin.math.*

/** Both passes keep the real camera image uncovered outside the explicitly scanned surfaces and rays. */
internal class UnderwaterLight(private val root:Entity,fogTexture:TextureResource,shaftTexture:TextureResource) {
    private fun effect(blend:BlendingMode,texture:TextureResource)=UnlitMaterial.create(blend).apply {
        toGlobal();setDepthTest(true);setDepthWrite(false);setCullingMode(MaterialCullingMode.NONE);setBaseColorTexture(texture)
    }
    private val fogMaterial=effect(BlendingMode.TRANSPARENT,fogTexture)
    private val rayMaterial=effect(BlendingMode.ADD,shaftTexture)
    private var fog:Pair<Entity,MeshResource>?=null
    private var rays:Pair<Entity,MeshResource>?=null
    private var footprint=emptyList<List<Vector3>>()
    private var eyeAt:Vector3?=null
    private var nextUpdate=0f
    private fun remove(pair:Pair<Entity,MeshResource>?){pair?.let{(entity,mesh)->entity.destroy();mesh.close()}}
    private fun draw(g:ReefGeometry,m:UnlitMaterial,name:String):Pair<Entity,MeshResource>?{
        if(g.faces==0)return null
        val mesh=g.mesh(name);val entity=ModelEntity(mesh,m);root.addChild(entity)
        return entity to mesh
    }

    fun layout(ground:ReefGeometry,ceiling:ReefGeometry,plan:ReefFloorPlan,roof:ReefFloorPlan):Int{
        // Reuse the tiled surface topology. Never shade gaps between scans, doorways, windows or walls.
        footprint=listOf(ground to .003f,ceiling to -.026f).flatMap{(g,bias)->
            g.indices.chunked(3).map{tri->tri.map{index->g.points[index].let{Vector3(it.x,it.y+bias,it.z)}}}
        }
        remove(fog);fog=null;eyeAt=null;nextUpdate=0f
        val g=ReefGeometry()
        for((i,base) in plan.vents.withIndex()){
            val tx=base.x-1.04f;val tz=base.z+.44f
            val top=roof.height(tx,tz) ?: continue
            if(top<=base.y+.5f)continue
            for(k in 0..1){
                val angle=.48f+i*1.25f+k*1.5708f
                val radius=(1.04f+.17f*cos(i*1.71f)).coerceAtMost((top-base.y)*.43f)
                val dx=radius*cos(angle);val dz=radius*sin(angle)
                val first=g.points.size
                g.vertex(Vector3(tx-dx*.48f,top-.071f,tz-dz*.48f),0f,1f)
                g.vertex(Vector3(tx+dx*.48f,top-.071f,tz+dz*.48f),1f,1f)
                g.vertex(Vector3(base.x+dx,base.y+.03f,base.z+dz),1f,0f)
                g.vertex(Vector3(base.x-dx,base.y+.03f,base.z-dz),0f,0f)
                g.tri(first,first+1,first+2);g.tri(first,first+2,first+3)
            }
        }
        remove(rays);rays=draw(g,rayMaterial,"tracked-sunlight")
        return g.faces
    }
    fun tick(eye:Vector3?,t:Float){
        rays?.first?.move(.066f*sin(t*.48f),0f,.035f*sin(t*.36f))
        if(eye==null || footprint.isEmpty() || t<nextUpdate)return
        val last=eyeAt
        if(last!=null && hypot(eye.x-last.x,eye.z-last.z)<.65f)return
        val g=ReefGeometry()
        for(tri in footprint){
            val start=g.points.size
            for(p in tri)g.vertex(p,(.5f+(p.x-eye.x)/20f).coerceIn(0f,1f),(.5f+(p.z-eye.z)/20f).coerceIn(0f,1f))
            g.tri(start,start+1,start+2)
        }
        remove(fog);fog=draw(g,fogMaterial,"surface-distance-fog");eyeAt=eye;nextUpdate=t+.65f
    }
    fun close(){remove(fog);remove(rays);fogMaterial.close();rayMaterial.close()}
}
