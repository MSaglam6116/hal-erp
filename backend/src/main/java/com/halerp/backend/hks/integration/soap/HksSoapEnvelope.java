package com.halerp.backend.hks.integration.soap;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** SOAP 1.1 document/literal envelope shape pinned by the local WSDL snapshots. */
final class HksSoapEnvelope {
    static final String NAMESPACE = "http://schemas.xmlsoap.org/soap/envelope/";

    private HksSoapEnvelope() {}

    static Element payload(Element root) {
        if (!named(root, NAMESPACE, "Envelope")) throw new IllegalArgumentException("SOAP Envelope identity is invalid");
        Element body = null;
        for (Node node = root.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child && "Body".equals(child.getLocalName())) {
                if (body != null || !named(child, NAMESPACE, "Body")) {
                    throw new IllegalArgumentException("SOAP Body identity or cardinality is invalid");
                }
                body = child;
            }
        }
        if (body == null) throw new IllegalArgumentException("SOAP Body is missing");
        Element payload = null;
        for (Node node = body.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child) {
                if (payload != null) throw new IllegalArgumentException("SOAP Body must contain exactly one payload");
                payload = child;
            }
        }
        if (payload == null) throw new IllegalArgumentException("SOAP response payload is missing");
        return payload;
    }

    static boolean named(Element element, String namespace, String name) {
        return element != null && name.equals(element.getLocalName()) && namespace.equals(element.getNamespaceURI());
    }
}
