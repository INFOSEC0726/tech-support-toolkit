package com.techsupport.toolkit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class ImageStudioTest {
    private fun fixture() = Bitmap.createBitmap(3,2,Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.RED)
        setPixel(2,1,Color.BLUE)
    }
    private fun bitmap(id:Int, value:String, source:Bitmap) = requireNotNull(transformImage(id,source,value).bitmap)
    private fun export(output:ImageOutput) = ByteArrayOutputStream().apply(output::write).toByteArray()

    @Test fun geometry() {
        val input=fixture()
        assertEquals(8,bitmap(22,"8 4",input).width)
        assertEquals(Color.BLUE,bitmap(23,"2 1 1 1",input).getPixel(0,0))
        val rotated=bitmap(24,"90",input)
        assertEquals(2,rotated.width)
        assertEquals(3,rotated.height)
        assertEquals(Color.BLUE,bitmap(37,"horizontal",input).getPixel(0,1))
        assertEquals(Color.BLUE,bitmap(37,"vertical",input).getPixel(2,0))
        assertThrows(IllegalArgumentException::class.java) { transformImage(22,input,"4096 4") }
        assertThrows(IllegalArgumentException::class.java) { transformImage(23,input,"2 1 2 2") }
        assertThrows(IllegalArgumentException::class.java) { transformImage(24,input,"999") }
        assertThrows(IllegalStateException::class.java) { transformImage(37,input,"diagonal") }
    }

    @Test fun filesDecodeAndMetadataIsStripped() {
        val input=fixture()
        val jpeg=export(transformImage(25,input,"JPEG"))
        assertEquals(0xff,jpeg[0].toInt() and 255)
        assertEquals(0xd8,jpeg[1].toInt() and 255)
        assertEquals(3,BitmapFactory.decodeByteArray(jpeg,0,jpeg.size).width)
        val webp=export(transformImage(25,input,"WEBP"))
        assertEquals("WEBP",webp.copyOfRange(8,12).decodeToString())
        assertEquals(2,BitmapFactory.decodeByteArray(webp,0,webp.size).height)
        val context=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val geotagged=java.io.File.createTempFile("image-metadata-", ".jpg", context.cacheDir)
        try {
            geotagged.writeBytes(jpeg)
            ExifInterface(geotagged.absolutePath).apply { setAttribute(ExifInterface.TAG_ARTIST,"Test artist");saveAttributes() }
            assertEquals("Test artist",ExifInterface(geotagged.absolutePath).getAttribute(ExifInterface.TAG_ARTIST))
            val stripped=export(transformImage(27,readStudioImage { geotagged.inputStream() },""))
            assertEquals(3,BitmapFactory.decodeByteArray(stripped,0,stripped.size).width)
            assertNull(ExifInterface(stripped.inputStream()).getAttribute(ExifInterface.TAG_ARTIST))
        } finally { geotagged.delete() }
        assertThrows(IllegalArgumentException::class.java) { transformImage(25,input,"TIFF") }
    }

    @Test fun pixelProcessing() {
        val input=fixture()
        assertTrue(requireNotNull(transformImage(29,input,"2 1").report).contains("#FF0000FF"))
        assertEquals(Color.RED,bitmap(33,"2",input).getPixel(1,1))
        assertThrows(IllegalArgumentException::class.java) { transformImage(29,input,"3 1") }
        assertThrows(IllegalArgumentException::class.java) { transformImage(33,input,"0") }
        val gray=bitmap(34,"",input).getPixel(0,0)
        assertEquals(Color.red(gray),Color.blue(gray))
        val neutral=Bitmap.createBitmap(2,2,Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(100,100,100)) }
        assertEquals(120,Color.red(bitmap(35,"20",neutral).getPixel(0,0)))
        assertTrue(Color.red(bitmap(36,"2",neutral).getPixel(0,0)) in 71..73)
        assertThrows(IllegalArgumentException::class.java) { transformImage(35,input,"256") }
        assertThrows(IllegalArgumentException::class.java) { transformImage(36,input,"NaN") }
    }

    @Test fun decorations() {
        val input=Bitmap.createBitmap(180,80,Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        val output=bitmap(26,"Toolkit",input)
        assertTrue((50..79).any { y -> (0..179).any { x -> output.getPixel(x,y)!=Color.BLACK } })
        val bordered=bitmap(38,"2 #FFFFFF",input)
        assertEquals(184,bordered.width)
        assertEquals(Color.WHITE,bordered.getPixel(0,0))
        assertThrows(IllegalArgumentException::class.java) { transformImage(26,input,"") }
        assertThrows(IllegalArgumentException::class.java) { transformImage(38,input,"129 #FFFFFF") }
    }
}
