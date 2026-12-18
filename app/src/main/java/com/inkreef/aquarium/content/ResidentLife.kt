package com.inkreef.aquarium.content

import com.pico.spatial.core.math.Vector3
import org.json.JSONArray
import kotlin.math.*
import kotlin.random.Random

internal fun distance(a:Vector3,b:Vector3)=sqrt((a.x-b.x)*(a.x-b.x)+(a.y-b.y)*(a.y-b.y)+(a.z-b.z)*(a.z-b.z))
internal fun along(p:Vector3,d:Vector3,k:Float)=Vector3(p.x+d.x*k,p.y+d.y*k,p.z+d.z*k)
internal fun direction(a:Vector3,b:Vector3):Vector3{
    val n=distance(a,b).coerceAtLeast(.00001f)
    return Vector3((b.x-a.x)/n,(b.y-a.y)/n,(b.z-a.z)/n)
}

internal class SwimArea {
    private var mesh=emptyList<Vector3>()
    private var weights=FloatArray(0)
    private var centers=emptyList<Vector3>()
    var ceiling=Float.POSITIVE_INFINITY
    fun update(floor:JSONArray){
        mesh=(0 until floor.length()).map{val a=floor.getJSONArray(it); Vector3(a.getDouble(0).toFloat(),a.getDouble(1).toFloat(),a.getDouble(2).toFloat())}
        centers=mesh.chunked(3).filter{it.size==3}.map{Vector3((it[0].x+it[1].x+it[2].x)/3f,0f,(it[0].z+it[1].z+it[2].z)/3f)}
        var total=0f
        weights=FloatArray(mesh.size/3){i->
            val a=mesh[i*3];val b=mesh[i*3+1];val c=mesh[i*3+2]
            total+=abs((b.x-a.x)*(c.z-a.z)-(c.x-a.x)*(b.z-a.z));total
        }
    }
    fun floor(x:Float,z:Float):Float?{
        for(i in 0 until mesh.size-2 step 3){
            val a=mesh[i];val b=mesh[i+1];val c=mesh[i+2]
            val det=(b.z-c.z)*(a.x-c.x)+(c.x-b.x)*(a.z-c.z)
            if(abs(det)<1e-7f)continue
            val u=((b.z-c.z)*(x-c.x)+(c.x-b.x)*(z-c.z))/det
            val v=((c.z-a.z)*(x-c.x)+(a.x-c.x)*(z-c.z))/det
            if(u>=-.0001f && v>=-.0001f && u+v<=1.0001f)return u*a.y+v*b.y+(1-u-v)*c.y
        }
        return null
    }
    fun clamp(p:Vector3,base:Float?=null):Vector3?{
        val f=floor(p.x,p.z) ?: return null
        val y=if(base!=null) f+base else p.y.coerceIn(f+.18f,min(ceiling-.18f,f+2.3f).coerceAtLeast(f+.18f))
        return Vector3(p.x,y,p.z)
    }
    fun playerGoal(p:Vector3):Vector3?{
        clamp(p)?.let{return it}
        var best:Vector3?=null;var shortest=Float.MAX_VALUE
        for(i in 0 until mesh.size-2 step 3)for(j in 0..2){
            val a=mesh[i+j];val b=mesh[i+(j+1)%3];val dx=b.x-a.x;val dz=b.z-a.z
            val t=(((p.x-a.x)*dx+(p.z-a.z)*dz)/(dx*dx+dz*dz).coerceAtLeast(.00001f)).coerceIn(0f,1f)
            val c=centers[i/3]
            val q=Vector3(.98f*(a.x+t*dx)+.02f*c.x,p.y,.98f*(a.z+t*dz)+.02f*c.z)
            val gap=distance(q,p)
            if(gap<shortest){best=q;shortest=gap}
        }
        return best?.let{clamp(it)}
    }
    fun detour(from:Vector3,to:Vector3):Vector3?{
        val nodes=listOf(from)+centers+to
        val parent=IntArray(nodes.size){-1};parent[0]=0
        val queue=ArrayDeque<Int>();queue.add(0)
        while(queue.isNotEmpty()){
            val here=queue.removeFirst()
            for(i in 1 until nodes.size)if(parent[i]<0 && reachable(nodes[here],nodes[i])){
                parent[i]=here
                if(i==nodes.lastIndex){
                    var first=i
                    while(parent[first]!=0)first=parent[first]
                    val p=nodes[first];return Vector3(p.x,to.y,p.z)
                }
                queue.add(i)
            }
        }
        return null
    }
    fun pointAtFloor(origin:Vector3,ray:Vector3):Vector3?{
        if(ray.y>=-.025f)return null
        for(i in 1..120){
            val p=along(origin,ray,i*.05f)
            val floorY=floor(p.x,p.z) ?: continue
            if(p.y<=floorY)return Vector3(p.x,floorY,p.z)
        }
        return null
    }
    fun sample(r:Random):Vector3?{
        val total=weights.lastOrNull() ?: return null
        if(total<=0f)return null
        val draw=r.nextFloat()*total
        val i=weights.indexOfFirst{it>draw}.coerceAtLeast(0)*3
        val a=mesh[i];val b=mesh[i+1];val c=mesh[i+2]
        val u=sqrt(r.nextFloat());val v=r.nextFloat()
        val x=(1-u)*a.x+u*(1-v)*b.x+u*v*c.x
        val z=(1-u)*a.z+u*(1-v)*b.z+u*v*c.z
        val f=floor(x,z) ?: return null
        return Vector3(x,f+.23f+r.nextFloat()*(min(ceiling-f-.45f,1.95f).coerceAtLeast(.02f)),z)
    }
    fun reachable(a:Vector3,b:Vector3):Boolean{
        val n=ceil(hypot(b.x-a.x,b.z-a.z)/.12f).toInt().coerceAtLeast(1)
        return (1..n).all { val t=it.toFloat()/n;floor(a.x+(b.x-a.x)*t,a.z+(b.z-a.z)*t)!=null }
    }
}

