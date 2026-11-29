package cn.chronicle.core

/** Verify HTTP response framing before touching an existing partial model. */
object ModelDownloadRange {
 data class Response(val start:Long,val endExclusive:Long)
 fun validate(code:Int,requested:Long,total:Long,range:String?,length:Long,encoding:String?):Response{
  require(total>0&&requested in 0 until total)
  require(encoding.isNullOrBlank()||encoding.equals("identity",true)){"下载源返回压缩响应，无法安全续传"}
  require(length>=-1)
  val response=when(code){
   200->{require(range.isNullOrBlank()){"完整响应不应包含续传范围"};Response(0,total)}
   206->{
    val m=Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)").matchEntire(range.orEmpty())?:error("续传范围无效")
    val start=m.groupValues[1].toLongOrNull()?:error("续传起点无效")
    val end=m.groupValues[2].toLongOrNull()?:error("续传终点无效")
    val size=m.groupValues[3].toLongOrNull()?:error("续传总量无效")
    require(start==requested&&size==total&&end in start until total){"续传范围或模型大小不匹配"}
    Response(start,end+1)
   }
   else->error("HTTP $code")
  }
  require(length==-1L||length==response.endExclusive-response.start){"响应长度与模型清单不匹配"}
  return response
 }
}
