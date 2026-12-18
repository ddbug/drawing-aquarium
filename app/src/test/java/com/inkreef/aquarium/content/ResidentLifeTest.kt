package com.inkreef.aquarium.content

import com.pico.spatial.core.math.Vector3
import java.time.ZonedDateTime
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],application=android.app.Application::class)
class ResidentLifeTest{
    private val area=SwimArea().apply{
        update(JSONArray("[[-2,0,-2],[2,0,-2],[2,0,2],[-2,0,-2],[2,0,2],[-2,0,2]]"))
        ceiling=2.5f
    }
    @Test fun exploreAllQuadrantsAndDepths(){
        val school=(1..7).map{ResidentLife("fish-$it",ReefKind.FISH,Vector3(.01f*it,1f,0f))}
        val quadrants=mutableSetOf<Pair<Boolean,Boolean>>();var low=3f;var high=0f
        repeat(2400){for(f in school){
            f.advance(.05f,area,school,null)
            assertNotNull(area.floor(f.pos.x,f.pos.z))
            quadrants+=((f.pos.x>.0f) to (f.pos.z>.0f));low=minOf(low,f.pos.y);high=maxOf(high,f.pos.y)
        }}
        assertEquals(4,quadrants.size);assertTrue(high-low>1f)
    }
    @Test fun foodAndPlayerGoalsAttractButPlantsStayRooted(){
        val turtle=ResidentLife("turtle",ReefKind.TURTLE,Vector3(-1.4f,.5f,1.3f))
        val plant=ResidentLife("plant",ReefKind.SEAWEED,Vector3(-1f,.1f,-1f))
        val all=listOf(turtle,plant);val food=Vector3(-.6f,.7f,.6f)
        repeat(150){turtle.advance(.04f,area,all,food);plant.advance(.04f,area,all,food)}
        assertTrue(distance(turtle.pos,food)<.05f);assertEquals(-1f,plant.pos.x,0f)
        val head=Vector3(1.5f,1.3f,-1.5f)
        repeat(200){i->turtle.advance(.05f,area,all,head,distance(turtle.pos,head)/maxOf(.7f,10f-i*.05f))}
        assertTrue(distance(turtle.pos,head)<.05f)
        assertNotNull(area.pointAtFloor(Vector3(0f,1f,0f),Vector3(.3f,-.8f,.2f)))
        assertNull(area.clamp(Vector3(5f,1f,0f)))
    }
    @Test fun localMandarinClock(){
        val now=ZonedDateTime.parse("2026-12-11T14:00:00+08:00[Asia/Shanghai]")
        fun parse(s:String)=ReminderCommand.parse(s,now)
        val cmd=parse("乌龟，今天下午5点通知我要上线看剧")!!
        assertEquals(now.withHour(17).toInstant().toEpochMilli(),cmd.time)
        assertEquals("上线看剧",cmd.task)
        assertEquals(now.plusSeconds(20).toInstant().toEpochMilli(),parse("二十秒后提醒我看剧")!!.time)
        assertEquals(now.plusDays(1).withHour(8).withMinute(30).toInstant().toEpochMilli(),parse("明天早上八点半提醒我起床")!!.time)
        assertNull(parse("今天上午五点通知我看剧"));assertNull(parse("今天下午五点"));assertNull(parse("下午五点九十分提醒我游泳"))
    }
}

