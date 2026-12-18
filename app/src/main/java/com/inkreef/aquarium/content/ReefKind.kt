package com.inkreef.aquarium.content

import kotlin.math.*

enum class ReefKind(val label:String, val clip:String, val period:Float, val bones:List<String>) {
    FISH("鱼","Swim",1f,listOf("Spine","Tail")),
    SEAWEED("海草","Sway",3.2f,listOf("Holdfast","LeftBlade","MiddleBlade","RightBlade")),
    TURTLE("乌龟","Paddle",2.4f,listOf("Shell","RearUpper","FrontUpper","RearLower","FrontLower")),
    HUMAN("人","TreadWater",1.8f,listOf("Torso","LeftArm","RightArm","LeftLeg","RightLeg")),
    CORAL("珊瑚","",0f,listOf("Base")),
    OCTOPUS("八爪鱼","ArmRipple",2.6f,listOf("Mantle")+(1..8).map{"Arm"+it});

    val rooted get()=this==SEAWEED || this==CORAL
    fun pivot(j:Int):Pair<Float,Float> = when {
        j==0 -> 0f to 0f
        this==OCTOPUS -> ((j-4.5f)/11f) to .02f
        this==FISH -> -.14f to 0f
        this==SEAWEED -> (j-2)*.23f to -.40f
        this==TURTLE -> (if(j%2==1)-.18f else .20f) to (if(j<=2).19f else -.19f)
        else -> (if(j%2==1)-.08f else .08f) to (if(j<=2).12f else -.10f)
    }
    // x and y span -0.5..0.5 in the drawing, with y pointing up.
    fun influence(x:Float,y:Float):Pair<Int,Float> {
        val (joint,weight)=when(this){
            OCTOPUS -> {
                val j=(floor((x+.5f)*8).toInt().coerceIn(0,7)+1)
                j to ((.13f-y)/.42f)
            }
            CORAL -> 0 to 0f
            FISH -> 1 to ((-x-.09f)/.36f)
            SEAWEED -> (if(x<-.16f)1 else if(x>.16f)3 else 2) to ((y+.42f)/.72f)
            TURTLE -> (1+(if(x>0)1 else 0)+(if(y<0)2 else 0)) to ((abs(y)-.19f)/.22f)
            HUMAN -> if(y<-.1f)(if(x<0)3 else 4) to ((-.1f-y)/.25f)
                else (if(x<0)1 else 2) to ((abs(x)-.09f)/.24f*(if(y>.32f)0f else 1f))
        }
        return joint to weight.coerceIn(0f,1f)
    }
}

