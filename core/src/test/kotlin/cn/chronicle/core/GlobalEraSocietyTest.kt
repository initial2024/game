package cn.chronicle.core
import kotlin.test.*
class GlobalEraSocietyTest{
 private val poly=AtlasPolygon(listOf(listOf(AtlasPoint(0.0,0.0),AtlasPoint(1.0,0.0),AtlasPoint(0.0,1.0),AtlasPoint(0.0,0.0))))
 private val atlas=GlobalAtlas(listOf(AtlasCountry("ru","俄罗斯",listOf(poly)),AtlasCountry("cn","中国",listOf(poly))),listOf(AtlasRegion("r1","甲","ru",listOf(poly)),AtlasRegion("r2","乙","cn",listOf(poly))),emptyList(),emptyList(),false)
 private val hash="a".repeat(64)
 @Test fun allErasPreserveAtlasAndStateIdentity(){
  for(era in GlobalCampaignEngine.eras){
   val c=GlobalCampaignEngine.create(atlas,hash,"cn",era,1000,42)
   val preview=GlobalEraSociety.preview(atlas,era,42,true)
   val n=GlobalEraSociety.apply(atlas,c,true)
   assertEquals(c.countries.keys,n.countries.keys)
   assertEquals(GlobalCampaignEngine.owners(atlas,c),GlobalCampaignEngine.owners(atlas,n))
   assertEquals(c.mapHash,n.mapHash);assertEquals(c.actor,n.actor)
   assertEquals(preview.mapValues{it.value.name},n.countries.mapValues{it.value.name})
   assertEquals(2,n.countries.values.map{it.name}.distinct().size)
   for((id,state) in n.countries){assertNotNull(state.identity);assertEquals(c.countries.getValue(id),state.copy(name=c.countries.getValue(id).name,identity=null))}
   GlobalCampaignEngine.verify(atlas,n,hash)
   assertEquals(n,GlobalEraSociety.apply(atlas,n,true))
   assertEquals(n,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),n)))
  }
 }
 @Test fun ancientNamesAreNotModernLabelsAndKeepManualNames(){
  val c=GlobalCampaignEngine.create(atlas,hash,"cn","古代",1000,42)
  val n=GlobalEraSociety.apply(atlas,GlobalCampaignEngine.renameHome(c,"自定义王国"),true)
  assertEquals("自定义王国",n.countries.getValue("cn").name)
  assertNotEquals("俄罗斯",n.countries.getValue("ru").name)
  assertEquals("中国",GlobalEraSociety.apply(atlas,c,false).countries.getValue("cn").name)
  assertTrue(GlobalDialogue.card(n,"ru","史官").facts.contains(n.countries.getValue("ru").identity!!.thought))
  assertFails{GlobalEraSociety.verify(n.copy(countries=n.countries.mapValues{(_,s)->s.copy(identity=s.identity?.copy(taxTolerance=100))}))}
  val overview=GlobalCountryOverview.summarize(atlas,n).first{it.id=="ru"}
  assertEquals("俄罗斯",overview.sourceName)
  assertEquals(n.countries.getValue("ru").identity,overview.identity)
 }
 @Test fun largeNamePoolStaysUniqueAndDeterministic(){
  val large=atlas.copy(countries=(1..512).map{AtlasCountry("id$it","原国$it",listOf(poly))})
  val names=GlobalEraSociety.preview(large,"古代",42,true)
  assertEquals(512,names.values.map{it.name}.distinct().size)
  assertEquals(names,GlobalEraSociety.preview(large.copy(countries=large.countries.reversed()),"古代",42,true))
 }
 @Test fun reformPreservesTerritoryAndChargesBudgetWithCooldown(){
  val c=GlobalEraSociety.apply(atlas,GlobalCampaignEngine.create(atlas,hash,"cn","古代",1000,42),true)
  val before=c.countries.getValue(c.home)
  val target=GlobalEraSociety.options(c,c.home).first()
  val next=GlobalEraSociety.reform(c,target.institution)
  val n=next.countries.getValue(c.home)
  assertEquals(before.treasury-30,n.treasury);assertEquals(before.stability-5,n.stability)
  assertEquals(target.thought,n.identity!!.thought);assertEquals(1,n.identity!!.reformCount)
  assertEquals(before.name,n.name);assertEquals(c.actor,next.actor)
  assertEquals(GlobalCampaignEngine.owners(atlas,c),GlobalCampaignEngine.owners(atlas,next))
  assertFails{GlobalEraSociety.reform(next,before.identity!!.institution)}
  assertFails{GlobalEraSociety.reform(c,"现代不存在的制度")}
  assertFails{GlobalEraSociety.reform(c.copy(countries=c.countries+(c.home to before.copy(treasury=0))),target.institution)}
  assertEquals(next,SaveJson.decodeFromString(GlobalCampaign.serializer(),SaveJson.encodeToString(GlobalCampaign.serializer(),next)))
  GlobalCampaignEngine.verify(atlas,next,hash)
 }
 @Test fun pressureAndNpcReformsDoNotForcePlayer(){
  val c=GlobalEraSociety.apply(atlas,GlobalCampaignEngine.create(atlas,hash,"cn","古代",1000,42),true)
  val foreign=c.countries.getValue("ru")
  val initial=GlobalEraSociety.options(c,"ru").plus(foreign.identity!!).first{it.taxTolerance==22}
  val home=c.countries.getValue("cn")
  val stressed=c.copy(autonomousWorld=true,countries=c.countries+mapOf(
   "ru" to foreign.copy(tax=30,stability=70,treasury=500,identity=initial.copy(reformPressure=60)),
   "cn" to home.copy(tax=35,identity=home.identity!!.copy(reformPressure=90))))
  val next=GlobalEraSociety.advance(stressed)
  assertEquals(home.identity!!.institution,next.countries.getValue("cn").identity!!.institution)
  assertEquals(0,next.countries.getValue("cn").identity!!.reformCount)
  assertEquals(1,next.countries.getValue("ru").identity!!.reformCount)
  assertEquals(470L,next.countries.getValue("ru").treasury)
  assertEquals(0,GlobalEraSociety.advance(stressed.copy(autonomousWorld=false)).countries.getValue("ru").identity!!.reformCount)
  GlobalCampaignEngine.verify(atlas,next,hash)
 }

}
