package com.halerp.backend.hks.integration.soap;

import java.util.List;

public record HksSoapElement(String namespace, String name, String value,
                             boolean nil, List<HksSoapElement> children) {
    public HksSoapElement {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("SOAP element name is required");
        children = children == null ? List.of() : List.copyOf(children);
        if (nil && (value != null || !children.isEmpty())) throw new IllegalArgumentException("Nil element has no value");
        if (value != null && !children.isEmpty()) throw new IllegalArgumentException("SOAP element cannot have text and children");
    }
    public static HksSoapElement value(String namespace, String name, String value) {
        if (value == null) throw new IllegalArgumentException("Use nil() or omit an absent value");
        return new HksSoapElement(namespace, name, value, false, List.of());
    }
    public static HksSoapElement container(String namespace, String name, List<HksSoapElement> children) {
        return new HksSoapElement(namespace, name, null, false, children);
    }
    public static HksSoapElement nil(String namespace, String name) {
        return new HksSoapElement(namespace, name, null, true, List.of());
    }
    @Override public String toString() { return "HksSoapElement[name=" + name + ", value=REDACTED, children=" + children.size() + "]"; }
}
