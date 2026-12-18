package com.inkreef.aquarium.content

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.util.Log
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.*
import kotlin.random.Random

internal class ReefGeometry {
    val points=ArrayList<Vector3>()
    val uv=ArrayList<Vector2>()
    val indices=ArrayList<Int>()
    val faces get()=indices.size/3
    fun vertex(p:Vector3,u:Float,v:Float):Int {
        points.add(p);uv.add(Vector2(u,v));return points.lastIndex
    }
    fun tri(a:Int,b:Int,c:Int){indices.add(a);indices.add(b);indices.add(c)}
    fun model()=MeshModel(points,indices,
        List(points.size){Vector3(0f,1f,0f)},emptyList(),uv)
    fun mesh(name:String)=MeshResource.createWithMeshModel(model(),name=name).also{it.toGlobal()}
    fun stamp(model:ReefGeometry,x:Float,y:Float,z:Float,scale:Float,angle:Float){
        val first=points.size;val c=cos(angle)*scale;val s=sin(angle)*scale
        for(p in model.points)points.add(Vector3(x+p.x*c-p.z*s,y+p.y*scale,z+p.x*s+p.z*c))
        uv.addAll(model.uv)
        for(i in model.indices)indices.add(first+i)
    }
}

internal class ReefHabitat(private val root:Entity,private val board:Entity,private val blockers:FurnitureOcclusion,private val assets:AssetManager){
    private val textures=mutableListOf<TextureResource>()
    private val materials=mutableListOf<UnlitMaterial>()
    private val floorMeshes=mutableListOf<Pair<Entity,MeshResource>>()
    private val floors=linkedMapOf<UUID,List<Vector3>>()
    private val ceilings=linkedMapOf<UUID,List<Vector3>>()
    private var swell:LagoonSwell?=null
    private val sand=(0..7).map{texture("sand$it.jpg")}
    private val waterMat=material(texture("ripples.jpg","azure"))
    private val sandMat=material(sand[0]).apply{setBaseColor(Color4(.32f,.72f,1f,1f))}
    private val reefMat=material(texture("reef.png","azure"))
    private val templates=(0..7).map{read("patch$it")}
    private val gardens=mapOf(-1 to CoralGarden.build(-1),1 to CoralGarden.build(1))
    private val light=UnderwaterLight(root,texture("depth.png","azure"),texture("sunbeam.png","azure"))
    private val bubbles=BubbleVents(root,texture("bubble.png"))
    private val shoal=read("shoal").mesh("reef-shoal")
    private var schoolSites=emptyList<Vector3>()
    private val schools=mutableListOf<Entity>()
    private var footprintRevision=-1
    private var dirty=false
    private var rebuildAt=0f
    private var frame=-1
    private var motionAt=0f

