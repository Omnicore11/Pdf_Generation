package com.example.PdfGeneration.adapter.api.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.Unmarshaller;
import org.docx4j.Docx4J;
import org.docx4j.XmlUtils;
import org.docx4j.convert.out.FOSettings;
import org.docx4j.jaxb.Context;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart;
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart;
import org.docx4j.openpackaging.parts.WordprocessingML.MainDocumentPart;
import org.docx4j.TraversalUtil;
import org.docx4j.wml.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.io.*;
import java.math.BigInteger;
import java.util.*;

@Component
public class PdfGenerator {

    private static final Logger log = LoggerFactory.getLogger(PdfGenerator.class);
    private final ObjectMapper objectMapper;
    private final Environment env;

    public PdfGenerator(ObjectMapper objectMapper, Environment env) {
        this.objectMapper = objectMapper;
        this.env = env;
    }

    public byte[] generate(String segmentName) {
        log.info(" [START] PDF generation for segment: {}", segmentName);
        long startTime = System.currentTimeMillis();

        try {
            //  Determine segment
            String segmentKey = (segmentName != null && segmentName.equalsIgnoreCase("Private"))
                    ? "Private" : "Retail";
            log.info("[STEP 1] Segment resolved → {}", segmentKey);

            //  Load JSON data
            String dataPath = "/JSON/" + segmentKey + ".json";
            InputStream jsonIs = getClass().getResourceAsStream(dataPath);
            if (jsonIs == null) {
                log.error("[ERROR] JSON not found: {}", dataPath);
                throw new IllegalStateException("Missing JSON file: " + dataPath);
            }
            JsonNode dataNode = objectMapper.readTree(jsonIs);
            log.info("[STEP 2] Loaded data JSON: {}", dataPath);

            //  Load transactions JSON
            InputStream txIs = getClass().getResourceAsStream("/JSON/Transactions.json");
            if (txIs == null) {
                log.error("[ERROR] Transactions.json not found");
                throw new IllegalStateException("Missing Transactions.json");
            }
            JsonNode txRoot = objectMapper.readTree(txIs);
            JsonNode transactionsArray = txRoot.path("transactions");
            log.info("[STEP 3] Loaded {} transactions", transactionsArray.size());

            // Build Product map
            Map<String, Object> productMap = new LinkedHashMap<>();
            if (dataNode.has("Product")) {
                log.info("[STEP 4] Using 'Product' root from JSON");
                productMap = objectMapper.convertValue(dataNode.get("Product"), LinkedHashMap.class);
            } else if (dataNode.has("product")) {
                log.info("[STEP 4] Using lowercase 'product' root from JSON");
                Map<String, Object> productJson = objectMapper.convertValue(dataNode.get("product"), LinkedHashMap.class);
                Map<String, Object> customer = new LinkedHashMap<>();
                customer.put("CIF", productJson.getOrDefault("CustomerNo", ""));
                productMap.put("Customer", customer);
                productMap.put("ProductNum", productJson.getOrDefault("AccountNo", ""));
                productMap.put("ProductCode", productJson.getOrDefault("AccountType", ""));
                productMap.put("IBAN", productJson.getOrDefault("IBAN", ""));
                productMap.put("ProductCCY", productJson.getOrDefault("Currency", ""));
                productMap.put("CashLimit", productJson.getOrDefault("CashLineLimit", ""));
                productMap.put("UtilizedLimit", productJson.getOrDefault("Utilization", ""));
                productMap.put("AccountName", "John Doe");
            } else {
                log.warn("[WARN] JSON missing 'Product' key!");
            }

            if (dataNode.has("footer")) {
                productMap.put("footer", objectMapper.convertValue(dataNode.get("footer"), LinkedHashMap.class));
                log.info("[STEP 4b] Added footer block with {} keys", dataNode.get("footer").size());
            }

            //  Load DOCX template
            String templatePath = segmentKey.equalsIgnoreCase("Private")
                    ? env.getProperty("statement.template.pdf.private")
                    : env.getProperty("statement.template.pdf.retail");

            if (templatePath == null)
                throw new IllegalStateException("Template path missing for segment: " + segmentKey);

            templatePath = templatePath.replace("classpath:", "");
            if (!templatePath.startsWith("/")) templatePath = "/" + templatePath;

            InputStream templateIs = getClass().getResourceAsStream(templatePath);
            if (templateIs == null)
                throw new IllegalStateException("Template not found: " + templatePath);
            log.info("[STEP 5] Loaded DOCX template → {}", templatePath);

            WordprocessingMLPackage pkg = WordprocessingMLPackage.load(templateIs);
            ensurePageMargins(pkg);

            //  Preview header/footer placeholders (for debugging)
            logHeaderFooterPlaceholders(pkg);

            //  Flatten Product map into placeholders
            Map<String, String> replacements = new LinkedHashMap<>();
            flattenMapToReplacements("Product", productMap, replacements);
            log.info("[STEP 7] Prepared {} placeholders: {}", replacements.size(), replacements.keySet());

            //  Replace text across all parts
            replaceTextEverywhere(pkg, replacements);

            //  Populate transaction table
            List<Map<String, String>> txList = extractTransactions(transactionsArray);
            if (!txList.isEmpty()) {
                fillTransactionTable(pkg, txList);
                log.info("[STEP 9] Inserted {} transaction rows", txList.size());
            } else {
                removeTransactionMarkers(pkg);
                log.warn("[STEP 9] No transactions found — table markers cleared");
            }

            //Convert DOCX → PDF
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            FOSettings foSettings = new FOSettings();
            foSettings.setWmlPackage(pkg);

            try (InputStream fopCfg = getClass().getResourceAsStream("/fop-config.xml")) {
                if (fopCfg != null) {
                    JAXBContext jc = JAXBContext.newInstance(org.docx4j.convert.out.fopconf.Fop.class.getPackage().getName());
                    Unmarshaller u = jc.createUnmarshaller();
                    org.docx4j.convert.out.fopconf.Fop fopConfig =
                            (org.docx4j.convert.out.fopconf.Fop) u.unmarshal(fopCfg);
                    foSettings.setFopConfig(fopConfig);
                    log.info("[STEP 10a] Loaded FOP config");
                }
            }

            try {
                Docx4J.toFO(foSettings, baos, Docx4J.FLAG_EXPORT_PREFER_XSL);
                log.info("[STEP 10b] PDF generated via FO successfully");
            } catch (Exception e) {
                log.warn("[STEP 10c] FO failed ({}), fallback to direct PDF", e.getMessage());
                Docx4J.toPDF(pkg, baos);
            }

            long duration = System.currentTimeMillis() - startTime;
            log.info("[COMPLETE] PDF generation finished in {} ms", duration);
            return baos.toByteArray();

        } catch (Exception e) {
            log.error("[FAIL] PDF generation failed: {}", e.getMessage(), e);
            throw new RuntimeException("PDF generation failed: " + e.getMessage(), e);
        }
    }

