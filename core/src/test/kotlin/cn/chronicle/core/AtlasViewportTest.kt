package cn.chronicle.core
import kotlin.test.*
import kotlin.math.abs
class AtlasViewportTest{
 @Test fun projectionRoundTripAndFullMap(){
  for((w,h) in listOf(390.0 to 600.0,844.0 to 390.0,800.0 to 400.0)){
   val v=AtlasViewport(w,h);val c=v.clamp(AtlasCamera(.0001))
   val p=AtlasPoint(15.0,20.0);val (x,y)=v.screen(c,p);val q=assertNotNull(v.point(c,x,y))
   assertTrue(abs(p.lon-q.lon)<1e-8&&abs(p.lat-q.lat)<1e-8)
   val (x1,y1)=v.screen(c,AtlasPoint(-180.0,90.0));val(x2,y2)=v.screen(c,AtlasPoint(180.0,-90.0))
   assertTrue(x1>=-1e-8&&y1>=-1e-8&&x2<=w+1e-8&&y2<=h+1e-8)
   assertEquals((x2-x1)/2,y2-y1,1e-8)
  }
 }
 @Test fun focalZoomAndPanAreBounded(){
  val v=AtlasViewport(390.0,600.0);val c=v.clamp(AtlasCamera(2.0));val p=assertNotNull(v.point(c,150.0,260.0));val next=v.move(c,150.0,260.0,0.0,0.0,1.5);val q=assertNotNull(v.point(next,150.0,260.0))
  assertEquals(p.lon,q.lon,1e-8);assertEquals(p.lat,q.lat,1e-8)
  val extreme=v.move(next,195.0,300.0,1e6,-1e6,99.0);assertEquals(24.0,extreme.zoom)
  assertNotNull(v.point(extreme,0.0,0.0));assertNotNull(v.point(extreme,390.0,600.0))
 }
}
