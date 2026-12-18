package com.inkreef.aquarium.content

enum class Step { DRAW, READY, PULL, HELD }
internal enum class GestureEvent { NONE, GRAB, CANCEL, DETACH, RELEASE }

internal fun pullEvent(step:Step, tracked:Boolean, down:Boolean, previousDown:Boolean,
                       hitInk:Boolean, lift:Float):GestureEvent {
    if(!tracked) return if(step==Step.PULL || step==Step.HELD) GestureEvent.CANCEL else GestureEvent.NONE
    return when(step){
        Step.DRAW -> GestureEvent.NONE
        Step.READY -> if(hitInk && down && !previousDown) GestureEvent.GRAB else GestureEvent.NONE
        Step.PULL -> when {
            !down -> GestureEvent.CANCEL
            lift >= .098f -> GestureEvent.DETACH
            else -> GestureEvent.NONE
        }
        Step.HELD -> if(!down) GestureEvent.RELEASE else GestureEvent.NONE
    }
}
