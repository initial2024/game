package cn.chronicle.core

object GlobalClockPolicy {
 fun shouldPause(before:GlobalCampaign,after:GlobalCampaign):Boolean{
  if(after.year>=9999)return true
  if(before.actor?.alive==true&&after.actor?.alive!=true)return true
  if(before.civic?.pending!=after.civic?.pending&&after.civic?.pending!=null)return true
  if(before.social.encounter!=after.social.encounter&&after.social.encounter!=null)return true
  if(before.warHistory!=after.warHistory||before.warOwners!=after.warOwners||before.wars!=after.wars||before.seaConflict!=after.seaConflict)return true
  if(before.truces!=after.truces)return true
  if(before.marches.any{old->after.marches.none{it.unitId==old.unitId}})return true
  return false
 }
}
