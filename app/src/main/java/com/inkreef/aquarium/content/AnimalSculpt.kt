package com.inkreef.aquarium.content

import kotlin.math.*

internal data class Point3(val x:Float,val y:Float,val z:Float){
    operator fun plus(b:Point3)=Point3(x+b.x,y+b.y,z+b.z)
    operator fun minus(b:Point3)=Point3(x-b.x,y-b.y,z-b.z)
    operator fun times(k:Float)=Point3(x*k,y*k,z*k)
    fun cross(b:Point3)=Point3(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x)
    fun unit():Point3{val d=sqrt(x*x+y*y+z*z);return this*(1f/max(d,.00001f))}
}
internal data class SculptVertex(val point:Point3,val joint:Int,val weight:Float,val shade:Float)
internal data class SurfaceRange(val name:String,val first:Int,val count:Int)

/** One right-handed model frame for the body and the skeleton. All four hips or
 * eight arm sockets have distinct positions even when they overlap on the paper. */
internal class AnimalSculpt(val view:MeshView,val width:Float,val height:Float,val scale:Float,
    val center:Float,val mid:Float,val silhouette:List<Int>){
    val vertices=ArrayList<SculptVertex>()
    val surfaces=mutableListOf<SurfaceRange>()
    val sockets=MutableList(view.bones.size){Point3(0f,0f,0f)}
    private var joint=0
    private val top=view.top
    private val turtle=view.turtle
    private val forward=when{
        turtle!=null->Point3(turtle.dx,0f,turtle.dy)
        view.subject.mirror->Point3(-1f,0f,0f)
        else->Point3(1f,0f,0f)
    }
    private val across=Point3(-forward.z,0f,forward.x)
    private val up=Point3(0f,1f,0f)
    private val light=Point3(-.38f,.83f,.41f).unit()
    private val tau=(2*PI).toFloat()
    private fun axis(x:Float,y:Float,z:Float)=forward*x+up*y+across*z
    private fun vertex(p:Point3,n:Point3,w:Float=1f,tint:Float=1f):SculptVertex{
        val normal=n.unit()
        val diffuse=normal.x*light.x+normal.y*light.y+normal.z*light.z
        return SculptVertex(p,joint,if(joint==0)0f else w,(.68f+.31f*diffuse).coerceIn(.39f,1f)*tint)
    }
    private fun sheet(name:String,rows:Int,cols:Int,at:(Float,Float)->SculptVertex){
        val first=vertices.size
        val grid=Array(rows+1){i->Array(cols+1){j->at(i.toFloat()/rows,(j%cols)*tau/cols)}}
        for(i in 0 until rows)for(j in 0 until cols){
            val a=grid[i][j];val b=grid[i+1][j];val c=grid[i+1][j+1];val d=grid[i][j+1]
            vertices.addAll(listOf(a,b,c,a,c,d))
        }
        surfaces.add(SurfaceRange(name,first,vertices.size-first))
    }
    // Separate upper and lower polar radii create a deep dome over a shallow plastron.
    private fun ellipsoid(name:String,at:Point3,rx:Float,upper:Float,rz:Float,lower:Float=upper,tint:Float=1f,rows:Int=12,cols:Int=24){
        sheet(name,rows,cols){s,a->
            val lat=(s-.5f)*PI.toFloat();val h=sin(lat);val r=cos(lat)
            val ry=if(h>=0)upper else lower
            val off=axis(rx*r*cos(a),ry*h,rz*r*sin(a))
            vertex(at+off,axis(r*cos(a)/rx,h/ry,r*sin(a)/rz),tint=tint)
        }
    }
    private fun tube(name:String,at:(Float)->Point3,radius:(Float)->Float,flat:Float,segments:Int=12){
        sheet(name,segments,12){s,a->
            val tangent=(at(min(1f,s+.004f))-at(max(0f,s-.004f))).unit()
            val lateral=tangent.cross(up).unit()
            val vertical=lateral.cross(tangent).unit()
            val normal=lateral*cos(a)+vertical*(sin(a)/flat)
            vertex(at(s)+(lateral*cos(a)+vertical*(sin(a)*flat))*radius(s),normal,(s*3.5f).coerceAtMost(1f))
        }
    }
    fun build():AnimalSculpt{
        if(view.subject.kind==ReefKind.TURTLE)buildTurtle() else buildOctopus()
        check(vertices.size / 3 < 8_000) { "Sculpt exceeds triangle budget" }
        return this
    }
    private fun buildTurtle(){
        val body=if(turtle!=null)Point3((turtle.cx-center)*scale,0f,(turtle.cy-mid)*scale)
            else axis(-width*.105f,-height*.17f,0f)
        val long=if(turtle!=null)(turtle.along*scale).coerceIn(.066f,.119f) else width*.365f
        val wide=if(turtle!=null)(turtle.across*scale).coerceIn(long*.70f,long*.95f) else long*.79f
        val dome=wide*.98f
        ellipsoid("Carapace",body,long,dome,wide,wide*.17f,rows=20,cols=36)
        ellipsoid("ShellRim",body-up*(wide*.025f),long*1.012f,wide*.065f,wide*1.012f,wide*.075f,.86f,rows=8,cols=36)
        val headRadius=long*.255f
        val neckEnd=body+axis(long*1.21f,wide*.21f,0f)
        tube("Neck",{s->body+axis(long*(.79f+.46f*s),wide*(.02f+.19f*s),0f)},{headRadius*.72f},.9f,segments=8)
        ellipsoid("Head",neckEnd,headRadius*1.28f,headRadius,headRadius*.96f)
        for(side in listOf(-1f,1f)){
            val eye=neckEnd+axis(headRadius*.53f,headRadius*.41f,side*headRadius*.72f)
            ellipsoid("Eye"+side,eye,headRadius*.17f,headRadius*.17f,headRadius*.14f,tint=.20f,rows=6,cols=12)
        }
        for(j in 1..4){
            joint=j
            val front=if(j%2==0)1f else -1f
            val side=if(j>2)1f else -1f
            val hip=body+axis(front*long*.49f,-wide*.045f,side*wide*.60f)
            sockets[j]=hip
            fun path(s:Float)=hip+axis(front*long*(.33f*s+.12f*s*s),
                -wide*(.26f*sin(s*PI.toFloat()*.8f)+.14f*s),side*wide*(.64f*s+.12f*sin(s*PI.toFloat())))
            tube("Leg$j",::path,{s->long*(.164f-.057f*s)},.86f)
            ellipsoid("Foot$j",path(1f),long*.181f,long*.083f,long*.151f,rows=8,cols=16)
        }
    }
    private fun buildOctopus(){
        val span=max(width,height)
        val r=if(top)span*.234f else min(width*.32f,height*.318f)
        val ctr=if(top)Point3(0f,r*.90f,0f) else Point3(0f,height*.5f-r,0f)
        ellipsoid("Mantle",ctr,r,r,r,rows=20,cols=36)
        if(!top){
            val visible=if(view.subject.view==ArtView.FRONT)listOf(-1f,1f) else listOf(if(view.subject.mirror)-1f else 1f)
            for(side in visible){
                val eye=ctr+Point3(side*r*.43f,-r*.07f,r*.88f)
                ellipsoid("Eye"+side,eye,r*.13f,r*.15f,r*.10f,tint=.18f,rows=6,cols=12)
            }
        }
        for(j in 1..8){
            joint=j
            val angle=(j-1)*tau/8+.17f
            val radial=Point3(cos(angle),0f,sin(angle));val tangent=Point3(-radial.z,0f,radial.x)
            val start=ctr-up*(r*.72f)+radial*(r*.57f)
            sockets[j]=start
            val endRadius=if(top){
                val reach=silhouette.mapNotNull{i->
                    val x=(i%FishArt.W+.5f-center)*scale;val z=(i/FishArt.W+.5f-mid)*scale
                    val longitudinal=x*radial.x+z*radial.z
                    if(longitudinal>0 && abs(x*tangent.x+z*tangent.z)<longitudinal*.39f)longitudinal else null
                }.maxOrNull() ?: span*.46f
                reach.coerceIn(span*.35f,span*.61f)
            }else width*(.48f+.042f*sin(j*2.1f))
            val curl=if(j%3==1)-1f else 1f
            fun path(s:Float):Point3{
                val reach=(endRadius-r*.57f)*(s+.18f*sin(s*PI.toFloat()))
                val fall=if(top)r*(.23f*sin(s*PI.toFloat())+.09f*s)
                    else (height*.5f+start.y)*(.79f*sin(s*PI.toFloat()*.65f)+.18f*s)
                return start+radial*reach+tangent*(curl*r*(.20f*sin(2*PI.toFloat()*s)+.52f*s*s))-up*fall+
                    up*(r*.22f*s.pow(5))
            }
            tube("Arm$j",::path,{s->r*.226f*(1f-s).pow(.72f)},.9f,segments=20)
        }
    }
}

