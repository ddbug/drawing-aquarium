package com.inkreef.aquarium.content

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class WaterCycleTest {
    @Test fun surfaceDoesNotBreakThroughScannedCeilingOrFog(){
        var amplitude=0f
        for(i in 0..WaterCycle.FRAMES)for(n in -48..48){
            val h=WaterCycle.height(n*.341f,n*.724f,WaterCycle.phase(i))
            assertTrue(h in -.0211f.. .0211f)
            amplitude=max(amplitude,abs(h))
        }
        assertTrue(amplitude>.017f)
        assertEquals(WaterCycle.phase(0),WaterCycle.phase(WaterCycle.FRAMES),0f)
    }
    @Test fun mirroredRippleTilesMatchAndStayInsideTheirUvRange(){
        for(s in -10..10){
            val slope=s*.1f
            assertEquals(0f,WaterCycle.refract(0f,slope),0f)
            assertEquals(1f,WaterCycle.refract(1f,slope),0f)
            var previous=0f
            for(i in 1..100) {
                val u=WaterCycle.refract(i*.01f,slope)
                assertTrue(u>previous && u<=1f)
                previous=u
            }
        }
    }
}
