package cn.chronicle.core
import kotlin.test.*
class LifeReviewTest {
 private fun start()=ChronicleEngine.start(NewGame.create("测试国","测试君","富民治国","普通",19L,setting=EraRules.ANCIENT),false,false)
 @Test fun shortReignAndLegacyNotRated(){
  val w=start();assertEquals("史料不足",LifeReviewEngine.review(w,"身故").title)
  val old=w.copy(day=1000,sovereign=w.sovereign.copy(reignBaseline=null))
  val tracked=LifeReviewEngine.track(old)
  assertTrue(tracked.sovereign.reignBaseline!!.partial)
  assertEquals("功过待考（仅记录部分任期）",LifeReviewEngine.review(tracked.copy(day=1500),"身故").title)
 }
 @Test fun reviewUsesReignDeltaAndIsImmutable(){
  val w=start();val b=w.sovereign.reignBaseline!!
  val strong=w.copy(day=720,nation=w.nation.copy(morale=85,corruption=10,stability=80))
  assertEquals("明君",LifeReviewEngine.review(strong,"传位").title)
  val bad=w.copy(day=720,nation=w.nation.copy(morale=10,corruption=90,stability=10))
  assertEquals("昏君",LifeReviewEngine.review(bad,"身故").title)
  val closed=LifeReviewEngine.close(strong,"传位")
  assertEquals(b.startDay,closed.reignReviews.single().startDay)
  assertEquals(closed.reignReviews,LifeReviewEngine.close(strong.copy(sovereign=closed),"身故").reignReviews)
  val restored=SaveJson.decodeFromString<World>(SaveJson.encodeToString(World.serializer(),strong.copy(sovereign=closed)))
  assertEquals(closed.reignReviews,restored.sovereign.reignReviews)
 }
}
