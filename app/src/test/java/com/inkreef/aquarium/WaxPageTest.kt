package com.inkreef.aquarium.content

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],application=android.app.Application::class)
class WaxPageTest {
    @Test fun boundsAndUndoTail(){
        assertEquals(0,WaxPage.count(0))
        assertEquals(1,WaxPage.count(64))
        assertEquals(2,WaxPage.count(65))
        assertEquals(25,WaxPage.count(WaxPage.CAP))
        val marks=List(88){Mark(.08f,.01f,it%16,it%3==0)}
        val before=WaxPage.geometry(marks,64)
        val after=WaxPage.geometry(marks.take(65),64)
        assertEquals(128,before.faces)
        assertEquals(before.indices,after.indices)
        assertEquals(4,after.points.count{it.y>0})
        assertEquals(96,before.points.count{it.y>0})
        assertTrue(after.indices.all{it in after.points.indices})
    }
    @Test fun allVariantsUseTheCorrectAtlasCell(){
        val marks=List(64){Mark(0f,0f,it/4,it%4==0)}
        val page=WaxPage.geometry(marks,0)
        for(i in marks.indices){
            assertEquals(i,WaxPage.tile(marks[i].ink,i))
            for(j in 0..3){
                val uv=page.uv[i*4+j]
                assertEquals(i%8,(uv.x*8).toInt())
                assertEquals(i/8,((1-uv.y)*8).toInt())
            }
        }
    }
}