    // --- Utility & Debugging Methods ---

    private void logHeaderFooterPlaceholders(WordprocessingMLPackage pkg) {
        try {
            log.info(" [DEBUG] Scanning header/footer for placeholders...");
            pkg.getMainDocumentPart().getRelationshipsPart().getRelationships().getRelationship().forEach(rel -> {
                try {
                    String relType = rel.getType();
                    if (relType.contains("header")) {
                        HeaderPart headerPart = (HeaderPart)
                                pkg.getMainDocumentPart().getRelationshipsPart().getPart(rel);
                        String headerText = getText(headerPart);
                        log.info("🟢 HEADER [{}] content preview:\n{}", rel.getId(), headerText);
                    } else if (relType.contains("footer")) {
                        FooterPart footerPart = (FooterPart)
                                pkg.getMainDocumentPart().getRelationshipsPart().getPart(rel);
                        String footerText = getText(footerPart);
                        log.info("🟣 FOOTER [{}] content preview:\n{}", rel.getId(), footerText);
                    }
                } catch (Exception e) {
                    log.warn("[logHeaderFooterPlaceholders] Error reading part {}: {}", rel.getId(), e.getMessage());
                }
            });
        } catch (Exception ex) {
            log.warn("[logHeaderFooterPlaceholders] Could not read header/footer: {}", ex.getMessage());
        }
    }

    private void ensurePageMargins(WordprocessingMLPackage pkg) {
        try {
            Body body = pkg.getMainDocumentPart().getJaxbElement().getBody();
            SectPr sectPr = body.getSectPr();
            if (sectPr == null) sectPr = Context.getWmlObjectFactory().createSectPr();
            SectPr.PgMar pgMar = sectPr.getPgMar();
            if (pgMar == null) pgMar = Context.getWmlObjectFactory().createSectPrPgMar();
            pgMar.setTop(BigInteger.valueOf(720));
            pgMar.setBottom(BigInteger.valueOf(720));
            pgMar.setLeft(BigInteger.valueOf(720));
            pgMar.setRight(BigInteger.valueOf(720));
            sectPr.setPgMar(pgMar);
            body.setSectPr(sectPr);
        } catch (Exception e) {
            log.warn("[WARN] Page margin setup failed: {}", e.getMessage());
        }
    }

    private void flattenMapToReplacements(String prefix, Map<String, Object> map, Map<String, String> out) {
        map.forEach((k, v) -> {
            String key = (prefix == null || prefix.isEmpty()) ? k : prefix + "." + k;
            if (v instanceof Map)
                flattenMapToReplacements(key, (Map<String, Object>) v, out);
            else
                out.put("«" + key + "»", v == null ? "" : v.toString());
        });
    }

