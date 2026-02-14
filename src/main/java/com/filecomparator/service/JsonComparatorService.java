package com.filecomparator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;

@Service
@RequiredArgsConstructor
public class JsonComparatorService implements FileComparator {

    private final ObjectMapper objectMapper;
    private static final double SIMILARITY_THRESHOLD = 0.25;

    // ================= PUBLIC API =================

    public boolean areEqual(Path file1, Path file2) throws IOException {
        JsonNode t1 = normalize(objectMapper.readTree(file1.toFile()));
        JsonNode t2 = normalize(objectMapper.readTree(file2.toFile()));
        return Objects.equals(t1, t2);
    }

    public List<String> findDifferences(Path file1, Path file2) throws IOException {

        JsonNode t1 = normalize(objectMapper.readTree(file1.toFile()));
        JsonNode t2 = normalize(objectMapper.readTree(file2.toFile()));

        List<String> diffs = new ArrayList<>();
        compare("root", t1, t2, diffs);

        return diffs;
    }

    // ================= NORMALIZATION =================

    private JsonNode normalize(JsonNode node) {

        if (node == null || node.isNull() || node.isMissingNode()) return node;

        if (node.isArray()) return normalizeArray((ArrayNode) node);
        if (node.isObject()) return normalizeObject(node);
        if (node.isNumber()) return normalizeNumber(node);

        return node;
    }

    private ArrayNode normalizeArray(ArrayNode array) {

        ArrayNode result = objectMapper.createArrayNode();

        for (JsonNode item : array) {
            result.add(normalize(item));
        }

        return result;
    }

    private JsonNode normalizeObject(JsonNode node) {

        List<String> keys = new ArrayList<>();
        node.fieldNames().forEachRemaining(keys::add);
        Collections.sort(keys);

        ObjectNode obj = objectMapper.createObjectNode();

        for (String key : keys) {
            obj.set(key, normalize(node.get(key)));
        }

        return obj;
    }

    private JsonNode normalizeNumber(JsonNode node) {

        try {
            BigDecimal decimal = new BigDecimal(node.asText());
            return objectMapper.getNodeFactory()
                    .numberNode(decimal.stripTrailingZeros());
        } catch (Exception e) {
            return node;
        }
    }

    // ================= MAIN COMPARISON =================

    private void compare(String path, JsonNode n1, JsonNode n2, List<String> diffs) {

        if (n1 == null && n2 == null) return;

        if (n1 == null || n1.isMissingNode()) {
            diffs.add(path + ": Missing in first file");
            return;
        }

        if (n2 == null || n2.isMissingNode()) {
            diffs.add(path + ": Missing in second file");
            return;
        }

        if (n1.isNull() && n2.isNull()) return;

        if (n1.isNull() || n2.isNull()) {
            diffs.add(path + ": null mismatch");
            return;
        }

        if (n1.getNodeType() != n2.getNodeType()) {
            diffs.add(path + ": Type mismatch - " + n1.getNodeType() + " vs " + n2.getNodeType());
            return;
        }

        if (n1.isObject()) {
            compareObjects(path, n1, n2, diffs);
            return;
        }

        if (n1.isArray()) {
            compareArrays(path, n1, n2, diffs);
            return;
        }

        if (!compareScalarValues(n1, n2)) {
            diffs.add(path + ": [" + formatValue(n1) + "] vs [" + formatValue(n2) + "]");
        }
    }

    // ================= OBJECT COMPARISON =================

    private void compareObjects(String path, JsonNode o1, JsonNode o2, List<String> diffs) {

        Set<String> fields = new HashSet<>();
        o1.fieldNames().forEachRemaining(fields::add);
        o2.fieldNames().forEachRemaining(fields::add);

        for (String field : fields) {

            String p = path + "." + field;

            if (!o1.has(field)) {
                diffs.add(p + ": Missing in first file");
            } else if (!o2.has(field)) {
                diffs.add(p + ": Missing in second file");
            } else {
                compare(p, o1.get(field), o2.get(field), diffs);
            }
        }
    }

    // ================= ARRAY COMPARISON =================

    private void compareArrays(String path, JsonNode a1, JsonNode a2, List<String> diffs) {

        List<ArrayElement> list1 = buildArrayList(a1);
        List<ArrayElement> list2 = buildArrayList(a2);

        List<ArrayElement> remaining1 = new ArrayList<>();
        List<ArrayElement> remaining2 = new ArrayList<>(list2);

        // Remove exact matches
        for (ArrayElement e1 : list1) {

            boolean found = false;

            for (int j = 0; j < remaining2.size(); j++) {
                if (Objects.equals(e1.node, remaining2.get(j).node)) {
                    remaining2.remove(j);
                    found = true;
                    break;
                }
            }

            if (!found) remaining1.add(e1);
        }

        // Detect missing / modified
        List<ArrayElement> missing1 = new ArrayList<>();
        List<ArrayElement> modified1 = new ArrayList<>();
        detectMissingModified(missing1, modified1, remaining1, remaining2);

        List<ArrayElement> missing2 = new ArrayList<>();
        List<ArrayElement> modified2 = new ArrayList<>();
        detectMissingModified(missing2, modified2, remaining2, remaining1);

        if (a1.size() != a2.size()) {
            diffs.add(path + ": Array size differs (" + a1.size() + " vs " + a2.size() + ")");
        }

        missing1.forEach(e ->
                diffs.add(path + "[" + e.originalIndex + "] only in first file -> " + formatValue(e.node))
        );

        missing2.forEach(e ->
                diffs.add(path + "[" + e.originalIndex + "] only in second file -> " + formatValue(e.node))
        );

        matchAndCompareModified(path, modified1, modified2, diffs);
    }

