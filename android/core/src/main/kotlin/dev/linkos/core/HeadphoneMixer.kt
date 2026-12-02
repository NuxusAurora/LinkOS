package dev.linkos.core

/** One bounded PCM FIFO per live source. Output clock belongs to the physical headphones. */
class HeadphoneMixer {
    private class Source(var gain:Int) {
        val samples=ShortArray(4 * AudioShareProtocol.MAX_PAYLOAD / 2)
        var read=0
        var available=0

        fun append(pcm:ByteArray) {
            val count=pcm.size/2
            val lost=(available+count-samples.size).coerceAtLeast(0)
            read=(read+lost)%samples.size
            available-=lost
            var write=(read+available)%samples.size
            for (index in pcm.indices step 2) {
                samples[write]=((pcm[index].toInt() and 255) or (pcm[index+1].toInt() shl 8)).toShort()
                write=(write+1)%samples.size
            }
            available+=count
        }
    }
    private val sources=linkedMapOf<String,Source>()
    @Synchronized fun attach(peer:String,gain:Int) {
        require(peer.isNotEmpty() && peer.length<=128 && gain in 0..100)
        check(peer in sources || sources.size<64)
        if(peer !in sources)sources[peer]=Source(gain) else sources.getValue(peer).gain=gain
    }
    @Synchronized fun volume(peer:String,gain:Int) {require(gain in 0..100);sources[peer]?.gain=gain}
    @Synchronized fun remove(peer:String){sources.remove(peer)}
    @Synchronized fun clear(){sources.clear()}
    @Synchronized fun offer(peer:String,pcm:ByteArray):Boolean {
        require(pcm.size in 4..AudioShareProtocol.MAX_PAYLOAD && pcm.size%4==0)
        val source=sources[peer]?:return false
        source.append(pcm)
        return true
    }
    @Synchronized fun render(output:ShortArray,accumulator:IntArray) {
        require(output.size==accumulator.size && output.size%2==0)
        accumulator.fill(0)
        for(source in sources.values) {
            val count=minOf(output.size,source.available)
            for(index in 0 until count){
                accumulator[index]+=source.samples[source.read].toInt()*source.gain/100
                source.read=(source.read+1)%source.samples.size
            }
            source.available-=count
        }
        for(index in output.indices)output[index]=accumulator[index].coerceIn(-32768,32767).toShort()
    }
}
