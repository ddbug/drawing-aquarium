package com.inkreef.aquarium.content

import kotlin.math.*

/** Fit the shell and a smaller axial lobe in drawing pixels. The long axis of the
 * shell supplies a deterministic convention when the artist omits the head. */
internal class TurtleForm(val cx:Float,val cy:Float,val dx:Float,val dy:Float,
    val along:Float,val across:Float,val head:Float,val radius:Float){
    val yaw get()=atan2(-dy,dx)*180f/PI.toFloat()
    fun axes(x:Float,y:Float):Pair<Float,Float>{
        val u=x-cx;val v=y-cy
        return (u*dx+v*dy) to (-u*dy+v*dx)
    }
    fun dome(x:Int,y:Int):Float{
        val (a,b)=axes(x+.5f,y+.5f)
        val shell=(1-(a/along).pow(2)-(b/across).pow(2)).coerceAtLeast(0f)
        val skull=(1-((a-head)/(radius*1.2f)).pow(2)-(b/radius).pow(2)).coerceAtLeast(0f)
        return .005f+.034f*sqrt(shell)+.017f*sqrt(skull)
    }
    fun limb(x:Float,y:Float):Pair<Int,Float>{
        val (a,b)=axes(x,y)
        if(a>along*.76f && abs(b)<radius*1.18f)return 0 to 0f
        val j=1+(if(a>0)1 else 0)+(if(b>0)2 else 0)
        return j to ((abs(b)/across-.62f)/.52f).coerceIn(0f,1f)
    }
    fun anchor(j:Int):Pair<Float,Float>{
        if(j==0)return cx to cy
        val a=(if(j%2==0).54f else -.54f)*along
        val b=(if(j>2).65f else -.65f)*across
        return cx+a*dx-b*dy to cy+a*dy+b*dx
    }
    companion object{
        fun correctSide(out:BooleanArray,color:IntArray,ink:List<Mark>,mirror:Boolean):List<Mark>{
            val w=FishArt.W;val h=FishArt.H;val cells=out.indices.filter{!out[it]}
            if(cells.isEmpty())return emptyList()
            val sign=if(mirror)-1f else 1f
            val xs=cells.map{(it%w)*sign};val hi=xs.max();val lo=xs.min();val length=hi-lo+1
            val nose=cells.filter{it%w*sign>hi-length*.09f}
            val y=nose.map{it/w}.sorted().let{it[it.size/2]}.toFloat()
            val turtleHeight=cells.maxOf{it/w}-cells.minOf{it/w}+1
            val radius=(turtleHeight*.13f).coerceIn(1.5f,4f)
            val x=hi-length*.054f
            val skin=inkColor(ink.groupingBy{it.ink}.eachCount().maxByOrNull{it.value}?.key ?: 3)
            for(i in out.indices){
                val u=i%w*sign-x;val v=i/w-y
                if((u/(radius*1.3f)).pow(2)+(v/radius).pow(2)<=1 ||
                    (u in -radius*2.5f..0f && abs(v)<radius*.56f)){
                    if(out[i])color[i]=skin
                    out[i]=false
                }
            }
            val eye=Mark(((x+radius*.28f)*sign/(w-1)-.5f)*.48f,((y-radius*.32f)/(h-1)-.5f)*.30f,2,true)
            return if(ink.any{inkColor(it.ink)==palette[2] && hypot(it.x-eye.x,it.z-eye.z)<.012f})emptyList() else listOf(eye)
        }
        fun correct(out:BooleanArray,color:IntArray,ink:List<Mark>):Pair<TurtleForm,List<Mark>>{
            val w=FishArt.W;val h=FishArt.H
            val cells=out.indices.filter{!out[it]}
            require(cells.isNotEmpty()){"请画出龟壳轮廓"}
            val dist=FloatArray(w*h){if(out[it])0f else 100f}
            for(i in cells){
                val x=i%w;val y=i/w
                if(x==0 || y==0 || x==w-1 || y==h-1){dist[i]=1f;continue}
                dist[i]=min(dist[i],min(min(dist[i-1],dist[i-w])+1,min(dist[i-w-1],dist[i-w+1])+1.4142f))
            }
            for(i in cells.asReversed())if(i%w in 1 until w-1 && i/w in 1 until h-1)
                dist[i]=min(dist[i],min(min(dist[i+1],dist[i+w])+1,min(dist[i+w-1],dist[i+w+1])+1.4142f))
            val r=dist.max().coerceAtLeast(2f)
            val core=cells.filter{dist[it]>=r*.73f}
            val cx=core.map{it%w+.5f}.average().toFloat();val cy=core.map{it/w+.5f}.average().toFloat()
            var xx=0f;var xy=0f;var yy=0f
            for(i in cells){val x=i%w+.5f-cx;val y=i/w+.5f-cy;xx+=x*x;yy+=y*y;xy+=x*y}
            val angle=.5f*atan2(2*xy,xx-yy)
            var dx=cos(angle);var dy=sin(angle)
            if(if(abs(dy)>abs(dx))dy>0 else dx<0){dx=-dx;dy=-dy}
            val lobes=cells.filter{i->
                val x=i%w+.5f-cx;val y=i/w+.5f-cy;val d=hypot(x,y)
                val k=dist[i]
                d>r*1.12f && abs((x*dx+y*dy)/d)>.76f && k>=max(1.6f,r*.21f) &&
                    i%w in 1 until w-1 && i/w in 1 until h-1 &&
                    intArrayOf(-1,1,-w,w).all{dist[i+it]<=k}
            }
            val tip=lobes.maxByOrNull { i->
                val x=i%w+.5f-cx;val y=i/w+.5f-cy
                dist[i]*abs(x*dx+y*dy)/hypot(x,y)
            }
            if(tip!=null){
                val x=tip%w+.5f-cx;val y=tip/w+.5f-cy;val n=hypot(x,y);dx=x/n;dy=y/n
            }
            val along=(r*1.25f).coerceAtLeast(3f);val across=r.coerceAtLeast(2.5f)
            val rad=(if(tip==null)r*.39f else dist[tip]).coerceIn(max(1.4f,r*.28f),max(2f,r*.50f))
            val head=if(tip==null)along+rad*.7f else hypot(tip%w+.5f-cx,tip/w+.5f-cy).coerceAtLeast(along*.9f)
            val f=TurtleForm(cx,cy,dx,dy,along,across,head,rad)
            val pigment=ink.groupingBy{it.ink}.eachCount().maxByOrNull{it.value}?.key ?: 3
            val skin=inkColor(pigment)
            for(i in out.indices){
                val (a,b)=f.axes(i%w+.5f,i/w+.5f)
                if(((a-head)/(rad*1.20f)).pow(2)+(b/rad).pow(2)<=1f ||
                    (a in along*.62f..head && abs(b)<rad*.57f)){
                    if(out[i])color[i]=skin
                    out[i]=false
                }
            }
            val eyes=mutableListOf<Mark>()
            for(side in listOf(-1f,1f)){
                val a=head+.25f*rad;val b=side*rad*.53f
                val x=cx+a*dx-b*dy;val y=cy+a*dy+b*dx
                if(x in 1f..(w-2f) && y in 1f..(h-2f)){
                    val eye=Mark((x/(w-1)-.5f)*.48f,(y/(h-1)-.5f)*.30f,2,true)
                    if(ink.none{inkColor(it.ink)==palette[2] && hypot(it.x-eye.x,it.z-eye.z)<.012f})eyes.add(eye)
                }
            }
            return f to eyes
        }
    }
}

