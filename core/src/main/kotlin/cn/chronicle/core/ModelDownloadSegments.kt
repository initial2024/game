package cn.chronicle.core

/** Complete bounded HTTP 206 segments from the same source, preserving valid partial progress. */
object ModelDownloadSegments {
 fun complete(initial:Long,total:Long,maxResponses:Int=4096,checkpoint:()->Unit={},request:(Long)->Long):Long{
  require(total>0&&initial in 0..total&&maxResponses in 1..4096)
  var offset=initial
  var responses=0
  while(offset<total){
   checkpoint()
   require(responses++<maxResponses){"下载源分段次数过多，已保留断点"}
   val next=request(offset)
   require(next>offset&&next<=total){"下载源未取得有效进展"}
   offset=next
  }
  return offset
 }
}
