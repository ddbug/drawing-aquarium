package com.inkreef.aquarium.content

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

/** One shared vertex per grid corner keeps neighbouring faces joined during a pull. */
internal class PaperGrid {
    companion object {
        const val COLUMNS=32
        const val ROWS=20
        const val STRIDE=COLUMNS+1
        const val SIZE=STRIDE*(ROWS+1)
        val triangles=buildList {
            for(row in 0 until ROWS)for(col in 0 until COLUMNS){
                val i=row*STRIDE+col
                add(i);add(i+STRIDE);add(i+1)
                add(i+1);add(i+STRIDE);add(i+STRIDE+1)
            }
        }
        fun u(i:Int)=(i%STRIDE).toFloat()/COLUMNS
        fun v(i:Int)=(i/STRIDE).toFloat()/ROWS
        fun x(i:Int)=(u(i)-.5f)*.48f
        fun z(i:Int)=(v(i)-.5f)*.30f
    }
    private val weights=FloatArray(SIZE)
    private var gripX=Float.NaN
    private var gripZ=Float.NaN
    private var amount=0f
    fun height(i:Int)=weights[i]*amount
    fun deform(x:Float,z:Float,lift:Float):Boolean{
        val next=lift.coerceIn(0f,.10f)
        if(next==0f && amount==0f)return false
        if(x!=gripX || z!=gripZ){
            gripX=x;gripZ=z
            for(i in weights.indices){
                val px=PaperGrid.x(i);val pz=PaperGrid.z(i)
                val dx=px-x;val dz=pz-z
                val edge=min(.24f-abs(px),.15f-abs(pz)).div(.055f).coerceIn(0f,1f)
                weights[i]=exp(-(dx*dx+dz*dz)/.0035f)*edge
            }
        }else if(next==amount)return false
        amount=next
        return true
    }
}
