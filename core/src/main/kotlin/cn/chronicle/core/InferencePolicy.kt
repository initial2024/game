package cn.chronicle.core

/** Runtime policy, not a throughput benchmark. Larger and expert models receive a
 * longer native deadline, but a cancellation is always terminal for the request. */
object InferencePolicy {
 enum class Task { CHAT, NARRATE, INTENT }
 fun deadlineMs(bytes:Long,moe:Boolean,task:Task):Int{
  val large=moe||bytes>=1_000_000_000L
  return when(task){
   Task.CHAT->if(large)180000 else 120000
   Task.NARRATE->if(large)180000 else 90000
   Task.INTENT->if(large)120000 else 60000
  }
 }
}
