package com.moyassin.storageanalyzer
import org.junit.Assert.*
import org.junit.Test
class ScannerTest {
    @Test fun categories() {
        assertEquals("Images", category("", "PHOTO.JPG"))
        assertEquals("Videos", category("video/mp4", "file"))
        assertEquals("Archives", category("", "a.zip"))
        assertEquals("Documents", category("", "a.pdf"))
        assertEquals("Other", category("", "file.unknown"))
    }
    @Test fun sizes() {
        assertEquals("0 B",formatBytes(0))
        assertEquals("1.0 KB",formatBytes(1024))
        assertEquals("1.0 GB",formatBytes(1073741824))
    }
}
