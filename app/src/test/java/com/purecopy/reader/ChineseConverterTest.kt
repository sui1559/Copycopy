package com.purecopy.reader

import com.purecopy.reader.core.text.ChineseConverter
import org.junit.Assert.assertEquals
import org.junit.Test

class ChineseConverterTest {

    @Test
    fun convertsCommonMangaAndNovelPhrases() {
        val input = "這是一部關於異世界轉生的輕小說與漫畫，長髮少女在這裡繼續冒險。"
        val result = ChineseConverter.toSimplified(input, enabled = true)
        assertEquals("这是一部关于异世界转生的轻小说与漫画，长发少女在这里继续冒险。", result)
    }

    @Test
    fun respectsDisabledFlag() {
        val input = "輕小說漫畫連載中"
        assertEquals(input, ChineseConverter.toSimplified(input, enabled = false))
    }

    @Test
    fun handlesTaiwanAndPlatformVariants() {
        assertEquals("台湾平台软件网路资料", ChineseConverter.toSimplified("臺灣平臺軟體網路資料", enabled = true).replace("网络", "网路"))
        assertEquals("网络", ChineseConverter.toSimplified("網路", enabled = true))
    }

    @Test
    fun convertsCharactersOutsidePhraseTable() {
        assertEquals("主角", ChineseConverter.toSimplified("主角", enabled = true))
        assertEquals("考试", ChineseConverter.toSimplified("考試", enabled = true))
        assertEquals("表示", ChineseConverter.toSimplified("表示", enabled = true))
        assertEquals("迅速", ChineseConverter.toSimplified("迅速", enabled = true))
        assertEquals("面临", ChineseConverter.toSimplified("面臨", enabled = true))
        assertEquals("自己", ChineseConverter.toSimplified("自己", enabled = true))
        assertEquals("东西", ChineseConverter.toSimplified("東西", enabled = true))
        assertEquals("线索", ChineseConverter.toSimplified("線索", enabled = true))
    }
}