internal class ResidentLife(val id:String,val kind:ReefKind,var pos:Vector3) {
    private val rng=Random(id.hashCode())
    var destination:Vector3?=null
    private var retry=0f
    private var route:Vector3?=null
    private var routeTime=0f
    var yaw=0f
    var drawnToFood=false
    fun advance(dt:Float,area:SwimArea,others:List<ResidentLife>,override:Vector3?,hurry:Float=0f){
        if(kind.rooted || dt<=0)return
        retry-=dt
        if(override==null && (destination==null || distance(pos,destination!!)<.14f || retry<=0f)){
            var best:Vector3?=null;var score=-1f
            repeat(10){
                val p=area.sample(rng)
                if(p!=null && area.reachable(pos,p)){
                    val space=others.asSequence().filter{it!==this && !it.kind.rooted}.minOfOrNull{distance(it.destination ?: it.pos,p)} ?: 2f
                    val value=min(space,2f)+min(distance(pos,p),3f)*.45f
                    if(value>score){best=p;score=value}
                }
            }
            destination=best;retry=if(best==null).8f else 10f+rng.nextFloat()*8f
        }
        routeTime-=dt
        if(override==null)route=null
        else if(routeTime<=0f || route?.let{distance(it,pos)<.10f}==true){
            route=if(area.reachable(pos,override))null else area.detour(pos,override)
            routeTime=1f
        }
        val goal=route ?: override ?: destination ?: return
        val dist=distance(pos,goal)
        if(dist<.035f)return
        val speed=if(hurry>0f)max(.52f,hurry) else when(kind){ReefKind.TURTLE->.23f;ReefKind.OCTOPUS->.27f;ReefKind.HUMAN->.20f;else->.38f}*(if(override!=null)1.75f else 1f)
        var d=direction(pos,goal)
        if(override==null){
            var sx=0f;var sz=0f
            for(o in others)if(o!==this){
                val gap=distance(pos,o.pos)
                if(gap in .001f.. .34f){val k=(.34f-gap)*2f/gap;sx+=(pos.x-o.pos.x)*k;sz+=(pos.z-o.pos.z)*k}
            }
            d=direction(Vector3.ZERO,Vector3(d.x+sx,d.y,d.z+sz))
        }
        val next=area.clamp(along(pos,d,min(dist,speed*dt)))
        if(next==null){destination=null;return}
        val dx=next.x-pos.x;val dz=next.z-pos.z
        if(abs(dx)+abs(dz)>.00001f){
            val desired=atan2(-dz,dx)*57.29578f
            yaw+=((desired-yaw+540f)%360f-180f).coerceIn(-140f*dt,140f*dt)
            yaw=(yaw+360f)%360f
        }
        pos=next
    }
}

