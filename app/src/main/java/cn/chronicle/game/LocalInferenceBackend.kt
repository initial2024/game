package cn.chronicle.game

/** Backend boundary. ModelManager retains ownership of the mutex and installed-file lifecycle.
 * Implementations must be synchronous; cancel must be callable while a native call is running.
 * No executable or library is loaded from user-controlled model directories.
 */
internal interface LocalInferenceBackend {
 val id:String
 fun load(path:String,threads:Int,context:Int):Boolean
 fun formatChat(roles:Array<String>,content:Array<ByteArray>,template:String):ByteArray
 fun countTokens(prompt:ByteArray):Int
 fun generate(prompt:ByteArray,tokens:Int,timeout:Int):ByteArray
 fun generateStreaming(prompt:ByteArray,tokens:Int,timeout:Int,sink:NativeTokenSink):ByteArray
 fun cancel()
 fun unload()
}
internal object LlamaInferenceBackend:LocalInferenceBackend{
 override val id=if(BuildConfig.EXPERIMENTAL_ENGINE)"llama.cpp-qwen3-candidate"else"llama.cpp-stable"
 override fun load(path:String,threads:Int,context:Int)=NativeBridge.load(path,threads,context)
 override fun formatChat(roles:Array<String>,content:Array<ByteArray>,template:String)=NativeBridge.formatChat(roles,content,template)
 override fun countTokens(prompt:ByteArray)=NativeBridge.countTokens(prompt)
 override fun generate(prompt:ByteArray,tokens:Int,timeout:Int)=NativeBridge.generate(prompt,tokens,timeout)
 override fun generateStreaming(prompt:ByteArray,tokens:Int,timeout:Int,sink:NativeTokenSink)=NativeBridge.generateStreaming(prompt,tokens,timeout,sink)
 override fun cancel()=NativeBridge.cancel()
 override fun unload()=NativeBridge.unload()
}
