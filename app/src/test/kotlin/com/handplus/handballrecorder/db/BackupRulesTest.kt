package com.handplus.handballrecorder.db

import androidx.test.platform.app.InstrumentationRegistry
import com.handplus.handballrecorder.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.xmlpull.v1.XmlPullParser

/** バックアップに入れるのは記録の DB だけ。DB の名前を変えたのに規則を直し忘れると、黙って何も入らなくなる。 */
@RunWith(RobolectricTestRunner::class)
class BackupRulesTest {

    @Test
    fun `古い端末の規則`() = assertEquals(DB_FILES, includes(R.xml.backup_rules))

    /** クラウドと、端末から端末への引っ越しの 2 組。 */
    @Test
    fun `新しい端末の規則`() = assertEquals(DB_FILES + DB_FILES, includes(R.xml.data_extraction_rules))

    private fun includes(rules: Int): List<Pair<String, String>> {
        val xml = InstrumentationRegistry.getInstrumentation().targetContext.resources.getXml(rules)
        return generateSequence(xml.next()) { if (it == XmlPullParser.END_DOCUMENT) null else xml.next() }
            .filter { it == XmlPullParser.START_TAG && xml.name == "include" }
            .map { xml.getAttributeValue(null, "domain") to xml.getAttributeValue(null, "path") }
            .toList()
    }

    private companion object {
        val DB_FILES = listOf("database" to ShellDatabase.NAME, "database" to "${ShellDatabase.NAME}-wal")
    }
}
