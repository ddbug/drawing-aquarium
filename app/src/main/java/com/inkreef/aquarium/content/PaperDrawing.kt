package com.inkreef.aquarium.content

import android.graphics.*
import kotlin.math.*

/** Sample a single drawing on light paper; compensate for broad, slowly varying
 * shadows before tracing connected horizontal ink runs back into board coordinates. */
object PaperDrawing {
    private val swatches=listOf(0xffd86c40,0xff31578b,0xff30333c,0xff539276,0xffd4a33c,0xffac5488,
        0xff846298,0xffb94949,0xff548caa,0xff858451,0xff87634a,0xff828080).map{it.toInt()}
    private fun rgb(c:Int)=intArrayOf(Color.red(c),Color.green(c),Color.blue(c))
    // Fit each visible paper edge to a consistent dark-to-light transition.
    // This also separates a fin touching the paper edge from the tabletop.
    private fun paperMargin(span:Int,depth:Int,brightness:(Int,Int)->Int):IntArray {
        val margin=IntArray(span){2}
        val columns=(span/10 until span-span/10 step max(1,span/48)).toList()
        var best=0.0
        for(tilt in -8..8){
            val slope=tilt*.025f
            for(mid in 1..depth/5){
                var support=0;var strength=0
                for(x in columns){
                    val y=(mid+slope*(x-span*.5f)).roundToInt()
                    if(y !in 2 until depth-3)continue
                    val contrast=(brightness(x,y+2)+brightness(x,y+1)-brightness(x,y-1)-brightness(x,y-2))/2
                    if(contrast>=10){support++;strength+=min(contrast,55)}
                }
                if(support<columns.size*.54)continue
                val score=strength.toDouble()/columns.size
                if(score>best){
                    best=score
                    for(x in margin.indices)margin[x]=(mid+slope*(x-span*.5f)).roundToInt().plus(3).coerceIn(2,depth/4)
                }
            }
        }
        return margin
    }

