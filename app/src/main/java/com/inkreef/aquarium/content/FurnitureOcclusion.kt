package com.inkreef.aquarium.content

import android.util.Log
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import com.pico.spatial.sense.mesh.MeshAnchor
import com.pico.spatial.sense.plane.PlaneAnchor
import java.util.UUID

/** PICO's occlusion surface writes real geometry to depth while revealing the camera image. */
internal class FurnitureOcclusion(private val root:Entity) {
    private val bundle=AssetBundle.load("asset://shallows/furniture.bundle")
    private val material=try{
        ShaderGraphMaterial.loadFromAssetBundle(bundle,"Furniture/Room/DepthOnly").apply {
            toGlobal();setCullingMode(MaterialCullingMode.NONE);setDepthTest(true);setDepthWrite(true)
        }
    }catch(e:ResourceLoadingException){
        Log.e("InkReefDepth","Furniture occlusion material unavailable on this runtime",e)
        null
    }
    val supported get()=material!=null
    private val chunks=mutableMapOf<UUID,Pair<Entity,MeshResource>>()
    private val planes=mutableMapOf<UUID,Pair<Entity,MeshResource>>()
    private val signatures=mutableMapOf<UUID,Triple<Int,Int,Int>>()
    private val pending=linkedMapOf<UUID,MeshAnchor>()
    private val ignored=setOf("FLOOR","CEILING","OPENING","VIRTUAL_WALL")
    private val detailed=setOf("TABLE","CHAIR","SOFA","BED")
    private val furniture=setOf("TABLE","SOFA","CHAIR","CABINET","BED","PLANT","SCREEN","COLUMN",
        "BEAM","CURTAIN","REFRIGERATOR","WASHING_MACHINE","AIR_CONDITIONER","LAMP","STAIRWAY")
    private data class Footprint(val x0:Float,val x1:Float,val z0:Float,val z1:Float,val bottom:Float)
    private val footprints=mutableMapOf<Pair<Boolean,UUID>,Footprint>()
    var footprintRevision=0
        private set
    fun available(p:Vector3,r:Float)=footprints.values.none{b->
        b.bottom<p.y+1.05f && p.x+r>b.x0 && p.x-r<b.x1 && p.z+r>b.z0 && p.z-r<b.z1
    }
    private fun footprint(key:Pair<Boolean,UUID>,value:Footprint?){
        val old=footprints[key]
        if(old==value)return
        if(value==null)footprints.remove(key) else footprints[key]=value
        footprintRevision++
    }
    private fun footprint(key:Pair<Boolean,UUID>,entity:Entity,points:List<Vector3>){
        if(points.isEmpty()){footprint(key,null);return}
        val xs=listOf(points.minOf{it.x},points.maxOf{it.x})
        val ys=listOf(points.minOf{it.y},points.maxOf{it.y})
        val zs=listOf(points.minOf{it.z},points.maxOf{it.z})
        val corners=xs.flatMap{x->ys.flatMap{y->zs.map{z->entity.convertPositionTo(Vector3(x,y,z),root)}}}
        fun cm(v:Float)=kotlin.math.round(v*100)/100f
        footprint(key,Footprint(cm(corners.minOf{it.x}),cm(corners.maxOf{it.x}),cm(corners.minOf{it.z}),cm(corners.maxOf{it.z}),cm(corners.minOf{it.y})))
    }
    private val solidFurniture=setOf("BED","SOFA","CABINET","TABLE","CHAIR","REFRIGERATOR","WASHING_MACHINE")
    fun mesh(anchor:MeshAnchor,removed:Boolean){
        if(!supported)return
        if(removed){
            pending.remove(anchor.anchorUUID);signatures.remove(anchor.anchorUUID);footprint(false to anchor.anchorUUID,null)
            retire(chunks.remove(anchor.anchorUUID))
        }else pending[anchor.anchorUUID]=anchor
    }
    fun plane(a:PlaneAnchor,removed:Boolean){
        if(!supported)return
        val id=a.anchorUUID
        if(removed || a.semantics.toString() !in furniture){retire(planes.remove(id));footprint(true to id,null);return}
        if(a.indices.isEmpty()){retire(planes.remove(id));footprint(true to id,null);return}
        val mesh=MeshResource.loadFromPlaneAnchor(id).also{it.toGlobal()}
        replace(planes,id,mesh,a.transform)
        if(a.semantics.name in solidFurniture)footprint(true to id,planes.getValue(id).first,a.vertices)
        else footprint(true to id,null)
        Log.i("InkReefDepth","plane="+a.semantics+" triangles="+a.indices.size/3)
    }
    fun flush(){
        val iterator=pending.entries.iterator()
        if(!iterator.hasNext())return
        val (id,a)=iterator.next();iterator.remove()
        val vertices=a.vertices;val indices=a.indices;val labels=a.semantics
        val signature=Triple(vertices.hashCode(),indices.hashCode(),labels.hashCode())
        val occupied=when{
            labels.isEmpty()->emptyList()
            labels.size==1->if(labels.first().name in solidFurniture)vertices else emptyList()
            labels.size==vertices.size->vertices.filterIndexed{i,_->labels[i].name in solidFurniture}
            labels.all{it.name in solidFurniture}->vertices
            else->emptyList()
        }
        if(signatures[id]==signature){
            chunks[id]?.first?.let{place(it,a.transform);footprint(false to id,it,occupied)}
            return
        }
        val perVertex=labels.size==vertices.size
        val perFace=!perVertex && labels.size==indices.size/3
        val selected=ArrayList<Int>()
        var i=0
        while(i+2<indices.size){
            val x=indices[i];val y=indices[i+1];val z=indices[i+2]
            if(x in vertices.indices && y in vertices.indices && z in vertices.indices){
                val skip=when {
                    perVertex->labels[x].name in ignored && labels[y].name in ignored && labels[z].name in ignored
                    perFace->labels[i/3].name in ignored
                    labels.size==1->labels[0].name in ignored
                    else->false
                }
                if(!skip){selected.add(x);selected.add(y);selected.add(z)}
            }
            i+=3
        }
        if(selected.isEmpty()){retire(chunks.remove(id));footprint(false to id,null);signatures[id]=signature;return}
        val fine=labels.any{it.name in detailed}
        val depth=DepthGeometry(vertices,selected).budget(if(fine)1400 else 650)
        val g=ReefGeometry();val remap=IntArray(depth.points.size){-1}
        for(old in depth.indices){
            if(remap[old]<0)remap[old]=g.vertex(depth.points[old],0f,0f)
            g.indices+=remap[old]
        }
        replace(chunks,id,g.mesh("furniture-depth-"+id),a.transform)
        signatures[id]=signature
        footprint(false to id,chunks.getValue(id).first,occupied)
        Log.i("InkReefDepth","chunk="+id+" triangles="+g.faces+" source="+selected.size/3+" labels="+labels.distinct().joinToString()+" live="+chunks.size)
    }
    private fun replace(map:MutableMap<UUID,Pair<Entity,MeshResource>>,id:UUID,mesh:MeshResource,t:Transform){
        val previous=map[id]
        val entity=previous?.first ?: ModelEntity(mesh,requireNotNull(material)).also{root.addChild(it)}
        if(previous!=null)entity.components[ModelComponent::class.java]!!.mesh=mesh
        place(entity,t)
        map[id]=entity to mesh
        previous?.second?.close()
    }
    private fun place(entity:Entity,t:Transform){
        entity.pose.setPosition(root.convertPositionFrom(t.position,null))
        entity.pose.setQuaternion(root.convertRotationFrom(t.rotation.toQuat(),null))
        entity.pose.setScaleVector(t.scale)
    }
    private fun retire(slot:Pair<Entity,MeshResource>?){slot?.let{(e,m)->e.destroy();m.close()}}
    fun close(){
        pending.clear();chunks.values.forEach(::retire);planes.values.forEach(::retire)
        chunks.clear();planes.clear();material?.close();bundle.close()
    }
}
