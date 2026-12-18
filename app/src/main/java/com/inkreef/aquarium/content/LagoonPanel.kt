package com.inkreef.aquarium.content

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text

private val white=Color.White
private val inkBlue=Color(0xff073b65)
private val foam=Color(0xffb9f9ff)
private val lagoon=Color(0xff073f89)
private val seaGlass=Color(0x99032d60)
private enum class Emblem { FISH,CRAYON,WORKS,FOOD,DONE,PHOTO,CAMERA,UNDO,HOME,ANCHOR,ROTATE,TURTLE,SHELL,PAINT,STAR,CHEST }
private class OceanArt(private val assets:android.content.res.AssetManager){
    private fun decode(path:String)=assets.open("azure/"+path).use{requireNotNull(BitmapFactory.decodeStream(it))}
    val panel=decode("panel.jpg").asImageBitmap()
    private val tiles=decode("tools.png").let{atlas->
        val w=atlas.width/4
        val h=atlas.height/4
        val icons=List(16){Bitmap.createBitmap(atlas,it%4*w,it/4*h,w,h).asImageBitmap()}
        atlas.recycle()
        icons
    }
    operator fun get(symbol:Emblem):ImageBitmap=tiles[symbol.ordinal]
}
@Composable
private fun Icon(art:OceanArt,symbol:Emblem,size:Int){
    Image(art[symbol],null,Modifier.size(size.dp))
}
@Composable
private fun TrayButton(art:OceanArt,icon:Emblem,label:String,width:Int=78,primary:Boolean=false,
                       enabled:Boolean=true,action:()->Unit){
    val round=RoundedCornerShape(20.dp)
    val shades=when{
        primary && enabled->listOf(Color(0xffffef9b),Color(0xffffbb4b))
        !enabled->listOf(Color(0x88427cba),Color(0x99365888))
        else->listOf(Color(0xd82383d5),Color(0xe0085299))
    }
    Column(Modifier.width(width.dp).height(82.dp).clip(round)
        .background(Brush.verticalGradient(shades)).border(1.5.dp,if(primary)Color(0xfffff6c1) else Color(0x807ee6ff),round)
        .clickable(enabled=enabled,onClick=action),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Icon(art,icon,43)
        Spacer(Modifier.height(2.dp))
        Text(label,color=if(primary && enabled)inkBlue else if(enabled)white else Color(0xffb4c7e4),fontSize=19.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
    }
}
@Composable
private fun BoardTitle(art:OceanArt,a:Aquarium,library:Boolean,located:Boolean){
    val title=when{
        !located->"开启水族馆"
        library->"我的作品"
        a.step==Step.DRAW->"绘图水族馆"
        else->"捏提放生"
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Icon(art,if(library)Emblem.CHEST else Emblem.FISH,53)
        Spacer(Modifier.width(8.dp))
        Text(title,color=white,fontSize=26.sp,fontWeight=FontWeight.Bold,maxLines=1)
        Spacer(Modifier.weight(1f))
        Row(Modifier.background(seaGlass,RoundedCornerShape(20.dp)).padding(horizontal=13.dp,vertical=5.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
            when{
                !located->{
                    Icon(art,Emblem.ANCHOR,26)
                    Text(if(a.hasFloor)"地面已识别" else "寻找地面",color=foam,fontSize=17.sp)
                }
                library->Text("共 "+a.store.works.length()+" 件",color=foam,fontSize=17.sp)
                a.step==Step.DRAW->{
                    Icon(art,Emblem.PAINT,27)
                    Text("当前颜色",color=foam,fontSize=16.sp)
                    Box(Modifier.size(23.dp).background(Color(palette[a.color]),CircleShape).border(2.dp,white,CircleShape))
                    Text(inkNames[a.color],color=white,fontSize=18.sp,fontWeight=FontWeight.Bold)
                }
                else->{
                    Icon(art,Emblem.SHELL,26)
                    Text(when(a.step){Step.HELD->"已入库";Step.PULL->"向上提";else->"准备提取"},color=white,fontSize=17.sp)
                }
            }
        }
    }
}
@Composable
private fun Collection(a:Aquarium,art:OceanArt){
    val works=remember(a.libraryVersion){a.store.works.keys().asSequence().toList().asReversed()}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        TrayButton(art,Emblem.UNDO,"返回",76){a.library=false}
        Spacer(Modifier.width(12.dp))
        if(works.isEmpty()){
            Text("还没有作品。把画好的生物从纸上提起，就能收藏。",color=white,fontSize=17.sp)
        }else LazyRow(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            items(works,key={it}){id->
                val thumbnail=remember(id){BitmapFactory.decodeFile(a.store.preview(id).path,
                    BitmapFactory.Options().apply{inSampleSize=2})?.asImageBitmap()}
                Column(Modifier.width(101.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xffe6f8ff))
                    .clickable{a.reuse(id);a.library=false}.padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    if(thumbnail!=null)Image(thumbnail,"作品预览",Modifier.fillMaxWidth().height(61.dp))
                    else Icon(art,Emblem.PHOTO,61)
                    Text(a.store.works.getJSONObject(id).getString("name"),fontSize=15.sp,color=inkBlue,fontWeight=FontWeight.Bold,maxLines=1)
                }
            }
        }
    }
}

