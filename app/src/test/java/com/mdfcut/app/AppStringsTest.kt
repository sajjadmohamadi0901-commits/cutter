package com.mdfcut.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStringsTest {
    @Test fun persianAndEnglishKeepTheirOriginalText() {
        assertEquals("پروژه جدید", appText("fa", "پروژه جدید", "New project"))
        assertEquals("New project", appText("en", "پروژه جدید", "New project"))
    }

    @Test fun arabicAndTurkishUseTheirOwnTranslations() {
        assertEquals("مشروع جديد", appText("ar", "پروژه جدید", "New project"))
        assertEquals("Yeni proje", appText("tr", "پروژه جدید", "New project"))
        assertEquals("حفظ", appText("ar", "ذخیره", "Save"))
        assertEquals("Kaydet", appText("tr", "ذخیره", "Save"))
    }

    @Test fun dynamicProjectAndOffcutLabelsKeepTheirValues() {
        assertEquals("قصاصة اللوح 12", appText("ar", "پرت ورق 12", "Offcut sheet 12"))
        assertEquals("Levha artığı 7", appText("tr", "پرت ورق 7", "Offcut sheet 7"))
        assertEquals(
            "“Kitchen” projesi silinsin mi? Bu işlem geri alınamaz.",
            appText("tr", "پروژه «Kitchen» حذف شود؟ این کار قابل بازگشت نیست.", "Delete project “Kitchen”? This cannot be undone.")
        )
    }

    @Test fun rightToLeftLayoutIsSelectedOnlyForPersianAndArabic() {
        assertTrue(isRightToLeftLanguage("fa"))
        assertTrue(isRightToLeftLanguage("ar"))
        assertFalse(isRightToLeftLanguage("en"))
        assertFalse(isRightToLeftLanguage("tr"))
    }

    @Test fun newlyAddedLanguageCatalogHasUnitAndStockTranslations() {
        assertEquals("مم", appText("ar", "میلی‌متر", "mm"))
        assertEquals("سم", appText("ar", "سانتی‌متر", "cm"))
        assertEquals("inç", appText("tr", "اینچ", "in"))
        assertEquals("Kalınlık (mm)", appText("tr", "ضخامت (میلی‌متر)", "Thickness (mm)"))
    }
}
