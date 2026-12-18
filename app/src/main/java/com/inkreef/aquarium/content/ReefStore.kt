package com.inkreef.aquarium.content

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ReefStore(private val context: Context) {
    private val prefs=context.getSharedPreferences("inkreef-local-v1",Context.MODE_PRIVATE)
    private val tools=context.getSharedPreferences("inkreef-tools",Context.MODE_PRIVATE)
    var selectedInk:Int
        get()=tools.getInt("crayon",0).takeIf{it in palette.indices} ?: 0
        set(value){require(value in palette.indices);tools.edit().putInt("crayon",value).apply()}
    val works=get("works")
    val rooms=get("rooms")
    private fun get(key:String)=JSONObject(prefs.getString(key,"{}") ?: "{}")
    private fun commit(key:String,data:JSONObject) {
        check(prefs.edit().putString(key,data.toString()).commit()) { "本地存储写入失败" }
    }
    private companion object { const val FORM_VERSION = 3 }
    private fun prefix(id:String):String {
        val work=works.optJSONObject(id) ?: return "fish-"
        return when {
            work.optBoolean("uprightFishFile") -> "upright-fish-"
            work.optBoolean("sculptFile") && work.optInt("formVersion") >= 3 -> "sculpt-v3-"
            work.optBoolean("sculptFile") -> "sculpt-"
            work.optBoolean("upgraded") -> "dorsal-"
            else -> "fish-"
        }
    }
    fun model(id:String)=File(context.filesDir,prefix(id)+id+".glb")
    fun preview(id:String)=File(context.filesDir,prefix(id)+id+".png")
    fun kindOf(id:String)=ReefKind.values().firstOrNull{it.name==works.getJSONObject(id).optString("kind")} ?: ReefKind.FISH
    fun subjectOf(id:String):Subject{
        val w=works.getJSONObject(id);val k=kindOf(id)
        val view=ArtView.values().firstOrNull{it.name==w.optString("view")} ?: if(k.rooted)ArtView.FIXED else ArtView.SIDE
        return Subject(k,view,w.optDouble("angle",0.0).toFloat(),w.optBoolean("mirror"))
    }
    private fun attributes(w:JSONObject,subject:Subject,b:Baked){
        w.put("view",subject.view.name).put("angle",subject.angle.toDouble()).put("mirror",subject.mirror)
        w.put("heading",b.heading.toDouble()).put("cx",b.centerX.toDouble()).put("cz",b.centerZ.toDouble()).put("scale",b.scale.toDouble())
    }
    // Publish the migrated model and thumbnail together by switching filenames only
    // after both writes finish. Existing resident IDs and original strokes survive.
    fun upgradeSculpt(id:String){
        val old=works.getJSONObject(id)
        val kind=kindOf(id)
        val legacyFish = kind==ReefKind.FISH && old.optString("view")=="TOP" && old.optInt("fishViewVersion")==0
        if(!legacyFish && (kind !in listOf(ReefKind.OCTOPUS,ReefKind.TURTLE) || old.optInt("formVersion")>=FORM_VERSION))return
        val ink=marks(old.getJSONArray("marks"))
        val subject=if(legacyFish){
            // Preserve authored top views. Only recover a legacy photo when its
            // crayon occupancy closely matches a calibrated side-profile fish.
            if(!LocalRecognizer.matchesKnownSideFishPhoto(ink))return
            LocalRecognizer.classify(ink,paper=true).takeIf{ it.kind==kind && it.view==ArtView.SIDE } ?: return
        }else if(old.has("view"))subjectOf(id) else LocalRecognizer.classify(ink,kind)
        val stem=if(legacyFish)"upright-fish-" else "sculpt-v3-"
        val b=FishArt.bake(ink,File(context.filesDir,"$stem$id.glb"),File(context.filesDir,"$stem$id.png"),subject.kind,subject)
        val w=JSONObject(old.toString());attributes(w,subject,b);if(legacyFish)w.put("uprightFishFile",true).put("fishViewVersion",1) else w.put("sculptFile",true)
        w.put("formVersion",FORM_VERSION).put("baseOffset",b.base.toDouble());works.put(id,w)
        try{commit("works",works)}catch(e:Exception){works.put(id,old);throw e}
    }
    fun saveArt(id:String, ink:List<Mark>,kind:ReefKind=ReefKind.FISH,baseOffset:Float=0f,subject:Subject?=null,baked:Baked?=null){
        if(works.has(id))return
        val entry=JSONObject().put("marks",JSONArray(ink.map{it.json()})).put("kind",kind.name).put("baseOffset",baseOffset.toDouble()).put("name",kind.label+" · "+(works.length()+1))
        if(subject!=null && baked!=null)attributes(entry,subject,baked)
        if(kind==ReefKind.FISH)entry.put("fishViewVersion",1)
        entry.put("formVersion",FORM_VERSION)
        works.put(id,entry)
        try { commit("works",works) } catch(e:Exception){works.remove(id);throw e}
    }
    fun setRoom(id:String) {
        if(!rooms.has(id)) rooms.put(id,JSONObject().put("residents",JSONArray()))
        commit("rooms",rooms)
    }
    fun floor(id:String,triangles:JSONArray){
        val r=rooms.getJSONObject(id)
        if(r.optJSONArray("floor")?.toString()==triangles.toString())return
        r.put("floor",triangles);commit("rooms",rooms)
    }
    fun landmarks(id:String,data:JSONArray){
        val r=rooms.getJSONObject(id)
        if(r.optJSONArray("landmarks")?.toString()==data.toString())return
        r.put("landmarks",data);commit("rooms",rooms)
    }
    fun addReminder(room:String,resident:String,time:Long,task:String){
        val residents=rooms.getJSONObject(room).getJSONArray("residents")
        val r=(0 until residents.length()).map{residents.getJSONObject(it)}.first{it.getString("id")==resident}
        val list=r.optJSONArray("reminders") ?: JSONArray().also{r.put("reminders",it)}
        list.put(JSONObject().put("time",time).put("task",task))
        try{saveResidents()}catch(e:Exception){list.remove(list.length()-1);throw e}
    }
    internal fun saveResidents()=commit("rooms",rooms)
    fun spawn(id:String,art:String,x:Float,y:Float,z:Float):JSONObject{
        require(works.has(art))
        val res=JSONObject().put("id",UUID.randomUUID().toString()).put("art",art)
            .put("x",x.toDouble()).put("y",y.toDouble()).put("z",z.toDouble())
        val list=rooms.getJSONObject(id).getJSONArray("residents")
        list.put(res)
        try {commit("rooms",rooms)}catch(e:Exception){list.remove(list.length()-1);throw e}
        return res
    }
}

