package net.kd2yfy.hamradiobanner.core

import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/** Parse XML from the internet safely (no DTDs or external entities). */
internal fun parseXml(bytes: ByteArray): Element {
    val f = DocumentBuilderFactory.newInstance()
    f.isNamespaceAware = true
    runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
    runCatching { f.setFeature("http://xml.org/sax/features/external-general-entities", false) }
    runCatching { f.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    f.isExpandEntityReferences = false
    return f.newDocumentBuilder().parse(bytes.inputStream()).documentElement
}

internal val Element.name: String get() = (localName ?: tagName).substringAfter(':').lowercase()

internal fun Element.children(): List<Element> =
    (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }

internal fun Element.all(): Sequence<Element> = sequence {
    yield(this@all)
    for (c in children()) yieldAll(c.all())
}

internal fun Element.childText(name: String): String? = children().firstOrNull { it.name == name }?.textContent?.trim()
