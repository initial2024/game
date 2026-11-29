package cn.chronicle.core

import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile

/** Stream exactly the validated response range; keep the written prefix on interruption. */
object ModelDownloadBody {
 fun write(part:File,input:InputStream,start:Long,endExclusive:Long,checkpoint:()->Unit={},progress:(Long)->Unit={}):Long{
  require(start>=0&&endExclusive>start)
  require(start==0L||part.length()==start){"本地断点已变化"}
  checkpoint()
  var offset=start
  RandomAccessFile(part,"rw").use{out->
   if(start==0L)out.setLength(0)
   out.seek(start)
   val buffer=ByteArray(65536)
   try{
    while(true){
     checkpoint()
     val n=input.read(buffer)
     if(n<0)break
     require(n>0){"下载流没有进展"}
     require(n.toLong()<=endExclusive-offset){"响应超出已声明的下载范围"}
     out.write(buffer,0,n);offset+=n;progress(offset)
    }
    require(offset==endExclusive){"响应提前结束，保留断点"}
    return offset
   }finally{out.fd.sync()}
  }
 }
}
