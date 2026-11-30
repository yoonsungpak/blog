package ng.yoonsu.blog.attachment.controller;

import jakarta.validation.Valid;
import ng.yoonsu.blog.attachment.dto.create.CreateAttachmentRequestDto;
import ng.yoonsu.blog.attachment.dto.create.CreateAttachmentResponseDto;
import ng.yoonsu.blog.attachment.service.AttachmentService;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.common.response.ApiResponse;
import ng.yoonsu.blog.common.security.annotation.WriterOnly;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.Resource;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/attachments")
public class AttachmentController {

    private final AttachmentService attachmentService;

    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping(path = { "", "/" }, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @WriterOnly
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreateAttachmentResponseDto> create(
            @Valid @ModelAttribute
            CreateAttachmentRequestDto request,

            @AuthenticationPrincipal
            AuthenticatedUser user
    ) {
        return ApiResponse.ok("FILE_UPLOADED", attachmentService.create(request, user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resource> download(@PathVariable String id, @AuthenticationPrincipal AuthenticatedUser user) {
        var file = attachmentService.download(id, user);
        var disposition = file.image() ? ContentDisposition.inline() : ContentDisposition.attachment();
        var response = ResponseEntity.ok();
        if (file.publiclyAccessible()) {
            response.cacheControl(CacheControl.noCache().cachePublic()).eTag(id);
        } else {
            response.cacheControl(CacheControl.noStore());
        }
        return response
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.sizeBytes())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        disposition.filename(file.originalFilename(), StandardCharsets.UTF_8).build().toString())
                .body(file.resource());
    }
}
