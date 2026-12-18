package com.inkreef.aquarium.content

import org.junit.Assert.*
import org.junit.Test

class PaperGridTest {
    @Test fun onlyTheOuterBorderHasUnpairedEdges(){
        val edges=mutableMapOf<Pair<Int,Int>,Int>()
        for(face in PaperGrid.triangles.chunked(3)){
            assertEquals(3,face.toSet().size)
            for(i in face.indices){
                val a=face[i];val b=face[(i+1)%3]
                assertTrue(a in 0 until PaperGrid.SIZE)
                val edge=minOf(a,b) to maxOf(a,b)
                edges[edge]=(edges[edge]?:0)+1
            }
        }
        assertEquals(2*(PaperGrid.ROWS+PaperGrid.COLUMNS),edges.values.count{it==1})
        for((edge,count) in edges){
            val (a,b)=edge
            val border=(PaperGrid.u(a)==PaperGrid.u(b) && PaperGrid.u(a) in listOf(0f,1f)) ||
                (PaperGrid.v(a)==PaperGrid.v(b) && PaperGrid.v(a) in listOf(0f,1f))
            assertEquals(if(border)1 else 2,count)
        }
    }

    @Test fun liftFollowsGripPinsPerimeterAndSettlesExactly(){
        val grid=PaperGrid()
        val middle=PaperGrid.SIZE/2
        assertTrue(grid.deform(0f,0f,.061f))
        assertFalse(grid.deform(0f,0f,.061f))
        assertEquals(.061f,grid.height(middle),.00001f)
        assertTrue(grid.deform(.03f,-.075f,.15f))
        assertEquals(.10f,grid.height(middle-5*PaperGrid.STRIDE+2),.00001f)
        for(i in 0 until PaperGrid.SIZE){
            if(PaperGrid.u(i) in listOf(0f,1f) || PaperGrid.v(i) in listOf(0f,1f))
                assertEquals(0f,grid.height(i),0f)
        }
        assertTrue(grid.deform(.03f,-.075f,0f))
        assertTrue((0 until PaperGrid.SIZE).all{grid.height(it)==0f})
    }
}
