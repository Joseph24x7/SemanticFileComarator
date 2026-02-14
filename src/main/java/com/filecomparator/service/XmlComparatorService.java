package com.filecomparator.service;

import org.springframework.stereotype.Service;
import org.w3c.dom.*;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Path;
import java.util.*;

@Service
public class XmlComparatorService implements FileComparator {

    // ⭐ ADD SIMILARITY THRESHOLD
    private static final int SIMILARITY_THRESHOLD = 5; // Lower = more similar

    /* ============================================================
       INTERFACE METHODS
       ============================================================ */

    @Override
    public boolean areEqual(Path file1, Path file2) throws Exception {

        Document d1 = parseXml(file1);
        Document d2 = parseXml(file2);

        normalize(d1.getDocumentElement());
        normalize(d2.getDocumentElement());

        return compareNodes(d1.getDocumentElement(), d2.getDocumentElement());
    }

    @Override
    public List<String> findDifferences(Path file1, Path file2) throws Exception {

        Document d1 = parseXml(file1);
        Document d2 = parseXml(file2);

        normalize(d1.getDocumentElement());
        normalize(d2.getDocumentElement());

        List<String> diffs = new ArrayList<>();

        compareNodesDetailed(
                d1.getDocumentElement(),
                d2.getDocumentElement(),
                "root",
                diffs
        );

        return diffs;
    }

    /* ============================================================
       XML PARSER
       ============================================================ */

    private Document parseXml(Path file) throws Exception {

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setIgnoringComments(true);
        factory.setNamespaceAware(true);

        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(file.toFile());
    }

    private void normalize(Node node) {
        node.normalize();
    }

    /* ============================================================
       BASIC EQUALITY CHECK
       ============================================================ */

    private boolean compareNodes(Node n1, Node n2) {

        if (!n1.getNodeName().equals(n2.getNodeName()))
            return false;

        if (!compareAttributes(n1, n2))
            return false;

        if (!Objects.equals(text(n1), text(n2)))
            return false;

        List<Element> c1 = children(n1);
        List<Element> c2 = children(n2);

        if (c1.size() != c2.size())
            return false;

        boolean[] matched = new boolean[c2.size()];

        for (Element e1 : c1) {

            boolean found = false;

            for (int i = 0; i < c2.size(); i++) {

                if (!matched[i] && compareNodes(e1, c2.get(i))) {
                    matched[i] = true;
                    found = true;
                    break;
                }
            }

            if (!found) return false;
        }

        return true;
    }

    /* ============================================================
       DETAILED COMPARISON
       ============================================================ */

    private void compareNodesDetailed(
            Node n1,
            Node n2,
            String path,
            List<String> diffs
    ) {

        if (!n1.getNodeName().equals(n2.getNodeName())) {
            diffs.add(path + ": Node name differs "
                    + n1.getNodeName() + " vs " + n2.getNodeName());
            return;
        }

        compareAttributesDetailed(path, n1, n2, diffs);

        String t1 = text(n1);
        String t2 = text(n2);

        if (!Objects.equals(t1, t2) && (!t1.isEmpty() || !t2.isEmpty())) {
            diffs.add(path + ": Text differs [" + t1 + "] vs [" + t2 + "]");
        }

        greedyMatch(children(n1), children(n2), path, diffs);
    }

    /* ============================================================
       GREEDY MATCHING FIX
       ============================================================ */

    private void greedyMatch(
            List<Element> list1,
            List<Element> list2,
            String path,
            List<String> diffs
    ) {

        // ⭐ REPORT SIZE DIFFERENCE FIRST
        if (list1.size() != list2.size()) {
            diffs.add(path + ": Child element count differs ("
                    + list1.size() + " vs " + list2.size() + ")");
        }

        boolean[] matched2 = new boolean[list2.size()];

        for (int i = 0; i < list1.size(); i++) {

            Element e1 = list1.get(i);

            int bestIndex = -1;
            int bestScore = Integer.MAX_VALUE;

            for (int j = 0; j < list2.size(); j++) {

                if (matched2[j]) continue;

                int score = similarityScore(e1, list2.get(j));

                if (score < bestScore) {
                    bestScore = score;
                    bestIndex = j;
                }
            }

            // ⭐ FIX: Check similarity threshold
            if (bestIndex == -1 || bestScore > SIMILARITY_THRESHOLD) {
                diffs.add(path + "[" + i + "] only in first file -> "
                        + e1.getNodeName());
            } else {

                matched2[bestIndex] = true;

                // ⭐ Only compare if similar enough
                compareNodesDetailed(
                        e1,
                        list2.get(bestIndex),
                        path + "[" + i + "→" + bestIndex + "]",
                        diffs
                );
            }
        }

        // ⭐ Report unmatched from list2
        for (int j = 0; j < list2.size(); j++) {
            if (!matched2[j]) {
                diffs.add(path + "[" + j + "] only in second file -> "
                        + list2.get(j).getNodeName());
            }
        }
    }

