package org.vib.parser.xml.model

import org.vib.toolbox.newLine
import org.vib.toolbox.repeat

class XmlEntry (
    val name: String,
    val value: String?,
    val children: List<XmlEntry>,
    val attributes: Map<String, String>,
    val headerAttributes: Map<String, String>? = null
){
    val isSection = children.isNotEmpty() && value == null
    val isEmptyValue =  children.isEmpty() && value == null // <TAG attr=value />
    val hasHeader = headerAttributes != null

    constructor(name: String, value: String, attributes: Map<String, String>? = null, headerAttributes: Map<String, String>? = null): this(
        name, value, listOf(), attributes ?: mapOf(), headerAttributes
    )

    constructor( name: String, children: List<XmlEntry>, attributes: Map<String, String>? = null,  headerAttributes: Map<String, String>? = null): this(
        name, null, children, attributes ?: mapOf(), headerAttributes
    )


    init {
        if(value != null) {
            require(children.isEmpty()) { "Parameter $name cannot contains children!" }
        }
    }

    override fun toString(): String {
        val sb = StringBuilder()
        writeToStringBuilder(0, sb);
        return sb.toString()
    }

    private fun writeToStringBuilder(intend: Int, sb: StringBuilder){
        if(hasHeader){
            sb.repeat("\t", intend)
            sb.append("<?xml")
            for (entry in headerAttributes!!) {
                sb.append(" ").append(entry.key).append("=\"").append(entry.value).append("\"")
            }
            sb.append("?>\n")
        }
        sb.repeat("\t", intend)
        sb.append("<").append(name)

        for (entry in attributes) {
            sb.append(" ").append(entry.key).append("=").append("\"").append(entry.value).append("\"")
        }

        if(isEmptyValue){
            sb.append("/>")
            return
        }
        else {
            sb.append(">")
        }

        if(isSection){
            sb.newLine()
            for (entry in children) {
                entry.writeToStringBuilder(intend+1, sb)
                sb.newLine()
            }
            sb.repeat("\t", intend)

        }
        else{
            sb.append(value)
        }

        sb.append("</").append(name).append(">")

    }

    operator fun get(itemName: String) : XmlEntry? {
        for (entry in children) {
            if(entry.name == itemName) return entry
        }
        return null
    }

    fun getItem(vararg items: String) : XmlEntry? {
        var current = this
        var currentItem = items
        for (item in items) {
            for (entry in current.children) {
                if(entry.name == item){
                    current = entry
                    break
                }
            }
        }
        return current
    }


}