@Composable
internal fun LagoonPanel(a:Aquarium,permitted:Boolean,busy:Boolean,record:()->Unit,restore:()->Unit,openPaper:(Boolean)->Unit){
    val assets=LocalContext.current.assets
    val art=remember(assets){OceanArt(assets)}
    val located=a.room.isNotEmpty()
    val library=located && a.library
    val drawing=a.step==Step.DRAW
    val round=RoundedCornerShape(36.dp)
    Box(Modifier.width(670.dp).clip(round).background(lagoon).border(2.dp,Color(0xff79ddff),round)){
        Image(art.panel,null,Modifier.matchParentSize(),contentScale=ContentScale.FillBounds)
        Column(Modifier.fillMaxWidth().padding(horizontal=24.dp,vertical=15.dp)){
            BoardTitle(art,a,library,located)
            Spacer(Modifier.height(7.dp))
            if(library)Collection(a,art)
            else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp,Alignment.CenterHorizontally),
                verticalAlignment=Alignment.CenterVertically){
                if(!located){
                    TrayButton(art,Emblem.HOME,"记录新空间",164,true,permitted && !busy && a.hasFloor,record)
                    TrayButton(art,Emblem.ANCHOR,"重新对齐",164,enabled=permitted && !busy,action=restore)
                }else if(a.step==Step.PULL || a.step==Step.HELD){
                    Row(Modifier.height(82.dp),verticalAlignment=Alignment.CenterVertically){
                        Icon(art,if(a.step==Step.HELD)Emblem.STAR else Emblem.SHELL,56)
                        Text(if(a.step==Step.HELD)"松开手，让它游进水族馆" else "捏住笔迹，继续向上提",fontSize=23.sp,color=white,fontWeight=FontWeight.Bold)
                    }
                }else{
                    TrayButton(art,Emblem.CRAYON,"新画"){a.reset()}
                    if(drawing)TrayButton(art,Emblem.UNDO,"撤销",enabled=a.canUndo){a.undoStroke()}
                    TrayButton(art,Emblem.WORKS,"作品库"){a.library=true}
                    if(drawing){
                        TrayButton(art,Emblem.PHOTO,"导入"){openPaper(false)}
                        TrayButton(art,Emblem.CAMERA,"拍照"){openPaper(true)}
                    }
                    TrayButton(art,Emblem.FOOD,if(a.feedArmed)"收起" else "鱼粮",primary=a.feedArmed){a.armFood()}
                    if(drawing)TrayButton(art,Emblem.DONE,"完成",92,true){a.finish()}
                    if(a.editableKind)TrayButton(art,Emblem.TURTLE,"改类别",94){a.changeKind()}
                    if(a.editableKind && !a.kind.rooted && a.kind!=ReefKind.HUMAN)TrayButton(art,Emblem.ROTATE,"换视角",94){a.changeView()}
                }
            }
            Spacer(Modifier.height(11.dp))
            val hint=when{
                !permitted->"请在系统授权面板允许空间数据访问"
                busy->"正在对齐房间…"
                library->"左右滑动浏览，点选作品后即可再次放生"
                !located && !a.hasFloor->"环顾房间，低头看看脚下的地面"
                !located && a.hasFloor && a.message.startsWith("未对齐")->"未找到匹配的空间，可记录当前房间或重新对齐"
                a.message.startsWith("空间已对齐") || a.message.startsWith("已按房间轮廓")->"轻触右侧调色板选色，用食指在纸上画画"
                a.step==Step.PULL->"提前松开会取消提取，画布将回弹"
                a.step==Step.HELD->"已自动保存到作品库"
                else->a.message
            }
            Box(Modifier.fillMaxWidth().background(Color(0xc0032c64),RoundedCornerShape(18.dp)).padding(horizontal=15.dp,vertical=7.dp),
                contentAlignment=Alignment.Center){
                Text(hint,color=white,fontSize=19.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            if(!a.occlusion.supported)Text("系统暂不兼容家具遮挡材质，家具遮挡未启用",color=Color(0xffffe5a5),fontSize=16.sp)
        }
    }
}

@Composable
internal fun LagoonNotice(message:String,dismiss:()->Unit){
    Row(Modifier.width(388.dp).background(lagoon,RoundedCornerShape(24.dp)).padding(16.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Text(message,Modifier.weight(1f),color=white,fontWeight=FontWeight.Bold,fontSize=19.sp)
        Text("知道了",Modifier.background(Color(0xffffd47d),RoundedCornerShape(17.dp)).clickable(onClick=dismiss).padding(12.dp),color=inkBlue,fontSize=16.sp)
    }
}