enum class ArtView(val label:String){SIDE("侧面"),FRONT("正面"),TOP("俯视"),FIXED("")}
data class Subject(val kind:ReefKind,val view:ArtView,val angle:Float=0f,val mirror:Boolean=false){
    val supported get()=kind!=ReefKind.HUMAN || view!=ArtView.TOP
}
object LocalRecognizer {
    // Small offline silhouette vocabulary. Compare resampled stroke paths in both
    // directions so missing limbs and extra branches contribute to the distance.
    private val shapes=mapOf(
        ReefKind.OCTOPUS to listOf("25,46 18,34 20,20 31,9 47,5 62,8 73,19 75,33 68,47|30,45 20,59 8,63 2,59|35,49 29,69 13,76|43,49 42,69 31,86 21,87|49,50 52,73 44,90|58,48 65,68 61,85|65,44 78,61 93,61 99,52|61,27 65,27","22,47 19,34 21,19 32,8 49,4 65,8 77,21 80,38 76,48|25,43 17,54 9,57 3,52|31,46 20,65 9,70 3,66|39,47 31,73 22,82 15,80|45,48 42,79 34,91|54,48 56,80 63,92|60,47 70,77 79,82|68,45 80,65 91,69 98,62|75,43 86,54 97,51","26,52 20,35 28,13 48,6 66,12 78,32 72,53 61,61 40,61 26,52|26,49 12,61 1,58|31,55 18,73 6,74|37,58 29,80 18,84|44,59 40,86 34,94|53,60 55,84 63,92|59,57 70,79 81,83|66,53 79,68 92,70|73,47 87,53 98,47"),
        ReefKind.FISH to listOf("0,20 20,33 37,19 62,16 86,25 100,39 84,51 59,60 34,57 20,46 0,63 0,20"),
        ReefKind.TURTLE to listOf("16,39 24,23 44,17 63,22 75,34 85,25 97,28 100,39 89,46 77,44 68,56 48,62 27,56 16,39|23,25 7,9 16,5 34,21|58,21 70,2 80,6 69,28|27,55 12,69 20,74 40,59|59,59 74,74 81,69 69,52"),
        ReefKind.HUMAN to listOf("46,24 40,19 39,12 44,4 54,3 59,9 58,12 64,16 58,18 56,24 49,25|47,25 40,42 43,57 54,61 56,44 52,29|49,33 59,46 76,42|47,58 36,74 27,91 18,92|53,59 61,74 67,90 78,90","40,18 38,10 42,3 52,1 59,8 58,18 51,23 42,20|49,23 49,57 30,94|49,57 69,95|18,46 48,29 81,43","40,22 35,12 42,2 55,1 63,12 57,22 42,22|41,23 18,48 23,54 41,37 38,60 29,92 39,95 50,69 63,95 73,92 59,58 57,37 79,54 84,47 59,23 41,23"),
        ReefKind.SEAWEED to listOf("40,90 20,70 25,48 10,18|42,90 38,71 52,48 42,28 50,4|45,90 66,72 60,52 77,26","12,95 7,72 17,50 8,28 13,6|38,95 49,70 37,48 50,26 45,2|69,95 63,70 79,46 69,29 77,13"),
        ReefKind.CORAL to listOf("48,92 48,23|48,69 18,49 18,28|20,50 5,42 3,28|48,55 71,42 72,17|70,43 88,30 88,14|48,36 32,25 31,9|47,75 77,66 88,50","48,95 43,66 27,55 13,55 7,47 10,41 25,44 18,24 24,20 33,43 42,49 37,26 40,8 47,6 49,36 59,43 67,29 66,13 73,9 78,31 69,52 82,50 93,35 98,41 89,59 62,66 58,93 48,95")
    )
    private val additional=mapOf(
        Subject(ReefKind.OCTOPUS,ArtView.FRONT) to listOf(shapes.getValue(ReefKind.OCTOPUS)[0]+"|38,33 43,33|56,33 61,33","24,45 20,32 25,17 38,7 52,4 67,10 77,26 78,42 72,50|24,44 13,57 2,56|30,47 20,64 9,71|38,50 29,74 17,84|45,51 42,82 34,93|54,52 56,82 63,93|61,49 71,76 80,82|67,45 82,65 93,68|74,43 87,54 98,49|41,32 43,32|57,32 59,32"),
        Subject(ReefKind.TURTLE,ArtView.SIDE) to listOf("5,59 11,45 21,30 37,23 50,24 63,34 72,49 79,44 84,34 94,33 99,39 95,48 83,51 78,59 68,63 66,74 57,74 54,63 29,64 24,75 15,74 19,62 5,59|11,54 32,58 54,57 71,53"),
        Subject(ReefKind.FISH,ArtView.TOP) to listOf("3,34 18,44 32,40 53,30 69,30 88,39 98,49 89,59 70,66 52,66 31,58 18,54 3,66 6,51 3,34|48,34 39,15 57,24 65,31|48,63 39,82 57,74 66,66|35,50 81,49"),
        Subject(ReefKind.HUMAN,ArtView.TOP) to listOf("30,45 31,29 41,19 54,18 66,27 71,42 68,53 57,62 45,63 34,55 30,45|32,35 20,36 9,46 5,59 11,65 18,59 24,49 32,48|68,35 81,38 92,49 96,61 90,66 82,60 76,49 69,48|26,48 30,63 42,73 60,72 73,60 76,49"),
        Subject(ReefKind.OCTOPUS,ArtView.TOP) to listOf("35,46 40,36 51,32 62,36 68,46 65,58 55,65 42,61 35,46|37,41 24,31 19,19 8,15|45,35 39,21 43,7 39,2|56,34 62,19 74,11 74,2|65,41 81,31 93,32 99,24|66,52 78,56 91,68 98,65|60,62 67,77 64,87 73,97|47,64 41,77 31,87 34,97|36,55 24,63 13,61 3,72")
    )
    private data class Shape(val samples:List<Pair<Float,Float>>,val aspect:Float,val filledExample:Boolean=false){
        // Compare where the crayon mass sits, even when two silhouettes have
        // nearly the same nearest-point distances around the outer edge.
        val mass by lazy {
            FloatArray(25).also { bins ->
                for((x,y) in samples) bins[(y*4.99f).toInt()*5+(x*4.99f).toInt()] += 1f/samples.size
            }
        }
        // Outer extents in vertical and horizontal strips retain fins, flukes
        // and the beak when a child changes the amount of interior hatching.
        val extents by lazy {
            val profile=FloatArray(40){ if(it%2==0) 1f else 0f }
            fun include(offset:Int,along:Float,across:Float){
                val first=offset+2*(along*9.99f).toInt()
                profile[first]=min(profile[first],across)
                profile[first+1]=max(profile[first+1],across)
            }
            for((x,y) in samples){include(0,x,y);include(20,y,x)}
            profile
        }
        val distances by lazy { FloatArray(625){i->
            val x=(i%25)/24f;val y=(i/25)/24f
            samples.minOf{p->val dx=p.first-x;val dy=p.second-y;dx*dx+dy*dy}
        }}
    }
    private fun shape(strokes:List<List<Pair<Float,Float>>>):Shape{
        val all=strokes.flatten()
        val x=all.minOf{it.first};val y=all.minOf{it.second}
        val w=(all.maxOf{it.first}-x).coerceAtLeast(.0001f)
        val h=(all.maxOf{it.second}-y).coerceAtLeast(.0001f)
        val grid=mutableSetOf<Pair<Int,Int>>()
        for(line in strokes){
            var prev=line.first()
            for(p in line){
                val steps=max(1,ceil(24*hypot((p.first-prev.first)/w,(p.second-prev.second)/h)).toInt())
                for(i in 0..steps){
                    val t=i.toFloat()/steps
                    grid+=((prev.first+(p.first-prev.first)*t-x)*24/w).roundToInt() to ((prev.second+(p.second-prev.second)*t-y)*24/h).roundToInt()
                }
                prev=p
            }
        }
        return Shape(grid.map{it.first/24f to it.second/24f},w/h)
    }
    private val refs=(shapes.mapKeys{(k,_)->Subject(k,when{ k.rooted->ArtView.FIXED;k==ReefKind.TURTLE->ArtView.TOP;else->ArtView.SIDE })}+additional)
        .mapValues { (_,variants)->variants.map{drawing->shape(drawing.split('|').map{line->
            line.split(' ').map{val xy=it.split(',');xy[0].toFloat() to xy[1].toFloat()}
        })} }
    private val photoRefs by lazy {
        val extra = CrayonTemplates.entries.groupBy { Subject(it.kind,it.view) }
        refs.mapValues { (subject, outlines) ->
            outlines + extra[subject].orEmpty().map { entry ->
                val samples = mutableListOf<Pair<Float,Float>>()
                entry.rows.split(',').forEachIndexed { y, row ->
                    val bits = row.toInt(16)
                    for(x in 0..24) if(bits and (1 shl x) != 0) samples += x/24f to y/24f
                }
                Shape(samples,entry.aspect,filledExample=true)
            }
        }
    }
    internal fun matchesKnownSideFishPhoto(ink:List<Mark>):Boolean{
        if(ink.isEmpty() || ink.any{it.ink>=0})return false
        val left=ink.minOf{it.x};val top=ink.minOf{it.z}
        val w=ink.maxOf{it.x}-left;val h=ink.maxOf{it.z}-top
        if(w<=0f || h<=0f)return false
        val rows=IntArray(25)
        for(m in ink){
            val x=((m.x-left)*24/w).roundToInt();val y=((m.z-top)*24/h).roundToInt()
            rows[y]=rows[y] or (1 shl x)
        }
        return CrayonTemplates.entries.any{ref->
            if(ref.kind!=ReefKind.FISH || ref.view!=ArtView.SIDE || abs(ln(w/h/ref.aspect))>.035f)false
            else {
                val expected=ref.rows.split(',').map{it.toInt(16)}
                val delta=rows.indices.sumOf{Integer.bitCount(rows[it] xor expected[it])}
                val total=rows.indices.sumOf{Integer.bitCount(rows[it] or expected[it])}
                delta<=.065f*total
            }
        }
    }
    fun detect(ink:List<Mark>)=classify(ink).kind
    fun classify(ink:List<Mark>,forceKind:ReefKind?=null,forceView:ArtView?=null, paper:Boolean=false):Subject{
        if(ink.isEmpty())return Subject(ReefKind.FISH,ArtView.SIDE)
        val strokes=mutableListOf<MutableList<Pair<Float,Float>>>()
        for(m in ink){if(strokes.isEmpty() || m.start)strokes.add(mutableListOf());strokes.last().add(m.x to m.z)}
        fun dist(a:Shape,b:Shape)=a.samples.sumOf{p->b.distances[(p.second*24).roundToInt()*25+(p.first*24).roundToInt()].toDouble()}/a.samples.size
        var best=Double.MAX_VALUE;var result=Subject(ReefKind.FISH,ArtView.SIDE)
        var outlineBest=Double.MAX_VALUE;var outlineSubject=result
        for(turn in 0 until 8)for(mirror in (if(turn==0)listOf(false,true) else listOf(false))){
            val angle=(turn*Math.PI/4).toFloat();val c=cos(angle);val t=sin(angle);val sign=if(mirror)-1f else 1f
            val sample=shape(strokes.map{line->line.map{(x,y)->(x*c-y*t)*sign to (x*t+y*c)}})
            for((subject,variants) in (if(paper) photoRefs else refs)){
                if(forceKind!=null && subject.kind!=forceKind || forceView!=null && subject.view!=forceView)continue
                if(turn!=0 && subject.view!=ArtView.TOP)continue
                val score=variants.minOf { template ->
                    val aspectGap=abs(ln(sample.aspect/template.aspect))
                    val outline=dist(sample,template)+dist(template,sample)
                    val lineScore=outline + .016*aspectGap
                    if(paper && !template.filledExample && lineScore<outlineBest){
                        outlineBest=lineScore
                        outlineSubject=subject.copy(angle=angle,mirror=mirror)
                    }
                    if(paper) {
                        val massGap=sample.mass.indices.sumOf { abs(sample.mass[it]-template.mass[it]).toDouble() }
                        val boundaryGap=sample.extents.indices.sumOf {
                            abs(sample.extents[it]-template.extents[it]).toDouble()
                        } / sample.extents.size
                        outline + .007*aspectGap + .010*massGap + .014*boundaryGap
                    } else lineScore
                }
                if(score<best){best=score;result=subject.copy(angle=angle,mirror=mirror)}
            }
        }
        // In a close match to a known line drawing, small internal eye marks
        // can distinguish two views of the same animal more reliably than fill.
        if(paper && best > .001 && result.kind==outlineSubject.kind && outlineBest<.004) return outlineSubject
        return result
    }
}
