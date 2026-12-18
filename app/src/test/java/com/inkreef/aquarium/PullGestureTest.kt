package com.inkreef.aquarium.content

import org.junit.Assert.assertEquals
import org.junit.Test

class PullGestureTest {
    @Test fun releaseRequiresCompletionFreshPinchAndLift(){
        fun event(step:Step,down:Boolean,old:Boolean,h:Float)=pullEvent(step,true,down,old,true,h)
        assertEquals(GestureEvent.NONE,event(Step.DRAW,true,false,.14f))
        assertEquals(GestureEvent.NONE,event(Step.READY,true,true,0f))
        assertEquals(GestureEvent.GRAB,event(Step.READY,true,false,0f))
        assertEquals(GestureEvent.NONE,event(Step.PULL,true,true,.09f))
        assertEquals(GestureEvent.CANCEL,event(Step.PULL,false,true,.09f))
        assertEquals(GestureEvent.DETACH,event(Step.PULL,true,true,.10f))
        assertEquals(GestureEvent.NONE,event(Step.HELD,true,true,.12f))
        assertEquals(GestureEvent.CANCEL,pullEvent(Step.HELD,false,false,true,false,.12f))
        assertEquals(GestureEvent.RELEASE,event(Step.HELD,false,true,.12f))
    }
}
