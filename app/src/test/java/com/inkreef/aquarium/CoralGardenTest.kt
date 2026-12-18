package com.inkreef.aquarium.content

import com.pico.spatial.core.math.Vector3
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.hypot

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk=[35],application=android.app.Application::class)
class CoralGardenTest{
    private fun plan(extent:Float,open:(Vector3,Float)->Boolean={_,_->true}):ReefFloorPlan{
        val a=Vector3(-extent,0f,-extent);val b=Vector3(extent,0f,-extent)
        val c=Vector3(extent,0f,extent);val d=Vector3(-extent,0f,extent)
        return ReefFloorPlan(listOf(listOf(a,b,c),listOf(a,c,d)),available=open,populate=false)
    }
    @Test fun bedsFitFootprintAndLeaveBudgetForExistingReef(){
        for(side in listOf(-1,1)){
            val g=CoralGarden.build(side)
            assertTrue(g.faces in 1..2300)
            assertTrue(g.indices.all{it in g.points.indices})
            assertTrue(g.uv.all{it.x in 0f..1f && it.y in 0f..1f})
            val reach=g.points.maxOf{hypot(it.x,it.z)}
            assertTrue("Footprint $reach",reach<=CoralGarden.FOOTPRINT)
        }
    }
    @Test fun plantsAvoidFurnitureAndSmallOrMissingFloors(){
        assertTrue(CoralGarden.sites(plan(.65f)).isEmpty())
        assertEquals(2,CoralGarden.sites(plan(3f)).size)
        val free=plan(4f){p,r->p.x>r}
        val sites=CoralGarden.sites(free)
        assertEquals(1,sites.size)
        assertTrue(sites.all{(p,k)->free.fits(p,k*CoralGarden.FOOTPRINT)})
        assertTrue(CoralGarden.sites(plan(4f){_,_->false}).isEmpty())
    }
}
