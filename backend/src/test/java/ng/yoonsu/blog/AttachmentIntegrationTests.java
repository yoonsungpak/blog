package ng.yoonsu.blog;

import com.jayway.jsonpath.JsonPath;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.text.Normalizer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import ng.yoonsu.blog.attachment.domain.Attachment;
import ng.yoonsu.blog.attachment.dto.create.CreateAttachmentRequestDto;
import ng.yoonsu.blog.attachment.repository.AttachmentRepository;
import ng.yoonsu.blog.attachment.service.AttachmentService;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.board.domain.Board;
import ng.yoonsu.blog.board.repository.BoardRepository;
import ng.yoonsu.blog.post.repository.PostRepository;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.user.domain.Role;
import ng.yoonsu.blog.user.domain.User;
import ng.yoonsu.blog.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import static ng.yoonsu.blog.ApiIntegrationTestSupport.loggedInAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:sqlite::memory:",
        "spring.datasource.hikari.maximum-pool-size=1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AttachmentIntegrationTests {
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR4nGP4/x8AAwAB//wl3FEAAAAASUVORK5CYII=");

    @TempDir
    static Path storageDirectory;

    @DynamicPropertySource
    static void attachmentStorage(DynamicPropertyRegistry registry) {
        registry.add("blog.attachments.storage-directory", storageDirectory::toString);
    }

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private BoardRepository boardRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private AttachmentRepository attachmentRepository;
    @Autowired private AttachmentService attachmentService;
    @Autowired private PlatformTransactionManager transactionManager;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void detectsAnOfficeDocumentFromItsContents() throws Exception {
        var author = saveUser("office-writer", Role.WRITER);
        var entries = Map.of(
                "[Content_Types].xml", """
                        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                          <Override PartName="/word/document.xml"
                            ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
                        </Types>
                        """,
                "_rels/.rels", """
                        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                          <Relationship Id="rId1" Target="word/document.xml"
                            Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument"/>
                        </Relationships>
                        """,
                "word/document.xml", """
                        <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                          <w:body><w:p><w:r><w:t>Test document</w:t></w:r></w:p></w:body>
                        </w:document>
                        """);
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            for (var entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        var file = new MockMultipartFile("file", "document.docx", "application/octet-stream", bytes.toByteArray());

        var response = mvc.perform(multipart("/api/attachments").file(file).param("isImage", "false")
                        .with(loggedInAs(author.getId())))
                .andExpect(status().isCreated()).andReturn();
        String id = JsonPath.read(response.getResponse().getContentAsString(), "$.data.attachment.id");
        assertThat(attachmentRepository.findById(id).orElseThrow().getContentType())
                .isEqualTo("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    }

    @Test
    void adminPurgesOnlyDeletedPostsAndOldUnlinkedFiles() throws Exception {
        var author = saveUser("cleanup-writer", Role.WRITER);
        var admin = saveUser("cleanup-admin", Role.ADMIN);
        var board = boardRepository.save(new Board("정리 검증", "cleanup-board", author.getId(), true));
        var active = postRepository.save(new Post(author, board, "공개 글", "<p>본문</p>"));
        var deleted = new Post(author, board, "삭제한 글", "<p>본문</p>");
        deleted.setDeletedAt(Instant.now());
        deleted = postRepository.save(deleted);

        var attached = attachmentRepository.save(new Attachment(UUID.randomUUID() + ".png", "cover.png",
                "image/png", PNG.length, true, author, deleted));
        ReflectionTestUtils.setField(attached, "createdAt", Instant.now().minus(25, ChronoUnit.HOURS));
        attached = attachmentRepository.save(attached);
        deleted.setCoverImage(attached);
        postRepository.save(deleted);
        var path = Files.write(storageDirectory.resolve(attached.getStorageKey()), PNG);
        var pending = attachmentRepository.save(new Attachment(UUID.randomUUID() + ".png", "pending.png",
                "image/png", PNG.length, true, author, null));
        var endpoint = "/api/admin/cleanup";

        mvc.perform(get(endpoint).with(loggedInAs(author.getId()))).andExpect(status().isForbidden());
        mvc.perform(get(endpoint).with(loggedInAs(admin.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deletedPosts[0].id").value(deleted.getId()))
                .andExpect(jsonPath("$.data.orphanFiles").isEmpty());
        mvc.perform(delete(endpoint + "/posts/{id}", active.getId()).with(loggedInAs(admin.getId())))
                .andExpect(status().isNotFound());
        mvc.perform(delete(endpoint + "/files/{id}", attached.getId()).with(loggedInAs(admin.getId())))
                .andExpect(status().isNotFound());
        mvc.perform(delete(endpoint + "/storage-files/{key}", attached.getStorageKey()).with(loggedInAs(admin.getId())))
                .andExpect(status().isNotFound());
        mvc.perform(delete(endpoint + "/files/{id}", pending.getId()).with(loggedInAs(admin.getId())))
                .andExpect(status().isNotFound());
        mvc.perform(delete(endpoint + "/posts/{id}", deleted.getId()).with(loggedInAs(admin.getId())))
                .andExpect(status().isOk());

        assertThat(postRepository.findById(deleted.getId())).isEmpty();
        assertThat(path).exists();
        mvc.perform(get(endpoint).with(loggedInAs(admin.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orphanFiles[0].id").value(attached.getId()));
        mvc.perform(delete(endpoint + "/files/{id}", attached.getId()).with(loggedInAs(admin.getId())))
                .andExpect(status().isOk());
        assertThat(attachmentRepository.findById(attached.getId())).isEmpty();
        assertThat(path).doesNotExist();

        var storageOnly = Files.write(storageDirectory.resolve(UUID.randomUUID() + ".png"), PNG);
        Files.setLastModifiedTime(storageOnly, FileTime.from(Instant.now().minus(25, ChronoUnit.HOURS)));
        mvc.perform(get(endpoint).with(loggedInAs(admin.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orphanFiles[0].id").value(storageOnly.getFileName().toString()))
                .andExpect(jsonPath("$.data.orphanFiles[0].storageOnly").value(true));
        mvc.perform(delete(endpoint + "/storage-files/{key}", storageOnly.getFileName()).with(loggedInAs(admin.getId())))
                .andExpect(status().isOk());
        assertThat(storageOnly).doesNotExist();
    }

    @Test
    void limitsGeneralAttachmentsPerPostSeparatelyFromImages() throws Exception {
        var author = saveUser("limit-writer", Role.WRITER);
        var board = boardRepository.save(new Board("첨부 한도", "attachment-limits", author.getId(), true));
        var fileIds = new ArrayList<String>();
        var mebibyte = 1024L * 1024;
        for (int index = 0; index < 6; index++) {
            var attachment = new Attachment(UUID.randomUUID() + ".txt", "file.txt", "text/plain",
                    (index == 5 ? 11 : 10) * mebibyte, false, author, null);
            fileIds.add("\"" + attachmentRepository.save(attachment).getId() + "\"");
        }
        var image = attachmentRepository.save(new Attachment(UUID.randomUUID() + ".png", "image.png",
                "image/png", 10 * mebibyte, true, author, null));
        var requestBody = """
                {"board_id":"%d","title":"첨부 한도","content":"<p>본문</p>","file_ids":[%s],"image_ids":["%s"]}
                """;

        mvc.perform(post("/api/posts").with(loggedInAs(author.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody.formatted(board.getId(), String.join(",", fileIds), image.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ATTACHMENT_COUNT_EXCEEDED"));
        mvc.perform(post("/api/posts").with(loggedInAs(author.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody.formatted(board.getId(), String.join(",", fileIds.subList(1, 6)), image.getId())))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.code").value("ATTACHMENT_TOTAL_SIZE_EXCEEDED"));
        mvc.perform(post("/api/posts").with(loggedInAs(author.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody.formatted(board.getId(), String.join(",", fileIds.subList(0, 5)), image.getId())))
                .andExpect(status().isCreated());

        var oversizedImage = new MockMultipartFile("file", "large.png", "image/png", PNG) {
            @Override
            public long getSize() {
                return 10 * mebibyte + 1;
            }
        };
        mvc.perform(multipart("/api/attachments").file(oversizedImage).param("isImage", "true")
                        .with(loggedInAs(author.getId())))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.code").value("IMAGE_SIZE_EXCEEDED"));
    }

    @Test
    void normalizesDecomposedKoreanFilenameAndDownloadsWithUtf8() throws Exception {
        var author = saveUser("unicode-writer", Role.WRITER);
        var filename = "한글 첨부.txt";
        var bytes = "첨부파일 내용".getBytes(StandardCharsets.UTF_8);
        var file = new MockMultipartFile("file", Normalizer.normalize(filename, Normalizer.Form.NFD),
                "text/plain", bytes);
        var upload = mvc.perform(multipart("/api/attachments").file(file).param("isImage", "false")
                        .with(loggedInAs(author.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.attachment.originalFilename").value(filename))
                .andReturn();
        String url = JsonPath.read(upload.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.url");
        mvc.perform(get(url).with(loggedInAs(author.getId())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString(
                        "filename*=UTF-8''%ED%95%9C%EA%B8%80%20%EC%B2%A8%EB%B6%80.txt")))
                .andExpect(content().bytes(bytes));
    }

    @ParameterizedTest
    @ValueSource(strings = {"jpeg", "png"})
    void imageUploadAppliesExifOrientationBeforeRemovingMetadata(String format) throws Exception {
        var author = saveUser(format + "-orientation", Role.WRITER);
        var original = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
        var graphics = original.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, 20, 20);
        graphics.setColor(Color.BLUE);
        graphics.fillRect(20, 0, 20, 20);
        graphics.dispose();

        var buffer = new ByteArrayOutputStream();
        ImageIO.write(original, format, buffer);
        var encoded = buffer.toByteArray();
        var tiff = HexFormat.of().parseHex("49492a0008000000010012010300010000000600000000000000");
        boolean jpeg = "jpeg".equals(format);
        var input = jpeg ? jpegWithExif(encoded, tiff) : pngWithChunk(encoded, 33, "eXIf", tiff);

        var file = new MockMultipartFile("file", "portrait." + format, "image/" + format, input);
        var result = mvc.perform(multipart("/api/attachments").file(file).param("isImage", "true")
                        .with(loggedInAs(author.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        String id = JsonPath.read(result.getResponse().getContentAsString(), "$.data.attachment.id");
        var attachment = attachmentRepository.findById(id).orElseThrow();
        var bytes = Files.readAllBytes(storageDirectory.resolve(attachment.getStorageKey()));
        var cleaned = ImageIO.read(new ByteArrayInputStream(bytes));

        assertThat(new String(bytes, StandardCharsets.ISO_8859_1)).doesNotContain(jpeg ? "Exif" : "eXIf");
        assertThat(cleaned.getWidth()).isEqualTo(20);
        assertThat(cleaned.getHeight()).isEqualTo(40);
        assertThat(new Color(cleaned.getRGB(10, 8)).getRed()).isGreaterThan(220);
        assertThat(new Color(cleaned.getRGB(10, 32)).getBlue()).isGreaterThan(220);
    }

    private static byte[] jpegWithExif(byte[] jpeg, byte[] tiff) throws Exception {
        var input = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(input)) {
            output.write(jpeg, 0, 2);
            output.writeShort(0xffe1);
            output.writeShort(tiff.length + 8);
            output.writeBytes("Exif\0\0");
            output.write(tiff);
            output.write(jpeg, 2, jpeg.length - 2);
        }
        return input.toByteArray();
    }

    @Test
    void imageUsesDetectedMimeTypeAndBecomesPublicWhenPublished() throws Exception {
        var author = saveUser("image-writer", Role.WRITER);
        var board = boardRepository.save(new Board("공개 글", "image-board", author.getId(), true));
        var png = pngWithLocationMetadata();
        var file = new MockMultipartFile("file", "photo.PNG", "application/octet-stream", png);
        var result = mvc.perform(multipart("/api/attachments").file(file).param("isImage", "true")
                        .with(loggedInAs(author.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.url").exists())
                .andReturn();
        String url = JsonPath.read(result.getResponse().getContentAsString(), "$.data.url");
        String id = JsonPath.read(result.getResponse().getContentAsString(), "$.data.attachment.id");
        var attachment = attachmentRepository.findById(id).orElseThrow();
        assertThat(attachment.getContentType()).isEqualTo("image/png");
        assertThat(attachment.getCreatedAt()).isNotNull();
        var stored = Files.readAllBytes(storageDirectory.resolve(attachment.getStorageKey()));
        assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("private-location");
        assertThat(attachment.getSizeBytes()).isEqualTo(stored.length);
        Number reportedSize = JsonPath.read(result.getResponse().getContentAsString(),
                "$.data.attachment.sizeBytes");
        assertThat(reportedSize.longValue()).isEqualTo(stored.length);
        var original = ImageIO.read(new ByteArrayInputStream(png));
        var cleaned = ImageIO.read(new ByteArrayInputStream(stored));
        assertThat(cleaned.getRGB(0, 0)).isEqualTo(original.getRGB(0, 0));

        mvc.perform(get(url)).andExpect(status().isNotFound());
        mvc.perform(get(url).with(loggedInAs(author.getId())))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("Content-Disposition", startsWith("inline")))
                .andExpect(content().bytes(stored));

        mvc.perform(post("/api/posts").with(loggedInAs(author.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"board_id":"%d","title":"이미지 글","content":"<img src='%s'>"}
                                """.formatted(board.getId(), url)))
                .andExpect(status().isCreated());
        var publicResponse = mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("public")))
                .andExpect(header().string("Cache-Control", containsString("no-cache")))
                .andExpect(header().exists("ETag"))
                .andExpect(content().bytes(stored))
                .andReturn();
        var etag = publicResponse.getResponse().getHeader("ETag");
        mvc.perform(get(url).header("If-None-Match", etag))
                .andExpect(status().isNotModified())
                .andExpect(content().string(""));

        var post = postRepository.findAll().stream()
                .filter(entry -> entry.getTitle().equals("이미지 글")).findFirst().orElseThrow();
        mvc.perform(delete("/api/posts/{id}", post.getId()).with(loggedInAs(author.getId())))
                .andExpect(status().isOk());
        mvc.perform(get(url).header("If-None-Match", etag)).andExpect(status().isNotFound());
    }

    private static byte[] pngWithLocationMetadata() throws Exception {
        var text = "Location\0private-location".getBytes(StandardCharsets.ISO_8859_1);
        return pngWithChunk(PNG, PNG.length - 12, "tEXt", text);
    }

    private static byte[] pngWithChunk(byte[] png, int offset, String chunkType, byte[] data) throws Exception {
        var bytes = new ByteArrayOutputStream();
        var output = new DataOutputStream(bytes);
        var type = chunkType.getBytes(StandardCharsets.US_ASCII);
        var crc = new CRC32();
        crc.update(type);
        crc.update(data);
        output.write(png, 0, offset);
        output.writeInt(data.length);
        output.write(type);
        output.write(data);
        output.writeInt((int) crc.getValue());
        output.write(png, offset, png.length - offset);
        return bytes.toByteArray();
    }

    @Test
    void nonImageFilesAreDownloadedAndCannotBeDeclaredImages() throws Exception {
        var author = saveUser("file-writer", Role.WRITER);
        var file = new MockMultipartFile("file", "notes.txt", "text/plain", "Notes".getBytes(StandardCharsets.UTF_8));

        mvc.perform(multipart("/api/attachments").file(file).param("isImage", "true")
                        .with(loggedInAs(author.getId())))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("FILE_MIME_TYPE_NOT_ALLOWED"));
        var result = mvc.perform(multipart("/api/attachments").file(file).param("isImage", "false")
                        .with(loggedInAs(author.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        String url = JsonPath.read(result.getResponse().getContentAsString(), "$.data.url");
        mvc.perform(get(url).with(loggedInAs(author.getId())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", startsWith("attachment")))
                .andExpect(content().string("Notes"));

        var publicBoard = boardRepository.save(new Board("공개 파일", "public-file-board", author.getId(), true));
        var privateBoard = boardRepository.save(new Board("비공개 파일", "private-file-board", author.getId(), false));
        var admin = saveUser("file-admin", Role.ADMIN);
        mvc.perform(post("/api/posts").with(loggedInAs(author.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"board_id":"%d","title":"첨부파일 글","content":"<p><a href='%s'>Notes</a></p>"}
                                """.formatted(publicBoard.getId(), url)))
                .andExpect(status().isCreated());
        var etag = mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(header().exists("ETag"))
                .andReturn().getResponse().getHeader("ETag");

        var post = postRepository.findAll().stream()
                .filter(entry -> entry.getTitle().equals("첨부파일 글")).findFirst().orElseThrow();
        mvc.perform(patch("/api/posts/{id}", post.getId()).with(loggedInAs(admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"board_id\":\"%d\"}".formatted(privateBoard.getId())))
                .andExpect(status().isOk());
        mvc.perform(get(url).header("If-None-Match", etag)).andExpect(status().isNotFound());
        mvc.perform(get(url).with(loggedInAs(author.getId()))).andExpect(status().isNotFound());
        mvc.perform(get(url).header("If-None-Match", etag).with(loggedInAs(admin.getId())))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void publishingOnePostMakesAllItsUploadedImagesAndFilesAvailable() throws Exception {
        var author = saveUser("multi-writer", Role.WRITER);
        var board = boardRepository.save(new Board("여러 첨부파일", "multi-attachments", author.getId(), true));
        var urls = new ArrayList<String>();
        var ids = new ArrayList<String>();
        var body = new StringBuilder();
        for (int index = 0; index < 5; index++) {
            boolean image = index < 2;
            var filename = image ? "photo-" + index + ".png" : "notes-" + index + ".txt";
            var type = image ? "image/png" : "text/plain";
            var bytes = image ? PNG : "Notes".getBytes(StandardCharsets.UTF_8);
            var result = mvc.perform(multipart("/api/attachments")
                            .file(new MockMultipartFile("file", filename, type, bytes))
                            .param("isImage", String.valueOf(image)).with(loggedInAs(author.getId())))
                    .andExpect(status().isCreated())
                    .andReturn();
            String url = JsonPath.read(result.getResponse().getContentAsString(), "$.data.url");
            urls.add(url);
            ids.add(JsonPath.read(result.getResponse().getContentAsString(), "$.data.attachment.id"));
            if (index < 4) {
                body.append(image ? "<img src='%s'>".formatted(url) : "<p><a href='%s'>%s</a></p>".formatted(url, filename));
            }
        }

        mvc.perform(post("/api/posts").with(loggedInAs(author.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"board_id":"%d","title":"여러 파일이 있는 글","content":"%s",
                                 "image_ids":["%s","%s"],"file_ids":["%s","%s"],"cover_image_id":"%s"}
                                """.formatted(board.getId(), body, ids.get(0), ids.get(1),
                                ids.get(2), ids.get(3), ids.get(1))))
                .andExpect(status().isCreated());

        var post = postRepository.findAll().stream()
                .filter(entry -> entry.getTitle().equals("여러 파일이 있는 글")).findFirst().orElseThrow();
        assertThat(post.getCoverImage().getId()).isEqualTo(ids.get(1));

        assertThat(urls).doesNotHaveDuplicates();
        for (var url : urls.subList(0, 4)) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
        mvc.perform(get(urls.get(4))).andExpect(status().isNotFound());

        mvc.perform(patch("/api/posts/{id}", post.getId()).with(loggedInAs(author.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"<img src='%s'><p><a href='%s'>Notes</a></p>",
                                 "image_ids":["%s"],"file_ids":["%s"],"cover_image_id":"%s"}
                                """.formatted(urls.get(0), urls.get(4), ids.get(0), ids.get(4), ids.get(0))))
                .andExpect(status().isOk());
        assertThat(postRepository.findById(post.getId()).orElseThrow().getCoverImage().getId())
                .isEqualTo(ids.get(0));
        mvc.perform(get(urls.get(0))).andExpect(status().isOk());
        mvc.perform(get(urls.get(4))).andExpect(status().isOk());
        for (var url : urls.subList(1, 4)) {
            mvc.perform(get(url)).andExpect(status().isNotFound());
        }

        mvc.perform(patch("/api/posts/{id}", post.getId()).with(loggedInAs(author.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"<p>본문</p>","image_ids":[],"file_ids":[],"cover_image_id":null}
                                """))
                .andExpect(status().isOk());
        assertThat(postRepository.findById(post.getId()).orElseThrow().getCoverImage()).isNull();
        mvc.perform(get(urls.get(0))).andExpect(status().isNotFound());
        mvc.perform(get(urls.get(4))).andExpect(status().isNotFound());
    }

    @Test
    void rollingBackAnUploadRemovesTheStoredFile() {
        var author = saveUser("rollback-writer", Role.WRITER);
        var file = new MockMultipartFile("file", "rollback.txt", "text/plain",
                "Rollback".getBytes(StandardCharsets.UTF_8));

        var result = new TransactionTemplate(transactionManager).execute(transaction -> {
            var response = attachmentService.create(new CreateAttachmentRequestDto(file, false),
                    new AuthenticatedUser(author.getId(), author.getUsername()));
            var attachment = attachmentRepository.findById(response.attachment().id()).orElseThrow();
            assertThat(storageDirectory.resolve(attachment.getStorageKey())).exists();
            transaction.setRollbackOnly();
            return attachment;
        });

        assertThat(result).isNotNull();
        assertThat(storageDirectory.resolve(result.getStorageKey())).doesNotExist();
        assertThat(attachmentRepository.existsById(result.getId())).isFalse();
    }

    private User saveUser(String name, Role role) {
        var user = new User(name, "test-hash");
        user.setRole(role);
        return userRepository.save(user);
    }
}
