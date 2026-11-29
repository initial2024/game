package cn.chronicle.core

/** New-world defaults are explicit; existing serialized campaigns retain original flags. */
data class GlobalScenarioRules(
 val autonomy:Boolean=true,val succession:Boolean=true,val continuousWar:Boolean=true,
 val economy:Boolean=true,val events:Boolean=true
){
 fun apply(atlas:GlobalAtlas,c:GlobalCampaign):GlobalCampaign{
  val next=if(c.stateSuccession!=succession)GlobalStateSuccession.setEnabled(atlas,c,succession)else c
  return next.copy(autonomousWorld=autonomy,continuousWars=continuousWar,livingEconomy=economy,historicalEvents=events)
 }
 companion object {
  fun from(c:GlobalCampaign)=GlobalScenarioRules(c.autonomousWorld,c.stateSuccession,c.continuousWars,c.livingEconomy,c.historicalEvents)
 }
}
