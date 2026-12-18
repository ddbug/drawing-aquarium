package com.inkreef.aquarium.content

import kotlin.math.*

internal class MeshView(val subject:Subject,cells:List<Int>,val turtle:TurtleForm?){
    val top=subject.view==ArtView.TOP
    private val c=cos(subject.angle);private val s=sin(subject.angle)
    private val sign=if(subject.mirror)-1f else 1f
    private fun oriented(x:Float,y:Float)=(x*c-y*s)*sign to x*s+y*c
    private val coords=cells.map{oriented(it%FishArt.W+.5f,it/FishArt.W+.5f)}
    private val left=coords.minOf{it.first};private val right=coords.maxOf{it.first}
    private val upper=coords.minOf{it.second};private val lower=coords.maxOf{it.second}
    val heading:Float=turtle?.yaw ?: ((subject.angle*180f/PI.toFloat())+if(subject.mirror)180f else 0f)
    private fun normalized(x:Float,y:Float):Pair<Float,Float>{
        val (u,v)=oriented(x,y)
        return (u-(right+left)*.5f)/(right-left+1) to ((lower+upper)*.5f-v)/(lower-upper+1)
    }
    private fun pixel(u:Float,v:Float):Pair<Float,Float>{
        val rx=(u*(right-left+1)+(right+left)*.5f)*sign;val ry=(lower+upper)*.5f-v*(lower-upper+1)
        return rx*c+ry*s to -rx*s+ry*c
    }
    private fun radial(j:Int)=((j-1)*PI/4).toFloat()
    val bones=when{
        top && subject.kind==ReefKind.HUMAN->listOf("HeadAndBody","LeftArm","RightArm")
        else->subject.kind.bones
    }
    fun influence(x:Float,y:Float,far:Boolean):Pair<Int,Float>{
        turtle?.let{return it.limb(x,y)}
        val (u,v)=normalized(x,y)
        if(top && subject.kind==ReefKind.OCTOPUS){
            val sector=((atan2(v,u)/(PI.toFloat()/4)).roundToInt()+8)%8
            return sector+1 to ((hypot(u,v)-.14f)/.30f).coerceIn(0f,1f)
        }
        if(top && subject.kind==ReefKind.HUMAN)return (if(u<0)1 else 2) to ((abs(u)-.21f)/.23f).coerceIn(0f,1f)
        if(subject.kind==ReefKind.TURTLE && !top){
            val j=(if(u<0)1 else 2)+(if(far)2 else 0)
            return j to ((-.19f-v)/.28f).coerceIn(0f,1f)
        }
        return subject.kind.influence(u,v)
    }
    fun pivot(j:Int):Pair<Float,Float>{
        turtle?.let{return it.anchor(j)}
        val (u,v)=when{
            j==0 -> 0f to 0f
            top && subject.kind==ReefKind.OCTOPUS -> cos(radial(j))*.14f to sin(radial(j))*.14f
            top && subject.kind==ReefKind.HUMAN -> (if(j==1)-.21f else .21f) to 0f
            else->subject.kind.pivot(j)
        }
        return pixel(u,v)
    }
    fun depth(x:Int,y:Int,d:Float,back:Boolean):Float{
        if(!top)return if(back)-d else d
        val (u,v)=normalized(x+.5f,y+.5f)
        val form=when(subject.kind){
            ReefKind.TURTLE->turtle!!.dome(x,y)
            ReefKind.OCTOPUS->.004f+.044f*sqrt((1-(u*u+v*v)/.05f).coerceAtLeast(0f))
            ReefKind.HUMAN->.012f+.053f*sqrt((1-(u/.245f).pow(2)-(v/.37f).pow(2)).coerceAtLeast(0f))
            else->.006f+.030f*sqrt((1-(u/.45f).pow(2)-(v/.24f).pow(2)).coerceAtLeast(0f))
        }
        return if(back)-form*(if(subject.kind==ReefKind.HUMAN)1.15f else .35f) else form
    }
}

