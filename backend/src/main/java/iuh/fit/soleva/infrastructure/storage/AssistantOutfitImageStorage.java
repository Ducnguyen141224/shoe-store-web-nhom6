package iuh.fit.soleva.infrastructure.storage;

import iuh.fit.soleva.core.service.CatalogException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/** Separate private storage; filenames alone never grant access to another user's photo. */
@Component
public class AssistantOutfitImageStorage {
    private final Path root;
    public AssistantOutfitImageStorage(@Value("${app.ai.outfit.storage-root:./assistant-private/outfits}") String location) {
        root = Path.of(location).toAbsolutePath().normalize();
    }

    public CatalogImageStorage.Stored store(long userId, MultipartFile file) {
        return new CatalogImageStorage(owner(userId).toString()).storeSearchImage(file);
    }

    public CatalogImageStorage.Media read(long userId, String key) {
        Path directory = owner(userId);
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(directory)) throw missing();
        return new CatalogImageStorage(directory.toString()).read(key);
    }

    /** The AI gets resized pixels as PNG, without the original photo metadata. */
    public byte[] visionPng(long userId, String key) {
        byte[] bytes = read(userId, key).bytes();
        try {
            var source = ImageIO.read(new ByteArrayInputStream(bytes));
            if (source == null) throw missing();
            double scale = Math.min(1, 1280d / Math.max(source.getWidth(), source.getHeight()));
            int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
            int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
            var output = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            var graphics = output.createGraphics();
            try {
                graphics.setColor(Color.WHITE); graphics.fillRect(0, 0, width, height);
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                graphics.drawImage(source, 0, 0, width, height, null);
            } finally { graphics.dispose(); }
            var encoded = new ByteArrayOutputStream(); ImageIO.write(output, "png", encoded); return encoded.toByteArray();
        } catch (IOException error) { throw missing(); }
    }

    private Path owner(long userId) {
        if (userId <= 0) throw missing();
        Path directory = root.resolve(Long.toString(userId)).normalize();
        if (!directory.getParent().equals(root) || Files.isSymbolicLink(root) || Files.isSymbolicLink(directory)) throw missing();
        return directory;
    }

    private CatalogException missing() { return new CatalogException(404, "OUTFIT_IMAGE_NOT_FOUND", "Không tìm thấy ảnh outfit của bạn."); }
}
