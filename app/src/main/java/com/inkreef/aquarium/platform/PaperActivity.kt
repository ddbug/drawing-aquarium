package com.inkreef.aquarium.platform

import android.app.Activity
import android.content.*
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.inkreef.aquarium.content.PaperDrawing
import java.io.File
import java.util.UUID

class PaperActivity:Activity(){
    private lateinit var capture:File
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        capture=File(cacheDir,"paper-capture/paper.jpg")
        if(savedInstanceState!=null)return
        val source=intent
        if(source.action==Intent.ACTION_SEND){
            val uri=source.getParcelableExtra(Intent.EXTRA_STREAM,Uri::class.java)
            if(uri==null || uri.scheme!="content"){finish();return}
            read(uri);return
        }
        val take=source.getBooleanExtra("take",false)
        val pick=if(take){
            capture.parentFile?.mkdirs()
            val output=FileProvider.getUriForFile(this,packageName+".paper",capture)
            Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT,output).apply{
                clipData=ClipData.newRawUri("paper",output)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }else Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true)
        try{startActivityForResult(pick,if(take)2 else 1)}catch(e:ActivityNotFoundException){
            publish(null,if(take)"此设备未提供系统相机，请选取纸面照片" else "系统图片选择器不可用");finish()
        }
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK){finish();return}
        val uri=if(requestCode==2)FileProvider.getUriForFile(this,packageName+".paper",capture) else data?.data
        if(uri!=null)read(uri) else finish()
    }
    private fun read(uri:Uri){
        Thread{
            try{
                val image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,uri)){decoder,info,_->
                    decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.setTargetSampleSize((maxOf(info.size.width,info.size.height)/800).coerceAtLeast(1))
                }
                val sheet=PaperDrawing.readSheet(image)
                try{publish(sheet.json(),"")}finally{if(sheet.photo!==image)sheet.photo?.recycle();image.recycle()}
            }catch(e:Exception){publish(null,e.message ?: "无法读取图片")}
            runOnUiThread{
                if(intent.action==Intent.ACTION_SEND)android.widget.Toast.makeText(this,"请回到墨海洋馆查看纸画",android.widget.Toast.LENGTH_SHORT).show()
                finish()
            }
        }.start()
    }
    private fun publish(ink:String?,error:String){
        getSharedPreferences("paper-input",MODE_PRIVATE).edit().putString("id",UUID.randomUUID().toString())
            .putString("ink",ink).putString("error",error).commit()
    }
}

