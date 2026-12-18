package com.inkreef.aquarium.content

import com.pico.spatial.core.math.Vector3
import org.junit.Assert.*
import org.junit.Test

class DepthGeometryTest {
    @Test fun preservesOpeningInTabletop(){
        val points=(0..40).flatMap{x->(0..40).map{z->Vector3(x/40f,.76f,z/40f)}}
        val indices=mutableListOf<Int>()
        for(x in 0 until 40)for(z in 0 until 40){
            if(x in 12..27 && z in 12..27)continue
            val a=x*41+z;indices.addAll(listOf(a,a+1,a+42,a,a+42,a+41))
        }
        val small=DepthGeometry(points,indices).budget(650)
        assertTrue(small.indices.size/3 in 1..650)
        assertTrue(small.indices.all{it in small.points.indices})
        val plane=ReefFloorPlan(small.indices.chunked(3).map{tri->tri.map{small.points[it]}})
        assertNull(plane.height(.5f,.5f))
        assertEquals(.76f,plane.height(.2f,.2f)!!,.0001f)
    }
}
