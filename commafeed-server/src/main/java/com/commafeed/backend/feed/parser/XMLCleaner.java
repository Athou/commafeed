package com.commafeed.backend.feed.parser;

import jakarta.inject.Singleton;

import org.ahocorasick.trie.Emit;
import org.ahocorasick.trie.Trie;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.jdom2.Verifier;

import java.util.Collection;

@Singleton
public class XMLCleaner {

    private static final String DOCTYPE = "<!DOCTYPE";

    private final Trie trie = Trie.builder().ignoreOverlaps().addKeywords(HtmlEntities.HTML_ENTITIES).build();

    public String clean(String xml) {
        xml = removeCharactersBeforeFirstXmlTag(xml);
        xml = removeInvalidXmlCharacters(xml);
        xml = replaceHtmlEntitiesWithNumericEntities(xml);
        xml = removeDoctypeDeclarations(xml);
        return xml;
    }

    String removeCharactersBeforeFirstXmlTag(String xml) {
        if (StringUtils.isBlank(xml)) {
            return null;
        }

        int pos = xml.indexOf('<');
        return pos < 0 ? null : xml.substring(pos);
    }

    String removeInvalidXmlCharacters(String xml) {
        if (StringUtils.isBlank(xml)) {
            return null;
        }

        if (xml.codePoints().allMatch(Verifier::isXMLCharacter)) {
            return xml;
        }

        return xml.codePoints()
                .filter(Verifier::isXMLCharacter)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }

    // https://stackoverflow.com/a/40836618
    String replaceHtmlEntitiesWithNumericEntities(String source) {
        if (StringUtils.isBlank(source)) {
            return null;
        }

        if (source.indexOf('&') < 0) {
            return source;
        }

        StringBuilder sb = new StringBuilder(source.length());

        Collection<Emit> emits = trie.parseText(source);

        int prevIndex = 0;
        for (Emit emit : emits) {
            int matchIndex = emit.getStart();

            sb.append(source, prevIndex, matchIndex);
            sb.append(HtmlEntities.HTML_TO_NUMERIC_MAP.get(emit.getKeyword()));
            prevIndex = emit.getEnd() + 1;
        }

        // Add the remainder of the string (contains no more matches).
        sb.append(source, prevIndex, source.length());

        return sb.toString();
    }

    String removeDoctypeDeclarations(String xml) {
        if (StringUtils.isBlank(xml)) {
            return null;
        }

        // Remove everything from "<!DOCTYPE" to the next ">", in linear time.
        // We look for "<!DOCTYPE" in the output instead of the input, so that fragments joined together by a removal
        // are also removed (e.g. "<!DOCT<!DOCTYPE x>YPE y>").
        StringBuilder sb = new StringBuilder(xml.length());
        int doctypeStart = -1;
        for (int i = 0; i < xml.length(); i++) {
            char c = xml.charAt(i);
            if (doctypeStart >= 0 && c == '>') {
                sb.setLength(doctypeStart);
                doctypeStart = -1;
            } else {
                sb.append(c);
                // "<!DOCTYPE" can only be completed by its last character
                if (doctypeStart < 0 && (c == 'E' || c == 'e') && Strings.CI.endsWith(sb, DOCTYPE)) {
                    doctypeStart = sb.length() - DOCTYPE.length();
                }
            }
        }

        return sb.toString();
    }
}
