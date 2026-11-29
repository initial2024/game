package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalConflictPair(val first:String,val second:String)
object GlobalConflictYear {
 fun pairs(c:GlobalCampaign):Set<Pair<String,String>> =
  (c.annualConflicts.map{it.first to it.second}+c.wars.map{GlobalNpcEngine.pair(it.attacker,it.defender)}+listOfNotNull(c.seaConflict?.let{GlobalNpcEngine.pair(it.attacker,it.defender)})).toSet()
 fun remember(c:GlobalCampaign):GlobalCampaign{
  val pairs=pairs(c).sortedWith(compareBy<Pair<String,String>>{it.first}.thenBy{it.second})
  return GlobalProtectionEngine.rememberDefense(c.copy(annualConflicts=pairs.map{GlobalConflictPair(it.first,it.second)},annualContested=c.annualContested+c.wars.map{it.target}))
 }
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val ids=atlas.regions.map{it.id}.toSet()
  require(c.annualContested.all{it in ids})
  require(c.annualConflicts.size<=512&&c.annualConflicts.distinct().size==c.annualConflicts.size)
  require(c.annualConflicts.all{it.first<it.second&&it.first in c.countries&&it.second in c.countries})
 }
}
