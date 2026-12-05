package org.onamhs.scrollfact.analysis;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/v1/reader/gemini-limits")
public class GeminiLimitsController {
    private final GeminiLimitsService limits;
    private final ActiveReader reader;
    private final ProfileService profiles;
    public GeminiLimitsController(GeminiLimitsService limits,ActiveReader reader,ProfileService profiles) {this.limits=limits;this.reader=reader;this.profiles=profiles;}
    public record Input(String profileId,String model,int rpm,long tpm) {}
    private String model(jakarta.servlet.http.HttpServletRequest request) {
        if (!Set.of("127.0.0.1","::1","0:0:0:0:0:0:0:1").contains(request.getRemoteAddr())) throw new ApiFailure(403,"local_settings_only","호출 한도는 로컬 서버에서 설정해 주세요.");
        var status=reader.status();
        if (!Boolean.TRUE.equals(status.get("configured")) || !"Google Gemini".equals(status.get("provider"))) throw new ApiFailure(409,"gemini_not_active","Gemini 연결을 먼저 적용해 주세요.");
        return (String)status.get("model");
    }
    @GetMapping public ResponseEntity<?> get(jakarta.servlet.http.HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(limits.get(model(request)));
    }
    @PostMapping(consumes="application/json") public ResponseEntity<?> save(@RequestBody Input input,jakarta.servlet.http.HttpServletRequest request) {
        String model=model(request);
        var profile=profiles.status();
        if (input.profileId()==null || input.profileId().isBlank() || !input.profileId().equals(profile.get("id")) || !model.equals(input.model()))
            throw new ApiFailure(409,"profile_changed","계정이나 모델이 변경됐습니다. 설정을 다시 열어 주세요.");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(limits.save(model,input.rpm(),input.tpm()));
    }
}
