package org.vib.parser.xml.model.builder

import org.vib.parser.xml.model.XmlEntry
import org.vib.toolbox.builders.Builder
import org.vib.toolbox.builders.MapBuilder


class XmlParameterBuilder internal constructor(var name: String, var value : Any = "",  val attributes:  MutableMap<String, Any> = mutableMapOf()): Builder<XmlEntry> {
    override fun build(): XmlEntry {
        return XmlEntry(name, value.toString(), attributes.mapValues { it.value.toString() })
    }

    fun attributes(builder: MapBuilder<String, Any>.() -> Unit){
        val map = MapBuilder<String, Any>(attributes).apply(builder).build()
        attributes(map, true)
    }

    fun attributes(map: Map<String, Any>, overwrite: Boolean = false){
        if(overwrite) this.attributes.clear()
        this.attributes.putAll(map)
    }

}
