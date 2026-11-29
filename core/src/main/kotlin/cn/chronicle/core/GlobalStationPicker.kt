package cn.chronicle.core

object GlobalStationPicker {
 fun region(atlas:GlobalAtlas,c:GlobalCampaign,selection:AtlasSelection):String?{
  if(!GlobalLifeEngine.canGovern(c))return null
  val id=when(selection.kind){
   "region"->selection.id
   "city"->atlas.cities.firstOrNull{it.id==selection.id}?.regionId
   else->null
  }?:return null
  if(GlobalCampaignEngine.owners(atlas,c)[id]!=c.home||GlobalConstruction.blocked(c,id))return null
  return id
 }
}
