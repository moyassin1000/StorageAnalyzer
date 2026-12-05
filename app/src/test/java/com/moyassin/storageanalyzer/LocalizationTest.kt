package com.moyassin.storageanalyzer
import org.junit.Assert.*
import org.junit.Test
class LocalizationTest {
    @Test fun digits(){assertEquals("12345.67",normalizeDigits("١٢٣۴۵.٦٧"));assertEquals("123",normalizeDigits("123"))}
    @Test fun categories(){assertEquals("الصور",translatedCategory("Images",true));assertEquals("Images",translatedCategory("Images",false));assertEquals("ملفات تثبيت التطبيقات",translatedCategory("APK",true))}
    @Test fun history(){assertEquals("حذف",translatedAction("Delete",true));assertEquals("Scan",translatedAction("Scan",false))}
    @Test fun units(){assertTrue(displayBytes(1048576,true).endsWith("م.ب"));assertEquals("1.0 MB",displayBytes(1048576,false))}
    @Test fun errors(){assertEquals("اسم الملف غير صالح.",localizedError(IllegalArgumentException("Invalid file name"),true));assertFalse(localizedError(IllegalStateException("unrecognized provider error"),true).contains("provider"))}
}
