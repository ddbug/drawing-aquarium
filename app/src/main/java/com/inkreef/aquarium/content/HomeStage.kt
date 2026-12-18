package com.inkreef.aquarium.content

import android.content.pm.PackageManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.core.math.*
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.plane.PlaneTrackingManager
import com.pico.spatial.sense.mesh.MeshTrackingManager
import com.pico.spatial.sense.world.*
import com.pico.spatial.tracking.hand.*
import com.pico.spatial.ui.foundation.content.SpatialView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun HomeStage(){
    val ctx=LocalContext.current
    val a=remember{Aquarium(ReefStore(ctx.applicationContext),ctx.assets)}
    val hands=remember{HandTrackingProvider()}
    val hmd=remember{com.pico.spatial.tracking.hmd.HMDTrackingProvider()}
    val voice=remember{AnimalVoice(ctx,a::spoken){a.message=it}}
    DisposableEffect(voice){voice.warm();onDispose{voice.close()}}
    LaunchedEffect(a.voiceResident){a.voiceResident?.let{voice.listen(it)} ?: voice.stop()}
    val scope=rememberCoroutineScope()
    val inbox=remember{ctx.getSharedPreferences("paper-input",android.content.Context.MODE_PRIVATE)}
    fun takePaper(take:Boolean){
        ctx.startActivity(android.content.Intent(ctx,com.inkreef.aquarium.platform.PaperActivity::class.java)
            .putExtra("take",take).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    var attached by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var permitted by remember{mutableStateOf(false)}
    suspend fun align(create:Boolean,manual:Boolean=false){
        if(busy)return
        busy=true
        try{
            val known=a.store.rooms.keys().asSequence().map(UUID::fromString).toList()
            val anchor=if(create && a.hasFloor){
                (WorldTrackingManager.createAnchor(Vector3.ZERO,EulerAngles(0f,0f,0f),"InkReef") as? WorldTrackingResult.Success)?.data
            }else if(known.isNotEmpty()){
                (WorldTrackingManager.loadAnchor(known.toTypedArray()) as? WorldTrackingResult.Success)?.data?.firstOrNull()
            }else null
            if(anchor!=null)a.locate(anchor.anchorUUID.toString(),anchor.transform.position,anchor.transform.rotation.toQuat())
            else if(!create && a.matchScannedRoom(manual))return
            else a.message=if(create)"请先环顾房间并识别地面" else "未对齐已有房间，可重试或记录新空间"
        }catch(e:Exception){a.message="空间定位失败："+e.message}finally{busy=false}
    }
    LaunchedEffect(attached){
        if(attached)while(true){
            permitted=ctx.checkSelfPermission("com.picovr.permission.SPATIAL_DATA")==PackageManager.PERMISSION_GRANTED
            val id=inbox.getString("id",null)
            if(id!=null && (a.step==Step.DRAW || a.step==Step.READY)){
                val data=inbox.getString("ink",null)
                if(data!=null)runCatching{if(data.startsWith("["))a.importDrawing(marks(org.json.JSONArray(data)))
                    else a.importSheet(PaperSheet.parse(data))
                    a.library=false}
                    .onFailure{a.message="导入失败："+it.message}
                else a.message=inbox.getString("error","无法读取照片") ?: "无法读取照片"
                if(inbox.getString("id",null)==id)inbox.edit().clear().apply()
            }
            delay(500)
        }
    }
    DisposableEffect(attached,permitted){
        if(!attached || !permitted)onDispose{} else{
            val planes=PlaneTrackingManager.subscribeAnchorUpdate{u->scope.launch{a.plane(u.anchor,u.event==AnchorUpdate.Event.REMOVED)}}
            val meshes=MeshTrackingManager.subscribeAnchorUpdate{u->scope.launch{a.occlusion.mesh(u.anchor,u.event==AnchorUpdate.Event.REMOVED)}}
            val world=WorldTrackingManager.subscribeAnchorUpdate{u->scope.launch{
                if(u.anchor.anchorUUID.toString()==a.room){
                    if(u.event==AnchorUpdate.Event.REMOVED)a.lostRoom()
                    else a.locate(a.room,u.anchor.transform.position,u.anchor.transform.rotation.toQuat())
                }
            }}
            PlaneTrackingManager.start();if(a.occlusion.supported)MeshTrackingManager.start();hands.start();hmd.start()
            val job=scope.launch{
                if(a.store.rooms.length()>0){
                    align(false)
                    repeat(12){
                        if(a.room.isNotEmpty())return@launch
                        delay(1000)
                        if(a.hasFloor)align(false)
                    }
                }
            }
            onDispose{job.cancel();planes.cancel();meshes.cancel();world.cancel();MeshTrackingManager.stop();PlaneTrackingManager.stop();hands.stop();hmd.stop();voice.stop()}
        }
    }
    LaunchedEffect(attached,permitted){
        if(attached && permitted){
            var previous=0L
            while(true)withFrameNanos{now->
                val data=hands.latestData
                a.leftFeed(data?.left?.get(HandJoint.Index.INDEX_TIP)?.position?.takeUnless{it==Vector3.ZERO},data?.leftPinch?.takeIf{it.isReady}?.pinchValue ?: 0f)
                val pose=data?.right
                val tip=pose?.get(HandJoint.Index.INDEX_TIP)?.position
                val strength=data?.rightPinch?.takeIf{it.isReady}?.pinchValue ?: 0f
                val aim=data?.rightAim?.takeIf{it.isReady}?.aimPose
                val ray=if(tip==null)null else if(aim!=null)along(tip,aim.rotation.rotateVector(Vector3(0f,0f,-1f)),1f)
                    else pose?.get(HandJoint.Index.INDEX_PROXIMAL)?.position?.let{along(tip,direction(it,tip),1f)}
                val head=hmd.latestData?.hmdPose
                val target=head?.let{along(it.position,it.rotation.rotateVector(Vector3(0f,-.18f,-.70f)),1f)}
                a.tick(tip?.takeUnless{it==Vector3.ZERO},strength,if(previous==0L)0f else ((now-previous)/1e9f).coerceAtMost(.08f),ray,target,head?.rotation?.toEulerAngles()?.yaw ?: 0f,head?.position)
                previous=now
            }
        }
    }
    DisposableEffect(Unit){onDispose{a.dispose()}}
    SpatialView(attachments={AttachmentPanel("tools"){
        LagoonPanel(a,permitted,busy,record={scope.launch{align(true)}},
            restore={scope.launch{align(false,true)}},openPaper=::takePaper)
    }
        AttachmentPanel("reminder"){
            if(a.notice.isNotEmpty())LagoonNotice(a.notice,a::dismissNotice)
        }
    }){content,attachments->
        content.addEntity(a.root)
        attachments.entity("tools")?.let{a.root.addChild(it);it.move(-.026f,1.305f,-.704f);it.pose.setEulerAngles(EulerAngles(-20f,0f,0f))}
        attachments.entity("reminder")?.let{a.root.addChild(it);a.noticePanel=it}
        attached=true
    }
}