    private void replaceTextEverywhere(WordprocessingMLPackage pkg, Map<String, String> replacements) {
        replaceTextInPart(pkg.getMainDocumentPart(), replacements);
        pkg.getMainDocumentPart().getRelationshipsPart().getRelationships().getRelationship().forEach(rel -> {
            try {
                String relType = rel.getType();
                if (relType.contains("header")) {
                    HeaderPart headerPart = (HeaderPart)
                            pkg.getMainDocumentPart().getRelationshipsPart().getPart(rel);
                    replaceTextInPart(headerPart, replacements);
                } else if (relType.contains("footer")) {
                    FooterPart footerPart = (FooterPart)
                            pkg.getMainDocumentPart().getRelationshipsPart().getPart(rel);
                    replaceTextInPart(footerPart, replacements);
                }
            } catch (Exception e) {
                log.warn("[replaceTextEverywhere] Error in relationship {}: {}", rel.getId(), e.getMessage());
            }
        });
    }

    private void replaceTextInPart(Object part, Map<String, String> replacements) {
        List<Object> texts = getAllElementsOfType(part, Text.class);
        for (Object o : texts) {
            Text t = (Text) o;
            if (t.getValue() == null) continue;
            String val = t.getValue();
            for (Map.Entry<String, String> e : replacements.entrySet())
                if (val.contains(e.getKey())) val = val.replace(e.getKey(), e.getValue());
            t.setValue(val);
        }
    }

    private List<Map<String, String>> extractTransactions(JsonNode transactionsNode) {
        List<Map<String, String>> txList = new ArrayList<>();
        if (transactionsNode.isArray()) {
            for (JsonNode tx : transactionsNode) {
                Map<String, String> map = new HashMap<>();
                map.put("Date", tx.path("date").asText(""));
                map.put("Description", tx.path("description").asText(""));
                map.put("Debit", tx.path("debit").asText(""));
                map.put("Credit", tx.path("credit").asText(""));
                map.put("RunningBalance", tx.path("balance").asText(""));
                txList.add(map);
            }
        }
        return txList;
    }

    private void fillTransactionTable(WordprocessingMLPackage pkg, List<Map<String, String>> txList) {
        List<Object> tables = getAllElementsOfType(pkg.getMainDocumentPart(), Tbl.class);
        for (Object tObj : tables) {
            Tbl tbl = (Tbl) tObj;
            List<Object> rows = getAllElementsOfType(tbl, Tr.class);
            int startIdx = -1, endIdx = -1;
            for (int i = 0; i < rows.size(); i++) {
                String rowText = getText(rows.get(i));
                if (rowText.contains("TableStart:Transaction")) startIdx = i;
                if (rowText.contains("TableEnd:Transaction")) endIdx = i;
            }
            if (startIdx != -1 && endIdx != -1) {
                Tr templateRow = (Tr) rows.get(startIdx + 1);
                int insertPos = tbl.getContent().indexOf(rows.get(endIdx));
                for (Map<String, String> tx : txList) {
                    Tr clone = XmlUtils.deepCopy(templateRow);
                    List<Object> txts = getAllElementsOfType(clone, Text.class);
                    for (Object to : txts) {
                        Text t = (Text) to;
                        if (t.getValue() == null) continue;
                        for (Map.Entry<String, String> entry : tx.entrySet())
                            t.setValue(t.getValue().replace("«" + entry.getKey() + "»", entry.getValue()));
                    }
                    tbl.getContent().add(insertPos++, clone);
                }
                tbl.getContent().remove(templateRow);
                return;
            }
        }
    }

    private void removeTransactionMarkers(WordprocessingMLPackage pkg) {
        for (Object o : getAllElementsOfType(pkg.getMainDocumentPart(), Text.class)) {
            Text t = (Text) o;
            if (t.getValue() != null)
                t.setValue(t.getValue().replace("TableStart:Transaction", "").replace("TableEnd:Transaction", ""));
        }
    }

    private List<Object> getAllElementsOfType(Object root, Class<?> toSearch) {
        List<Object> result = new ArrayList<>();
        new TraversalUtil(root, new TraversalUtil.Callback() {
            @Override public List<Object> apply(Object o) {
                if (toSearch.isAssignableFrom(o.getClass())) result.add(o);
                return null;
            }
            @Override public boolean shouldTraverse(Object o) { return true; }
            @Override public void walkJAXBElements(Object o) {}
            @Override public List<Object> getChildren(Object o) { return TraversalUtil.getChildrenImpl(o); }
        });
        return result;
    }

    private String getText(Object obj) {
        StringBuilder sb = new StringBuilder();
        for (Object o : getAllElementsOfType(obj, Text.class)) {
            Text t = (Text) o;
            if (t.getValue() != null) sb.append(t.getValue());
        }
        return sb.toString();
    }
}
