package cn.chronicle.core
import kotlin.test.*
class InferencePolicyTest{
 @Test fun deadlinesRemainBounded(){
  for(task in InferencePolicy.Task.entries){
   val small=InferencePolicy.deadlineMs(491400032,false,task)
   val dense=InferencePolicy.deadlineMs(1282439264,false,task)
   val moe=InferencePolicy.deadlineMs(717000000,true,task)
   assertTrue(small in 60000..180000)
   assertTrue(dense>=small&&moe>=small)
   assertTrue(dense<=180000&&moe<=180000)
  }
 }
}