    /* ============================================================
       SIMILARITY LOGIC
       ============================================================ */

    private int similarityScore(Element e1, Element e2) {

        int score = 0;

        if (!e1.getNodeName().equals(e2.getNodeName()))
            return 1000;

        score += attributeDifference(e1, e2) * 10; // ⭐ Increased from 2 to 10

        if (!Objects.equals(text(e1), text(e2)))
            score += 5;

        score += Math.abs(children(e1).size() - children(e2).size());

        return score;
    }

    private int attributeDifference(Node n1, Node n2) {

        NamedNodeMap a1 = n1.getAttributes();
        NamedNodeMap a2 = n2.getAttributes();

        int diff = Math.abs(
                (a1 == null ? 0 : a1.getLength())
                        - (a2 == null ? 0 : a2.getLength())
        );

        if (a1 != null && a2 != null) {

            for (int i = 0; i < a1.getLength(); i++) {

                Node attr = a1.item(i);
                Node other = a2.getNamedItem(attr.getNodeName());

                if (other == null ||
                        !Objects.equals(attr.getNodeValue(), other.getNodeValue())) {
                    diff++;
                }
            }
        }

        return diff;
    }

    /* ============================================================
       ATTRIBUTE COMPARISON
       ============================================================ */

    private boolean compareAttributes(Node n1, Node n2) {

        NamedNodeMap a1 = n1.getAttributes();
        NamedNodeMap a2 = n2.getAttributes();

        if (a1 == null && a2 == null) return true;
        if (a1 == null || a2 == null) return false;
        if (a1.getLength() != a2.getLength()) return false;

        for (int i = 0; i < a1.getLength(); i++) {

            Node attr = a1.item(i);
            Node other = a2.getNamedItem(attr.getNodeName());

            if (other == null) return false;

            if (!Objects.equals(attr.getNodeValue(), other.getNodeValue()))
                return false;
        }

        return true;
    }

    private void compareAttributesDetailed(
            String path,
            Node n1,
            Node n2,
            List<String> diffs
    ) {

        NamedNodeMap a1 = n1.getAttributes();
        NamedNodeMap a2 = n2.getAttributes();

        Set<String> names = new HashSet<>();

        if (a1 != null)
            for (int i = 0; i < a1.getLength(); i++)
                names.add(a1.item(i).getNodeName());

        if (a2 != null)
            for (int i = 0; i < a2.getLength(); i++)
                names.add(a2.item(i).getNodeName());

        for (String name : names) {

            String v1 = a1 != null && a1.getNamedItem(name) != null
                    ? a1.getNamedItem(name).getNodeValue()
                    : null;

            String v2 = a2 != null && a2.getNamedItem(name) != null
                    ? a2.getNamedItem(name).getNodeValue()
                    : null;

            if (!Objects.equals(v1, v2)) {
                diffs.add(path + "@" + name + ": [" + v1 + "] vs [" + v2 + "]");
            }
        }
    }

    /* ============================================================
       HELPERS
       ============================================================ */

    private List<Element> children(Node node) {

        List<Element> list = new ArrayList<>();

        NodeList nl = node.getChildNodes();

        for (int i = 0; i < nl.getLength(); i++) {
            if (nl.item(i).getNodeType() == Node.ELEMENT_NODE) {
                list.add((Element) nl.item(i));
            }
        }

        return list;
    }

    private String text(Node node) {

        NodeList nl = node.getChildNodes();

        for (int i = 0; i < nl.getLength(); i++) {

            if (nl.item(i).getNodeType() == Node.TEXT_NODE) {
                return nl.item(i).getTextContent().trim();
            }
        }

        return "";
    }
}