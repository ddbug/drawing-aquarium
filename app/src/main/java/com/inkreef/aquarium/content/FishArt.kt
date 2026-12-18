package com.inkreef.aquarium.content

import android.graphics.*
import org.json.JSONArray
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.File
import kotlin.math.*

data class Mark(val x: Float, val z: Float, val ink: Int, val start: Boolean) {
    fun json() = JSONArray(listOf(x,z,ink,start))
}
data class Baked(val base:Float,val heading:Float,val centerX:Float,val centerZ:Float,val scale:Float)
fun marks(data: JSONArray) = (0 until data.length()).map { i ->
    val a=data.getJSONArray(i)
    Mark(a.getDouble(0).toFloat(),a.getDouble(1).toFloat(),a.getInt(2),a.getBoolean(3))
}

// Triangulated front and back height fields share their exact silhouette at the rim.
// Each category binds the colored silhouette to its own set of joint pivots.
object FishArt {
    const val W=80
    const val H=52
    fun raster(m: List<Mark>): Bitmap {
        val image=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(image)
        val paint=Paint().apply { strokeWidth=2.2f; strokeCap=Paint.Cap.ROUND }
        m.forEachIndexed { i,p ->
            paint.color=inkColor(p.ink)
            val prev=if(p.start || i==0) p else m[i-1]
            fun px(x: Float)=(x/.48f+.5f)*(W-1)
            fun py(z: Float)=(.5f+z/.30f)*(H-1)
            canvas.drawLine(px(prev.x),py(prev.z),px(p.x),py(p.z),paint)
            canvas.drawPoint(px(p.x),py(p.z),paint)
        }
        return image
    }

