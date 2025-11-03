package org.vib.parser.xml

import org.vib.logs.exceptions.UnfinishedObjectException
import org.vib.logs.pipeline.context.PipelineExecutionContext
import org.vib.logs.reader.configuration.StreamDeserializerConfiguration
import org.vib.logs.stream.AStreamDeserializer
import org.vib.parser.xml.model.XmlEntry
import org.vib.toolbox.reader.HistoryReader
import org.vib.toolbox.reader.IHistoryReader
import org.vib.toolbox.reader.MatchPosition
import org.vib.toolbox.reader.readChar
import org.vib.toolbox.reader.skipSpaces
import javax.xml.stream.XMLStreamConstants
import javax.xml.stream.XMLStreamReader

class XmlRecordStreamDeserializer(val checkCloseTag: Boolean = false) : AStreamDeserializer<XmlEntry>(){

    companion object{
        val configs : StreamDeserializerConfiguration<XmlEntry> = StreamDeserializerConfiguration.Companion.createFor<XmlEntry>(XmlRecordStreamDeserializer()){
            whenLines {
                this.currentLine{ it.contains("<?xml") }
            }
        }
        fun requireOrUnfinished(boolean: Boolean, message: () -> String){
            if(!boolean){
                throw UnfinishedObjectException(message.invoke())
            }
        }

        fun requireOrUnfinished(boolean: Boolean){
            if(!boolean){
                throw UnfinishedObjectException()
            }
        }
    }


    /**
     * "<?xml version='1.0' encoding='UTF-8'?>"
     */
    private fun tryToReadHeaderAndReturnVersion(reader: HistoryReader, context: PipelineExecutionContext): String?{
        // " <?xml version='1.0' encoding='UTF-8'?>"
        //  |
        val position = reader.markPosition()

        val prefix = reader.readTo(' ', matchPosition = MatchPosition.BEFORE, readLimit = 10)
        if(prefix != "<?xml"){
            reader.resetPosition(position)
            return null
        }
        // " <?xml version='1.0' encoding='UTF-8'?>"
        //       |
        val params = mutableMapOf<String, String>()
        var delimiter : Char? = null
        while (true) {
            reader.skipSpaces()
            if (reader.peekNext() == '?'){
                reader.goForward(2)
                return break
            }
            val key = reader.readTo('=', matchPosition = MatchPosition.BEFORE) ?: error("Canon parse xml header: illegal key!")
            reader.goForward(2) // skip = and "
            if(delimiter == null) {
                delimiter = reader.peekCurrent() ?: error("Canon parse xml header: illegal value!")
            }
            val value = reader.readTo(delimiter,  matchPosition = MatchPosition.BEFORE) ?: error("Canon parse xml header: illegal value!")

            reader.goForward()

            params[key] = value

        }

        context.recordContext.params["XML-Schema"] = params

        return params["version"]
    }

