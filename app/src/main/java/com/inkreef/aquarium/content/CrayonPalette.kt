package com.inkreef.aquarium.content

import kotlin.math.abs
import kotlin.math.roundToInt

// Indices 0..3 are stored in legacy works. Photo strokes use signed ARGB values.
val palette=listOf(
    0xffed773e,0xff245893,0xff272830,0xff52ad86,
    0xffef4050,0xffffad1c,0xffffe44d,0xffa0d843,
    0xff169555,0xff00beba,0xff40caff,0xff3867f1,
    0xff9453db,0xffff71ac,0xff9c593b,0xffffffff
).map{it.toInt()}
fun inkColor(ink:Int)=if(ink<0)ink else palette[ink]
internal val inkNames=listOf(
    "橘子橙","深海蓝","墨黑","薄荷绿","珊瑚红","琥珀金","柠檬黄","青柠绿",
    "海草绿","孔雀青","天蓝","宝石蓝","水母紫","樱花粉","栗棕","珍珠白"
)

/** The render mesh and the hit test share these board-local coordinates, in metres. */
internal object Tray {
    val colors=listOf(4,0,5,6, 7,8,3,9, 10,11,1,12, 13,14,2,15)
    const val CX=.378f
    const val CZ=-.036f
    const val SPACING=.051f
    const val RADIUS=.0235f
    const val HEIGHT=.058f
    const val TILT=.24f
    fun x(cell:Int)=CX+(cell%4-1.5f)*SPACING
    fun z(cell:Int)=CZ+(cell/4-1.5f)*SPACING
    fun top(z:Float)=HEIGHT-(z-CZ)*TILT
    fun cell(x:Float,z:Float):Int{
        val col=((x-CX)/SPACING+1.5f).roundToInt()
        val row=((z-CZ)/SPACING+1.5f).roundToInt()
        if(col !in 0..3 || row !in 0..3)return -1
        val i=row*4+col
        val dx=x-x(i);val dz=z-z(i)
        return if(dx*dx+dz*dz<=RADIUS*RADIUS)i else -1
    }
}

/** One pick per approach. Do not change colour when a resting finger drifts into another well. */
internal class TrayFinger {
    var hover=-1
        private set
    private var pressed=false
    private var lastDown=false
    var picked=-1
        private set
    fun reset(){
        hover=-1;pressed=false;lastDown=false;picked=-1
    }
    fun update(x:Float,y:Float,z:Float,down:Boolean):Boolean{
        val height=y-Tray.top(z)
        picked=-1
        val inside=abs(x-Tray.CX)<.118f && abs(z-Tray.CZ)<.12f && height in -.046f.. .089f
        if(!inside){
            reset()
            lastDown=down
            return false
        }
        hover=Tray.cell(x,z)
        if(!down && height>.036f)pressed=false
        if(hover>=0 && !pressed && (height in -.022f.. .017f || (down && !lastDown && height in -.022f.. .081f))){
            pressed=true
            picked=Tray.colors[hover]
        }
        lastDown=down
        return true
    }
}
