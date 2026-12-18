package com.inkreef.aquarium.content

import android.graphics.Bitmap
import android.graphics.Canvas
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Vector3

/** Contiguous stamps share a mesh and all 64 wax nib variants share one texture.
 * Only the unfinished page is rebuilt while drawing. Finished pages stay immutable. */
internal object WaxPage {
    const val SIZE=64
    const val CAP=1600
    const val PITCH=36
    const val EDGE=PITCH*8
    fun tile(ink:Int,index:Int)=ink*4+(index and 3)
    fun count(n:Int)=(n+SIZE-1)/SIZE
    fun geometry(marks:List<Mark>,start:Int,limit:Int=marks.size):ReefGeometry{
        val g=ReefGeometry()
        for(i in start until start+SIZE){
            if(i>=limit){
                // Keep the topology fixed on SDK versions that reuse the allocated mesh buffer.
                repeat(4){g.vertex(Vector3.ZERO,0f,0f)}
            }else{
                val p=marks[i]
                val tile=tile(p.ink,i)
                val u=(tile%8*PITCH+PITCH*.5f)/EDGE
                val v=1-(tile/8*PITCH+PITCH*.5f)/EDGE
                val du=15.8f/EDGE
                val r=.0041f
                val y=.003f+i*(.00135f/CAP)
                g.vertex(Vector3(p.x-r,y,p.z-r),u-du,v+du)
                g.vertex(Vector3(p.x+r,y,p.z-r),u+du,v+du)
                g.vertex(Vector3(p.x+r,y,p.z+r),u+du,v-du)
                g.vertex(Vector3(p.x-r,y,p.z+r),u-du,v-du)
            }
            val q=g.points.size-4
            g.tri(q,q+3,q+1);g.tri(q+1,q+3,q+2)
        }
        return g
    }
}

internal class LiveCrayon(private val board:Entity) {
    private val pages=mutableListOf<Pair<ModelEntity,MeshResource>>()
    private var size=0
    private val texture=run {
        val atlas=Bitmap.createBitmap(WaxPage.EDGE,WaxPage.EDGE,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(atlas)
        for(color in palette.indices)for(variant in 0..3){
            val tile=WaxPage.tile(color,variant)
            canvas.drawBitmap(Crayon.nib(color,variant),tile%8*WaxPage.PITCH+2f,tile/8*WaxPage.PITCH+2f,null)
        }
        try{TextureResource.create(atlas).also{it.toGlobal()}}finally{atlas.recycle()}
    }
    private val material=UnlitMaterial.create(BlendingMode.MASKED).apply{
        toGlobal();setBaseColorTexture(texture);setOpacityThreshold(.4f);setCullingMode(MaterialCullingMode.NONE)
    }
    private fun dropLast(){
        val (entity,mesh)=pages.removeAt(pages.lastIndex)
        entity.destroy();mesh.close()
    }
    fun sync(marks:List<Mark>){
        val count=WaxPage.count(marks.size)
        while(pages.size>count)dropLast()
        for(p in minOf(size,marks.size)/WaxPage.SIZE until count){
            val g=WaxPage.geometry(marks,p*WaxPage.SIZE)
            if(p<pages.size)pages[p].second.replaceWithMeshModel(g.model())
            else{
                val mesh=g.mesh("wax-page-"+p)
                val entity=ModelEntity(mesh,material)
                board.addChild(entity)
                pages+=entity to mesh
            }
        }
        size=marks.size
    }
    fun clear(){while(pages.isNotEmpty())dropLast();size=0}
    fun close(){clear();material.close();texture.close()}
}
