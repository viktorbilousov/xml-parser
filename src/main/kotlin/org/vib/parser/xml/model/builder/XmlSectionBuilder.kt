package org.vib.parser.xml.model.builder

import org.vib.parser.xml.model.XmlEntry
import org.vib.toolbox.builders.Builder
import org.vib.toolbox.builders.MapBuilder
import kotlin.collections.iterator


class XmlSectionBuilder internal constructor(var name: String,
                                             val attributes:  MutableMap<String, Any> = mutableMapOf(),
                                             private val headerAttributes: MutableMap<String, String>? = null,
): Builder<XmlEntry>{
        
        val children = mutableListOf<XmlEntry>()
        
        infix fun String.withSection(builder: XmlSectionBuilder.() -> Unit){
            section(this, builder)
        }
        
        infix fun String.withParameter(value: Any){
            parameter(this, value)
        }
        
        infix fun String.with(value: Any){
            val entry = from(this,value)
            children.add(entry)
        }
        
        fun from(pair: Pair<*,*>){
            val key = pair.first?.toString() ?: return
            val value = pair.second ?: ""
            from(key, value)
        }
        
        fun from(map: Map<*,*>){
            val els = fromMapRec(map)
            children.addAll(els)
        }

        fun from(list: List<Pair<String, *>>){
            val elements  = mutableListOf<XmlEntry>()
            for (any in list) {
                val el = from(any.first, any)
                elements.add(el)
            }
            children.addAll(elements)
        }
        
        protected fun from(key: String, any: Any) : XmlEntry{
            if(any is List<*>){
                return fromListRec(key, any)
            }
            else if(any is Array<*>){
                return fromListRec(key, any.toList())
            }
            else if(any is Map<*,*>){
                val els = fromMapRec(any)
                return XmlEntry(key, els)
            }
            else {
                val obj = any.toString()
                return XmlEntry(key, obj) 
            }
        }
        
        private fun fromListRec(key: String, list: List<*>, elementKey: String = "") : XmlEntry {
            return if (list.isEmpty()) {
                 XmlEntry(key, "")
            }
            else if (list.first() is Pair<*, *>) {
                val elements  = mutableListOf<XmlEntry>()
                for (any in list) {
                    any as Pair<*,*>
                    val el = from(any.first.toString(), any.second ?: "")
                    elements.add(el)
                }
                XmlEntry(key, elements)
                
            } else if (elementKey.isNotBlank()) {
                val elements  = mutableListOf<XmlEntry>()

                for (any in list) {
                    val el = from(elementKey, any ?: "")
                    elements.add(el)
                }
                XmlEntry(key, elements)
            }
            else{
                val str = list.joinToString(", ")
                  XmlEntry(key, str)
            }
        }

        private fun fromMapRec(map: Map<*,*>): List<XmlEntry>{
            val children: MutableList<XmlEntry> = mutableListOf()
            for (entry in map) {
                val key = entry.key?.toString() ?: continue
                val value = entry.value ?: ""
                val el = from(key, value)
                children.add(el)
            }
            return children
        }
        
        fun parameter(name: String, value: Any, attributres: Map<String, Any> = mapOf()){
            children.add(XmlEntry(name, value.toString(), attributres.toMutableMap().mapValues { it.value.toString() }))
        }

        fun parameter(name: String, value: Any, attrBuilder: MapBuilder<String, Any>.() -> Unit){
            val attr = MapBuilder<String, Any>().apply(attrBuilder).build()
            parameter(name, value, attr)
        }

        fun parameter(name: String, builder: XmlParameterBuilder.() -> Unit){
            val param = XmlParameterBuilder(name).apply(builder).build()
            children.add(param)
        }
        
        fun section(name: String, builder: XmlSectionBuilder.() -> Unit){
            val section = XmlSectionBuilder(name).apply(builder).build()
            children.add(section)
        }

        fun add(entry: XmlEntry){
            this.children.add(entry)
        }
        
        fun attributes(builder: MapBuilder<String, Any>.() -> Unit){
            val map = MapBuilder<String, Any>(attributes).apply(builder).build()
            attributes(map, true)
        }
        
        fun attributes(map: Map<String, Any>, overwrite: Boolean = false){
            if(overwrite) this.attributes.clear()
            this.attributes.putAll(map)
        }
        
        override fun build(): XmlEntry {
            require(name.isNotBlank()) {"Name is empty!"}
            return XmlEntry( name, children, attributes.mapValues{it.value.toString()}, headerAttributes)
        }
    }