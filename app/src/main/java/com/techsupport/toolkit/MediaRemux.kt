package com.techsupport.toolkit

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import java.io.File
import java.nio.ByteBuffer

internal val remuxOperations=mapOf(
    42 to FileOperation.VideoTrim,
    43 to FileOperation.AudioFromVideo,
    44 to FileOperation.AudioTrim,
    49 to FileOperation.MuteVideo
)

internal val remuxTools=listOf(
    Triple(42,"Video Trimmer","वीडियो ट्रिम करें"),
    Triple(43,"Video to Audio Converter","वीडियो से ऑडियो"),
    Triple(44,"Audio Trimmer","ऑडियो ट्रिम करें"),
    Triple(49,"Video Audio Remover","वीडियो से आवाज़ हटाएँ")
).map { (id,en,hi) -> Tool(id,en,hi,Category.Media,emptyList(),FileSpec.Operations,null) }

internal fun trimMilliseconds(value:String):LongRange {
    val pieces=value.split(',')
    require(pieces.size==2) { "Enter start and end milliseconds, separated by a comma." }
    val start=pieces[0].trim().toLong()
    val end=pieces[1].trim().toLong()
    require(start>=0 && end>start && end<=86_400_000L) { "Enter a nonempty range within 24 hours." }
    return start..end
}

internal fun runMediaRemux(
    context:Context, uri:Uri, operation:FileOperation, output:File, argument:String, checkpoint:()->Unit
):OperationResult {
    val extractor=MediaExtractor()
    var muxer:MediaMuxer?=null
    try {
        extractor.setDataSource(context,uri,null)
        val trim=if(operation in setOf(FileOperation.VideoTrim,FileOperation.AudioTrim)) trimMilliseconds(argument) else null
        val formats=(0 until extractor.trackCount).associateWith(extractor::getTrackFormat)
        fun mediaType(format:MediaFormat)=format.getString(MediaFormat.KEY_MIME).orEmpty()
        val video=formats.entries.firstOrNull { mediaType(it.value).startsWith("video/") }
        val audio=formats.entries.firstOrNull { mediaType(it.value).startsWith("audio/") }
        val selection=when(operation) {
            FileOperation.VideoTrim -> listOfNotNull(requireNotNull(video) {"No video track found."},audio)
            FileOperation.AudioFromVideo -> listOf(requireNotNull(audio) {"No audio track found."}).also { require(video!=null) {"Choose a video file."} }
            FileOperation.AudioTrim -> listOf(requireNotNull(audio) {"No audio track found."})
            FileOperation.MuteVideo -> listOf(requireNotNull(video) {"No video track found."})
            else -> error("Unsupported media operation.")
        }
        require(selection.all { mediaType(it.value) in setOf("video/avc","video/hevc","audio/mp4a-latm") }) {
            "Use H.264 or H.265 video and AAC audio in an MP4 container."
        }
        val durations=selection.mapNotNull { track ->
            track.value.takeIf { it.containsKey(MediaFormat.KEY_DURATION) }?.getLong(MediaFormat.KEY_DURATION)
        }
        val requestedEnd=trim?.last?.times(1000L) ?: Long.MAX_VALUE
        if(trim!=null && durations.isNotEmpty()) require(requestedEnd<=durations.max()) { "The end is past the media duration." }
        val requestedStart=trim?.first?.times(1000L) ?: 0L
        if(trim != null && video!=null && selection.any { it.key==video.key }) {
            extractor.selectTrack(video.key)
            extractor.seekTo(requestedStart,MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        }
        val hasVideo=video!=null && selection.any { it.key==video.key }
        val boundary=if(trim!=null && hasVideo) {
            extractor.sampleTime.also { require(it>=0) { "No usable video keyframe was found." } }
        } else requestedStart
        if(trim!=null && hasVideo && video!=null) extractor.unselectTrack(video.key)
        val writer=MediaMuxer(output.absolutePath,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer=writer
        if(hasVideo) {
            val retriever=MediaMetadataRetriever()
            try {
                retriever.setDataSource(context,uri)
                val rotation=retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
                if(rotation in setOf(0,90,180,270)) writer.setOrientationHint(checkNotNull(rotation))
            } finally { retriever.release() }
        }
        val outTracks=selection.associate { entry -> entry.key to writer.addTrack(entry.value) }
        selection.forEach { extractor.selectTrack(it.key) }
        if(trim!=null) extractor.seekTo(boundary,MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        writer.start()
        val buffer=ByteBuffer.allocateDirect(8*1024*1024)
        val info=MediaCodec.BufferInfo()
        val written=mutableSetOf<Int>()
        while(true) {
            checkpoint()
            val track=extractor.sampleTrackIndex
            if(track<0) break
            val timestamp=extractor.sampleTime
            if(timestamp>=boundary && timestamp<requestedEnd) {
                val rawFlags=extractor.sampleFlags
                require(rawFlags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED==0) { "Encrypted tracks cannot be exported." }
                buffer.clear()
                val size=extractor.readSampleData(buffer,0)
                if(size<0) break
                require(size<=buffer.capacity()) { "A media sample exceeds the processing limit." }
                val flags=if(rawFlags and MediaExtractor.SAMPLE_FLAG_SYNC!=0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                info.set(0,size,timestamp-boundary,flags)
                writer.writeSampleData(outTracks.getValue(track),buffer,info)
                written.add(track)
            }
            if(!extractor.advance()) break
        }
        require(written.containsAll(outTracks.keys)) { "A selected track has no samples in this range." }
        writer.stop()
        writer.release()
        muxer=null
        checkpoint()
        val verify=MediaExtractor()
        try {
            verify.setDataSource(output.absolutePath)
            check(verify.trackCount==selection.size) { "The exported media could not be reopened." }
        } finally { verify.release() }
        val keyframe=if(trim!=null && hasVideo) "\nVideo starts at keyframe ${boundary/1000} ms." else ""
        return OperationResult("${written.size} track(s) · ${output.length()} bytes$keyframe",output)
    } catch(failure:Exception) {
        output.delete()
        throw failure
    } finally {
        muxer?.release()
        extractor.release()
    }
}
