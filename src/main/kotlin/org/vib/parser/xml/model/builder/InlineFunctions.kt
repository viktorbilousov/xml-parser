package org.vib.parser.xml.model.builder

import org.vib.parser.xml.model.XmlEntry


fun xml(name: String, sectionBuilder: XmlSectionBuilder.() -> Unit): XmlEntry {
    return XmlSectionBuilder(name).apply(sectionBuilder).build()
}
fun xmlParameter(name: String, builder: XmlParameterBuilder.() -> Unit): XmlEntry {
    return XmlParameterBuilder(name).apply(builder).build()
}

fun xmlParameter(name: String, value: String, builder: XmlParameterBuilder.() -> Unit): XmlEntry {
    return XmlParameterBuilder(name, value).apply(builder).build()
}

private fun toMapRec(entry: XmlEntry, map: MutableMap<String, Any>){
    if(entry.isSection){
        val subMap = mutableMapOf<String, Any>()
        for (xmlEntry in entry.children) {
            toMapRec(xmlEntry, subMap)
        }
        map[entry.name] = subMap
    }
    else{
        map[entry.name] = entry.value ?: ""
    }
}

fun XmlEntry.toMap(): Map<String, Any>{
    val map = mutableMapOf<String, Any>()
    toMapRec(this, map)
    return map
}