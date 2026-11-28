package cn.chronicle.core

import kotlinx.serialization.Serializable

// In-game judgments only. Snapshot deltas belong to this reign, not its predecessor.
@Serializable data class ReignBaseline(val generation:Int,val startDay:Int,val name:String,val nation:Nation,val abuse:Int,val partial:Boolean=false)
@Serializable data class ReignReview(val generation:Int,val name:String,val startDay:Int,val endDay:Int,val reason:String,val title:String,val facts:List<String>,val partial:Boolean)
object LifeReviewEngine {
 fun baseline(w:World,partial:Boolean=false)=ReignBaseline(w.sovereign.generation,w.day,w.ruler,w.nation,w.caseBook.witnessedRulerAbuse,partial)
 fun track(w:World):World {
  if(!w.sovereign.initialized||w.ended||w.sovereign.reignBaseline?.generation==w.sovereign.generation)return w
  return w.copy(sovereign=w.sovereign.copy(reignBaseline=baseline(w,true)))
 }
 fun review(w:World,reason:String):ReignReview {
  val b=w.sovereign.reignBaseline?.takeIf{it.generation==w.sovereign.generation}?:baseline(w,true)
  val n=w.nation; val old=b.nation
  val abuse=(w.caseBook.witnessedRulerAbuse-b.abuse).coerceAtLeast(0)
  val days=(w.day-b.startDay).coerceAtLeast(0)
  val good=n.morale-old.morale>=10 && old.corruption-n.corruption>=8 && n.stability>=55 && n.debt<=old.debt+300
  val bad=n.morale-old.morale<=-15 && n.stability<=35 && (n.corruption-old.corruption>=10||n.debt-old.debt>=500)
  val title=when{
   days<360 -> "史料不足"
   b.partial -> "功过待考（仅记录部分任期）"
   abuse>=3 && n.morale<45 -> "暴政之君"
   bad -> "昏君"
   good && abuse==0 -> "明君"
   n.morale>=55&&n.stability>=55&&abuse==0 -> "守成之君"
   else -> "功过并存"
  }
  fun change(name:String,before:Long,after:Long)="$name：$before → $after"
  return ReignReview(b.generation,w.ruler,b.startDay,w.day,reason,title,listOf(
   change("民心",old.morale.toLong(),n.morale.toLong()),
   change("稳定",old.stability.toLong(),n.stability.toLong()),
   change("腐败",old.corruption.toLong(),n.corruption.toLong()),
   change("债务",old.debt,n.debt),
   change("人口",old.population,n.population),
   "本记录期已登记王命强制处置：$abuse 次",
   "本评价为游戏规则推定，不是史实评价；不以领土扩张单独定功。"
  ),b.partial)
 }
 fun close(w:World,reason:String):SovereignState {
  val s=w.sovereign
  if(s.reignReviews.any{it.generation==s.generation})return s
  return s.copy(reignReviews=s.reignReviews+review(w,reason),reignBaseline=null)
 }
}