    private fun readXml(reader: HistoryReader, context: PipelineExecutionContext, version: String): XmlEntry{
        val stack = ArrayDeque<XmlEntry>()
        var currentText : String? = null
        var root: XmlEntry? = null
        var next : Char? = null
        var delimiter: Char? =null
        var key: String? =null
        var value: String? =null
        requireOrUnfinished(reader.goForwardTo("<", matchPosition = MatchPosition.BEFORE)) {"Cannot find start of xml body"}
        while (true) {
            next = reader.peekNext()  ?: throw UnfinishedObjectException("End of file!")

            if (next == '<') {
                reader.goForward()
                next = reader.readChar() ?: throw UnfinishedObjectException("End of file!")
                // comment section
                if (next == '!') {
                    // check <!--
                    if (reader.readChar() == '-' && reader.readChar() == '-') {
                        // skip comments
                        requireOrUnfinished(
                            reader.goForwardTo(
                                "-->",
                                matchPosition = MatchPosition.AFTER
                            )
                        ) { "Cannot find end of comment!" }
                    } else {
                        error("Illegal xml comment section!")
                    }
                }
                // close tag
                else if (next == '/') {


                    if(checkCloseTag){
                        val expectedName = stack.lastOrNull()?.name
                        requireOrUnfinished(expectedName == null) {"Unexpected Close tag!"}

                        val tag = reader.readTo('>',
                            matchPosition = MatchPosition.AFTER,
                            nullIfNotFound = true,
                            resetOnFail = true)

                        requireOrUnfinished(tag != null) { "Cannot find end of close tag `${stack.lastOrNull()?.name}`" }

                        requireOrUnfinished(tag!!.trim() == expectedName) {"Unexpected close tag $tag, expected $expectedName"}

                    }
                    else {

                        requireOrUnfinished(
                            reader.goForwardTo(
                                ">",
                                matchPosition = MatchPosition.AFTER,
                                resetOnFail = true
                            )
                        ) { "Cannot find end of close tag `${stack.lastOrNull()?.name}`" }
                    }
                    val finished = stack.removeLast()

                    val textValue = currentText?.ifBlank { null }

                    val completedEntry = if (textValue != null) {
                        XmlEntry(finished.name, textValue, finished.attributes)
                    } else {
                        XmlEntry(finished.name, finished.children, finished.attributes)
                    }

                    if (stack.isEmpty()) {
                        root = completedEntry
                        return root
                    } else {
                        val parent = stack.removeLast()
                        val updatedChildren = parent.children.toMutableList() + completedEntry
                        stack.addLast(XmlEntry(parent.name, updatedChildren, parent.attributes))
                    }
                    currentText = null
                }
                // open tag
                else {
                    reader.goBack()
                    reader.skipSpaces()
                    val tag = reader.readTo(' ', '>', '/', matchPosition = MatchPosition.BEFORE)
                        ?: throw UnfinishedObjectException("No Tag name found!")
                    val attributes: MutableMap<String, String> = mutableMapOf()

                    // attributes loop
                    while (true) {
                        reader.skipSpaces()
                        next = reader.peekNext()
                        if (next == '>' || next == '/') {
                            break
                        }
                        key = reader.readTo('=', matchPosition = MatchPosition.BEFORE)!!.trim()
                        reader.goForward()
                        reader.skipSpaces()
                        delimiter = reader.readChar() ?: throw UnfinishedObjectException("Error by reading value of attr $key")
                        value = reader.readTo(delimiter, matchPosition = MatchPosition.BEFORE)
                            ?: throw UnfinishedObjectException("Error by reading value of attr $key")

                        reader.goForward()
                        attributes[key] = value
                    }



                    // Push new entry
                    val entry = XmlEntry(
                        name = tag,
                        value = null,
                        children = mutableListOf(),
                        attributes = attributes
                    )

                    if(reader.peekNext() == '/'){
                        reader.goForward(2)

                        if (stack.isEmpty()) {
                            root = entry
                            return root
                        } else {
                            val parent = stack.removeLast()
                            val updatedChildren = parent.children.toMutableList() + entry
                            stack.addLast(XmlEntry(parent.name, updatedChildren, parent.attributes))
                        }

                    }
                    else {
                        stack.addLast(entry)
                    }
                }
            }
            else{
                reader.goForward()
                currentText = reader.readTo('<', matchPosition = MatchPosition.BEFORE)!!
            }
        }

    }

    /**
     * Reads XML from [XMLStreamReader] and returns the root XmlEntry.
     */
    private fun readXmlEntry(reader: XMLStreamReader, historyReader: HistoryReader): XmlEntry {
        val stack = ArrayDeque<XmlEntry>()
        var currentText = StringBuilder()
        var root: XmlEntry? = null

        while (reader.hasNext()) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> {
                    // Create attributes map
                    val attributes = (0 until reader.attributeCount).associate {
                        reader.getAttributeLocalName(it) to reader.getAttributeValue(it)
                    }

                    // Push new entry
                    val entry = XmlEntry(
                        name = reader.localName,
                        value = null,
                        children = mutableListOf(),
                        attributes = attributes
                    )
                    stack.addLast(entry)
                    currentText = StringBuilder()
                }

                XMLStreamConstants.CHARACTERS -> {
                    val text = reader.text.trim()
                    if (text.isNotEmpty()) {
                        currentText.append(text)
                    }
                }

                XMLStreamConstants.END_ELEMENT -> {
                    val finished = stack.removeLast()
                    val textValue = currentText.toString().ifBlank { null }

                    val completedEntry = if (textValue != null) {
                        XmlEntry(finished.name, textValue, finished.attributes)
                    } else {
                        XmlEntry(finished.name, (finished.children), finished.attributes)
                    }

                    if (stack.isEmpty()) {
                        root = completedEntry
                        return root
                    } else {
                        val parent = stack.removeLast()
                        val updatedChildren = parent.children.toMutableList() + completedEntry
                        stack.addLast(XmlEntry(parent.name, updatedChildren, parent.attributes))
                    }
                    currentText = StringBuilder()
                }
            }
        }

         throw UnfinishedObjectException("No root element found!")
    }


    private fun readNext(reader: HistoryReader, context: PipelineExecutionContext): XmlEntry{
        if(reader.peekNext() != '<'){
            requireOrUnfinished(reader.goForwardTo('<', matchPosition = MatchPosition.BEFORE, readLimit = IHistoryReader.ReadLimit.END_OF_BUFFER)) {"Cannot find start of xml!"}
        }

        val version = tryToReadHeaderAndReturnVersion(reader, context) ?: "1.0"
        return readXml(reader, context, version)
    }


    override fun deserializeNextRecord(
        reader: HistoryReader,
        context: PipelineExecutionContext
    ): XmlEntry? {
        requireOrUnfinished(reader.goForwardTo('<', '\n',  readLimit = IHistoryReader.ReadLimit.END_OF_BUFFER)) {"cannot find start of xml"}
        requireOrUnfinished(reader.peekNext() == '<') {"cannot find start of xml"}
        val result =  readNext(reader, context)
        return result
    }
}