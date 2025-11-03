package org.vib.parser.xml.model.builder

import org.vib.parser.xml.model.XmlEntry
import org.vib.toolbox.builders.Builder

class XmlEntryBuilder: Builder<XmlEntry> {

    var name: String? = null
    var value: String? = null
    var children: MutableList<XmlEntry> = mutableListOf()
    var attributes: MutableMap<String, String> = mutableMapOf()

    fun reset(){
        name = null
        value = null
        children.clear()
        attributes.clear()
    }

    override fun build(): XmlEntry {
        return XmlEntry(name!!, value, children.toList(), attributes.toMap())
    }
}