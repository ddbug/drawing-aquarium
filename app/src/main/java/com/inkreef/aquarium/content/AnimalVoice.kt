package com.inkreef.aquarium.content

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipInputStream

/** Capture only while an animal is in hand. Model, audio and decoder stay on the device. */
internal class AnimalVoice(context:Context,private val words:(String,String)->Unit,private val status:(String)->Unit){
    private val ctx=context.applicationContext
    private val main=Handler(Looper.getMainLooper())
    private val worker=Executors.newSingleThreadExecutor()
    private val generation=AtomicInteger()
    @Volatile private var closed=false
    private var model:Model?=null
    private fun load():Model{
        model?.let{return it}
        val name="vosk-model-small-cn-0.22"
        val dir=File(ctx.filesDir,name).canonicalFile
        val marker=File(dir,"ready")
        if(!marker.exists()){
            ZipInputStream(ctx.assets.open("$name.zip").buffered()).use{zip->
                while(true){
                    val entry=zip.nextEntry ?: break
                    val dest=File(ctx.filesDir,entry.name).canonicalFile
                    require(dest==dir || dest.path.startsWith(dir.path+File.separator))
                    if(!entry.isDirectory){dest.parentFile?.mkdirs();dest.outputStream().buffered().use{zip.copyTo(it)}}
                    zip.closeEntry()
                }
            }
            marker.writeText("1")
        }
        return Model(dir.path).also{model=it}
    }
    fun warm(){worker.execute{runCatching{load()}.onFailure{android.util.Log.e("InkReefVoice","Model initialization failed",it)}}}
    fun stop(){generation.incrementAndGet()}
    fun listen(id:String){
        val gen=generation.incrementAndGet()
        if(ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){status("请在应用权限中允许麦克风，再抓住生物说话");return}
        worker.execute {
            try{
                val local=load()
                if(gen!=generation.get())return@execute
                val hz=16000
                val buffer=AudioRecord.getMinBufferSize(hz,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
                require(buffer>0)
                val mic=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,hz,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(buffer,4096))
                try{
                    Recognizer(local,hz.toFloat()).use{decoder->
                        decoder.setMaxAlternatives(6)
                        mic.startRecording()
                        check(mic.recordingState==AudioRecord.RECORDSTATE_RECORDING)
                        android.util.Log.d("InkReefLife","listening resident="+id)
                        main.post{if(gen==generation.get())status("正在听 · 请说提醒时间和事项")}
                        val buf=ShortArray(1024)
                        var count=0;var result=""
                        while(gen==generation.get() && count<hz*25){
                            val n=mic.read(buf,0,buf.size);check(n>0);count+=n
                            if(decoder.acceptWaveForm(buf,n)){
                                val segment=MandarinResult.text(decoder.result)
                                result+=segment
                                if(ReminderCommand.parse(result)!=null)break
                            }
                        }
                        result+=MandarinResult.text(decoder.finalResult)
                        if(result.isNotBlank())main.post{if(!closed)words(id,result)}
                        else if(count>hz/2)main.post{if(!closed && generation.get()==gen)status("没有听清，请松手后再抓住重说")}
                    }
                }finally{if(mic.recordingState==AudioRecord.RECORDSTATE_RECORDING)mic.stop();mic.release()}
            }catch(e:Exception){main.post{if(!closed && generation.get()==gen)status("离线语音暂不可用："+e.localizedMessage)}}
        }
    }
    fun close(){closed=true;stop();worker.execute{model?.close();model=null};worker.shutdown()}
}


internal object MandarinResult{
    fun text(json:String):String{
        val raw=JSONObject(json);val rows=raw.optJSONArray("alternatives") ?: return raw.optString("text")
        if(rows.length()==0)return ""
        val first=rows.getJSONObject(0);val top=first.optString("text").filterNot{it.isWhitespace()}
        // Preserve free dictation. Resolve the ambiguous final syllable only when
        // the decoder itself proposes the same sentence with a common object of 看.
        if(top.endsWith("看去") && !Regex("[向往朝].{0,5}看去$").containsMatchIn(top)){
            for(i in 1 until rows.length()){
                val candidate=rows.getJSONObject(i)
                val text=candidate.optString("text").filterNot{it.isWhitespace()}
                if(text==top.dropLast(1)+"剧" && first.optDouble("confidence")-candidate.optDouble("confidence")<=3.5)return text
            }
        }
        return top
    }
}