    fun read(bitmap:Bitmap):List<Mark> = extract(bitmap,false).pieces.single().ink
    internal fun readSheet(bitmap:Bitmap):PaperSheet = extract(bitmap,true)
    private fun extract(bitmap:Bitmap,split:Boolean):PaperSheet{
        require(bitmap.width>=20 && bitmap.height>=20){"图片太小，请选清晰的纸面图"}
        val factor=360f/max(bitmap.width,bitmap.height)
        val w=max(1,(bitmap.width*factor).roundToInt());val h=max(1,(bitmap.height*factor).roundToInt())
        require(min(w,h)>=32){"请裁切至纸上的单个生物"}
        val scaled=Bitmap.createScaledBitmap(bitmap,w,h,true)
        val p=IntArray(w*h);scaled.getPixels(p,0,w,0,0,w,h)
        val l=IntArray(p.size){i->if(Color.alpha(p[i])<128)255 else (Color.red(p[i])*3+Color.green(p[i])*6+Color.blue(p[i]))/10}
        val tw=(w+23)/24;val th=(h+23)/24
        val lights=IntArray(tw*th){i->
            val left=i%tw*24;val top=i/tw*24
            val values=mutableListOf<Int>()
            for(y in top until min(h,top+24) step 2)for(x in left until min(w,left+24) step 2)values.add(l[y*w+x])
            values.sort();values[(values.size-1)*9/10]
        }
        val global=lights.sorted()[lights.size*4/5]
        require(global>=105){"纸面太暗，请增加光照"}
        val white=IntArray(p.size){i->
            val c=p[i];val r=Color.red(c);val g=Color.green(c);val b=Color.blue(c)
            l[i]-(maxOf(r,g,b)-minOf(r,g,b))/2
        }
        val upper=paperMargin(w,h){x,y->white[y*w+x]}
        val lower=paperMargin(w,h){x,y->white[(h-1-y)*w+x]}
        val leftEdge=paperMargin(h,w){y,x->white[y*w+x]}
        val rightEdge=paperMargin(h,w){y,x->white[y*w+w-1-x]}
        // A cream sheet in warm window light can itself have a 50-level RGB
        // spread. Estimate its tint from lit pixels just inside the fitted sheet.
        val rimTint=mutableListOf<Int>()
        val band=max(6,min(w,h)/10)
        for(y in 2 until h-2 step 3)for(x in 2 until w-2 step 3){
            val inset=minOf(y-upper[x],h-1-lower[x]-y,x-leftEdge[y],w-1-rightEdge[y]-x)
            val i=y*w+x
            if(inset in 2..band && l[i]>=global-35){
                val c=rgb(p[i]);rimTint+=c.max()-c.min()
            }
        }
        rimTint.sort()
        val chromaThreshold=if(rimTint.size>=16) (rimTint[rimTint.size*3/4]+24).coerceIn(49,85) else 49
        val mask=BooleanArray(p.size)
        for(y in 2 until h-2)for(x in 2 until w-2){
            if(y<upper[x] || y>=h-lower[x] || x<leftEdge[y] || x>=w-rightEdge[y])continue
            val i=y*w+x;val ch=rgb(p[i])
            val local=lights[(y/24)*tw+x/24]
            val paper=max(local,global-46)
            mask[i]=Color.alpha(p[i])>=128 && (paper-l[i]>max(25,paper/7) ||
                (ch.max()-ch.min()>chromaThreshold && ch.min()<paper-38))
        }
        val pixels=mutableListOf<Int>();val queue=ArrayDeque<Int>()
        for(seed in mask.indices){
            if(!mask[seed])continue
            val region=mutableListOf<Int>()
            queue.add(seed);mask[seed]=false
            while(queue.isNotEmpty()){
                val i=queue.removeFirst();region.add(i)
                for(dy in -1..1)for(dx in -1..1){
                    val j=i+dy*w+dx
                    if(j in mask.indices && mask[j]){mask[j]=false;queue.add(j)}
                }
            }
            // A photographed desk or a shadow along the paper edge often forms a
            // connected frame. Keep isolated extremities of the drawing near an edge.
            if(region.size < max(5,w*h/16000)) continue
            val edgeBand = max(4, min(w,h)/14)
            val outer = region.count {
                val x=it%w; val y=it/w
                x<edgeBand || x>=w-edgeBand || y<edgeBand || y>=h-edgeBand
            }
            val touchesFrame = region.any { it%w==2 || it%w==w-3 || it/w==2 || it/w==h-3 }
            if(touchesFrame && outer > region.size*.55) continue
            pixels.addAll(region)
        }
        // Cluster nearby fragments of the same crayon mark before calculating
        // its bounds. A fleck of desk or a crease should not scale down the subject.
        var groups=listOf<List<Int>>(pixels)
        if(pixels.isNotEmpty()){
            val block = if(split) max(3,max(w,h)/80) else max(4,max(w,h)/40)
            val cols=(w+block-1)/block; val rows=(h+block-1)/block
            fun bin(i:Int)=(i/w/block)*cols+(i%w/block)
            val counts=IntArray(cols*rows)
            val atMargin=IntArray(cols*rows)
            for(i in pixels){
                val b=bin(i);val x=i%w;val y=i/w
                counts[b]++
                val nearFittedEdge=(upper[x]>2 && y-upper[x]<band) ||
                    (lower[x]>2 && h-y-lower[x]<band) ||
                    (leftEdge[y]>2 && x-leftEdge[y]<band) ||
                    (rightEdge[y]>2 && w-x-rightEdge[y]<band)
                if(nearFittedEdge)atMargin[b]++
            }
            val edgeFragment=BooleanArray(counts.size)
            val owner=IntArray(counts.size)
            val sizes=IntArray(counts.size)
            for(seed in counts.indices){
                if(counts[seed]==0 || sizes[seed]!=0) continue
                val cluster=mutableListOf<Int>(); var total=0
                queue.add(seed); sizes[seed]=-1
                while(queue.isNotEmpty()){
                    val b=queue.removeFirst();cluster.add(b);total+=counts[b]
                    for(y in max(0,b/cols-1)..min(rows-1,b/cols+1)){
                        for(x in max(0,b%cols-1)..min(cols-1,b%cols+1)){
                            val n=y*cols+x
                            if(counts[n]>0 && sizes[n]==0){sizes[n]=-1;queue.add(n)}
                        }
                    }
                }
                val onEdge=cluster.sumOf { atMargin[it] } > total*.80
                for(b in cluster){sizes[b]=total;edgeFragment[b]=onEdge;owner[b]=seed}
            }
            val largest=sizes.max()
            val minimum=largest/40
            val main=sizes.indices.filter { sizes[it]>=max(1,minimum) }
            val leftBin=main.minOf { it%cols }-1; val rightBin=main.maxOf { it%cols }+1
            val topBin=main.minOf { it/cols }-1; val bottomBin=main.maxOf { it/cols }+1
            pixels.removeAll {
                val b=bin(it)
                (edgeFragment[b] && sizes[b]<largest/10) ||
                    (sizes[b]<minimum && (b%cols !in leftBin..rightBin || b/cols !in topBin..bottomBin))
            }
            if(split){
                val regions=pixels.groupBy { owner[bin(it)] }.values.sortedByDescending { it.size }
                val objects=mutableListOf<MutableList<Int>>()
                val bounds=mutableListOf<Rect>()
                for(region in regions){
                    val box=Rect(region.minOf{it%w},region.minOf{it/w},region.maxOf{it%w}+1,region.maxOf{it/w}+1)
                    // Isolated eyes and pigment islands belong to their enclosing subject.
                    val parent=bounds.indexOfFirst { it.contains(box) }
                    if(parent>=0){ objects[parent].addAll(region);continue }
                    if(region.size < max(24,largest/32) || min(box.width(),box.height())<9)continue
                    objects.add(region.toMutableList());bounds.add(box)
                }
                if(objects.size>1) groups=objects
            }
        }
        require(pixels.size in 24..w*h*57/100){"请用浅色纸，只保留一幅清晰的画"}
        val sheetScale=PaperSheet.metersPerPixel(w,h)
        val pieces=groups.map { group -> samplePiece(group,w,p,l,h,sheetScale) }
        val photo=if(pieces.size>1){
            val k=min(1f,900f/max(bitmap.width,bitmap.height))
            Bitmap.createScaledBitmap(bitmap,(bitmap.width*k).roundToInt(),(bitmap.height*k).roundToInt(),true)
        }else null
        return PaperSheet(pieces,photo)
    }
    private fun samplePiece(pixels:List<Int>,w:Int,p:IntArray,l:IntArray,h:Int,sheetScale:Float):PaperPiece {
        val left=pixels.minOf{it%w};val right=pixels.maxOf{it%w}
        val top=pixels.minOf{it/w};val bottom=pixels.maxOf{it/w}
        require(right-left>=8 && bottom-top>=8){"未找到完整轮廓"}
        val px=min(.34f/(right-left+1),.215f/(bottom-top+1))
        val cell=max(1f,max(right-left+1,bottom-top+1)/66f)
        val gw=((right-left)/cell).toInt()+1;val gh=((bottom-top)/cell).toInt()+1
        val selected=IntArray(gw*gh){-1}
        for(i in pixels){
            val x=((i%w-left)/cell).toInt();val y=((i/w-top)/cell).toInt();val j=y*gw+x
            if(selected[j]<0 || l[i]<l[selected[j]])selected[j]=i
        }
        val result=mutableListOf<Mark>()
        for(y in 0 until gh){
            var last=0
            for(x in 0 until gw){
                val i=selected[y*gw+x]
                if(i<0){last=0;continue}
                val ch=rgb(p[i])
                val color=swatches.minBy{c->
                    val d=rgb(c);(0..2).sumOf{k->(ch[k]-d[k])*(ch[k]-d[k])}
                }
                val bx=(x*cell-(right-left)/2f)*px
                val bz=(y*cell-(bottom-top)/2f)*px
                result.add(Mark(bx,bz,color,last!=color));last=color
            }
        }
        require(result.size>=10){"笔迹过少，请把画拍大一些"}
        return PaperPiece(result,((right+left+1-w)/2f)*sheetScale,((bottom+top+1-h)/2f)*sheetScale,sheetScale/px)
    }
}

