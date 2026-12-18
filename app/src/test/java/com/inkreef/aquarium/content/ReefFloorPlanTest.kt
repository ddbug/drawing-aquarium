package com.inkreef.aquarium.content

import com.pico.spatial.core.math.Vector3
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],application=android.app.Application::class)
class ReefFloorPlanTest {
    private fun rect(x:Float,z:Float,w:Float,d:Float,y:Float=0f):List<List<Vector3>>{
        val a=Vector3(x,y,z);val b=Vector3(x+w,y,z);val c=Vector3(x+w,y,z+d);val e=Vector3(x,y,z+d)
        return listOf(listOf(a,b,c),listOf(a,c,e))
    }
    @Test fun concaveRoomAndDisconnectedRaisedFloor(){
        val t=rect(-5f,-4f,8f,2f)+rect(-5f,-2f,2f,5f)+rect(7f,4f,3f,3f,.45f)
        val plan=ReefFloorPlan(t)
        assertNull(plan.height(0f,0f))
        assertEquals(5,plan.vents.size)
        assertTrue(plan.vents.any{it.y==.45f || kotlin.math.abs(it.y-.45f)<.001f})
        for(p in plan.vents)assertTrue(plan.fits(p,.26f))
        for(i in plan.vents.indices)for(j in 0 until i)assertTrue(distance(plan.vents[i],plan.vents[j])>=1.65f)
        assertEquals(plan.vents,ReefFloorPlan(t.reversed()).vents)
    }
    @Test fun furnitureClearsDecorationAndVentsButKeepsTheFloorUnderneath(){
        val floor=rect(-3f,-3f,6f,6f)
        val plan=ReefFloorPlan(floor,Vector3.ZERO,{p,r->p.x+r < -1f || p.x-r > 1f})
        assertNotNull(plan.height(0f,0f))
        assertFalse(plan.fits(Vector3.ZERO,.35f))
        assertTrue(plan.vents.isNotEmpty())
        for(p in plan.vents)assertTrue(kotlin.math.abs(p.x)>1.26f)
    }
    @Test fun resizedOrRemovedFloorRecomputesHabitat(){
        val full=ReefFloorPlan(rect(4f,8f,6f,6f))
        val small=ReefFloorPlan(rect(4f,8f,1.2f,1.2f))
        assertTrue(full.vents.size>small.vents.size)
        assertEquals(1,small.vents.size)
        assertTrue(small.vents.all{small.fits(it,.26f)})
        val removed=ReefFloorPlan(emptyList())
        assertTrue(removed.vents.isEmpty() && removed.sites.isEmpty())
    }
}
