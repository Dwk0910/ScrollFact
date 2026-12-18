package org.onamhs.scrollfact.analysis;

import java.util.UUID;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.LoggerFactory;

final class ProviderFailure {
    static ApiFailure transport(String provider, String model, java.io.IOException failure) {
        return transport(provider, model, failure, UUID.randomUUID().toString());
    }
    static ApiFailure transport(String provider, String model, java.io.IOException failure, String id) {
        String kind = failure instanceof java.net.http.HttpTimeoutException ? "TIMEOUT" : "NETWORK_ERROR";
        LoggerFactory.getLogger(ProviderFailure.class).warn("AI error id={} provider={} model={} transport={}", id, provider, model, kind);
        return new ApiFailure(502, "provider_transport", provider + " " + kind + " · 통신에 실패했습니다. (오류 번호 " + id + ")");
    }
    static ApiFailure response(String provider, String model, int http, byte[] body) {
        return response(provider, model, http, body, 1, UUID.randomUUID().toString());
    }
    static ApiFailure response(String provider, String model, int http, byte[] body, int attempts, String id) {
        String status = "UNKNOWN";
        String classification = http == 503 ? "PROVIDER_UNAVAILABLE" : "HTTP_ERROR";
        String replacement = "";
        String quotaDetail = "";
        try {
            var error = new ObjectMapper().readTree(body).path("error");
            String value = error.path("status").asText();
            String message = error.path("message").asText();
            if (http == 429) {
                String lower=message.toLowerCase(java.util.Locale.ROOT);
                boolean daily=lower.contains("per day")||lower.contains("(tpd)")||lower.contains("(rpd)")||lower.contains("daily");
                classification=daily?"DAILY_QUOTA":"RATE_LIMIT";
                status=classification;
                quotaDetail=daily?"선택한 모델의 일일 사용량 한도에 도달했습니다.":"선택한 모델의 일시적인 사용량 한도에 도달했습니다.";
                var wait=java.util.regex.Pattern.compile("(?i)try again in ([0-9.hms ]{1,40})").matcher(message);
                if(wait.find())quotaDetail+=" 제공자 재시도 안내: "+wait.group(1).strip()+".";
            }
            if (http == 400) {
                String lower = message.toLowerCase(java.util.Locale.ROOT);
                boolean schema = lower.contains("schema") || lower.contains("response_format");
                if (schema && (lower.contains("too many states") || lower.contains("too complex") || lower.contains("complexity")))
                    classification = "RESPONSE_SCHEMA_COMPLEXITY";
                else if (schema && (lower.contains("unsupported") || lower.contains("not supported") || lower.contains("invalid")))
                    classification = "RESPONSE_SCHEMA_INVALID";
            }
            if (http == 503) {
                String lower = message.toLowerCase(java.util.Locale.ROOT);
                if (lower.contains("high demand")) classification = "PROVIDER_HIGH_DEMAND";
                else if (lower.contains("overload")) classification = "PROVIDER_OVERLOADED";
                else if (lower.contains("capacity")) classification = "PROVIDER_CAPACITY";
            }
            if (http == 404 && message.contains("no longer available to new users")) {
                classification = "MODEL_UNAVAILABLE_TO_NEW_USERS";
                var match = java.util.regex.Pattern.compile("use models/([A-Za-z0-9._-]{1,100})").matcher(message);
                if (match.find()) replacement = match.group(1);
            }
            if (value.matches("[A-Z_]{1,64}")) status = value;
        } catch (Exception ignored) { }
        String reason = switch(http) {
            case 400 -> "요청 형식 또는 API 키를 확인해 주세요.";
            case 401, 403 -> "API 키 인증 또는 권한이 거부됐습니다.";
            case 404 -> "해당 모델이나 API 경로를 찾지 못했습니다. 모델 목록에서 다시 선택해 주세요.";
            case 502, 503, 504 -> "제공자가 일시적으로 요청을 처리하지 못했습니다. 잠시 후 다시 분석해 주세요.";
            case 402 -> "결제 상태를 확인해 주세요.";
            case 413 -> "한 요청의 입력·출력 토큰이 제공자 허용량을 초과했습니다. 서버의 요청 크기를 줄여야 합니다.";
            case 429 -> "사용량 또는 요청 한도에 도달했습니다.";
            default -> "제공자 요청에 실패했습니다.";
        };
        if (classification.equals("MODEL_UNAVAILABLE_TO_NEW_USERS")) reason = "선택한 모델은 신규 사용자에게 제공되지 않습니다." + (replacement.isEmpty() ? " 다른 모델을 선택해 주세요." : " Google 권장 대체 모델: " + replacement + ". 설정에서 변경해 주세요.");
        String code = "provider_failed";
        if (classification.equals("RESPONSE_SCHEMA_COMPLEXITY")) {
            code = "provider_schema_complexity";
            reason = "서버가 요청한 응답 형식이 너무 복잡하여 제공자가 거부했습니다. 요청 형식을 점검해야 합니다.";
        } else if (classification.equals("RESPONSE_SCHEMA_INVALID")) {
            code = "provider_schema_invalid";
            reason = "서버가 요청한 응답 형식을 제공자가 지원하지 않거나 유효하지 않다고 판단했습니다.";
        }
        if(!quotaDetail.isEmpty())reason=quotaDetail;
        if (attempts > 1) reason += " 총 " + attempts + "회 시도했습니다.";
        // Only allowlisted metadata: never log upstream free text, keys, or article contents.
        LoggerFactory.getLogger(ProviderFailure.class).warn("AI error id={} provider={} model={} http={} status={} reason={} suggestedModel={} attempts={}", id, provider, model, http, status, classification, replacement, attempts);
        return new ApiFailure(502, code, provider + " HTTP " + http + " · " + status + ": " + reason + " (오류 번호 " + id + ")", http);
    }
}
