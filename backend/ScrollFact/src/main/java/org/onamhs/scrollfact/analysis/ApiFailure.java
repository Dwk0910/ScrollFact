package org.onamhs.scrollfact.analysis;

public class ApiFailure extends RuntimeException {
    public final int status;
    public final String code;
    public final Integer providerHttpStatus;
    public ApiFailure(int status, String code, String detail) {
        this(status, code, detail, null);
    }
    public ApiFailure(int status, String code, String detail, Integer providerHttpStatus) {
        super(detail);
        this.status = status;
        this.code = code;
        this.providerHttpStatus = providerHttpStatus;
    }
}
