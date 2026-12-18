package com.inkreef.aquarium.content

import androidx.compose.runtime.*
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.ecs.animation.AnimationPlaybackController
import com.pico.spatial.core.math.*
import com.pico.spatial.sense.plane.PlaneAnchor
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.*

internal val Entity.pose get()=components[TransformComponent::class.java]!!
internal fun Entity.move(x:Float,y:Float,z:Float){pose.setPosition(Vector3(x,y,z))}

private data class Swimmer(val e:Entity,val life:ResidentLife,val record:JSONObject,val kind:ReefKind,val heading:Float,val motion:AnimationPlaybackController?,val art:String)
@OptIn(com.pico.spatial.core.annotation.ExperimentalSpatialApi::class)
class Aquarium(val store:ReefStore,assets:android.content.res.AssetManager) {
    val root=Entity()
    val anchored=Entity()
    val board=Entity()
    var step by mutableStateOf(Step.DRAW)
    var message by mutableStateOf("环顾房间，识别地面后记录空间")
    var room by mutableStateOf("")
    var surfaces by mutableStateOf("")
    var libraryVersion by mutableIntStateOf(0)
    var color by mutableIntStateOf(store.selectedInk)
        private set
    var library by mutableStateOf(false)
    var canUndo by mutableStateOf(false)
        private set
    private val paletteVisible get()=step==Step.DRAW && room.isNotEmpty() && !library
    private val tray:PaintTray
    private val leftPaint=TrayFinger()
    private val rightPaint=TrayFinger()
    private fun colorTouch(finger:TrayFinger,p:Vector3?,down:Boolean):Boolean{
        if(!paletteVisible || p==null){finger.reset();return false}
        if(!finger.update(p.x,p.y,p.z,down))return false
        if(finger.picked>=0){
            color=finger.picked
            tray.choose(color)
            store.selectedInk=color
            contact=false
            if(feedArmed)feedArmed=false
            message="用食指贴着画布画画，画好后点「完成」"
            android.util.Log.i("InkReefPalette","ink=$color hand="+if(finger===leftPaint)"left" else "right")
        }
        return true
    }
    var hasFloor by mutableStateOf(false)
    internal val occlusion=FurnitureOcclusion(root)
    private val habitat:ReefHabitat
    private val mats=mutableMapOf<Int,UnlitMaterial>()
    private val cube=MeshResource.createBox(Vector3(1f)).also { it.toGlobal() }
    private val sphere=MeshResource.createSphere(1f).also { it.toGlobal() }
    private fun shape(parent:Entity,c:Int,x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,round:Boolean=false):Entity {
        val e=ModelEntity(if(round)sphere else cube,material(c))
        parent.addChild(e);e.move(x,y,z);e.pose.setScaleVector(Vector3(sx,sy,sz));return e
    }
    private fun material(c:Int)=mats.getOrPut(c){UnlitMaterial.create().apply{
        toGlobal()
        setBaseColor(Color4(((c ushr 16) and 255)/255f,((c ushr 8) and 255)/255f,(c and 255)/255f,1f))
    }}
    private val paper:PaperSurface
    private val draft=LiveCrayon(board)
    private var sourceMarks=0
    private var sourceImage:BoardImage?=null
    private var finishedInk:BoardImage?=null
    private val ink=mutableListOf<Mark>()
    private val swimmers=mutableListOf<Swimmer>()
    private val planes=mutableMapOf<UUID,Pair<PlaneAnchor,Entity>>()
    var kind by mutableStateOf(ReefKind.FISH)
        private set
    var subject by mutableStateOf(Subject(ReefKind.FISH,ArtView.SIDE))
        private set
    private var baked:Baked?=null
    private val pending=mutableListOf<PaperPiece>()
    private var selected:PaperPiece?=null
    private var photoBoard:BoardImage?=null
    val editableKind get()=photoBoard==null && step==Step.READY && !store.works.has(art)
    private var baseOffset=0f
    private var art=""
    private var held:Entity?=null
    private var contact=false
    private var pinched=false
    private var grip=Vector3.ZERO
    private var modelGrip=Vector3.ZERO
    private fun positionHeld(tip:Vector3, amount:Float){
        val e=held ?: return
        e.pose.setScaleVector(Vector3(amount))
        e.pose.setEulerAngles(EulerAngles(if(subject.view==ArtView.TOP || kind==ReefKind.FISH)0f else -90f*(1-amount),0f,0f))
        e.move(0f,0f,0f)
        val offset=e.convertPositionTo(modelGrip,board)
        e.move(tip.x-offset.x,tip.y-offset.y,tip.z-offset.z)
    }
    private fun fishGrip():Vector3{
        val gx=selected?.localX(grip.x) ?: grip.x
        val gz=selected?.localZ(grip.z) ?: grip.z
        baked?.let{b->
            val u=((gx/.48f+.5f)*(FishArt.W-1)+.5f-b.centerX)*b.scale
            val v=(b.centerZ-(gz/.30f+.5f)*(FishArt.H-1)-.5f)*b.scale
            return if(subject.view==ArtView.TOP)Vector3(u,0f,-v) else Vector3(u,v,0f)
        }
        val minX=ink.minOf{it.x};val maxX=ink.maxOf{it.x}
        val minZ=ink.minOf{it.z};val maxZ=ink.maxOf{it.z}
        val scale=.28f/max(.02f,max(maxX-minX,maxZ-minZ))
        return Vector3((grip.x-(minX+maxX)/2)*scale,((minZ+maxZ)/2-grip.z)*scale,0f)
    }
    private var stretch=0f
    private var residentsTraceAt=0f
    private var traceAt=0f
    private val area=SwimArea()
    private var player:Vector3?=null
    private var grabbed:Swimmer?=null
    private var grabStart=Vector3.ZERO
    private var grabOffset=Vector3.ZERO
    private var rayDepth=0f
    private var placement:Vector3?=null
    var voiceResident by mutableStateOf<String?>(null)
        private set
    var feedArmed by mutableStateOf(false)
        private set
    private var food:Vector3?=null
    private var foodUntil=0f
    private val pellets=mutableListOf<Entity>()
    private var marker:Entity?=null
    var notice by mutableStateOf("")
        private set
    var noticePanel:Entity?=null
    private var shown:Pair<Swimmer,JSONObject>?=null
    private var elapsed=0f
    private var floor=JSONArray()
    init {
        root.addChild(anchored);root.addChild(board);board.move(-.137f,1.08f,-.475f)
        habitat=ReefHabitat(root,board,occlusion,assets)
        paper=PaperSurface(board,material(0xfffffcf3.toInt()))
        tray=PaintTray(board,color)
        tray.update(false,-1,0f)
    }
    fun plane(p:PlaneAnchor,removed:Boolean){
        occlusion.plane(p,removed)
        planes.remove(p.anchorUUID)?.second?.destroy()
        val label=p.semantics.toString().uppercase()
        if(!removed && label in setOf("FLOOR","WALL","CEILING")){
            val e=Entity()
            root.addChild(e);e.pose.setPosition(root.convertPositionFrom(p.transform.position,null))
            e.pose.setQuaternion(root.convertRotationFrom(p.transform.rotation.toQuat(),null))
            planes[p.anchorUUID]=p to e
            val surface=if(label=="FLOOR" || label=="CEILING"){
                val vertices=p.vertices.map{e.convertPositionTo(it,root)}
                p.indices.map{vertices[it]}
            }else emptyList()
            habitat.updateSurface(p.anchorUUID,label,surface)
        }else habitat.updateSurface(p.anchorUUID,label,emptyList())
        hasFloor=planes.values.any{it.first.semantics.toString()=="FLOOR"}
        if(label=="CEILING" || label=="FLOOR"){
            fun height(type:String)=planes.values.filter{it.first.semantics.toString()==type}.mapNotNull{(plane,entity)->
                plane.vertices.firstOrNull()?.let{entity.convertPositionTo(it,root).y}
            }.minOrNull()
            val bottom=height("FLOOR") ?: 0f
            habitat.fitLighting(height("CEILING") ?: (bottom+3.2f))
        }
        surfaces=planes.values.groupingBy{it.first.semantics.toString()}.eachCount().entries.joinToString("  "){ "${it.key} ${it.value}" }
        if(room.isNotEmpty() && hasFloor)recordFloor()
    }
    private fun landmarks(target:Entity?):JSONArray{
        val rows=mutableListOf<String>()
        for((p,e) in planes.values){
            val label=p.semantics.toString()
            if(label !in setOf("WALL","CEILING") || p.vertices.isEmpty())continue
            val vs=p.vertices.map{e.convertPositionTo(it,target)}
            fun key(f:(Vector3)->Float)= (vs.map(f).average()*20).roundToInt()
            rows.add(listOf(label,key{it.x},key{it.y},key{it.z}).joinToString(","))
        }
        return JSONArray(rows.sorted())
    }
    // Geometry fallback is valid only in an already coincident reference frame.
    // Do not infer an orientation from a rectangular floor or choose between ambiguous rooms.
    fun matchScannedRoom(allowLegacy:Boolean):Boolean{
        if(!hasFloor || room.isNotEmpty())return false
        val current=mutableListOf<Vector3>()
        for((p,e) in planes.values)if(p.semantics.toString()=="FLOOR")
            p.indices.forEach{current.add(e.convertPositionTo(p.vertices[it],null))}
        if(current.isEmpty())return false
        val features=landmarks(null)
        val observed=(0 until features.length()).map(features::getString).toSet()
        val matches=store.rooms.keys().asSequence().filter{id->
            val saved=store.rooms.getJSONObject(id)
            val v=saved.optJSONArray("floor") ?: return@filter false
            val old=(0 until v.length()).map{v.getJSONArray(it)}.map{Vector3(it.getDouble(0).toFloat(),it.getDouble(1).toFloat(),it.getDouble(2).toFloat())}
            fun close(a:Vector3,b:Vector3)=abs(a.x-b.x)<.035f && abs(a.y-b.y)<.035f && abs(a.z-b.z)<.035f
            if(old.isEmpty() || !old.all{a->current.any{close(a,it)}} || !current.all{a->old.any{close(a,it)}})return@filter false
            val prior=saved.optJSONArray("landmarks")
            if(prior==null)return@filter allowLegacy
            val keys=(0 until prior.length()).map(prior::getString).toSet()
            keys.size>=4 && keys.any{it.startsWith("CEILING")} && keys.any{it.startsWith("WALL")} &&
                observed.intersect(keys).size>=.85*max(keys.size,observed.size)
        }.toList()
        if(matches.size!=1)return false
        locate(matches.single(),Vector3.ZERO,Quat.identity())
        message="已按房间轮廓重新对齐，原有居民已恢复"
        return true
    }
    private fun recordFloor(){
        val result=JSONArray()
        for((p,e) in planes.values)if(p.semantics.toString()=="FLOOR"){
            for(i in p.indices){val v=e.convertPositionTo(p.vertices[i],anchored);result.put(JSONArray(listOf(v.x,v.y,v.z)))}
        }
        if(result.length()>0){floor=result;area.update(result);store.floor(room,result)}
        area.ceiling=planes.values.filter{it.first.semantics.toString()=="CEILING"}.flatMap{(p,e)->p.vertices.take(4).map{e.convertPositionTo(it,anchored).y}}.minOrNull() ?: Float.POSITIVE_INFINITY
        val geometry=landmarks(anchored)
        if(geometry.length()>=4)store.landmarks(room,geometry)
    }
    fun locate(id:String,position:Vector3,rotation:Quat){
        anchored.pose.setPosition(root.convertPositionFrom(position,null))
        anchored.pose.setQuaternion(root.convertRotationFrom(rotation,null))
        if(id==room)return
        clearInteractions();swimmers.forEach{it.e.destroy()};swimmers.clear();room=id;store.setRoom(id)
        val saved=store.rooms.getJSONObject(id)
        floor=saved.optJSONArray("floor") ?: JSONArray()
        area.update(floor)
        if(hasFloor)recordFloor()
        val list=saved.getJSONArray("residents")
        for(i in 0 until list.length())addResident(list.getJSONObject(i))
        if(pending.isNotEmpty())showPending()
        else message="空间已对齐 · 食指贴近画布作画，完成后捏住笔迹上提"
    }
    fun lostRoom(){
        clearInteractions();swimmers.forEach{it.e.destroy()};swimmers.clear();room="";cancel()
        message="空间定位已丢失，请重新对齐"
    }
    private fun floorHeight(x:Float,z:Float)=area.floor(x,z)
    private fun clearDraft(){
        sourceImage?.close();sourceImage=null;sourceMarks=0
        draft.clear()
    }
    private fun updateDraft(){
        draft.sync(ink.subList(sourceMarks,ink.size))
        canUndo=ink.size>sourceMarks
    }
    fun reset(){
        library=false;feedArmed=false
        pending.clear();selected=null;photoBoard?.close();photoBoard=null
        clearActive()
        if(room.isNotEmpty())message="轻触右侧调色板选色，用食指在纸上画画"
    }
    fun undoStroke(){
        if(!canUndo || step!=Step.DRAW || ink.isEmpty() || photoBoard!=null)return
        val start=ink.indexOfLast{it.start}.coerceAtLeast(sourceMarks)
        while(ink.size>start){
            ink.removeAt(ink.lastIndex)
        }
        updateDraft()
        contact=false
        message=if(ink.isNotEmpty())"已撤销上一笔" else "画布已清空，轻触右侧调色板选色"
    }
    private fun clearActive(){
        if(art.isNotEmpty() && !store.works.has(art)){store.model(art).delete();store.preview(art).delete()}
        finishedInk?.close();finishedInk=null
        held?.destroy();held=null;clearDraft();ink.clear();canUndo=false
        art="";step=Step.DRAW;contact=false;stretch=0f;warp()
    }
    fun finish(){
        if(room.isEmpty()){message="请先记录或对齐当前空间";return}
        generateDrawing()
    }
    private fun generateDrawing(paper:Boolean=false){
        if(ink.size<6){message="请先画出作品的轮廓";return}
        subject=LocalRecognizer.classify(ink,paper=paper);kind=subject.kind
        if(!subject.supported){message="请改画人物侧面，当前笔迹已保留";return}
        art=UUID.randomUUID().toString()
        bake()
    }
    fun changeKind(){
        if(!editableKind)return
        kind=ReefKind.values()[(kind.ordinal+1)%ReefKind.values().size]
        subject=LocalRecognizer.classify(ink,kind,if(kind==ReefKind.HUMAN)ArtView.SIDE else null)
        bake()
    }
    fun changeView(){
        if(!editableKind || kind.rooted || kind==ReefKind.HUMAN)return
        val options=if(kind==ReefKind.OCTOPUS)listOf(ArtView.FRONT,ArtView.SIDE,ArtView.TOP) else listOf(ArtView.SIDE,ArtView.TOP)
        subject=LocalRecognizer.classify(ink,kind,options[(options.indexOf(subject.view)+1)%options.size])
        bake()
    }
    internal fun importSheet(sheet:PaperSheet){
        if(sheet.pieces.size==1){importDrawing(sheet.pieces.single().ink);return}
        require(sheet.pieces.isNotEmpty())
        val photo=requireNotNull(sheet.photo)
        val supported=sheet.pieces.filter { it.subject.supported }
        require(supported.isNotEmpty()){"未找到可放生的生物"}
        reset()
        photoBoard=try{BoardImage.photo(board,paper.mesh,photo)}finally{photo.recycle()}
        pending.addAll(supported)
        showPending()
    }
    private fun showPending(){
        step=Step.READY
        val names=pending.joinToString("、"){it.subject.kind.label}
        message=if(room.isEmpty())"已识别："+names+" · 请先记录或对齐空间"
            else "可捏提："+names
    }
    private fun activate(piece:PaperPiece):Boolean{
        if(selected===piece && art.isNotEmpty() && baked!=null)return true
        clearActive()
        selected=piece;subject=piece.subject;kind=subject.kind;ink.addAll(piece.ink)
        art=UUID.randomUUID().toString();baked=null
        bake()
        if(baked!=null)return true
        val error=message;clearActive();selected=null;step=Step.READY;message=error;return false
    }
    fun importDrawing(lines:List<Mark>){
        reset();ink.addAll(lines);generateDrawing(paper=true)
        // Photo ink uses raw ARGB. Keep it in a separate flat layer if the user must correct an outline.
        if(step==Step.DRAW && ink.isNotEmpty()){
            sourceImage=BoardImage.drawing(board,paper.mesh,ink)
            sourceMarks=ink.size
        }
    }
    private fun bake(){
        step=Step.DRAW
        runCatching { baked=FishArt.bake(ink,store.model(art),store.preview(art),kind,subject);baseOffset=baked!!.base;ready() }
            .onFailure { message="生成失败："+it.message }
    }
    private fun ready(){
        if(photoBoard==null && finishedInk==null){
            finishedInk=BoardImage.drawing(board,paper.mesh,ink)
            clearDraft()
            canUndo=false
        }
        step=Step.READY;message=listOf(kind.label,subject.view.label,"捏住笔迹，向上提取").filter{it.isNotBlank()}.joinToString(" · ");contact=false
    }
    fun reuse(id:String){
        if(room.isEmpty()){message="请先对齐空间";return}
        reset();store.upgradeSculpt(id);art=id;kind=store.kindOf(id);subject=store.subjectOf(id)
        val w=store.works.getJSONObject(id)
        baked=if(w.has("scale"))Baked(w.optDouble("baseOffset",0.0).toFloat(),w.getDouble("heading").toFloat(),w.getDouble("cx").toFloat(),w.getDouble("cz").toFloat(),w.getDouble("scale").toFloat()) else null
        baseOffset=store.works.getJSONObject(id).optDouble("baseOffset",0.0).toFloat();ink.addAll(marks(store.works.getJSONObject(id).getJSONArray("marks")));ready()
    }
    fun cancel(){
        if(step==Step.PULL || step==Step.HELD){held?.destroy();held=null;step=Step.READY}
        contact=false;pinched=false
    }
    private fun warp(){
        paper.warp(grip,stretch)
    }
    fun tick(point:Vector3?,strength:Float,dt:Float,aim:Vector3?=null,headTarget:Vector3?=null,headYaw:Float=0f,eyePosition:Vector3?=null){
        player=headTarget?.let{anchored.convertPositionFrom(it,null)}
        val ray=if(point!=null && aim!=null)direction(anchored.convertPositionFrom(point,null),anchored.convertPositionFrom(aim,null)) else null

        elapsed+=dt
        occlusion.flush()
        habitat.tick(elapsed,eyePosition?.let{root.convertPositionFrom(it,null)})
        if(stretch>0f && step!=Step.PULL){
            stretch*=exp(-dt*24)
            if(stretch<.0003f)stretch=0f
            warp()
        }
        updateResidents(dt)
        if(notice.isNotEmpty() && headTarget!=null){
            val p=root.convertPositionFrom(headTarget,null)
            noticePanel?.move(p.x,p.y+.18f,p.z)
            noticePanel?.pose?.setQuaternion(root.convertRotationFrom(EulerAngles(0f,headYaw,0f).toQuat(),null))
        }
        if(elapsed>=residentsTraceAt && android.util.Log.isLoggable("InkReefMotion",android.util.Log.DEBUG)){
            residentsTraceAt=elapsed+1f
            for(s in swimmers){
                if(s.kind==ReefKind.FISH)traceFishPose(s.e,s.art,"swim")
                val reminder=s.record.optJSONArray("reminders")?.optJSONObject(0)
                if(reminder!=null){
                    val left=reminder.getLong("time")-java.lang.System.currentTimeMillis()
                    android.util.Log.d("InkReefLife","reminder="+s.life.id+" left="+left+" player="+player+" distance="+player?.let{distance(it,s.life.pos)}+" shown="+(shown?.first===s))
                }
                val v=s.e.convertPositionTo(Vector3.ZERO,anchored)
                android.util.Log.d("InkReefMotion","id="+s.life.id+" kind="+s.kind+" center="+v.x+","+v.y+","+v.z+
                    " playing="+(s.motion?.isPlaying() ?: false)+" time="+(s.motion?.getTime() ?: 0f))
            }
        }
        val paintHit=if(grabbed==null)colorTouch(rightPaint,point?.let{board.convertPositionFrom(it,null)},strength>.76f) else false
        tray.update(paletteVisible,if(rightPaint.hover>=0)rightPaint.hover else leftPaint.hover,dt)
        if(paintHit){
            setMarker(null);contact=false;pinched=strength>.42f
            return
        }
        if(point==null){if(grabbed!=null)endResidentGrab(false)
            if(pullEvent(step,false,false,pinched,false,0f)==GestureEvent.CANCEL)cancel()
            contact=false;pinched=false;return}
        val p=board.convertPositionFrom(point,null)
        if(elapsed>traceAt && android.util.Log.isLoggable("InkReefHand",android.util.Log.DEBUG)){
            traceAt=elapsed+.20f
            val localTip=anchored.convertPositionFrom(point,null)
            android.util.Log.d("InkReefHand","tip="+localTip.x+","+localTip.y+","+localTip.z+" ray="+ray+" player="+player)
            android.util.Log.d("InkReefHand","board=["+p.x+","+p.y+","+p.z+"] pinch="+strength+" state="+step+" marks="+ink.size)
        }
        val down=strength>if(pinched).42f else .76f
        val near=abs(p.x)<.236f && abs(p.z)<.146f && p.y in -.012f.. .018f
        if(room.isNotEmpty() && step!=Step.PULL && step!=Step.HELD && interact(anchored.convertPositionFrom(point,null),ray,down,near)){
            pinched=down;contact=false;return
        }
        if(library && near){pinched=down;contact=false;return}
        val canGrab=room.isNotEmpty() && step==Step.READY && near && down && !pinched
        val hit=canGrab && if(photoBoard!=null){
            val target=pending.firstOrNull { it.contains(p.x,p.z) }
            target!=null && activate(target)
        }else ink.any{hypot(it.x-p.x,it.z-p.z)<.018f}
        val event=pullEvent(step,true,down,pinched,hit,p.y-grip.y)
        when(step){
            Step.DRAW->{
                if(near && room.isNotEmpty() && !library && !down && ink.size-sourceMarks<WaxPage.CAP){
                    val last=ink.lastOrNull()
                    val d=if(last==null)0f else hypot(p.x-last.x,p.z-last.z)
                    if(!contact || d>.0035f){
                        val steps=if(contact)ceil(d/.0038f).toInt().coerceIn(1,40) else 1
                        for(i in 1..min(steps,WaxPage.CAP-ink.size+sourceMarks)){
                            val t=i.toFloat()/steps
                            val x=if(contact && last!=null)last.x+(p.x-last.x)*t else p.x
                            val z=if(contact && last!=null)last.z+(p.z-last.z)*t else p.z
                            ink.add(Mark(x,z,color,!contact && i==1))
                        }
                        updateDraft()
                    };contact=true
                }else contact=false
            }
            Step.READY->if(event==GestureEvent.GRAB){
                grip=p;modelGrip=fishGrip();held=Entity.load(store.model(art)).also{board.addChild(it);it.pose.setScaleVector(Vector3(.001f));it.pose.setPosition(p)}
                step=Step.PULL;message="继续上提，或松手取消"
            }
            Step.PULL->if(event==GestureEvent.CANCEL){cancel()}else{
                stretch=(p.y-grip.y).coerceIn(0f,.10f);warp()
                val emergence=(stretch/.098f).coerceIn(.001f,1f)
                positionHeld(p,emergence)
                if(kind==ReefKind.FISH && android.util.Log.isLoggable("InkReefMotion",android.util.Log.DEBUG) && emergence>.02f)
                    held?.let { traceFishPose(it,art,if(event==GestureEvent.DETACH)"detach" else "pull") }
                if(event==GestureEvent.DETACH){
                    store.saveArt(art,ink,kind,baseOffset,subject,baked);libraryVersion++;step=Step.HELD;message="作品已入库，松指放生"
                }
            }
            Step.HELD->{positionHeld(p,1f)
                if(event==GestureEvent.RELEASE){
                    val v=held?.convertPositionTo(Vector3.ZERO,anchored) ?: anchored.convertPositionFrom(point,null)
                    val floorY=floorHeight(v.x,v.z)
                    if(room.isNotEmpty() && floorY!=null){
                        addResident(store.spawn(room,art,v.x,if(kind.rooted)floorY+baseOffset else v.y,v.z));message="已放生 · 可从作品库再次取出"
                    }else message="该处不在已识别的地面上方，作品已收回"
                    val piece=selected
                    if(piece!=null && room.isNotEmpty() && floorY!=null){
                        pending.remove(piece);photoBoard?.erase(piece)
                    }
                    if(pending.isEmpty()){
                        val status=message
                        reset()
                        message=status
                    } else {
                        clearActive();selected=null;showPending()
                    }
                }
            }
        }
        pinched=down
    }
    fun armFood(){feedArmed=!feedArmed;message=if(feedArmed)"在水中捏一下投放鱼粮" else "已收起鱼粮"}
    private var leftPinched=false
    fun leftFeed(tip:Vector3?,strength:Float){
        val down=tip!=null && strength>if(leftPinched).42f else .76f
        if(colorTouch(leftPaint,tip?.let{board.convertPositionFrom(it,null)},down)){
            leftPinched=down
            return
        }
        if(down && !leftPinched && room.isNotEmpty() && grabbed==null && step!=Step.PULL && step!=Step.HELD){
            area.clamp(anchored.convertPositionFrom(tip!!,null))?.let{scatterFood(it)}
        }
        leftPinched=down
    }
    private fun scatterFood(pos:Vector3){
        food=pos;foodUntil=elapsed+9f;feedArmed=false
        pellets.forEach{it.destroy()};pellets.clear()
        repeat(7){i->pellets+=shape(anchored,0xffefb652.toInt(),pos.x+.045f*cos(i*2.4f),pos.y+.012f*i,pos.z+.045f*sin(i*2.4f),.012f,.012f,.012f,true)}
        swimmers.forEach{it.life.drawnToFood=!it.kind.rooted && distance(it.life.pos,pos)<=1.6f}
        message="已投食 · 附近生物 "+swimmers.count{it.life.drawnToFood};android.util.Log.d("InkReefLife","feed count="+swimmers.count{it.life.drawnToFood}+" at="+pos)
    }
    private fun clearInteractions(){
        grabbed=null;voiceResident=null;feedArmed=false;food=null
        marker?.destroy();marker=null;pellets.forEach{it.destroy()};pellets.clear()
        shown=null;notice=""
    }
    private fun setMarker(p:Vector3?){
        if(p==null){marker?.destroy();marker=null;return}
        val e=marker ?: shape(anchored,0xffffd069.toInt(),p.x,p.y,p.z,.023f,.023f,.023f,true).also{marker=it}
        e.pose.setPosition(p)
    }
    private fun endResidentGrab(commit:Boolean){
        val s=grabbed ?: return
        val p=if(commit)placement ?: grabStart else grabStart
        s.life.pos=p;s.e.pose.setPosition(p);s.life.destination=null
        if(commit){android.util.Log.d("InkReefLife","place "+s.life.id+" "+p);s.record.put("x",p.x.toDouble()).put("y",p.y.toDouble()).put("z",p.z.toDouble());store.saveResidents()}
        grabbed=null;placement=null;voiceResident=null;setMarker(null)
    }
    private fun interact(tip:Vector3,ray:Vector3?,down:Boolean,nearBoard:Boolean):Boolean{
        val held=grabbed
        if(held!=null){
            if(!down){endResidentGrab(true);return true}
            val target=if(rayDepth>0f && ray!=null)area.pointAtFloor(tip,ray) ?: along(tip,ray,rayDepth) else if(rayDepth>0f)return true
                else Vector3(tip.x+grabOffset.x,tip.y+grabOffset.y,tip.z+grabOffset.z)
            val base=if(held.kind.rooted)store.works.getJSONObject(held.art).optDouble("baseOffset",0.0).toFloat() else null
            placement=area.clamp(target,base)
            placement?.let{held.life.pos=it;held.e.pose.setPosition(it)}
            if(rayDepth>0f)setMarker(placement)
            return true
        }
        if(nearBoard){setMarker(null);return false}
        if(feedArmed){
            if(down && !pinched){
                val pos=area.clamp(tip)
                if(pos!=null){
                    scatterFood(pos)
                }
            }
            return true
        }
        val near=swimmers.filter{distance(it.life.pos,tip)<.16f}.minByOrNull{distance(it.life.pos,tip)}
        var depth=Float.MAX_VALUE;var remote:Swimmer?=null
        if(near==null && ray!=null)for(s in swimmers)if(s.kind.rooted){
            val p=s.life.pos
            val t=(p.x-tip.x)*ray.x+(p.y-tip.y)*ray.y+(p.z-tip.z)*ray.z
            if(t in .16f..6f && t<depth && distance(p,along(tip,ray,t))<.16f){remote=s;depth=t}
        }
        setMarker(remote?.life?.pos)
        val s=near ?: remote ?: return false
        if(down && !pinched){
            android.util.Log.d("InkReefLife","grab "+s.life.id+" "+s.kind+" remote="+(near==null))
            grabbed=s;grabStart=s.life.pos;placement=grabStart;rayDepth=if(near!=null)0f else depth
            grabOffset=Vector3(grabStart.x-tip.x,grabStart.y-tip.y,grabStart.z-tip.z)
            if(!s.kind.rooted){voiceResident=s.life.id;message="抓住了"+s.kind.label+"，可以说出提醒时间和事项"}
            else message="移动手调整位置，松指放置"
            return true
        }
        return false
    }
    fun spoken(id:String,words:String){
        val s=swimmers.firstOrNull{it.life.id==id && !it.kind.rooted} ?: return
        val parsed=ReminderCommand.parse(words)
        if(parsed==null){message="听到「"+words+"」，请说未来的时间和要提醒的事";return}
        store.addReminder(room,id,parsed.time,parsed.task)
        message=s.kind.label+"会在 "+java.text.SimpleDateFormat("MM-dd HH:mm",java.util.Locale.CHINA).format(java.util.Date(parsed.time))+" 提醒你："+parsed.task
    }
    fun dismissNotice(){
        shown?.let{(s,item)->val list=s.record.getJSONArray("reminders")
            for(i in 0 until list.length())if(list.getJSONObject(i)===item){list.remove(i);break}
            store.saveResidents()}
        shown=null;notice=""
    }
    private fun updateResidents(dt:Float){
        if(swimmers.isEmpty())return
        if(food!=null && elapsed>=foodUntil){food=null;pellets.forEach{it.destroy()};pellets.clear()}
        val others=swimmers.map{it.life};val now=java.lang.System.currentTimeMillis()
        for(s in swimmers){
            if(s.kind.rooted)continue
            val list=s.record.optJSONArray("reminders")
            val reminder=if(list==null)null else (0 until list.length()).map{list.getJSONObject(it)}.minByOrNull{it.getLong("time")}
            val remaining=reminder?.let{it.getLong("time")-now} ?: Long.MAX_VALUE
            val follow=if(remaining<=10000)player?.let{area.playerGoal(it)} else null
            if(remaining<=0 && shown==null && reminder!=null){android.util.Log.d("InkReefLife","notice "+s.life.id+" delayMs="+(-remaining));shown=s to reminder;notice=s.kind.label+"提醒你："+reminder.getString("task")}
            if(s!==grabbed){
                val goal=follow ?: food?.takeIf{s.life.drawnToFood}
                val hurry=if(follow==null)0f else distance(s.life.pos,follow)/max(.7f,remaining/1000f)
                s.life.advance(dt,area,others,goal,hurry)
                s.e.pose.setPosition(s.life.pos)
                s.e.pose.setEulerAngles(EulerAngles(0f,s.life.yaw-s.heading,0f))
            }
        }
    }
    private fun traceFishPose(e:Entity,id:String,phase:String){
        val mesh=e.findSkinnedMeshEntity().firstOrNull() ?: e
        val origin=mesh.convertPositionTo(Vector3.ZERO,null)
        val axis=mesh.convertPositionTo(Vector3(0f,1f,0f),null)
        val dx=axis.x-origin.x;val dy=axis.y-origin.y;val dz=axis.z-origin.z
        android.util.Log.d("InkReefMotion","fish=$id phase=$phase up="+dy/sqrt(dx*dx+dy*dy+dz*dz))
    }
    private fun addResident(r:JSONObject){
        store.upgradeSculpt(r.getString("art"))
        val e=Entity.load(store.model(r.getString("art")));anchored.addChild(e)
        val p=Vector3(r.getDouble("x").toFloat(),r.getDouble("y").toFloat(),r.getDouble("z").toFloat())
        e.pose.setPosition(p)
        val kind=store.kindOf(r.getString("art"))
        val candidates=e.findSkinnedMeshEntity().toList()+e
        var motion:AnimationPlaybackController?=null
        if(kind.clip.isNotEmpty()){
            for(entity in candidates){
                val resources=entity.getAnimationResources()
                val clip=resources.firstOrNull{it.getName()==kind.clip} ?: resources.firstOrNull() ?: continue
                motion=entity.playAnimation(clip.repeat(100000))
                break
            }
        }
        swimmers.add(Swimmer(e,ResidentLife(r.getString("id"),kind,p),r,kind,store.works.getJSONObject(r.getString("art")).optDouble("heading",0.0).toFloat(),motion,r.getString("art")))
    }
    fun dispose(){
        finishedInk?.close();finishedInk=null
        photoBoard?.close();photoBoard=null
        clearDraft();draft.close()
        occlusion.close();habitat.close()
        root.destroy()
        tray.close()
        paper.mesh.close()
        mats.values.forEach { it.close() }
        cube.close()
        sphere.close()
    }
}