    private void detectMissingModified(List<ArrayElement> missing1, List<ArrayElement> modified1, List<ArrayElement> remaining1, List<ArrayElement> remaining2) {
        for (ArrayElement e1 : remaining1) {
            if (isMissingElement(e1.node, remaining2)) missing1.add(e1);
            else modified1.add(e1);
        }
    }

    // ================= SMART MATCHING =================

    private void matchAndCompareModified(
            String path,
            List<ArrayElement> m1,
            List<ArrayElement> m2,
            List<String> diffs) {

        List<ArrayElement> list1 = new ArrayList<>(m1);
        List<ArrayElement> list2 = new ArrayList<>(m2);

        while (!list1.isEmpty() && !list2.isEmpty()) {

            double bestScore = -1;
            int bestI = -1;
            int bestJ = -1;

            for (int i = 0; i < list1.size(); i++) {
                for (int j = 0; j < list2.size(); j++) {

                    double score = calculateSimilarity(
                            list1.get(i).node,
                            list2.get(j).node
                    );

                    if (score > bestScore) {
                        bestScore = score;
                        bestI = i;
                        bestJ = j;
                    }
                }
            }

            ArrayElement e1 = list1.remove(bestI);
            ArrayElement e2 = list2.remove(bestJ);

            compare(path + "[" + e1.originalIndex + "→" + e2.originalIndex + "]",
                    e1.node, e2.node, diffs);
        }

        list1.forEach(e ->
                diffs.add(path + "[" + e.originalIndex + "] only in first file -> " + formatValue(e.node))
        );

        list2.forEach(e ->
                diffs.add(path + "[" + e.originalIndex + "] only in second file -> " + formatValue(e.node))
        );
    }

    // ================= SIMILARITY =================

    private boolean isMissingElement(JsonNode node, List<ArrayElement> others) {

        if (others.isEmpty()) return true;

        for (ArrayElement other : others) {
            if (calculateSimilarity(node, other.node) > SIMILARITY_THRESHOLD)
                return false;
        }

        return true;
    }

    private double calculateSimilarity(JsonNode n1, JsonNode n2) {

        if (Objects.equals(n1, n2)) return 1.0;
        if (n1.getNodeType() != n2.getNodeType()) return 0.0;

        if (n1.isObject()) return calculateObjectSimilarity(n1, n2);
        if (n1.isArray()) return calculateArraySimilarity(n1, n2);

        return 0.0;
    }

    private double calculateObjectSimilarity(JsonNode o1, JsonNode o2) {

        Set<String> fields = new HashSet<>();
        o1.fieldNames().forEachRemaining(fields::add);
        o2.fieldNames().forEachRemaining(fields::add);

        if (fields.isEmpty()) return 1.0;

        int match = 0;

        for (String f : fields) {
            if (o1.has(f) && o2.has(f) && Objects.equals(o1.get(f), o2.get(f))) {
                match++;
            }
        }

        return (double) match / fields.size();
    }

    private double calculateArraySimilarity(JsonNode a1, JsonNode a2) {

        int min = Math.min(a1.size(), a2.size());
        int max = Math.max(a1.size(), a2.size());

        if (max == 0) return 1.0;

        int match = 0;

        for (int i = 0; i < min; i++) {
            if (Objects.equals(a1.get(i), a2.get(i))) match++;
        }

        return (double) match / max;
    }

    // ================= HELPERS =================

    private List<ArrayElement> buildArrayList(JsonNode array) {

        List<ArrayElement> list = new ArrayList<>();

        for (int i = 0; i < array.size(); i++) {
            list.add(new ArrayElement(i, array.get(i)));
        }

        return list;
    }

    private static class ArrayElement {

        final int originalIndex;
        final JsonNode node;

        ArrayElement(int index, JsonNode node) {
            this.originalIndex = index;
            this.node = node;
        }
    }

    private boolean compareScalarValues(JsonNode n1, JsonNode n2) {
        if (n1.isNumber() && n2.isNumber()) {
            try {
                BigDecimal d1 = new BigDecimal(n1.asText()).stripTrailingZeros();
                BigDecimal d2 = new BigDecimal(n2.asText()).stripTrailingZeros();
                return d1.compareTo(d2) == 0;
            } catch (NumberFormatException e) {
                return Objects.equals(n1.asText(), n2.asText());
            }
        }
        return Objects.equals(n1.asText(), n2.asText());
    }

    private String formatValue(JsonNode node) {

        if (node == null || node.isNull()) return "null";
        return node.toString();
    }
}