    fun bake(m: List<Mark>, file: File, thumbnail: File, kind:ReefKind=ReefKind.FISH, subject:Subject=LocalRecognizer.classify(m,kind)):Baked {
        require(subject.supported){"请改画人物侧面"}
        val img=raster(m)
        val colors=IntArray(W*H); img.getPixels(colors,0,W,0,0,W,H)
        val outside=BooleanArray(colors.size)
        val q=ArrayDeque<Int>()
        fun visit(i:Int) { if(!outside[i] && colors[i]==0){outside[i]=true;q.add(i)} }
        for(x in 0 until W){visit(x);visit((H-1)*W+x)}
        for(y in 0 until H){visit(y*W);visit(y*W+W-1)}
        while(q.isNotEmpty()){
            val i=q.removeFirst(); if(i%W>0)visit(i-1);if(i%W<W-1)visit(i+1)
            if(i>=W)visit(i-W);if(i<colors.size-W)visit(i+W)
        }
        val correction=if(kind==ReefKind.TURTLE && subject.view==ArtView.TOP)TurtleForm.correct(outside,colors,m) else null
        val eyes=if(kind==ReefKind.TURTLE && subject.view==ArtView.SIDE)TurtleForm.correctSide(outside,colors,m,subject.mirror) else correction?.second.orEmpty()
        val occupied=colors.indices.filter { !outside[it] }
        require(occupied.size>=8) { "请把轮廓画大一些" }
        val left=occupied.minOf{it%W};val right=occupied.maxOf{it%W}
        val top=occupied.minOf{it/W};val bottom=occupied.maxOf{it/W}
        val scale=.28f/max(1,max(right-left,bottom-top))
        val height=FloatArray(colors.size)
        // Spread the artist's nearest pigment only inside a closed region.
        val wave=ArrayDeque<Int>()
        for(i in occupied)if(colors[i]!=0)wave.add(i)
        while(wave.isNotEmpty()){
            val i=wave.removeFirst()
            for(j in intArrayOf(i-1,i+1,i-W,i+W)){
                if(j !in colors.indices || abs(j%W-i%W)>1 || outside[j] || colors[j]!=0)continue
                colors[j]=colors[i];wave.add(j)
            }
        }
        val texture=Crayon.texture(m+eyes,colors,outside)
        val view=MeshView(subject,occupied,correction?.first)
        for(i in occupied){

            val x=i%W;val y=i/W
            var d=1
            while(d<8 && x-d>=0 && x+d<W && y-d>=0 && y+d<H &&
                !outside[i-d] && !outside[i+d] && !outside[i-W*d] && !outside[i+W*d]) d++
            height[i]=sqrt(d.toFloat())*.009f
        }

        val center=(left+right)*.5f;val midY=(top+bottom)*.5f
        val solid=kind==ReefKind.OCTOPUS || kind==ReefKind.TURTLE
        val sculpt=if(solid)AnimalSculpt(view,(right-left+1)*scale,(bottom-top+1)*scale,scale,center,midY,occupied).build() else null
        val gl=FishGlb(view,sculpt)
        fun occupiedAt(x:Int,y:Int)=x in 0 until W && y in 0 until H && !outside[y*W+x]
        fun corner(x:Int,y:Int,sign:Int):FloatArray{
            var sum=0f;var count=0
            for(dy in -1..0)for(dx in -1..0) if(occupiedAt(x+dx,y+dy)){sum+=view.depth(x+dx,y+dy,height[(y+dy)*W+x+dx],sign<0);count++}
            val depth=if(count==4)sum/4 else sign*.0018f
            return floatArrayOf((x-center)*scale,(midY-y)*scale,depth)
        }
        if(sculpt==null)for(i in occupied){
            val x=i%W;val y=i/W
            val front=arrayOf(corner(x,y,1),corner(x+1,y,1),corner(x+1,y+1,1),corner(x,y+1,1))
            val back=arrayOf(corner(x,y,-1),corner(x+1,y,-1),corner(x+1,y+1,-1),corner(x,y+1,-1))
            gl.quad(front.reversedArray());gl.quad(back)
            val neighbours=listOf(x to y-1,x+1 to y,x to y+1,x-1 to y)
            neighbours.forEachIndexed { j,n -> if(!occupiedAt(n.first,n.second)){
                val k=(j+1)%4;gl.quad(arrayOf(front[j],front[k],back[k],back[j]))
            } }
        }
        // Fill unmapped texels with nearby artist pigment. Invented back faces and
        // occluded limbs thus sample wax grain even where the paper was blank.
        val surfaceTexture=if(sculpt==null)texture else{
            wave.addAll(occupied)
            val covered=BooleanArray(colors.size){!outside[it]}
            while(wave.isNotEmpty()){
                val i=wave.removeFirst()
                for(j in intArrayOf(i-1,i+1,i-W,i+W)){
                    if(j !in colors.indices || covered[j] || abs(j%W-i%W)>1)continue
                    covered[j]=true;colors[j]=colors[i];wave.add(j)
                }
            }
            Crayon.texture(m+eyes,colors,BooleanArray(colors.size))
        }
        gl.save(file,surfaceTexture,scale,center,midY)
        val crop=Bitmap.createBitmap(texture,left*Crayon.SCALE,top*Crayon.SCALE,
            (right-left+1)*Crayon.SCALE,(bottom-top+1)*Crayon.SCALE)
        thumbnail.outputStream().use { crop.compress(Bitmap.CompressFormat.PNG,100,it) }
        return Baked((bottom+1-midY)*scale,view.heading,center,midY,scale)
    }
}

