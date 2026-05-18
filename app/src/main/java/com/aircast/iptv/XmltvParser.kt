package com.aircast.iptv

import com.aircast.domain.model.EpgProgramEntity
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import javax.xml.parsers.SAXParserFactory

object XmltvParser {

    fun parseXmltv(inputStream: InputStream): List<EpgProgramEntity> {
        val programs = mutableListOf<EpgProgramEntity>()
        val factory = SAXParserFactory.newInstance()
        val parser = factory.newSAXParser()

        val handler = object : DefaultHandler() {
            private var inProgramme = false
            private var inTitle = false
            private var inDesc = false
            private var channelId = ""
            private var startTime = 0L
            private var endTime = 0L
            private var title = ""
            private var desc: String? = null
            private val textBuf = StringBuilder()

            override fun startElement(uri: String, localName: String, qName: String, attrs: Attributes) {
                textBuf.clear()
                when (qName) {
                    "programme" -> {
                        inProgramme = true
                        channelId = attrs.getValue("channel") ?: ""
                        startTime = parseXmltvTime(attrs.getValue("start"))
                        endTime = parseXmltvTime(attrs.getValue("stop"))
                        title = ""
                        desc = null
                    }
                    "title" -> if (inProgramme) inTitle = true
                    "desc" -> if (inProgramme) inDesc = true
                }
            }

            override fun characters(ch: CharArray, start: Int, length: Int) {
                textBuf.append(ch, start, length)
            }

            override fun endElement(uri: String, localName: String, qName: String) {
                when (qName) {
                    "title" -> {
                        if (inTitle) { title = textBuf.toString(); inTitle = false }
                    }
                    "desc" -> {
                        if (inDesc) { desc = textBuf.toString(); inDesc = false }
                    }
                    "programme" -> {
                        if (inProgramme && channelId.isNotBlank() && title.isNotBlank()) {
                            programs += EpgProgramEntity(
                                channelId = channelId,
                                title = title,
                                startTime = startTime,
                                endTime = endTime,
                                description = desc
                            )
                        }
                        inProgramme = false
                    }
                }
            }
        }

        parser.parse(inputStream, handler)
        return programs
    }

    private fun parseXmltvTime(raw: String?): Long {
        raw ?: return 0L
        return try {
            SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).parse(raw.trim())?.time ?: 0L
        } catch (e: Exception) {
            0L
        }
    }
}
