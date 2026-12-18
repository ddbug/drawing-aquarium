package com.inkreef.aquarium.content

import org.junit.Test
import org.junit.Assert.*

class CrayonPaletteTest {
    @Test fun originalIndicesAndCameraArgbKeepTheirColors(){
        assertEquals(listOf(0xffed773e,0xff245893,0xff272830,0xff52ad86).map { it.toInt() },palette.take(4))
        assertEquals(0xff8fa731.toInt(),inkColor(0xff8fa731.toInt()))
        assertEquals(16,palette.distinct().size)
        assertEquals(16,inkNames.distinct().size)
        assertEquals(palette.indices.toList(),Tray.colors.sorted())
    }
    @Test fun allSwatchesHaveUniqueReachableHitAreasOffThePaper(){
        for(i in Tray.colors.indices){
            val x=Tray.x(i);val z=Tray.z(i)
            assertTrue(x-Tray.RADIUS>.252f)
            for((dx,dz) in listOf(0f to 0f,.021f to 0f,0f to -.021f)){
                assertEquals(i,Tray.cell(x+dx,z+dz))
            }
            val hand=TrayFinger()
            assertTrue(hand.update(x,Tray.top(z)+.005f,z,false))
            assertEquals(Tray.colors[i],hand.picked)
        }
        assertEquals(-1,Tray.cell(Tray.CX,Tray.CZ))
    }
    @Test fun driftPinchAndApproachDoNotGenerateExtraPicks(){
        val finger=TrayFinger();val z=Tray.z(0);val y=Tray.top(z)
        fun at(i:Int,h:Float,down:Boolean=false):Int{
            finger.update(Tray.x(i),y+h,z,down)
            return finger.picked
        }
        assertEquals(-1,at(0,.08f))
        assertEquals(Tray.colors[0],at(0,0f))
        assertEquals(-1,at(1,.005f))
        assertEquals(-1,at(1,.027f))
        assertEquals(-1,at(1,.055f))
        assertEquals(Tray.colors[1],at(1,.055f,true))
        assertEquals(-1,at(2,.04f,true))
        assertFalse(finger.update(.22f,.006f,0f,false))
        assertEquals(-1,finger.hover)
        assertEquals(Tray.colors[2],at(2,.004f))
    }
}
