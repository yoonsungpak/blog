package ng.yoonsu.blog.cleanup.controller;

import ng.yoonsu.blog.cleanup.service.CleanupService;
import ng.yoonsu.blog.cleanup.service.CleanupService.CleanupTargets;
import ng.yoonsu.blog.common.response.ApiResponse;
import ng.yoonsu.blog.common.security.annotation.AdminOnly;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/cleanup")
@PreAuthorize("isAuthenticated()")
public class CleanupController {
    private final CleanupService service;

    public CleanupController(CleanupService service) {
        this.service = service;
    }

    @GetMapping
    @AdminOnly
    public ResponseEntity<ApiResponse<CleanupTargets>> list() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.ok("CLEANUP_TARGETS", service.list()));
    }

    @DeleteMapping("/posts/{id}")
    @AdminOnly
    public ApiResponse<Void> purgePost(@PathVariable Long id) {
        service.purgePost(id);
        return ApiResponse.ok("POST_PURGED");
    }

    @DeleteMapping("/files/{id}")
    @AdminOnly
    public ApiResponse<Void> purgeFile(@PathVariable String id) {
        service.purgeFile(id);
        return ApiResponse.ok("ATTACHMENT_PURGED");
    }

    @DeleteMapping("/storage-files/{key}")
    @AdminOnly
    public ApiResponse<Void> purgeStorageFile(@PathVariable String key) {
        service.purgeStorageFile(key);
        return ApiResponse.ok("ATTACHMENT_PURGED");
    }
}
