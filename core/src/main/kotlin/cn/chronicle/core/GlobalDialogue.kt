package cn.chronicle.core

data class GlobalRoleCard(val country:String,val role:String,val facts:String)
object GlobalDialogue {
 val roles=listOf("史官","财政官","外交官","地方官")
 fun card(c:GlobalCampaign,country:String,role:String):GlobalRoleCard{
  val n=c.countries[country]?:error("国家不存在")
  require(role in roles)
  val facts=when(role){
   "史官"->if(country==c.home)c.notes.takeLast(3).joinToString("；").take(220)else"该国本年度人口${n.population}，稳定${n.stability}，繁荣${n.prosperity}。"
   "财政官"->if(country==c.home)"国库${n.treasury}，税率${n.tax}%，繁荣${n.prosperity}。"else"仅知公开模拟繁荣指数${n.prosperity}，不披露国库。"
   "外交官"->"与玩家所属国家关系："+if(country==c.home)"本国"else(c.diplomacy[country]?:50).toString()
   else->"本国模拟人口${n.population}，稳定${n.stability}。"
  }
  return GlobalRoleCard(country,role,"架空${c.era}，${c.year}年；${n.name.take(60)}的虚构$role；$facts")
 }
 fun fallback(card:GlobalRoleCard)="据当前模拟记录：${card.facts}。其他情况尚无确切记载。"
 fun clean(text:String,limit:Int)=text.filter{!it.isISOControl()||it=='\n'}.replace("<|","").replace("|>","").take(limit).trim()
}
