package ng.yoonsu.blog.attachment.service;

import ng.yoonsu.blog.attachment.domain.Attachment;
import ng.yoonsu.blog.attachment.dto.create.CreateAttachmentRequestDto;
import ng.yoonsu.blog.attachment.dto.create.CreateAttachmentResponseDto;
import ng.yoonsu.blog.attachment.exception.AttachmentErrorCode;
import ng.yoonsu.blog.attachment.repository.AttachmentRepository;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.post.dto.create.CreatePostRequestDto;
import ng.yoonsu.blog.user.domain.Role;
import ng.yoonsu.blog.user.exception.UserErrorCode;
import ng.yoonsu.blog.user.repository.UserRepository;
import org.apache.tika.Tika;
import org.apache.tika.io.TikaInputStream;
import org.owasp.html.HtmlPolicyBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import javax.imageio.ImageIO;
import javax.imageio.stream.FileImageOutputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.Normalizer;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Service
public class AttachmentService {

    private static final Logger log = LoggerFactory.getLogger(AttachmentService.class);
    private static final String DOWNLOAD_PREFIX = "/api/attachments/";
    private static final Pattern ATTACHMENT_ID = Pattern.compile("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private static final Pattern STORAGE_KEY = Pattern.compile(ATTACHMENT_ID.pattern() + "\\.[a-z0-9]+");
    private final UserRepository userRepository;
    private static final Map<String, Set<String>> ALLOWED_FILE_TYPES = Map.ofEntries(
            Map.entry("jpg", Set.of("image/jpeg")),
            Map.entry("jpeg", Set.of("image/jpeg")),
            Map.entry("png", Set.of("image/png")),
            Map.entry("gif", Set.of("image/gif")),
            Map.entry("webp", Set.of("image/webp")),
            Map.entry("pdf", Set.of("application/pdf")),
            Map.entry("txt", Set.of("text/plain")),
            Map.entry("csv", Set.of("text/csv", "text/plain")),
            Map.entry("docx", Set.of(
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            )),
            Map.entry("xlsx", Set.of(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            )),
            Map.entry("pptx", Set.of(
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            )),
            Map.entry("zip", Set.of("application/zip"))
    );
    private static final int MAX_FILE_COUNT = 5;
    private static final long MAX_TOTAL_FILE_SIZE = 50L * 1024 * 1024;
    private static final long MAX_IMAGE_SIZE = 10L * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 40_000_000;
    private final Tika tika;
    private final AttachmentRepository attachmentRepository;
    private final Path storageDirectory;

    public AttachmentService(UserRepository userRepository, Tika tika, AttachmentRepository attachmentRepository,
                             @Value("${blog.attachments.storage-directory:uploads}") String storageDirectory) {
        this.userRepository = userRepository;
        this.tika = tika;
        this.attachmentRepository = attachmentRepository;
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    @Transactional
    public CreateAttachmentResponseDto create(CreateAttachmentRequestDto request, AuthenticatedUser authenticatedUser) {
        var file = request.file();
        if (file.isEmpty()) {
            throw new BusinessException(AttachmentErrorCode.FILE_EMPTY);
        }
        var originalName = file.getOriginalFilename();
        if (originalName != null) {
            originalName = StringUtils.getFilename(originalName.replace('\\', '/')).replaceAll("\\p{Cntrl}", "");
            originalName = Normalizer.normalize(originalName, Normalizer.Form.NFC);
        }
        var extension = StringUtils.getFilenameExtension(originalName);

        if (request.isImage() && file.getSize() > MAX_IMAGE_SIZE) {
            throw new BusinessException(AttachmentErrorCode.IMAGE_SIZE_EXCEEDED);
        }
        if (file.getSize() > MAX_TOTAL_FILE_SIZE) {
            throw new BusinessException(AttachmentErrorCode.FILE_SIZE_EXCEEDED);
        }

        if (!StringUtils.hasText(extension)) {
            throw new BusinessException(AttachmentErrorCode.FILE_EXTENSION_MISSING);
        }

        extension = extension.toLowerCase(Locale.ROOT);
        Set<String> allowedMimeTypes = ALLOWED_FILE_TYPES.get(extension);
        if (allowedMimeTypes == null) {
            throw new BusinessException(AttachmentErrorCode.FILE_EXTENSION_NOT_ALLOWED);
        }

        String mimeType;

        try (var input = TikaInputStream.get(file.getInputStream())) {
            mimeType = tika.detect(input);
        } catch (IOException e) {
            throw new BusinessException(AttachmentErrorCode.FILE_VALIDATION_FAILED);
        }

        if (!allowedMimeTypes.contains(mimeType)) {
            throw new BusinessException(AttachmentErrorCode.FILE_TYPE_MISMATCH);
        }
        if (request.isImage() && !mimeType.startsWith("image/")) {
            throw new BusinessException(AttachmentErrorCode.FILE_MIME_TYPE_NOT_ALLOWED);
        }

        var user = userRepository.findByIdAndDeletedAtIsNull(authenticatedUser.userId())
                .orElseThrow(() -> new BusinessException(UserErrorCode.INVALID_USER));

        var storageKey = UUID.randomUUID() + "." + extension;
        var path = storageDirectory.resolve(storageKey);
        long storedSize;
        try {
            Files.createDirectories(storageDirectory);
            Files.createFile(path);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException e) {
                            log.warn("Could not remove rolled-back attachment {}", storageKey, e);
                        }
                    }
                }
            });
            if (mimeType.equals("image/jpeg") || mimeType.equals("image/png")) {
                var format = mimeType.equals("image/jpeg") ? "jpeg" : "png";
                try (var input = file.getInputStream()) {
                    storeImageWithoutMetadata(input, path, format);
                }
            } else {
                file.transferTo(path);
            }
            storedSize = Files.size(path);
            if (request.isImage() && storedSize > MAX_IMAGE_SIZE) {
                throw new BusinessException(AttachmentErrorCode.IMAGE_SIZE_EXCEEDED);
            }
            if (storedSize > MAX_TOTAL_FILE_SIZE) {
                throw new BusinessException(AttachmentErrorCode.FILE_SIZE_EXCEEDED);
            }
        } catch (IOException e) {
            log.warn("Could not store attachment {}", storageKey, e);
            throw new BusinessException(AttachmentErrorCode.FILE_STORAGE_FAILED);
        }

        Attachment attachment = new Attachment(storageKey, originalName, mimeType,
                storedSize, request.isImage(), user, null);
        attachmentRepository.save(attachment);

        return new CreateAttachmentResponseDto(
                DOWNLOAD_PREFIX + attachment.getId(),
                new CreateAttachmentResponseDto.AttachmentSummary(attachment.getId(), originalName,
                        storedSize, user.getId())
        );
    }

    private void storeImageWithoutMetadata(InputStream source, Path destination, String format) throws IOException {
        BufferedImage image;
        int orientation;
        try (var input = new MemoryCacheImageInputStream(source)) {
            orientation = "jpeg".equals(format) ? JpegOrientation.read(input) : 1;
            var reader = ImageIO.getImageReadersByFormatName(format).next();
            try {
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_IMAGE_PIXELS) {
                    throw new BusinessException(AttachmentErrorCode.IMAGE_DIMENSIONS_EXCEEDED);
                }
                image = reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new BusinessException(AttachmentErrorCode.IMAGE_PROCESSING_FAILED);
        }

        // A fresh raster prevents the source color model from carrying an embedded profile.
        int imageType = image.getColorModel().hasAlpha()
                ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        int width = image.getWidth();
        int height = image.getHeight();
        boolean swapsAxes = orientation >= 5;
        var cleanImage = new BufferedImage(swapsAxes ? height : width, swapsAxes ? width : height, imageType);
        var graphics = cleanImage.createGraphics();
        try {
            graphics.setComposite(java.awt.AlphaComposite.Src);
            graphics.drawImage(image, JpegOrientation.transform(orientation, width, height), null);
        } finally {
            graphics.dispose();
        }
        try (var output = new FileImageOutputStream(destination.toFile())) {
            if (!ImageIO.write(cleanImage, format, output)) {
                throw new IOException("No writer available for " + format);
            }
        }
    }

    @Transactional(readOnly = true)
    public Download download(String id, AuthenticatedUser user) {
        var attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND));
        var post = attachment.getPost();
        boolean publicPost = post != null && post.getDeletedAt() == null && post.getBoard().getPublic();
        if (!publicPost) {
            if (user == null || (post != null && post.getDeletedAt() != null)) {
                throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
            }
            var account = userRepository.findByIdAndDeletedAtIsNull(user.userId())
                    .orElseThrow(() -> new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND));
            var uploader = attachment.getUploadedBy();
            if (account.getRole() != Role.ADMIN &&
                    (post != null || uploader == null || !account.getId().equals(uploader.getId()))) {
                throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
            }
        }

        var path = storageDirectory.resolve(attachment.getStorageKey()).normalize();
        if (!path.startsWith(storageDirectory) || !Files.isRegularFile(path)) {
            throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
        }
        var filename = Normalizer.normalize(attachment.getOriginalFilename(), Normalizer.Form.NFC);
        return new Download(new FileSystemResource(path), filename,
                attachment.getContentType(), attachment.getSizeBytes(), attachment.getIsImage(), publicPost);
    }

    public void linkPostAttachments(Post post, CreatePostRequestDto request) {
        var userId = post.getAuthor().getId();
        if (request.imageIds() == null && request.fileIds() == null && request.coverImageId() == null) {
            linkPostAttachments(post, post.getContent(), userId);
            return;
        }

        linkPostAttachments(post, userId, request.imageIds(), request.fileIds(), request.coverImageId());
    }

    @Transactional
    public void purgeOrphan(String id, Instant cutoff) {
        var attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND));
        if (attachmentRepository.deleteOrphan(id, cutoff) == 0) {
            throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
        }

        var path = storageDirectory.resolve(attachment.getStorageKey()).normalize();
        if (!storageDirectory.equals(path.getParent()) || Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new BusinessException(AttachmentErrorCode.FILE_DELETE_FAILED);
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Could not delete orphan attachment {}", id, e);
            throw new BusinessException(AttachmentErrorCode.FILE_DELETE_FAILED);
        }
    }

    public List<UnregisteredFile> findUnregisteredFiles(Instant cutoff) {
        if (Files.notExists(storageDirectory)) return List.of();
        var storageKeys = new HashSet<>(attachmentRepository.findStorageKeys());
        try (var paths = Files.list(storageDirectory)) {
            return paths.filter(path -> STORAGE_KEY.matcher(path.getFileName().toString()).matches())
                    .filter(path -> !storageKeys.contains(path.getFileName().toString()))
                    .map(path -> readUnregisteredFile(path, cutoff))
                    .filter(Objects::nonNull)
                    .sorted(Comparator.comparing(UnregisteredFile::modifiedAt).thenComparing(UnregisteredFile::name))
                    .toList();
        } catch (IOException | UncheckedIOException e) {
            log.warn("Could not list attachment storage", e);
            throw new BusinessException(AttachmentErrorCode.FILE_STORAGE_READ_FAILED);
        }
    }

    public void purgeUnregisteredFile(String key, Instant cutoff) {
        if (!STORAGE_KEY.matcher(key).matches()) {
            throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
        }
        var path = storageDirectory.resolve(key);
        if (readUnregisteredFile(path, cutoff) == null || attachmentRepository.existsByStorageKey(key)) {
            throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Could not delete unregistered attachment {}", key, e);
            throw new BusinessException(AttachmentErrorCode.FILE_DELETE_FAILED);
        }
    }

    private UnregisteredFile readUnregisteredFile(Path path, Instant cutoff) {
        try {
            var attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            var modifiedAt = attributes.lastModifiedTime().toInstant();
            return attributes.isRegularFile() && !modifiedAt.isAfter(cutoff)
                    ? new UnregisteredFile(path.getFileName().toString(), attributes.size(), modifiedAt)
                    : null;
        } catch (NoSuchFileException e) {
            return null;
        } catch (IOException e) {
            log.warn("Could not inspect attachment {}", path.getFileName(), e);
            throw new BusinessException(AttachmentErrorCode.FILE_STORAGE_READ_FAILED);
        }
    }

    public record UnregisteredFile(String name, long sizeBytes, Instant modifiedAt) {}

    public void replacePostAttachments(Post post, String userId, String[] imageIds, String[] fileIds,
                                       String coverImageId) {
        var retained = linkPostAttachments(post, userId, imageIds, fileIds, coverImageId);
        for (var attachment : attachmentRepository.findAllByPost_Id(post.getId())) {
            if (!retained.contains(attachment.getId())) {
                attachment.setPost(null);
            }
        }
    }

    private Set<String> linkPostAttachments(Post post, String userId, String[] images, String[] files,
                                            String coverImageId) {
        Set<String> imageIds = images == null ? Set.of() : new HashSet<>(Arrays.asList(images));
        Set<String> fileIds = files == null ? Set.of() : new HashSet<>(Arrays.asList(files));
        if (coverImageId != null && !imageIds.contains(coverImageId)) {
            throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
        }

        Set<String> ids = new HashSet<>(imageIds);
        ids.addAll(fileIds);
        if (coverImageId == null) {
            post.setCoverImage(null);
        }
        linkPostAttachments(post, ids, userId, true, attachment -> {
            var id = attachment.getId();
            if ((imageIds.contains(id) && !attachment.getIsImage())
                    || (fileIds.contains(id) && attachment.getIsImage())) {
                throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
            }
            if (id.equals(coverImageId)) {
                post.setCoverImage(attachment);
            }
        });
        return ids;
    }

    public void linkPostAttachments(Post post, String content, String userId) {
        Set<String> ids = new HashSet<>();
        new HtmlPolicyBuilder()
                .allowElements((element, attributes) -> {
                    for (int index = 0; index < attributes.size(); index += 2) {
                        var value = attributes.get(index + 1);
                        if (value.startsWith(DOWNLOAD_PREFIX)) {
                            var id = value.substring(DOWNLOAD_PREFIX.length());
                            if (ATTACHMENT_ID.matcher(id).matches()) ids.add(id);
                        }
                    }
                    return null;
                }, "a", "img")
                .allowAttributes("href").onElements("a")
                .allowAttributes("src").onElements("img")
                .allowUrlProtocols("http", "https")
                .toFactory().sanitize(content);

        linkPostAttachments(post, ids, userId, false, attachment -> {});
    }

    private void linkPostAttachments(Post post, Set<String> ids, String userId, boolean replacing,
                                     Consumer<Attachment> onLinked) {
        if (ids.isEmpty()) return;
        if (ids.stream().anyMatch(id -> id == null || !ATTACHMENT_ID.matcher(id).matches())) {
            throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
        }
        var attachments = attachmentRepository.findAllById(ids);
        if (attachments.size() != ids.size()) {
            throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
        }
        validateFileLimits(post, attachments, replacing);
        for (var attachment : attachments) {
            var linkedPost = attachment.getPost();
            if (linkedPost != null) {
                if (!post.getId().equals(linkedPost.getId())) {
                    throw new BusinessException(AttachmentErrorCode.ATTACHMENT_ALREADY_LINKED);
                }
            } else {
                var uploader = attachment.getUploadedBy();
                if (uploader == null || !userId.equals(uploader.getId())) {
                    throw new BusinessException(AttachmentErrorCode.ATTACHMENT_NOT_FOUND);
                }
                attachment.attachTo(post);
            }
            onLinked.accept(attachment);
        }
    }

    private void validateFileLimits(Post post, List<Attachment> attachments, boolean replacing) {
        // Existing posts can still be edited and reduced if they were saved before these limits.
        if (attachments.stream().noneMatch(attachment -> !attachment.getIsImage() && attachment.getPost() == null)) {
            return;
        }
        var files = (replacing ? attachments.stream()
                : Stream.concat(attachments.stream(),
                        attachmentRepository.findAllByPost_Id(post.getId()).stream()).distinct())
                .filter(attachment -> !attachment.getIsImage()).toList();
        if (files.size() > MAX_FILE_COUNT) {
            throw new BusinessException(AttachmentErrorCode.ATTACHMENT_COUNT_EXCEEDED);
        }
        if (files.stream().mapToLong(Attachment::getSizeBytes).sum() > MAX_TOTAL_FILE_SIZE) {
            throw new BusinessException(AttachmentErrorCode.ATTACHMENT_TOTAL_SIZE_EXCEEDED);
        }
    }

    public record Download(Resource resource, String originalFilename, String contentType, long sizeBytes,
                           boolean image, boolean publiclyAccessible) {}
}
