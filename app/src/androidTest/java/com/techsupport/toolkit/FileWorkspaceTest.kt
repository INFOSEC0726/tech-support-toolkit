package com.techsupport.toolkit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class FileWorkspaceTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun countsPagesAndRendersExpectedPage() {
        val data=fixture("pdf") { file ->
            val pdf=PdfDocument()
            try {
                repeat(2) { index ->
                    val page=pdf.startPage(PdfDocument.PageInfo.Builder(120,80,index+1).create())
                    page.canvas.drawColor(if(index==0) Color.RED else Color.BLUE)
                    pdf.finishPage(page)
                }
                file.outputStream().use(pdf::writeTo)
            } finally { pdf.close() }
        }
        assertEquals("2 pages",renderFile(context,data,FileSpec.PdfCount,0).caption)
        val page=checkNotNull(renderFile(context,data,FileSpec.PdfView,2).preview)
        assertEquals(Color.BLUE,page.getPixel(page.width/2,page.height/2))
        assertThrows(IllegalArgumentException::class.java) { renderFile(context,data,FileSpec.PdfView,3) }
    }

    @Test fun compressesJpegAndOutputCanBeDecoded() {
        val data=fixture("png") { file ->
            val bitmap=Bitmap.createBitmap(144,96,Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.GREEN)
            try { file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) } }
            finally { bitmap.recycle() }
        }
        val compressed=checkNotNull(renderFile(context,data,FileSpec.ImageCompress,65).output)
        assertEquals(255,compressed[0].toInt() and 255)
        assertEquals(216,compressed[1].toInt() and 255)
        val bitmap=checkNotNull(BitmapFactory.decodeByteArray(compressed,0,compressed.size))
        assertEquals(144,bitmap.width)
        assertEquals(96,bitmap.height)
        assertThrows(IllegalArgumentException::class.java) { renderFile(context,data,FileSpec.ImageCompress,0) }
    }

    @Test fun videoFrameIsDecodableAndInvalidTimeIsRejected() {
        val data=fixture("mp4") { file -> writeVideo(file) }
        val result=renderFile(context,data,FileSpec.VideoFrame,0)
        val png=checkNotNull(result.output)
        assertArrayEquals(byteArrayOf(-119,80,78,71,13,10,26,10),png.copyOf(8))
        assertNotNull(BitmapFactory.decodeByteArray(png,0,png.size))
        assertThrows(IllegalArgumentException::class.java) { renderFile(context,data,FileSpec.VideoFrame,20_000) }
    }

    private fun fixture(extension:String, writer:(File)->Unit): PickedFile {
        var fileSize=0L
        val uri=writeShare(context,extension) { file -> writer(file);fileSize=file.length() }
        return PickedFile(uri,"fixture.$extension",fileSize)
    }
}

private fun writeVideo(file: File) {
    val width=128
    val height=96
    val mediaFormat=android.media.MediaFormat.createVideoFormat("video/avc",width,height).apply {
        setInteger(android.media.MediaFormat.KEY_COLOR_FORMAT,android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        setInteger(android.media.MediaFormat.KEY_BIT_RATE,140_000)
        setInteger(android.media.MediaFormat.KEY_FRAME_RATE,10)
        setInteger(android.media.MediaFormat.KEY_I_FRAME_INTERVAL,1)
    }
    val encoder=android.media.MediaCodec.createEncoderByType("video/avc")
    val muxer=android.media.MediaMuxer(file.absolutePath,android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    try {
        encoder.configure(mediaFormat,null,null,android.media.MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()
        val info=android.media.MediaCodec.BufferInfo()
        var frame=0
        var track=-1
        var done=false
        val end=android.os.SystemClock.elapsedRealtime()+15_000
        while(!done && android.os.SystemClock.elapsedRealtime()<end) {
            if(frame<=10) {
                val input=encoder.dequeueInputBuffer(10_000)
                if(input>=0) {
                    if(frame==10) encoder.queueInputBuffer(input,0,0,frame*100_000L,android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    else {
                        val image=checkNotNull(encoder.getInputImage(input))
                        image.planes.forEachIndexed { index, plane ->
                            val columns=if(index==0) width else width/2
                            val rows=if(index==0) height else height/2
                            val buffer=plane.buffer
                            val offset=buffer.position()
                            val color=if(index==0) (58+frame*12).toByte() else 128.toByte()
                            for(y in 0 until rows) for(x in 0 until columns) {
                                buffer.put(offset+y*plane.rowStride+x*plane.pixelStride,color)
                            }
                        }
                        encoder.queueInputBuffer(input,0,width*height*3/2,frame*100_000L,0)
                    }
                    frame++
                }
            }
            val output=encoder.dequeueOutputBuffer(info,10_000)
            if(output==android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track=muxer.addTrack(encoder.outputFormat)
                muxer.start()
            } else if(output>=0) {
                if(info.size>0 && info.flags and android.media.MediaCodec.BUFFER_FLAG_CODEC_CONFIG==0) {
                    muxer.writeSampleData(track,checkNotNull(encoder.getOutputBuffer(output)),info)
                }
                done=info.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM!=0
                encoder.releaseOutputBuffer(output,false)
            }
        }
        check(done) { "The synthetic video encoder did not finish." }
        muxer.stop()
    } finally {
        encoder.release()
        muxer.release()
    }
}
