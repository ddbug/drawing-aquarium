package com.inkreef.aquarium.content

import android.graphics.*
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*

/** The paper, finished crayon marks and photos share an indexed surface and UVs. */
internal class PaperSurface(parent:Entity,material:UnlitMaterial) {
    private val grid=PaperGrid()
    private val uv=List(PaperGrid.SIZE){Vector2(PaperGrid.u(it),1f-PaperGrid.v(it))}
    private val normals=List(PaperGrid.SIZE){Vector3(0f,1f,0f)}
    private fun model()=MeshModel(List(PaperGrid.SIZE){
        Vector3(PaperGrid.x(it),grid.height(it),PaperGrid.z(it))
    },PaperGrid.triangles,normals,emptyList(),uv)
    val mesh=MeshResource.createWithMeshModel(model(),name="inkreef-paper").also{it.toGlobal()}
    init {
        val sheet=ModelEntity(mesh,material)
        parent.addChild(sheet)
        sheet.move(0f,.0015f,0f)
    }
    fun warp(grip:Vector3,lift:Float){
        if(grid.deform(grip.x,grip.z,lift))mesh.replaceWithMeshModel(model())
    }
}

internal class BoardImage(parent:Entity,mesh:MeshResource,draw:(Bitmap)->Unit){
    private val image=Bitmap.createBitmap(768,480,Bitmap.Config.ARGB_8888)
    private val material=UnlitMaterial.create(BlendingMode.MASKED).apply { toGlobal();setOpacityThreshold(.35f) }
    private var texture:TextureResource
    private val layer:Entity
    init {
        draw(image)
        texture=TextureResource.create(image).also { it.toGlobal();material.setBaseColorTexture(it) }
        layer=ModelEntity(mesh,material)
        parent.addChild(layer)
        layer.move(0f,.0025f,0f)
    }
    companion object {
        fun photo(parent:Entity,mesh:MeshResource,photo:Bitmap)=BoardImage(parent,mesh){image->
            val scale=PaperSheet.metersPerPixel(photo.width,photo.height)
            val hw=photo.width*scale/.48f*image.width/2
            val hh=photo.height*scale/.30f*image.height/2
            Canvas(image).drawBitmap(photo,null,RectF(image.width/2-hw,image.height/2-hh,
                image.width/2+hw,image.height/2+hh),Paint(Paint.FILTER_BITMAP_FLAG))
        }
        fun drawing(parent:Entity,mesh:MeshResource,ink:List<Mark>)=BoardImage(parent,mesh){image->
            val canvas=Canvas(image)
            val paint=Paint(Paint.FILTER_BITMAP_FLAG)
            val radius=.0041f*image.width/.48f
            val rect=RectF()
            for((index,p) in ink.withIndex()){
                val x=(p.x/.48f+.5f)*image.width
                val y=(p.z/.30f+.5f)*image.height
                rect.set(x-radius,y-radius,x+radius,y+radius)
                canvas.drawBitmap(Crayon.nib(p.ink,index%4),null,rect,paint)
            }
        }
    }
    fun erase(piece:PaperPiece){
        val w=image.width;val h=image.height
        val pixels=IntArray(w*h);image.getPixels(pixels,0,w,0,0,w,h)
        for(y in 0 until h)for(x in 0 until w){
            if(piece.contains(((x+.5f)/w-.5f)*.48f,((y+.5f)/h-.5f)*.30f))pixels[y*w+x]=0
        }
        image.setPixels(pixels,0,w,0,0,w,h)
        val old=texture
        texture=TextureResource.create(image).also {it.toGlobal();material.setBaseColorTexture(it)}
        old.close()
    }
    fun close(){
        layer.destroy();material.close();texture.close();image.recycle()
    }
}

