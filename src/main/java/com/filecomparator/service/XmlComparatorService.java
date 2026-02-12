package com.filecomparator.service;

import org.springframework.stereotype.Service;
import org.w3c.dom.*;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class XmlComparatorService implements FileComparator {

    public boolean areEqual(Path file1, Path file2) throws Exception {
        Document[] docs = parseAndNormalizeXmlDocuments(file1, file2);
        return compareNodes(docs[0].getDocumentElement(), docs[1].getDocumentElement());
    }

    public List<String> findDifferences(Path file1, Path file2) throws Exception {
        Document[] docs = parseAndNormalizeXmlDocuments(file1, file2);

        List<String> diffs = new ArrayList<>();
        compareNodesDetailed("root", docs[0].getDocumentElement(), docs[1].getDocumentElement(), diffs);
        return diffs;
    }

    // ================= PARSING =================

    private Document[] parseAndNormalizeXmlDocuments(Path f1, Path f2) throws Exception {
        Document d1 = parseXml(f1);
        Document d2 = parseXml(f2);

        normalizeElementOrder(d1.getDocumentElement());
        normalizeElementOrder(d2.getDocumentElement());

        return new Document[]{d1, d2};
    }

    private Document parseXml(Path file) throws Exception {

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setIgnoringComments(true);

        // 🔐 Prevent XXE attacks
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(file.toFile());
        doc.normalizeDocument();

        return doc;
    }

    // ================= NORMALIZATION =================

    private void normalizeElementOrder(Element element) {

        List<Element> children = getChildElements(element);

        Map<String, List<Element>> grouped =
                children.stream().collect(Collectors.groupingBy(Node::getNodeName, LinkedHashMap::new, Collectors.toList()));

        grouped.values().forEach(this::sortNodeGroup);

        // Rebuild order
        children.forEach(element::removeChild);
        grouped.values().forEach(list -> list.forEach(element::appendChild));

        children.forEach(this::normalizeElementOrder);
    }

    private void sortNodeGroup(List<Element> nodes) {

        if (nodes.size() <= 1) return;

        nodes.sort(Comparator
                .comparing((Element e) -> e.getAttribute("id"), Comparator.nullsLast(String::compareTo))
                .thenComparing(this::getTextContent));
    }

    // ================= COMPARISON =================

    private boolean compareNodes(Node n1, Node n2) {

        if (!basicNodeValidation(n1, n2)) return false;

        if (!compareAttributes(n1, n2)) return false;

        if (!Objects.equals(getTextContent(n1), getTextContent(n2))) return false;

        List<Element> c1 = getChildElements(n1);
        List<Element> c2 = getChildElements(n2);

        if (c1.size() != c2.size()) return false;

        for (int i = 0; i < c1.size(); i++) {
            if (!compareNodes(c1.get(i), c2.get(i))) return false;
        }

        return true;
    }

    private void compareNodesDetailed(String path, Node n1, Node n2, List<String> diffs) {

        if (!basicNodeValidationDetailed(path, n1, n2, diffs)) return;

        compareAttributesDetailed(path, n1, n2, diffs);

        String t1 = getTextContent(n1);
        String t2 = getTextContent(n2);

        if (!Objects.equals(t1, t2) && (!t1.isEmpty() || !t2.isEmpty())) {
            diffs.add(path + ": Text differs [" + t1 + "] vs [" + t2 + "]");
        }

        List<Element> c1 = getChildElements(n1);
        List<Element> c2 = getChildElements(n2);

        if (c1.size() != c2.size()) {
            diffs.add(path + ": Child count differs " + c1.size() + " vs " + c2.size());
        }

        for (int i = 0; i < Math.min(c1.size(), c2.size()); i++) {
            compareNodesDetailed(path + "/" + c1.get(i).getNodeName() + "[" + (i + 1) + "]",
                    c1.get(i), c2.get(i), diffs);
        }
    }

    // ================= VALIDATION =================

    private boolean basicNodeValidation(Node n1, Node n2) {
        return n1 != null &&
                n2 != null &&
                n1.getNodeType() == n2.getNodeType() &&
                Objects.equals(n1.getNodeName(), n2.getNodeName());
    }

    private boolean basicNodeValidationDetailed(String path, Node n1, Node n2, List<String> diffs) {

        if (n1 == null) {
            diffs.add(path + ": Missing in first file");
            return false;
        }

        if (n2 == null) {
            diffs.add(path + ": Missing in second file");
            return false;
        }

        if (n1.getNodeType() != n2.getNodeType()) {
            diffs.add(path + ": Node type differs");
            return false;
        }

        if (!Objects.equals(n1.getNodeName(), n2.getNodeName())) {
            diffs.add(path + ": Node name differs");
            return false;
        }

        return true;
    }

    // ================= ATTRIBUTES =================

    private boolean compareAttributes(Node n1, Node n2) {

        Map<String, String> a1 = getAttributes(n1);
        Map<String, String> a2 = getAttributes(n2);

        return a1.equals(a2);
    }

    private void compareAttributesDetailed(String path, Node n1, Node n2, List<String> diffs) {

        Map<String, String> a1 = getAttributes(n1);
        Map<String, String> a2 = getAttributes(n2);

        Set<String> allKeys = new HashSet<>(a1.keySet());
        allKeys.addAll(a2.keySet());

        for (String key : allKeys) {
            if (!Objects.equals(a1.get(key), a2.get(key))) {
                diffs.add(path + "@" + key + ": " + a1.get(key) + " vs " + a2.get(key));
            }
        }
    }

    private Map<String, String> getAttributes(Node node) {

        NamedNodeMap map = node.getAttributes();
        if (map == null) return Collections.emptyMap();

        Map<String, String> result = new HashMap<>();
        for (int i = 0; i < map.getLength(); i++) {
            Node attr = map.item(i);
            result.put(attr.getNodeName(), attr.getNodeValue());
        }
        return result;
    }

    // ================= HELPERS =================

    private List<Element> getChildElements(Node node) {

        NodeList children = node.getChildNodes();
        List<Element> elements = new ArrayList<>();

        for (int i = 0; i < children.getLength(); i++) {
            if (children.item(i).getNodeType() == Node.ELEMENT_NODE) {
                elements.add((Element) children.item(i));
            }
        }

        return elements;
    }

    private String getTextContent(Node node) {

        NodeList children = node.getChildNodes();
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < children.getLength(); i++) {
            if (children.item(i).getNodeType() == Node.TEXT_NODE) {
                String val = children.item(i).getNodeValue();
                if (val != null) sb.append(val.trim());
            }
        }

        return sb.toString();
    }
}
