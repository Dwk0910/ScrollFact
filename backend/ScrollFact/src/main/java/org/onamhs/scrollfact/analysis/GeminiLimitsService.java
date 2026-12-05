package org.onamhs.scrollfact.analysis;
import java.util.Map;
import org.springframework.stereotype.Service;
@Service
public class GeminiLimitsService {
    private final GeminiLimitRepository repository;
    private final GeminiCaller caller;
    @org.springframework.beans.factory.annotation.Autowired
    public GeminiLimitsService(GeminiLimitRepository repository) { this(repository,GeminiCaller.shared()); }
    GeminiLimitsService(GeminiLimitRepository repository, GeminiCaller caller) { this.repository=repository;this.caller=caller; }
    @jakarta.annotation.PostConstruct void restore() {
        for (var row:repository.findAll()) { validate(row.model,row.rpm,row.tpm); caller.setLimits(row.model,row.rpm,row.tpm); }
    }
    static void validate(String model, int rpm, long tpm) {
        if (model==null || !model.matches("[A-Za-z0-9._-]{1,100}") || rpm<1 || rpm>1_000_000 || tpm<1 || tpm>1_000_000_000L)
            throw new ApiFailure(400,"invalid_gemini_limits","모델과 RPM·TPM 양의 정수 한도를 확인해 주세요.");
    }
    synchronized Map<String,Object> get(String model) {
        var values=caller.limits(model);
        var row=repository.findById(model);
        return Map.of("model",model,"rpm",values.rpm(),"tpm",values.tpm(),"userConfigured",row.isPresent(),
            "updatedAt",row.map(r->r.updatedAt).orElse(0L),"scope","server_model");
    }
    synchronized Map<String,Object> save(String model,int rpm,long tpm) {
        validate(model,rpm,tpm);
        caller.limits(model); // Ensure capacity before saving. Does not reset history.
        repository.saveAndFlush(new GeminiLimit(model,rpm,tpm));
        caller.setLimits(model,rpm,tpm);
        return get(model);
    }
}
