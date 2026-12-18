package com.inkreef.aquarium.content

import java.time.ZonedDateTime

internal data class ResidentReminder(val time:Long,val task:String)

internal object ReminderCommand {
    private const val num="[0-9零〇一二两三四五六七八九十]+"
    private val absolute=Regex("(今天|明天|后天)?(凌晨|早上|上午|中午|下午|晚上)?("+num+")(?:点|时|[:：])(?:钟)?(半|一刻|三刻|"+num+"分?)?")
    private val relative=Regex("("+num+")(秒钟?|分钟|小时)(?:以)?后")
    private val request=Regex("(?:提醒|通知)(?:一下)?我(?:要)?(.+)")
    private fun number(s:String):Int? {
        s.toIntOrNull()?.let{return it}
        val d="零一二三四五六七八九"
        val n=s.replace('两','二').replace('〇','零')
        if(n.count{it=='十'}==1){
            val a=n.substringBefore('十');val b=n.substringAfter('十')
            val tens=if(a.isEmpty())1 else d.indexOf(a).takeIf{it>0} ?: return null
            val ones=if(b.isEmpty())0 else d.indexOf(b).takeIf{it>=0} ?: return null
            return tens*10+ones
        }
        return n.map { d.indexOf(it).takeIf{v->v>=0} ?: return null }.joinToString("").toIntOrNull()
    }
    fun parse(words:String,now:ZonedDateTime=ZonedDateTime.now()):ResidentReminder?{
        val s=words.filterNot{it.isWhitespace() || it in "，,。！!、"}
        val task=request.find(s) ?: return null
        val whenText=s.substring(0,task.range.first)
        val due=relative.find(whenText)?.let {
            val n=number(it.groupValues[1]) ?: return null
            now.plusSeconds(n.toLong()*when(it.groupValues[2]){"分钟"->60;"小时"->3600;else->1})
        } ?: run {
            val m=absolute.find(whenText) ?: return null
            val (day,period,hour,minute)=m.destructured
            var h=number(hour) ?: return null
            if(h !in 0..23 || period.isNotEmpty() && h !in 0..12)return null
            if(period in listOf("下午","晚上") && h<12 || period=="中午" && h in 1..10)h+=12
            if(period in listOf("凌晨","上午","早上") && h==12)h=0
            val min=when(minute){""->0;"半"->30;"一刻"->15;"三刻"->45;else->number(minute.removeSuffix("分"))?:return null}
            if(min !in 0..59)return null
            now.plusDays(when(day){"明天"->1L;"后天"->2L;else->0L}).withHour(h).withMinute(min).withSecond(0).withNano(0)
        }
        if(!due.isAfter(now))return null
        return ResidentReminder(due.toInstant().toEpochMilli(),task.groupValues[1])
    }
}

