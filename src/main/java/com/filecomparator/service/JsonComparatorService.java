package com.filecomparator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

@Service
@RequiredArgsConstructor
public class JsonComparatorService implements FileComparator {

    private final ObjectMapper objectMapper;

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

        if (node == null || node.isNull()) return node;

        if (node.isArray()) {
            return normalizeArray((ArrayNode) node);
        }

        if (node.isObject()) {
            return normalizeObject(node);
        }

        return node;
    }

    private ArrayNode normalizeArray(ArrayNode array) {

        List<JsonNode> items = new ArrayList<>();
        array.forEach(item -> items.add(normalize(item)));

        if (items.size() > 1 && items.stream().allMatch(JsonNode::isObject)) {
            items.sort(this::compareJsonObjects);
        }

        ArrayNode result = objectMapper.createArrayNode();
        items.forEach(result::add);

        return result;
    }

    private JsonNode normalizeObject(JsonNode node) {

        var obj = objectMapper.createObjectNode();

        for (Map.Entry<String, JsonNode> entry : node.properties()) {
            obj.set(entry.getKey(), normalize(entry.getValue()));
        }

        return obj;
    }

    // ================= SORTING =================

    private int compareJsonObjects(JsonNode a, JsonNode b) {

        // Prefer ID
        String id1 = a.has("id") ? a.get("id").asText() : null;
        String id2 = b.has("id") ? b.get("id").asText() : null;

        if (id1 != null && id2 != null) {
            return id1.compareTo(id2);
        }

        // Fallback → canonical string compare
        return a.toString().compareTo(b.toString());
    }

    // ================= COMPARISON =================

    private void compare(String path, JsonNode n1, JsonNode n2, List<String> diffs) {

        if (n1 == null || n1.isMissingNode()) {
            diffs.add(path + ": Missing in first file");
            return;
        }

        if (n2 == null || n2.isMissingNode()) {
            diffs.add(path + ": Missing in second file");
            return;
        }

        if (n1.getNodeType() != n2.getNodeType()) {
            diffs.add(path + ": Type mismatch " + n1.getNodeType() + " vs " + n2.getNodeType());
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

        if (!Objects.equals(n1.asText(), n2.asText())) {
            diffs.add(path + ": [" + n1.asText() + "] vs [" + n2.asText() + "]");
        }
    }

    private void compareObjects(String path, JsonNode o1, JsonNode o2, List<String> diffs) {

        Set<String> fields = new HashSet<>();
        o1.fieldNames().forEachRemaining(fields::add);
        o2.fieldNames().forEachRemaining(fields::add);

        for (String f : fields) {

            String p = path + "." + f;

            if (!o1.has(f)) {
                diffs.add(p + ": Missing in first file");
            } else if (!o2.has(f)) {
                diffs.add(p + ": Missing in second file");
            } else {
                compare(p, o1.get(f), o2.get(f), diffs);
            }
        }
    }

    private void compareArrays(String path, JsonNode a1, JsonNode a2, List<String> diffs) {

        if (a1.size() != a2.size()) {
            diffs.add(path + ": Size differs " + a1.size() + " vs " + a2.size());
        }

        int min = Math.min(a1.size(), a2.size());

        for (int i = 0; i < min; i++) {
            compare(path + "[" + i + "]", a1.get(i), a2.get(i), diffs);
        }

        for (int i = min; i < a1.size(); i++) {
            diffs.add(path + "[" + i + "]: Extra in first file");
        }

        for (int i = min; i < a2.size(); i++) {
            diffs.add(path + "[" + i + "]: Extra in second file");
        }
    }
}
