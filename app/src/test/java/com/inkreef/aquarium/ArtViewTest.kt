package com.inkreef.aquarium

import android.graphics.*
import com.inkreef.aquarium.content.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], application=android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtViewTest {
    private val cases=linkedMapOf(
        "FISH-SIDE" to "4,24 24,39 38,27 59,22 79,28 96,43 83,56 62,62 41,59 24,49 3,65 4,24|78,39 80,39",
        "FISH-TOP" to "6,35 20,44 41,37 56,31 73,34 89,42 96,49 86,57 69,65 54,64 34,57 20,52 5,66 10,50 6,35|50,35 42,18 55,24 65,32|49,62 41,78 58,70 65,63|34,49 57,48 80,50",
        "TURTLE-TOP" to "18,43 21,32 33,23 52,20 67,26 76,38 76,48 64,60 45,64 28,57 18,43|75,38 84,29 95,28 99,37 94,45 77,47|24,31 10,17 15,10 33,24|60,23 73,7 80,12 70,30|26,56 12,69 19,74 37,61|60,61 73,75 80,68 68,56",
        "TURTLE-SIDE" to "4,60 11,45 20,32 34,23 47,22 59,28 72,48 80,44 86,34 93,33 99,40 94,47 84,50 76,60 66,64 63,76 55,76 53,65 29,64 24,76 16,75 18,62 4,60|12,53 35,59 54,58 69,55",
        "HUMAN-SIDE" to "45,24 40,18 41,10 45,5 54,4 58,9 57,13 63,16 58,18 56,23 48,25|47,26 42,40 43,55 53,61 56,45 52,28|48,33 59,44 74,41|47,58 38,73 28,89 19,91|54,60 60,72 67,89 77,90",
        "HUMAN-TOP" to "33,41 35,30 44,21 56,20 65,28 70,41 66,54 55,62 43,60 34,52 33,41|34,35 22,38 12,46 7,59 11,65 19,57 25,48 33,48|68,36 81,41 91,50 95,61 89,65 82,56 76,50 69,48|26,50 33,64 46,73 60,70 73,59 75,52",
        "OCTOPUS-SIDE" to "26,46 19,33 21,19 32,10 48,6 61,9 72,20 74,34 67,46|30,45 19,58 9,62 3,59|36,48 28,68 14,75|42,50 40,69 31,85 22,86|49,51 51,73 44,89|58,48 64,68 60,84|64,44 79,60 92,60 98,51|60,28 64,28",
        "OCTOPUS-FRONT" to "23,46 20,35 24,20 34,10 49,6 65,11 75,23 78,38 74,47|24,43 15,54 6,57 2,51|29,47 22,59 13,69 5,68|37,49 32,69 21,81 15,80|45,50 43,75 34,90|53,50 56,73 62,91|60,48 69,72 79,82|67,46 79,64 91,68|73,43 86,54 96,50|41,32 43,32|57,32 59,32",
        "OCTOPUS-TOP" to "35,46 42,36 52,34 62,38 66,48 62,58 51,64 41,59 35,46|38,41 25,31 21,20 8,16|45,36 38,23 42,10 40,3|55,35 62,22 72,12 74,4|63,42 79,32 90,33 98,26|65,53 79,58 90,68 97,64|59,61 68,76 64,87 72,96|47,62 40,78 32,89 34,95|37,54 23,64 14,61 4,70"
    )
    @Test fun savedVersionTwoSculptRebuildsOnceAndKeepsResident(){
        val context=org.robolectric.RuntimeEnvironment.getApplication()
        val store=ReefStore(context)
        val id=java.util.UUID.randomUUID().toString()
        val ink=listOf(Mark(-.05f,.03f,3,true),Mark(-.04f,-.02f,3,false),
            Mark(.01f,-.04f,3,false),Mark(.06f,.01f,3,false),Mark(.03f,.03f,3,false),Mark(-.05f,.03f,3,false))
        val subject=Subject(ReefKind.TURTLE,ArtView.SIDE)
        store.saveArt(id,ink,subject.kind,subject=subject)
        store.setRoom(id)
        val resident=store.spawn(id,id,0f,0f,0f).getString("id")
        store.works.getJSONObject(id).put("formVersion",2).put("sculptFile",true).put("view","SIDE")
        val prefs=context.getSharedPreferences("inkreef-local-v1",0)
        assertTrue(prefs.edit().putString("works",store.works.toString()).commit())
        val oldPath=store.model(id)
        store.upgradeSculpt(id)
        val reloaded=ReefStore(context)
        assertNotEquals(oldPath,reloaded.model(id))
        assertTrue(reloaded.preview(id).length()>0)
        val bytes=reloaded.model(id).readBytes()
        val glb=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val doc=JSONObject(String(bytes,20,glb.getInt(12),Charsets.UTF_8))
        assertTrue(doc.getJSONArray("accessors").getJSONObject(0).getInt("count")/3 in 1..7999)
        assertEquals(3,reloaded.works.getJSONObject(id).getInt("formVersion"))
        assertEquals(resident,reloaded.rooms.getJSONObject(id).getJSONArray("residents").getJSONObject(0).getString("id"))
        val edited=reloaded.model(id).lastModified()
        reloaded.upgradeSculpt(id)
        assertEquals(edited,reloaded.model(id).lastModified())
    }
    @Test fun sideSwimmingPhotosUseFishRigForEitherHeading(){
        for(name in listOf("dolphin","sunfish")){
            val image=checkNotNull(javaClass.getResourceAsStream("/swimmers/$name.jpg")).use { BitmapFactory.decodeStream(it) }
            val ink=PaperDrawing.read(image)
            image.recycle()
            for(marks in listOf(ink,ink.map { it.copy(x=-it.x) })){
                val subject=LocalRecognizer.classify(marks,paper=true)
                assertEquals(name,ReefKind.FISH,subject.kind)
                assertEquals(name,ArtView.SIDE,subject.view)
            }
        }
    }
    @Test fun threeDrawingPhotoKeepsSeparateTargetsInBoardCoordinates(){
        val bitmap=javaClass.getResourceAsStream("/paper/fish-turtle-seaweed.jpg")!!.use { BitmapFactory.decodeStream(it) }
        val decoded=PaperDrawing.readSheet(bitmap)
        val sheet=PaperSheet.parse(decoded.json())
        assertEquals(3,sheet.pieces.size)
        fun target(x:Int,y:Int)=sheet.pieces.filter { it.contains((x-768)*(.28f/1024),(y-512)*(.28f/1024)) }
        for((point,kind) in listOf((400 to 290) to ReefKind.FISH,(1125 to 295) to ReefKind.TURTLE,(700 to 917) to ReefKind.SEAWEED)){
            val piece=target(point.first,point.second).single()
            assertEquals("at $point",kind,piece.subject.kind)
            val expected=when(kind){ ReefKind.FISH->ArtView.SIDE; ReefKind.TURTLE->ArtView.TOP; else->ArtView.FIXED }
            assertEquals("view at $point",expected,piece.subject.view)
        }
        assertTrue(target(754,275).isEmpty())
        assertTrue(target(1041,860).isEmpty())
        sheet.photo?.recycle();decoded.photo?.recycle()
    }
    @Test fun legacyStripedFishRecoversItsVerticalMeshWithoutChangingTheResident(){
        val photo=javaClass.getResourceAsStream("/paper/fish-turtle-seaweed.jpg")!!.use { BitmapFactory.decodeStream(it) }
        val sheet=PaperDrawing.readSheet(photo)
        val piece=sheet.pieces.single { it.subject.kind==ReefKind.FISH }
        val ctx=org.robolectric.RuntimeEnvironment.getApplication()
        val store=ReefStore(ctx)
        val id=java.util.UUID.randomUUID().toString()
        val old=Subject(ReefKind.FISH,ArtView.TOP)
        val baked=FishArt.bake(piece.ink,store.model(id),store.preview(id),old.kind,old)
        store.saveArt(id,piece.ink,old.kind,baked.base,old,baked)
        store.works.getJSONObject(id).remove("fishViewVersion")
        store.setRoom(id)
        val resident=store.spawn(id,id,.1f,1f,.2f).getString("id")
        store.upgradeSculpt(id)
        val reload=ReefStore(ctx)
        assertEquals(ArtView.SIDE,reload.subjectOf(id).view)
        assertEquals(resident,reload.rooms.getJSONObject(id).getJSONArray("residents").getJSONObject(0).getString("id"))
        val b=ByteBuffer.wrap(reload.model(id).readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        b.position(12);val size=b.int;b.int
        val doc=JSONObject(String(ByteArray(size).also{b.get(it)}))
        val pos=doc.getJSONArray("accessors").getJSONObject(0)
        fun extent(axis:Int)=pos.getJSONArray("max").getDouble(axis)-pos.getJSONArray("min").getDouble(axis)
        assertTrue(extent(1)>3*extent(2))
        sheet.photo?.recycle();photo.recycle()
    }
    @Test fun missingDorsalHeadIsRebuiltOnShellAxis(){
        val w=FishArt.W;val h=FishArt.H
        for(vertical in listOf(false,true)){
            val mask=BooleanArray(w*h){i->
                val x=(i%w-39f)/(if(vertical)7f else 10f);val y=(i/w-24f)/(if(vertical)10f else 7f)
                x*x+y*y>1
            }
            val old=mask.copyOf()
            val (form,eyes)=TurtleForm.correct(mask,IntArray(w*h),listOf(Mark(0f,0f,3,true)))
            assertTrue("correction adds head pixels",mask.indices.count{old[it] && !mask[it]}>6)
            assertEquals(2,eyes.size)
            assertTrue(if(vertical)form.dy<-.7f else form.dx>.7f)
        }
    }
    @Test fun recognizeBothViewsFromInkAndOfflinePaper(){
        val dir=File(System.getProperty("inkreef.export"),"multi-view").apply{mkdirs()}
        val failures=mutableListOf<String>()
        for((key,drawing) in cases){
            val (k,v)=key.split("-");val ink=mutableListOf<Mark>()
            val image=Bitmap.createBitmap(550,480,Bitmap.Config.ARGB_8888)
            val cv=Canvas(image);val paper=Paint()
            for(y in 0 until image.height){val shade=247-y/18;paper.color=Color.rgb(shade,shade-1,shade-9);cv.drawLine(0f,y.toFloat(),550f,y.toFloat(),paper)}
            val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeWidth=5f;strokeCap=Paint.Cap.ROUND}
            for((j,line) in drawing.split('|').withIndex()){
                val color=if(j==0)3 else if(j%3==1)1 else 2
                brush.color=palette[color]
                val pts=line.split(' ').map{val (x,y)=it.split(',');x.toFloat() to y.toFloat()}
                for((i,p) in pts.withIndex()){
                    val a=if(i==0)p else pts[i-1]
                    cv.drawLine(65+a.first*4.1f,33+a.second*4.1f,65+p.first*4.1f,33+p.second*4.1f,brush)
                    ink+=Mark((p.first-50)*.0022f,(p.second-50)*.0022f,color,i==0)
                }
            }
            val transformed=if(v=="TOP")ink.map{it.copy(x=-it.z,z=it.x)} else ink.map{it.copy(x=-it.x)}
            val alternate=LocalRecognizer.classify(transformed)
            if(alternate.kind.name!=k || alternate.view.name!=v)failures+="$key transformed -> "+alternate
            File(dir,"$key.jpg").outputStream().use{image.compress(Bitmap.CompressFormat.JPEG,92,it)}
            for((source,m) in listOf("ink" to ink,"paper" to PaperDrawing.read(image))){
                val sub=LocalRecognizer.classify(m,paper=source=="paper")
                if(sub.kind.name!=k || sub.view.name!=v){failures+="$key $source -> "+sub;continue}
                val gl=File(dir,"$key-$source.glb")
                if(key=="HUMAN-TOP"){
                    assertFalse(sub.supported)
                    val rejected=runCatching{FishArt.bake(m,File(dir,"rejected-human.glb"),File(dir,"rejected-human.png"),sub.kind,sub)}
                    assertTrue(rejected.exceptionOrNull() is IllegalArgumentException)
                    assertFalse(File(dir,"rejected-human.glb").exists())
                    continue
                }
                FishArt.bake(m,gl,File(dir,"$key-$source.png"),sub.kind,sub)
                val b=ByteBuffer.wrap(gl.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
                b.position(12);val count=b.int;b.int
                val doc=JSONObject(String(ByteArray(count).also{b.get(it)}))
                assertEquals(v,doc.getJSONObject("asset").getJSONObject("extras").getString("view"))
                val pos=doc.getJSONArray("accessors").getJSONObject(0)
                val dims=(0..2).map{pos.getJSONArray("max").getDouble(it)-pos.getJSONArray("min").getDouble(it)}
                if(k=="OCTOPUS" || k=="TURTLE"){
                    val meshes=doc.getJSONArray("meshes")
                    val accessors=doc.getJSONArray("accessors")
                    var triangles=0
                    for(mesh in 0 until meshes.length()){
                        val primitives=meshes.getJSONObject(mesh).getJSONArray("primitives")
                        for(i in 0 until primitives.length()){
                            val primitive=primitives.getJSONObject(i)
                            assertEquals(4,primitive.optInt("mode",4))
                            val elements=primitive.optInt("indices",primitive.getJSONObject("attributes").getInt("POSITION"))
                            val countElements=accessors.getJSONObject(elements).getInt("count")
                            assertEquals(0,countElements%3)
                            triangles+=countElements/3
                        }
                    }
                    assertTrue("$key $source exported $triangles triangles",triangles in 1..7999)
                    val parts=doc.getJSONObject("asset").getJSONObject("extras").getJSONArray("surfaces")
                    val names=(0 until parts.length()).map{parts.getJSONObject(it).getString("name")}
                    val expected=if(k=="OCTOPUS")(1..8).map{"Arm"+it} else (1..4).flatMap{listOf("Leg"+it,"Foot"+it)}
                    assertTrue(names.containsAll(expected))
                    val dataStart=28+count
                    val positions=doc.getJSONArray("bufferViews").getJSONObject(0).getInt("byteOffset")+dataStart
                    val part=parts.getJSONObject(0)
                    val dimension=(0..2).map{ax->
                        val vals=(0 until part.getInt("count")).map{i->b.getFloat(positions+(i*3+ax)*4)}
                        vals.max()-vals.min()
                    }
                    if(k=="OCTOPUS")assertTrue("spherical head: $dimension",dimension.min()/dimension.max()>.994f)
                    else assertTrue("raised shell: $dimension",dimension[1]>.37f*minOf(dimension[0],dimension[2]))
                    val nodes=doc.getJSONArray("nodes")
                    val roots=(0 until expected.size.coerceAtMost(if(k=="TURTLE")4 else 8)).map{i->nodes.getJSONObject(3+i).getJSONArray("translation").toString()}
                    assertEquals(roots.size,roots.distinct().size)
                }else if(v=="TOP")assertTrue("$key $dims",dims[2]>.10 && dims[1]<.17)
                else assertTrue("$key $dims",dims[1]>.07 && dims[2]<.08)
                val joints=doc.getJSONArray("skins").getJSONObject(0).getJSONArray("joints").length()
                if(k=="OCTOPUS")assertEquals(9,joints)
            }
        }
        File(dir,"verdict.txt").writeText(if(failures.isEmpty())"PASS: 8 supported drawings and 1 rejected top-view human x 2 input paths" else failures.joinToString("\n"))
        assertTrue(failures.joinToString("\n"),failures.isEmpty())
    }
}

