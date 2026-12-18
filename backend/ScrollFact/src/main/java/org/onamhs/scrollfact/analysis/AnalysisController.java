package org.onamhs.scrollfact.analysis;

import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import java.net.URI;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/v1/analyses")
public class AnalysisController {
    private final UploadReader uploads;
    private final AnalysisService analyses;
    private final AnalysisEvents events;
    public AnalysisController(UploadReader uploads, AnalysisService analyses, AnalysisEvents events) { this.uploads = uploads; this.analyses = analyses; this.events=events; }
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JobView> create(@RequestPart("metadata") Metadata metadata,
                                         @RequestPart("document") MultipartFile document,
                                         @RequestHeader("Idempotency-Key") String key) {
        JobView job = analyses.create(uploads.read(metadata, key, document));
        return ResponseEntity.accepted().location(URI.create("/v1/analyses/" + job.analysisId()))
            .header("X-ScrollFact-Events", "1").header(HttpHeaders.RETRY_AFTER, "2").cacheControl(CacheControl.noStore()).body(job);
    }
    @GetMapping("/{id}")
    public ResponseEntity<JobView> get(@PathVariable String id) {
        return ResponseEntity.ok().header("X-ScrollFact-Events", "1").cacheControl(CacheControl.noStore()).body(analyses.get(id));
    }
    @GetMapping("/{id}/result")
    public ResponseEntity<com.fasterxml.jackson.databind.JsonNode> result(@PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(analyses.result(id));
    }
    @GetMapping(value="/{id}/events", produces=MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<org.springframework.web.servlet.mvc.method.annotation.SseEmitter> events(@PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Accel-Buffering","no").body(events.open(id));
    }
    @PostMapping("/{id}/retry")
    public ResponseEntity<com.fasterxml.jackson.databind.JsonNode> retry(@PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(analyses.retry(id));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        analyses.delete(id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
