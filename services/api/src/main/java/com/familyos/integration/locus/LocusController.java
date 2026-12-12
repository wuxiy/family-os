package com.familyos.integration.locus;

import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/integrations/locus/v1")
public class LocusController {
    private final LocusService service;
    public LocusController(LocusService service) { this.service = service; }
    private void owner(HttpServletRequest request) {
        if (!"owner".equals(StpUtil.getLoginIdAsString())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        // A custom header requires an authorized CORS preflight for cross-origin requests.
        if (!"1".equals(request.getHeader("X-Locus-Management"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
    @PostMapping("/credentials")
    public ResponseEntity<LocusService.Issued> issue(HttpServletRequest request) {
        owner(request);
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(service.issue());
    }
    @GetMapping("/credentials")
    public ResponseEntity<List<LocusService.Credential>> list(HttpServletRequest request) {
        owner(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.list());
    }
    @PostMapping("/credentials/{id}/revoke")
    public ResponseEntity<Void> revoke(HttpServletRequest request, @PathVariable long id) {
        owner(request); service.revoke(id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<java.util.Map<String, String>> failure(ResponseStatusException error) {
        String code = error.getReason() == null ? "REQUEST_DENIED" : error.getReason();
        return ResponseEntity.status(error.getStatusCode()).cacheControl(CacheControl.noStore()).body(java.util.Map.of("code", code));
    }
    @GetMapping(value="/pending-tasks", produces=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<byte[]> read(HttpServletRequest request) throws Exception {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_JSON)
                .body(service.read(request.getHeader("Authorization"), request.getParameterMap()));
    }
}