private class FishGlb(val view:MeshView,val sculpt:AnimalSculpt?) {
    val kind get()=view.subject.kind
    private val pos=ArrayList<Float>()
    fun quad(p:Array<FloatArray>){
        for(j in intArrayOf(0,1,2,0,2,3)){
            p[j].forEach(pos::add)
        }
    }
    fun save(file:File,texture:Bitmap,scale:Float,center:Float,midY:Float){
        val n=sculpt?.vertices?.size ?: (pos.size/3)
        val chunk=java.io.ByteArrayOutputStream()
        val views=JSONArray();val access=JSONArray()
        fun block(bytes:ByteArray,type:Int,count:Int,shape:String,extra:String=""):Int{
            val offset=chunk.size();chunk.write(bytes);while(chunk.size()%4!=0)chunk.write(0)
            views.put(org.json.JSONObject("""{"buffer":0,"byteOffset":$offset,"byteLength":${bytes.size}}"""))
            access.put(org.json.JSONObject("""{"bufferView":${views.length()-1},"componentType":$type,"count":$count,"type":"$shape"$extra}"""))
            return access.length()-1
        }
        fun floats(v:List<Float>)=ByteBuffer.allocate(v.size*4).order(ByteOrder.LITTLE_ENDIAN).apply{v.forEach{putFloat(it)}}.array()
        val projected=sculpt?.vertices?.flatMap{listOf(it.point.x,it.point.y,it.point.z)} ?: if(!view.top)pos else ArrayList<Float>(pos.size).also{p->
            for(i in 0 until n){p.add(pos[3*i]);p.add(pos[3*i+2]);p.add(-pos[3*i+1])}
        }
        val bounds=(0..2).map{axis->(0 until n).map{projected[it*3+axis]}}
        block(floats(projected),5126,n,"VEC3", ""","min":${bounds.map{it.min()}},"max":${bounds.map{it.max()}}""")
        val uv=ArrayList<Float>(n*2)
        val joints=ByteArray(n*4)
        val weights=ArrayList<Float>(n*4)
        for(i in 0 until n){
            val vertex=sculpt?.vertices?.get(i)
            val x=vertex?.point?.x ?: pos[i*3]
            val y=if(vertex==null)pos[i*3+1] else if(view.top)-vertex.point.z else vertex.point.y
            uv.add(((x/scale+center)/FishArt.W).coerceIn(.001f,.999f));uv.add(((midY-y/scale)/FishArt.H).coerceIn(.001f,.999f))
            val (j,w)=if(vertex!=null)vertex.joint to vertex.weight else view.influence(x/scale+center,midY-y/scale,pos[i*3+2]<0)
            joints[i*4+1]=j.toByte()
            weights.addAll(listOf(1-w,w,0f,0f))
        }
        block(floats(uv),5126,n,"VEC2")
        block(joints,5121,n,"VEC4");block(floats(weights),5126,n,"VEC4")
        val bones=view.bones.indices
        val matrices=mutableListOf<Float>()
        val nodes=JSONArray("""[{"children":[1,2]},{"mesh":0,"skin":0}]""")
        for(joint in bones){
            val (u,v)=view.pivot(joint)
            val socket=sculpt?.sockets?.get(joint)
            val x=socket?.x ?: ((u-center)*scale);val rawY=(midY-v)*scale
            val y=socket?.y ?: if(view.top)0f else rawY
            val z=socket?.z ?: if(view.top)-rawY else 0f
            val matrix=MutableList(16){if(it%5==0)1f else 0f}
            matrix[12]=-x;matrix[13]=-y;matrix[14]=-z;matrices.addAll(matrix)
            val node=org.json.JSONObject().put("name",view.bones[joint]).put("translation",JSONArray(listOf(x,y,z)))
            if(joint==0 && bones.last>0)node.put("children",JSONArray((1..bones.last).map{it+2}))
            nodes.put(node)
        }
        block(floats(matrices),5126,bones.count(),"MAT4")
        var anim=""
        if(kind.clip.isNotEmpty()){
            val times=(0..8).map{kind.period*it/8}
            val time=block(floats(times),5126,times.size,"SCALAR",""", "min":[0],"max":[${kind.period}]""")
            val samplers=JSONArray();val channels=JSONArray()
            for(j in 1..bones.last){
                val rotation=(0..8).flatMap{i->
                    val phase=when(kind){ReefKind.OCTOPUS->j*.72;ReefKind.SEAWEED->j*.55;ReefKind.HUMAN->j*Math.PI;else->0.0}
                    val amplitude=when(kind){ReefKind.CORAL->0f;ReefKind.OCTOPUS->.23f;ReefKind.FISH->.24f;ReefKind.SEAWEED->.12f;ReefKind.TURTLE->if(j<=2).27f else -.27f;ReefKind.HUMAN->.23f}
                    val a=sin((i%8)*Math.PI/4+phase).toFloat()*amplitude
                    val v=sin(a)
                    val socket=sculpt?.sockets?.get(j)
                    if(kind==ReefKind.OCTOPUS && socket!=null){
                        val axis=Point3(-socket.z,0f,socket.x).unit()
                        listOf(axis.x*v,0f,axis.z*v,cos(a))
                    }else when{view.top && kind==ReefKind.TURTLE->listOf(view.turtle!!.dx*v,0f,view.turtle.dy*v,cos(a));view.top && kind!=ReefKind.FISH->listOf(0f,v,0f,cos(a));kind==ReefKind.FISH->listOf(0f,v,0f,cos(a));kind==ReefKind.TURTLE->listOf(0f,0f,v,cos(a));else->listOf(0f,0f,v,cos(a))}
                }
                val output=block(floats(rotation),5126,9,"VEC4")
                samplers.put(org.json.JSONObject("""{"input":$time,"output":$output}"""))
                channels.put(org.json.JSONObject("""{"sampler":${j-1},"target":{"node":${j+2},"path":"rotation"}}"""))
            }
            anim=""" "animations":[{"name":"${kind.clip}","samplers":$samplers,"channels":$channels}],"""
        }
        var colorAttribute=""
        val parts=JSONArray()
        if(sculpt!=null){
            val shade=block(floats(sculpt.vertices.flatMap{listOf(it.shade,it.shade,it.shade)}),5126,n,"VEC3")
            colorAttribute=""", "COLOR_0":$shade"""
            for(p in sculpt.surfaces)parts.put(org.json.JSONObject().put("name",p.name).put("first",p.first).put("count",p.count))
        }
        val png=java.io.ByteArrayOutputStream()
        texture.compress(Bitmap.CompressFormat.PNG,100,png)
        val imageView=views.length()
        views.put(org.json.JSONObject("""{"buffer":0,"byteOffset":${chunk.size()},"byteLength":${png.size()}}"""))
        chunk.write(png.toByteArray());while(chunk.size()%4!=0)chunk.write(0)
        val json="""{"asset":{"version":"2.0","extras":{"kind":"$kind","view":"${view.subject.view}","heading":${view.heading},"surfaces":$parts}},"extensionsUsed":["KHR_materials_unlit"],"scene":0,"scenes":[{"nodes":[0]}],"nodes":$nodes,"skins":[{"joints":${bones.map{it+2}},"inverseBindMatrices":4}],$anim"images":[{"bufferView":$imageView,"mimeType":"image/png"}],"textures":[{"source":0}],"materials":[{"doubleSided":true,"pbrMetallicRoughness":{"metallicFactor":0,"baseColorTexture":{"index":0}},"extensions":{"KHR_materials_unlit":{}}}],"meshes":[{"primitives":[{"attributes":{"POSITION":0,"TEXCOORD_0":1,"JOINTS_0":2,"WEIGHTS_0":3$colorAttribute},"material":0}]}],"buffers":[{"byteLength":${chunk.size()}}],"bufferViews":$views,"accessors":$access}"""
        val j=json.toByteArray();val padded=(j.size+3)/4*4
        val out=ByteBuffer.allocate(28+padded+chunk.size()).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(0x46546c67).putInt(2).putInt(out.capacity()).putInt(padded).putInt(0x4e4f534a).put(j)
        while(out.position()<20+padded)out.put(32)
        out.putInt(chunk.size()).putInt(0x004e4942).put(chunk.toByteArray());file.writeBytes(out.array())
    }
}

