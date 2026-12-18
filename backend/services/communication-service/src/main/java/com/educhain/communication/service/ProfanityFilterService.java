package com.educhain.communication.service;

import com.educhain.common.core.exception.BusinessException;
import com.educhain.common.core.exception.ErrorCode;
import com.educhain.communication.config.CommunicationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Configurable word-boundary profanity filter supporting masking or strict rejection of offensive terms.
 */
@Service
@RequiredArgsConstructor
public class ProfanityFilterService {

    private final CommunicationProperties properties;

    /**
     * Filters message copy according to {@code educhain.communication.profanity-mode}.
     */
    public String filter(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return rawText;
        }
        List<String> terms = properties.getProfanityTerms();
        if (terms == null || terms.isEmpty()) {
            return rawText;
        }
        String joined = terms.stream()
                .filter(t -> t != null && !t.isBlank())
                .map(t -> Pattern.quote(t.trim()))
                .reduce((a, b) -> a + "|" + b)
                .orElse("");
        if (joined.isEmpty()) {
            return rawText;
        }
        Pattern pattern = Pattern.compile("\\b(" + joined + ")\\b", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(rawText);
        if (!matcher.find()) {
            return rawText;
        }
        if (properties.getProfanityMode() == CommunicationProperties.ProfanityMode.REJECT) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Message contains prohibited language");
        }
        matcher.reset();
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(sb, "*".repeat(matcher.group().length()));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