    private fun texture(name:String,folder:String="shallows"):TextureResource{
        val image=assets.open("$folder/$name").use{requireNotNull(BitmapFactory.decodeStream(it))}
        return try{TextureResource.create(image).also{it.toGlobal();textures+=it}}finally{image.recycle()}
    }
    private fun material(texture:TextureResource)=UnlitMaterial.create().apply {
        toGlobal();setCullingMode(MaterialCullingMode.NONE);setBaseColorTexture(texture);materials.add(this)
    }
    private fun read(name:String):ReefGeometry {
        val b=ByteBuffer.wrap(assets.open("shallows/$name.mesh").use{it.readBytes()}).order(ByteOrder.LITTLE_ENDIAN)
        val verts=b.int;val count=b.int;val g=ReefGeometry()
        repeat(verts){g.vertex(Vector3(b.float,b.float,b.float),b.float,b.float)}
        repeat(count){g.indices+=b.short.toInt() and 65535}
        return g
    }
    fun updateSurface(id:UUID,label:String,points:List<Vector3>){
        update(floors,id,if(label=="FLOOR")points else emptyList())
        update(ceilings,id,if(label=="CEILING")points else emptyList())
    }
    private fun update(tracked:MutableMap<UUID,List<Vector3>>,id:UUID,triangleVertices:List<Vector3>){
        if(triangleVertices.isEmpty()){
            if(tracked.remove(id)!=null)dirty=true
        }else {
            val old=tracked[id]
            if(old==null || old.size!=triangleVertices.size || old.indices.any{distance(old[it],triangleVertices[it])>.008f}){
                tracked[id]=triangleVertices;dirty=true
            }
        }
    }
    fun tick(time:Float,eye:Vector3?){
        if(blockers.footprintRevision!=footprintRevision){footprintRevision=blockers.footprintRevision;dirty=true}
        if(dirty && time>=rebuildAt){rebuild();dirty=false;rebuildAt=time+.6f}
        val next=(time*5).toInt()%8
        if(next!=frame){frame=next;sandMat.setBaseColorTexture(sand[next])}
        if(time<motionAt)return
        motionAt=time+1f/20f
        swell?.update(time);light.tick(eye,time);bubbles.tick(time)
        for((i,e) in schools.withIndex()){
            val t=time*.24f+i*2.12f;val p=schoolSites[i]
            e.move(p.x+.3f*cos(t),p.y+.10f*sin(time*.43f+i),p.z+.3f*sin(t))
            e.pose.setEulerAngles(EulerAngles(0f,-t*57.29578f-90f,0f))
        }
    }
    fun fitLighting(top:Float){bubbles.top(top)}
    private fun rebuild(){
        val triangles=floors.values.flatten().chunked(3).filter{it.size==3}
        val ground=ReefGeometry();val reef=ReefGeometry();val water=ReefGeometry()
        val overhead=ceilings.values.flatten().chunked(3).filter{it.size==3}
        val roof=ReefFloorPlan(overhead,populate=false)
        val plan=ReefFloorPlan(triangles,board.convertPositionTo(Vector3(-.75f,0f,-1.55f),root),blockers::available)
        val tile=max(1.65f,plan.span/22f)
        for(t in triangles)tileTriangle(ground,t,tile,.018f)
        for(t in overhead)tileTriangle(water,t,max(4.4f,roof.span/6f),-.042f,5)
        val beds=CoralGarden.sites(plan)
        for((p,scale) in beds){
            val side=if(p.x<0)-1 else 1
            val garden=gardens.getValue(side)
            if(reef.faces+garden.faces<=CoralGarden.REEF_BUDGET)
                reef.stamp(garden,p.x,p.y+.015f,p.z,scale,side*.30f)
        }
        for((seed,p) in plan.sites.shuffled(Random(8341))){
            if(beds.any{(q,k)->hypot(q.x-p.x,q.z-p.z)<CoralGarden.FOOTPRINT*k+.32f})continue
            val r=Random(seed xor 3121);val shape=templates[r.nextInt(templates.size)]
            if(reef.faces+shape.faces>CoralGarden.REEF_BUDGET)continue
            var scale=.68f+r.nextFloat()*.50f
            val reach=shape.points.maxOf{sqrt(it.x*it.x+it.z*it.z)}
            if(!plan.fits(p,reach*scale))scale*=.54f
            if(plan.fits(p,reach*scale))reef.stamp(shape,p.x,p.y+.003f,p.z,scale,r.nextFloat()*6.2832f)
        }
        bubbles.place(plan.vents)
        val shaftFaces=light.layout(ground,water,plan,roof)
        schoolSites=plan.vents.filter{plan.fits(it,.83f)}.take(3).mapNotNull{p->
            val top=roof.height(p.x,p.z) ?: (p.y+2.4f)
            if(top-p.y<.8f)null else Vector3(p.x,p.y+min(1.3f,(top-p.y)*.55f),p.z)
        }
        while(schools.size>schoolSites.size)schools.removeAt(schools.lastIndex).destroy()
        while(schools.size<schoolSites.size){
            val e=ModelEntity(shoal,reefMat);root.addChild(e);e.pose.setScaleVector(Vector3(.36f));schools+=e
        }
        clearFloor()
        for((g,m) in listOf(ground to sandMat,reef to reefMat,water to waterMat))if(g.faces>0){
            val mesh=g.mesh(when(g){ground->"tracked-sand";water->"tracked-ceiling-water";else->"tracked-reef-beds"})
            val entity=ModelEntity(mesh,m);root.addChild(entity);floorMeshes+=entity to mesh
            if(g===water)swell=LagoonSwell(g,entity.components[ModelComponent::class.java]!!)
        }
        Log.i("InkReefHabitat","floorPlanes="+floors.size+" sand="+ground.faces+" foreground="+reef.faces+" gardens="+beds.size+" ceilingPlanes="+ceilings.size+" ceiling="+water.faces+" waveVertices="+water.points.size+" schools="+schools.size*750+" fog="+(water.faces+ground.faces)+" shafts="+shaftFaces+" vents="+plan.vents.size+" bubbles="+(plan.vents.size*64)+" areaM2="+plan.area+" sources="+plan.vents.joinToString { p->"("+p.x+","+p.y+","+p.z+")" })
    }
    private fun clip(polygon:List<Vector3>,axis:Int,edge:Float,sign:Int):List<Vector3>{
        if(polygon.isEmpty())return polygon
        fun offset(p:Vector3)=((if(axis==0)p.x else p.z)-edge)*sign
        val out=ArrayList<Vector3>();var a=polygon.last();var da=offset(a)
        for(b in polygon){
            val db=offset(b)
            if((da<0)!=(db<0)){
                val f=da/(da-db);out+=Vector3(a.x+(b.x-a.x)*f,a.y+(b.y-a.y)*f,a.z+(b.z-a.z)*f)
            }
            if(db>=0)out+=b
            a=b;da=db
        }
        return out
    }
    private fun tileTriangle(g:ReefGeometry,world:List<Vector3>,period:Float,bias:Float,subdivisions:Int=1){
        // Clip in a translated, rotated lattice. Do not put a mirror line at eye-space x=0.
        val angle=if(bias<0f).21f else -.31f
        val c=cos(angle);val s=sin(angle)
        val tx=period*.46f;val tz=period*.19f
        val t=world.map{p->Vector3(p.x*c-p.z*s+tx,p.y,p.x*s+p.z*c+tz)}
        val tile=period/subdivisions
        for(i in floor(t.minOf{it.x}/tile).toInt()..floor(t.maxOf{it.x}/tile).toInt()){
            val strip=clip(clip(t,0,i*tile,1),0,(i+1)*tile,-1)
            if(strip.size<3)continue
            for(j in floor(strip.minOf{it.z}/tile).toInt()..floor(strip.maxOf{it.z}/tile).toInt()){
                val poly=clip(clip(strip,1,j*tile,1),1,(j+1)*tile,-1)
                if(poly.size<3)continue
                val first=g.points.size
                for(p in poly){
                    val col=Math.floorDiv(i,subdivisions);val row=Math.floorDiv(j,subdivisions)
                    val u=(p.x/period-col).coerceIn(0f,1f);val v=(p.z/period-row).coerceIn(0f,1f)
                    val x=p.x-tx;val z=p.z-tz
                    g.vertex(Vector3(x*c+z*s,p.y+bias,z*c-x*s),if(col and 1==0)u else 1-u,if(row and 1==0)v else 1-v)
                }
                for(k in 1 until poly.size-1)g.tri(first,first+k,first+k+1)
            }
        }
    }
    private fun clearFloor(){for((entity,mesh) in floorMeshes){entity.destroy();mesh.close()};floorMeshes.clear();swell?.close();swell=null}
    fun close(){clearFloor();bubbles.close();light.close();schools.forEach{it.destroy()};shoal.close();materials.forEach{it.close()};textures.forEach{it.close()}}
}

