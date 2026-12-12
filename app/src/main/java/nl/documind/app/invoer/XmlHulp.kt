package nl.documind.app.invoer

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import java.io.IOException
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

// shortcut: het hele XML-bestand gaat in het geheugen; goed tot een paar duizend pagina's, daarboven stap voor stap lezen (XmlPullParser)
internal fun xml(bytes: ByteArray): Element {
    // Eigen entiteiten komen in documenten niet voor, wel in aanvallen ("billion laughs")
    if ("<!ENTITY" in String(bytes, Charsets.ISO_8859_1)) throw IOException("onveilige XML")
    val maker = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
    maker.setEntityResolver { _, _ -> InputSource(StringReader("")) } // nooit iets van buiten het bestand halen
    return try {
        maker.parse(bytes.inputStream()).documentElement
    } catch (e: SAXException) {
        throw IOException(e)
    }
}

internal val Node.naam: String get() = localName ?: nodeName.substringAfter(':')

internal val Element.kinderen: Sequence<Element> get() = generateSequence(firstChild) { it.nextSibling }.filterIsInstance<Element>()

internal fun Element.kind(naam: String): Element? = kinderen.firstOrNull { it.naam == naam }

/** Attribuut op naam, met welk voorvoegsel dan ook ("w:val", "r:embed"). */
internal fun Element.attr(naam: String): String? {
    for (i in 0 until attributes.length) attributes.item(i).let { if (it.naam == naam) return it.nodeValue }
    return null
}

/** Alle elementen met deze naam, hoe diep ook. */
internal fun Element.alle(naam: String): List<Element> =
    getElementsByTagNameNS("*", naam).let { l -> List(l.length) { l.item(it) as Element } }
