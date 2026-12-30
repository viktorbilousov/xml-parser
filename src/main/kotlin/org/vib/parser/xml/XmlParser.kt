package org.vib.parser.xml

import org.vib.logs.exceptions.ParserExecutorException
import org.vib.logs.pipeline.context.PipelineExecutionContext
import org.vib.logs.reader.FStreamReader
import org.vib.logs.reader.configuration.StreamDeserializerConfiguration
import org.vib.logs.utils.ParserExceptionHelper
import org.vib.parser.xml.model.XmlEntry
import org.vib.toolbox.reader.HistoryReader

object XmlParser {
    private val deserializer =   XmlRecordStreamDeserializer(false);
    private val deserializerWitHValidator =   XmlRecordStreamDeserializer(true);

    fun parse(string: String, validateXml : Boolean = true): XmlEntry?{
        val reader = HistoryReader.ofBuffered(string.reader())
        val parser = if(validateXml) deserializerWitHValidator else deserializer
        try {
            return parser.deserializeNext(reader, PipelineExecutionContext.create())
        }catch (e: Exception){
            if (string.isEmpty()) {
                throw ParserExecutorException("Error By execution parser XmlRecordStreamDeserializer, empty input", e)
            }
            throw ParserExceptionHelper.wrapParserExceptionInParserException(reader, "XmlRecordStreamDeserializer", e)
        }
    }


}