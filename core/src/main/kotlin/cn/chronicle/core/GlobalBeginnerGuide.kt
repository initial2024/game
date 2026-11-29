package cn.chronicle.core

/** Advisory only: opening help never advances time, spends money or mutates the save. */
object GlobalBeginnerGuide {
 data class Step(val action:String,val short:String,val detail:String)
 fun next(atlas:GlobalAtlas,c:GlobalCampaign?):Step{
  if(c==null)return Step("choose","选择国家","先查找或点选一个国家，再在开局设置中选择君主与模拟规则。")
  if(!GlobalLifeEngine.canGovern(c))return Step("person","经营人物生涯","当前角色没有国家治理权。打开人物面板，查看实际可用行动。")
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val domestic=GlobalConstruction.targets(atlas).filter{owners[it.region]==c.home}
  val safe=domestic.filterNot{GlobalConstruction.blocked(c,it.region)}
  if(safe.isEmpty())return Step("country","查看本国情况","当前无可建设的和平地点。先了解国情、领土与战事。")
  val keys=domestic.map{it.key}.toSet()
  if(c.construction.keys.none{it in keys}){
   val affordable=c.construction.size<4096&&(GlobalCampaignEngine.perk(c,"FREE_BUILD")||c.countries.getValue(c.home).treasury>=GlobalConstruction.buildings.first{it.id=="FARM"}.price)
   return if(affordable)Step("build","完成首项建设","选择一处本国和平地区或城市，建造一级农田（近现代为农业设施）。查看价格再确认。")
    else Step("country","核查财政","当前首项建设不可执行。先查看国库及地方财政，不要盲目批量投入。")
  }
  if(c.appointees.none{(key,p)->key in keys&&p.owner==c.home}){
   return if(safe.any{GlobalAppointments.problem(atlas,c,it)==null})Step("appoint","任命地方官","选择一个辖区，按能力与忠诚筛选，再手动确认任命。")
    else Step("country","检查任命条件","暂不具备任命条件；先查看财政和地方账目。")
  }
  return if(c.year<9999)Step("month","手动推进一月","先推进一个月，阅读实际纪年日志；财政主要按年结算。熟悉后再开启自动演化。")
   else Step("history","查看纪年史册","已达到时间上限，可查看存档中的历史记录。")
 }
}
