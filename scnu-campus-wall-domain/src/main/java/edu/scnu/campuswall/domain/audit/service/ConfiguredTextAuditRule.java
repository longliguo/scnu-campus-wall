package edu.scnu.campuswall.domain.audit.service;

import edu.scnu.campuswall.domain.audit.model.valobj.*;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Immutable after construction; phrase lookup avoids scanning the entire dictionary per post. */
public final class ConfiguredTextAuditRule implements ITextAuditRule {
    private static final java.util.regex.Pattern SEPARATORS = java.util.regex.Pattern.compile("[\\p{Z}\\p{P}\\p{Cf}\\s]+");
    private final Node root = new Node();
    private final List<AuditRuleVO> templates = new ArrayList<AuditRuleVO>();

    public ConfiguredTextAuditRule(List<AuditRuleVO> rules) {
        for (AuditRuleVO rule : rules) {
            if (rule.parts().isEmpty() || !List.of("REJECT", "REVIEW").contains(rule.action())) {
                throw new IllegalArgumentException("Invalid audit rule");
            }
            List<String> parts = rule.parts().stream().map((String part) -> {
                if (part == null || part.isBlank()) throw new IllegalArgumentException("Empty audit fragment");
                return Normalizer.normalize(part, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
            }).toList();
            if (parts.size() != 1) {
                templates.add(new AuditRuleVO(parts, rule.action(), rule.source()));
                continue;
            }
            Node node = root;
            for (char character : parts.get(0).toCharArray()) {
                node = node.children.computeIfAbsent(character, (Character key) -> new Node());
            }
            if (!"REJECT".equals(node.action)) { node.action = rule.action(); node.source = rule.source(); }
        }
    }

    @Override
    public AuditResultVO check(TextAuditContextVO context) {
        String reviewSource = null;
        String text = context.normalized();
        for (int start = 0; start < text.length(); start++) {
            Node node = root;
            for (int index = start; index < text.length(); index++) {
                node = node.children.get(text.charAt(index));
                if (node == null) break;
                if ("REJECT".equals(node.action)) return rejected(node.source);
                if ("REVIEW".equals(node.action)) reviewSource = node.source;
            }
        }
        String compact = SEPARATORS.matcher(text).replaceAll("");
        if (!compact.equals(text)) {
            for (int start = 0; start < compact.length(); start++) {
                Node node = root;
                for (int index = start; index < compact.length(); index++) {
                    node = node.children.get(compact.charAt(index));
                    if (node == null) break;
                    if ("REJECT".equals(node.action)) return rejected(node.source);
                }
            }
        }
        for (AuditRuleVO rule : templates) {
            if (rule.parts().stream().allMatch((String part) -> text.contains(part))) {
                if ("REJECT".equals(rule.action())) return rejected(rule.source());
                reviewSource = rule.source();
            }
        }
        return reviewSource != null ? new AuditResultVO(AuditDecisionEnumVO.REVIEW, "内容需要进一步审核", reviewSource) : AuditResultVO.next();
    }

    private static AuditResultVO rejected(String source) {
        return new AuditResultVO(AuditDecisionEnumVO.REJECTED, "包含禁止发布的内容", source);
    }

    private static final class Node {
        private final Map<Character, Node> children = new HashMap<Character, Node>();
        private String action;
        private String source;
    }
}
