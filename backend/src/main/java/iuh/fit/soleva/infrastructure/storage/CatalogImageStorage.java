package iuh.fit.soleva.infrastructure.storage;

import iuh.fit.soleva.core.service.CatalogException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Component
public class CatalogImageStorage {
    public static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final long MAX_PIXELS = 25_000_000;
    private static final String KEY = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg|webp)";
    private static final String CATALOG_PATH = "theo-danh-muc/[a-z0-9]+(?:-[a-z0-9]+)*/(?:[A-Z0-9]+|[a-z0-9]+(?:-[a-z0-9]+)*)_[a-z0-9]+(?:-[a-z0-9]+)*\\.(png|jpg|webp)";
    private static final String IMAGE_INDEX = ".catalog-200-images.properties";
    private final Path root;
    private volatile long indexMtime = -1L;
    private volatile Properties cachedIndex = new Properties();

    public CatalogImageStorage(@Value("${app.catalog.storage-root:./uploads/catalog}") String location) {
        try {
            Path requested = Path.of(location).toAbsolutePath().normalize();
            Files.createDirectories(requested);
            root = requested.toRealPath();
        } catch (IOException ex) { throw new IllegalStateException("Không mở được thư mục ảnh catalog.", ex); }
    }

    public record Stored(String key, String contentType, long byteSize, int width, int height) {}
    public record Media(byte[] bytes, String contentType) {}
    public record ValidatedImage(byte[] bytes, String contentType, int width, int height) {}

    public Stored store(MultipartFile file) {
        return writeValidated(validate(file));
    }

    /** Persist a customer-uploaded search/outfit photo with search-grade validation. */
    public Stored storeSearchImage(MultipartFile file) {
        return writeValidated(validateCustomerImage(file, "Vui lòng chọn ảnh để tìm kiếm."));
    }

    /** Persist a customer-uploaded exchange/return evidence photo (PNG/JPEG/WebP, max 8 MB). */
    public Stored storeEvidenceImage(MultipartFile file) {
        return writeValidated(validateCustomerImage(file, "Vui lòng chọn ảnh minh chứng."));
    }

    /** Check whether an uploaded UUID media key exists in managed storage. */
    public boolean existsUploaded(String key) {
        if (key == null || !key.matches(KEY)) return false;
        try {
            Path path = uploadPath(key);
            return Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(path);
        } catch (CatalogException ex) {
            return false;
        }
    }

    private Stored writeValidated(ValidatedImage image) {
        String ext = image.contentType().equals("image/jpeg") ? "jpg" : image.contentType().substring(6);
        String key = UUID.randomUUID() + "." + ext;
        try {
            Path path = uploadPath(key);
            Files.createDirectories(path.getParent());
            safePath(root.relativize(path).toString());
            Files.write(path, image.bytes(), StandardOpenOption.CREATE_NEW);
        }
        catch (IOException ex) { throw new CatalogException(503, "STORAGE_UNAVAILABLE", "Không lưu được ảnh, hãy thử lại."); }
        return new Stored(key, image.contentType(), image.bytes().length, image.width(), image.height());
    }

    /** Decode and validate without persisting an uploaded search image. */
    public ValidatedImage validate(MultipartFile file) {
        if (file == null) throw invalid("Vui lòng chọn ảnh để tìm kiếm.");
        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank() || filename.length() > 200
                || filename.contains("/") || filename.contains("\\") || filename.contains(":")
                || filename.chars().anyMatch(Character::isISOControl)) throw invalid("Tên file không hợp lệ.");
        String ext = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (ext.equals("jpeg")) ext = "jpg";
        if (!Set.of("png", "jpg", "webp").contains(ext)) throw invalid("Chỉ nhận PNG, JPEG và WebP.");
        if (file.getSize() > MAX_BYTES) throw tooLarge();
        byte[] bytes;
        try (InputStream stream = file.getInputStream()) { bytes = stream.readNBytes(MAX_BYTES + 1); }
        catch (IOException ex) { throw invalid("Không đọc được file ảnh."); }
        if (bytes.length > MAX_BYTES) throw tooLarge();
        if (bytes.length == 0) throw invalid("File ảnh rỗng.");
        int width;
        int height;
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid("Nội dung file không phải ảnh hợp lệ.");
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT).replace("jpeg", "jpg");
                if (!format.equals(ext)) throw invalid("Đuôi file không khớp nội dung ảnh.");
                checkEnd(bytes, ext);
                width = reader.getWidth(0);
                height = reader.getHeight(0);
                if (width < 1 || height < 1 || (long) width * height > MAX_PIXELS) throw invalid("Ảnh vượt quá 25 triệu điểm ảnh.");
                if (reader.read(0) == null) throw invalid("Không giải mã được ảnh.");
            } finally { reader.dispose(); }
        } catch (IOException | IllegalArgumentException ex) { throw invalid("File ảnh bị hỏng hoặc không được hỗ trợ."); }
        return new ValidatedImage(bytes, type(ext), width, height);
    }

    /** Decode and validate a customer search photo without enforcing filename extensions or strict trailing-byte layouts. */
    public ValidatedImage validateSearchImage(MultipartFile file) {
        return validateCustomerImage(file, "Vui lòng chọn ảnh để tìm kiếm.");
    }

    private ValidatedImage validateCustomerImage(MultipartFile file, String emptyMessage) {
        if (file == null) throw invalid(emptyMessage);
        String filename = file.getOriginalFilename();
        if (filename != null && (filename.length() > 200
                || filename.contains("/") || filename.contains("\\") || filename.contains(":")
                || filename.chars().anyMatch(Character::isISOControl))) {
            throw invalid("Tên file không hợp lệ.");
        }
        if (file.getSize() > MAX_BYTES) throw tooLarge();
        byte[] bytes;
        try (InputStream stream = file.getInputStream()) { bytes = stream.readNBytes(MAX_BYTES + 1); }
        catch (IOException ex) { throw invalid("Không đọc được file ảnh."); }
        if (bytes.length > MAX_BYTES) throw tooLarge();
        if (bytes.length == 0) throw invalid("File ảnh rỗng.");
        String format;
        int width;
        int height;
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid("Nội dung file không phải ảnh hợp lệ.");
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                format = reader.getFormatName().toLowerCase(Locale.ROOT).replace("jpeg", "jpg");
                if (!Set.of("png", "jpg", "webp").contains(format)) throw invalid("Chỉ nhận PNG, JPEG và WebP.");
                checkSearchImageIntegrity(bytes, format);
                width = reader.getWidth(0);
                height = reader.getHeight(0);
                if (width < 1 || height < 1 || (long) width * height > MAX_PIXELS) throw invalid("Ảnh vượt quá 25 triệu điểm ảnh.");
                if (reader.read(0) == null) throw invalid("Không giải mã được ảnh.");
            } finally { reader.dispose(); }
        } catch (IOException | IllegalArgumentException ex) { throw invalid("File ảnh bị hỏng hoặc không được hỗ trợ."); }
        return new ValidatedImage(bytes, type(format), width, height);
    }

    public Media read(String key) {
        Path path = resolve(key);
        try {
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(path)) throw missing();
            return new Media(Files.readAllBytes(path), type(key.substring(key.lastIndexOf('.') + 1)));
        } catch (IOException ex) { throw missing(); }
    }

    // Chỉ gọi cho UUID vừa tạo trong transaction bị rollback; ảnh đã commit luôn được giữ cho snapshot đơn.
    public void discardNewUpload(String key) {
        if (key == null || !key.matches(KEY)) throw missing();
        try { Files.deleteIfExists(uploadPath(key)); } catch (IOException ignored) { /* orphan có thể dọn ngoại tuyến */ }
    }

    private Path resolve(String key) {
        if (key == null || !key.matches(KEY)) throw missing();
        Path index = root.resolve(IMAGE_INDEX).normalize();
        if (Files.isRegularFile(index, LinkOption.NOFOLLOW_LINKS)) {
            Properties aliases = loadIndex(index);
            String relative = aliases.getProperty(key);
            if (relative != null) {
                if (!relative.matches(CATALOG_PATH)
                        || !relative.endsWith(key.substring(key.lastIndexOf('.')))) throw missing();
                return safePath(relative);
            }
        }
        Path uploaded = uploadPath(key);
        if (Files.exists(uploaded, LinkOption.NOFOLLOW_LINKS)) return uploaded;
        // Compatibility for older uploads until they are migrated.
        return safePath(key);
    }

    private Properties loadIndex(Path index) {
        try {
            long mtime = Files.getLastModifiedTime(index, LinkOption.NOFOLLOW_LINKS).toMillis();
            if (mtime == indexMtime) return cachedIndex;
            synchronized (this) {
                if (mtime == indexMtime) return cachedIndex;
                Properties loaded = new Properties();
                try (Reader reader = Files.newBufferedReader(index, StandardCharsets.UTF_8)) {
                    loaded.load(reader);
                }
                cachedIndex = loaded;
                indexMtime = mtime;
                return loaded;
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw missing();
        }
    }

    private Path uploadPath(String key) {
        return safePath("theo-danh-muc/tai-len/" + key);
    }

    private Path safePath(String relative) {
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root) || path.equals(root)) throw missing();
        Path current = root;
        for (Path part : root.relativize(path)) {
            current = current.resolve(part);
            if (Files.isSymbolicLink(current)) throw missing();
            try {
                if (Files.exists(current, LinkOption.NOFOLLOW_LINKS)
                        && !current.toRealPath().startsWith(root)) throw missing();
            } catch (IOException ex) { throw missing(); }
        }
        return path;
    }

    private void checkEnd(byte[] b, String ext) {
        int n = b.length;
        boolean valid = switch (ext) {
            case "jpg" -> n >= 4 && (b[n - 2] & 255) == 255 && (b[n - 1] & 255) == 217;
            case "png" -> n >= 12 && Arrays.equals(Arrays.copyOfRange(b, n - 12, n),
                    new byte[]{0, 0, 0, 0, 73, 69, 78, 68, (byte)174, 66, 96, (byte)130});
            case "webp" -> n >= 12 && (8L + Integer.toUnsignedLong((b[4] & 255) | (b[5] & 255) << 8
                    | (b[6] & 255) << 16 | (b[7] & 255) << 24)) == n;
            default -> false;
        };
        if (!valid) throw invalid("Ảnh bị cắt cụt hoặc có nội dung dư không hợp lệ.");
    }

    private void checkSearchImageIntegrity(byte[] b, String format) {
        int n = b.length;
        boolean valid = switch (format) {
            case "jpg" -> n >= 4 && (b[0] & 255) == 0xFF && (b[1] & 255) == 0xD8 && containsJpegEoi(b);
            case "png" -> containsPngIend(b);
            case "webp" -> n >= 12 && (8L + Integer.toUnsignedLong((b[4] & 255) | (b[5] & 255) << 8
                    | (b[6] & 255) << 16 | (b[7] & 255) << 24)) <= n;
            default -> false;
        };
        if (!valid) throw invalid("Ảnh bị cắt cụt hoặc không hợp lệ.");
    }

    private static boolean containsJpegEoi(byte[] b) {
        for (int i = 2; i < b.length - 1; i++) {
            if ((b[i] & 255) == 0xFF && (b[i + 1] & 255) == 0xD9) return true;
        }
        return false;
    }

    private static boolean containsPngIend(byte[] b) {
        byte[] iend = {0, 0, 0, 0, 73, 69, 78, 68, (byte) 174, 66, 96, (byte) 130};
        for (int i = 8; i <= b.length - iend.length; i++) {
            if (Arrays.equals(b, i, i + iend.length, iend, 0, iend.length)) return true;
        }
        return false;
    }

    private String type(String ext) { return ext.equals("jpg") ? "image/jpeg" : "image/" + ext; }
    private CatalogException invalid(String message) { return new CatalogException(400, "INVALID_IMAGE", message); }
    private CatalogException missing() { return new CatalogException(404, "MEDIA_NOT_FOUND", "Không tìm thấy ảnh."); }
    private CatalogException tooLarge() { return new CatalogException(413, "IMAGE_TOO_LARGE", "Mỗi ảnh tối đa 8 MB."); }
}
