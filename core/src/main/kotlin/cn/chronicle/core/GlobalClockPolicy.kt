package cn.chronicle.core

object GlobalClockPolicy {
 fun shouldPause(before:GlobalCampaign,after:GlobalCampaign):Boolean{
  if(after.year>=9999)return true
  if(before.actor?.alive==true&&after.actor?.alive!=true)return true
  if(before.civic?.pending!=after.civic?.pending&&after.civic?.pending!=null)return true
  if(before.social.encounter!=after.social.encounter&&after.social.encounter!=null)return true
  if(before.warHistory!=after.warHistory||before.warOwners!=after.warOwners||before.wars.map{it.copy(monthsRemaining=null)}!=after.wars.map{it.copy(monthsRemaining=null)}||before.seaConflict!=after.seaConflict)return true
  if(before.truces!=after.truces||before.fallenStates!=after.fallenStates||before.alliances!=after.alliances||before.protectorates!=after.protectorates||before.dynamicCountries!=after.dynamicCountries||before.worldEvents!=after.worldEvents||before.reunifications!=after.reunifications||before.reigns!=after.reigns)return true
  if(before.marches.any{old->before.units.any{it.id==old.unitId&&it.owner==before.home}&&after.marches.none{it.unitId==old.unitId}})return true
  return false
 }
}
