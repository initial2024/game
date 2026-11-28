package cn.chronicle.core

import kotlinx.serialization.Serializable

@Serializable data class GlobalTerritoryFrame(val year:Int,val month:Int,val overrides:Map<String,String>)
object GlobalTerritoryHistory {
 const val maxFrames=48
 private const val maxEntries=24000
 private fun frame(c:GlobalCampaign)=GlobalTerritoryFrame(c.year,c.month,c.warOwners+c.regionOwners)
 private fun stamp(f:GlobalTerritoryFrame)=f.year.toLong()*12+f.month
 fun record(before:GlobalCampaign,after:GlobalCampaign):GlobalCampaign{
  val old=frame(before);val next=frame(after)
  if(old.overrides==next.overrides)return after
  val initial=after.territoryHistory.ifEmpty{listOf(old)}
  val history=(initial+next).takeLast(maxFrames).toMutableList()
  while(history.size>1&&history.sumOf{it.overrides.size}>maxEntries)history.removeAt(0)
  // For exceptionally large maps, preserve live state instead of exceeding the history budget.
  return after.copy(territoryHistory=if(history.sumOf{it.overrides.size}<=maxEntries)history.toList()else emptyList())
 }
 fun frames(c:GlobalCampaign):List<GlobalTerritoryFrame>{
  val live=frame(c)
  return if(c.territoryHistory.lastOrNull()==live)c.territoryHistory else (c.territoryHistory+live).takeLast(maxFrames+1)
 }
 fun owners(atlas:GlobalAtlas,frame:GlobalTerritoryFrame)=atlas.regions.associate{it.id to (frame.overrides[it.id]?:it.sourceOwner)}
 fun verify(atlas:GlobalAtlas,c:GlobalCampaign){
  val ids=atlas.regions.map{it.id}.toSet()
  val h=c.territoryHistory
  require(h.size<=maxFrames&&h.sumOf{it.overrides.size}<=maxEntries)
  require(h.all{it.year in -5000..c.year&&it.month in 0..11&&stamp(it)<=c.year.toLong()*12+c.month&&it.overrides.keys.all{key->key in ids}&&it.overrides.values.all{owner->owner in c.countries}})
  require(h.zipWithNext().all{(a,b)->stamp(a)<=stamp(b)})
 }
}
