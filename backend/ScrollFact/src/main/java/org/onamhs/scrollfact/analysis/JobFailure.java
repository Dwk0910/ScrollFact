package org.onamhs.scrollfact.analysis;

/** Allowlisted diagnostics for UI recovery; never includes upstream response bodies or prompts. */
public record JobFailure(String code, int httpStatus, Integer providerHttpStatus, String action) {
    static JobFailure from(ApiFailure failure) {
        int status = failure.providerHttpStatus == null ? failure.status : failure.providerHttpStatus;
        String action;
        if (failure.code.equals("server_restarted")) action = "retry_manually";
        else if (failure.code.equals("provider_schema_complexity") || failure.code.equals("provider_schema_invalid")) action = "contact_support";
        else if (failure.providerHttpStatus != null && status == 400) action = "review_settings";
        else if (status == 401 || status == 402 || status == 403 || status == 404
                || failure.code.endsWith("_unconfigured")) action = "review_settings";
        else if (status == 429 || status == 503 || status == 504 || failure.code.equals("provider_transport")) action = "retry_later";
        else if (failure instanceof ReaderValidationFailure || status == 502
                || failure.code.equals("server_restarted")) action = "retry_manually";
        else if (status == 400 || status == 413 || status == 422) action = "review_input";
        else action = "contact_support";
        return new JobFailure(failure.code, failure.status, failure.providerHttpStatus, action);
    }
}
