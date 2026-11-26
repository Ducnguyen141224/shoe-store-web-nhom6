package iuh.fit.soleva.infrastructure.ai;

import iuh.fit.soleva.core.entity.ProductImage;
import iuh.fit.soleva.core.repository.ProductImageRepository;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage.ValidatedImage;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Perceptual, template-correlation (ZNCC), and cryptographic matcher against the shop's own product images:
 * - Tier 1: 100% deterministic match on exact bytes, re-encoded/resized images, and webpage card screenshots
 *   (including mix-blend-multiply tinted backgrounds, category badges, color-swatch footers, and white-on-white shoes).
 * - Tier 2: Continuous visual similarity scores [0..1] + dominant shoe colors for closest-match ranking.
 */
@Component
public class CatalogImageMatcher {
    private static final double EXACT_STRUCT_THRESHOLD = 0.88;
    private static final double EXACT_ZNCC_THRESHOLD = 0.90;
    private static final double EXACT_COLOR_THRESHOLD = 0.86;
    private static final double EXACT_COMBINED_THRESHOLD = 0.89;
    private static final double MAX_ASPECT_LOG_DIFF = 0.36;

    private final ProductImageRepository productImages;
    private final CatalogImageStorage storage;
    private final ConcurrentHashMap<String, VisualSignature> signatureCache = new ConcurrentHashMap<>();

    public CatalogImageMatcher(ProductImageRepository productImages, CatalogImageStorage storage) {
        this.productImages = productImages;
        this.storage = storage;
    }

    public record ShopImageMatch(
            List<Long> productIds,
            String productName,
            String colorName,
            double score,
            boolean exactBytes
    ) { }

    public record DominantColors(String primaryColor, String secondaryColor) { }

    public record VisualSignature(byte[] sha256, FrameFeatures full, FrameFeatures shoeBox) { }

    public record FrameFeatures(
            long hGrad,
            long vGrad,
            long aHash,
            float[] lum18,
            float[] spatialRgb,
            float[] fgColorHist,
            double aspect
    ) { }

    private record Similarity(double combined, double structSim, double zncc, double colorSim, double aspectDiff, boolean exactBytes) { }

    @Transactional(readOnly = true)
    public Optional<ShopImageMatch> findExactShopMatch(ValidatedImage uploaded) {
        VisualSignature querySig = computeSignature(uploaded.bytes());
        if (querySig == null) return Optional.empty();

        List<ProductImage> candidates = productImages.findAllForVisibleProducts();
        if (candidates.isEmpty()) return Optional.empty();
        warmSignatures(candidates);

        ProductImage bestFileImg = null;
        Similarity bestFileSim = null;

        Byte bestSpriteIdx = null;
        Similarity bestSpriteSim = null;
        List<ProductImage> spriteMatches = new ArrayList<>();

        for (ProductImage img : candidates) {
            VisualSignature candidateSig = loadSignature(img);
            if (candidateSig == null) continue;
            Similarity sim = compare(querySig, candidateSig);
            if (!isExactMatch(sim)) continue;

            if ("LOCAL_SPRITE".equals(img.getMediaKind())) {
                if (bestSpriteSim == null || sim.combined() > bestSpriteSim.combined() + 1e-6) {
                    bestSpriteSim = sim;
                    bestSpriteIdx = img.getSpriteIndex();
                    spriteMatches.clear();
                    spriteMatches.add(img);
                } else if (Objects.equals(bestSpriteIdx, img.getSpriteIndex())) {
                    spriteMatches.add(img);
                }
            } else {
                if (bestFileSim == null
                        || (sim.exactBytes() && !bestFileSim.exactBytes())
                        || (sim.exactBytes() == bestFileSim.exactBytes() && sim.combined() > bestFileSim.combined())) {
                    bestFileSim = sim;
                    bestFileImg = img;
                }
            }
        }

        if (bestFileImg != null) {
            String colorName = bestFileImg.getColor() != null && bestFileImg.getColor().isActive()
                    ? bestFileImg.getColor().getName() : null;
            return Optional.of(new ShopImageMatch(
                    List.of(bestFileImg.getProduct().getId()),
                    bestFileImg.getProduct().getName(),
                    colorName,
                    bestFileSim.combined(),
                    bestFileSim.exactBytes()
            ));
        }

        if (bestSpriteSim != null && !spriteMatches.isEmpty()) {
            List<Long> ids = spriteMatches.stream().map(i -> i.getProduct().getId()).distinct().toList();
            ProductImage first = spriteMatches.getFirst();
            String colorName = ids.size() == 1 && first.getColor() != null && first.getColor().isActive()
                    ? first.getColor().getName() : null;
            return Optional.of(new ShopImageMatch(
                    ids,
                    first.getProduct().getName(),
                    colorName,
                    bestSpriteSim.combined(),
                    bestSpriteSim.exactBytes()
            ));
        }

        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public Map<Long, Double> visualSimilarityByProduct(ValidatedImage uploaded) {
        VisualSignature querySig = computeSignature(uploaded.bytes());
        if (querySig == null) return Map.of();

        List<ProductImage> candidates = productImages.findAllForVisibleProducts();
        if (candidates.isEmpty()) return Map.of();
        warmSignatures(candidates);

        Map<Long, Double> scores = new HashMap<>();
        for (ProductImage img : candidates) {
            VisualSignature candidateSig = loadSignature(img);
            if (candidateSig == null) continue;
            double score = compare(querySig, candidateSig).combined();
            scores.merge(img.getProduct().getId(), score, Math::max);
        }
        return scores;
    }

    public DominantColors detectDominantColors(ValidatedImage uploaded) {
        VisualSignature sig = computeSignature(uploaded.bytes());
        if (sig == null) return new DominantColors(null, null);
        float[] hist = sig.shoeBox().fgColorHist();
        int first = -1, second = -1;
        float firstVal = 0.12f, secondVal = 0.10f;
        for (int i = 0; i < hist.length; i++) {
            if (hist[i] > firstVal) {
                second = first; secondVal = firstVal;
                first = i; firstVal = hist[i];
            } else if (hist[i] > secondVal) {
                second = i; secondVal = hist[i];
            }
        }
        return new DominantColors(binName(first), binName(second));
    }

    private static String binName(int bin) {
        return switch (bin) {
            case 0 -> "den";
            case 1, 2 -> "xam";
            case 3 -> "trang";
            case 4 -> "kem";
            case 5 -> "nau";
            case 6 -> "do";
            case 7 -> "cam";
            case 8 -> "vang";
            case 9, 10 -> "xanh la";
            case 11 -> "xanh navy";
            case 12 -> "xanh";
            case 13 -> "tim";
            case 14 -> "hong";
            default -> null;
        };
    }

    private void warmSignatures(List<ProductImage> candidates) {
        candidates.parallelStream().forEach(this::loadSignature);
    }

    private VisualSignature loadSignature(ProductImage img) {
        if ("LOCAL_SPRITE".equals(img.getMediaKind())) {
            if (img.getSpriteIndex() == null || img.getSpriteIndex() < 0 || img.getSpriteIndex() > 3) return null;
            Path sheet = findSpriteSheet();
            if (sheet == null) return null;
            long mtime;
            try { mtime = Files.getLastModifiedTime(sheet).toMillis(); }
            catch (IOException ex) { return null; }
            String cacheKey = "SPRITE:v2:" + sheet + ":" + mtime + ":" + img.getSpriteIndex();
            return signatureCache.computeIfAbsent(cacheKey, ignored -> computeSpriteSignature(sheet, img.getSpriteIndex()));
        }
        String cacheKey = "FILE:v2:" + img.getStorageKey() + ":" + img.getByteSize();
        VisualSignature cached = signatureCache.get(cacheKey);
        if (cached != null) return cached;
        try {
            byte[] bytes = storage.read(img.getStorageKey()).bytes();
            VisualSignature computed = computeSignature(bytes);
            if (computed != null) signatureCache.put(cacheKey, computed);
            return computed;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Path findSpriteSheet() {
        for (String candidate : List.of("../frontend/public/images/product-sheet.png", "frontend/public/images/product-sheet.png")) {
            Path p = Path.of(candidate).toAbsolutePath().normalize();
            if (Files.isRegularFile(p)) return p;
        }
        return null;
    }

    private static VisualSignature computeSpriteSignature(Path sheet, int spriteIndex) {
        try {
            BufferedImage fullSheet = ImageIO.read(sheet.toFile());
            if (fullSheet == null || fullSheet.getWidth() < 4 || fullSheet.getHeight() < 4) return null;
            int qw = fullSheet.getWidth() / 2;
            int qh = fullSheet.getHeight() / 2;
            int qx = (spriteIndex % 2) * qw;
            int qy = (spriteIndex / 2) * qh;
            BufferedImage sub = fullSheet.getSubimage(qx, qy, qw, qh);
            return computeSignatureFromImage(sha256(("SPRITE:" + spriteIndex + ":" + qw + "x" + qh).getBytes()), sub);
        } catch (IOException ex) {
            return null;
        }
    }

    public static VisualSignature computeSignature(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        try {
            BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(bytes));
            if (decoded == null || decoded.getWidth() < 2 || decoded.getHeight() < 2) return null;
            return computeSignatureFromImage(sha256(bytes), decoded);
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }

    private static VisualSignature computeSignatureFromImage(byte[] digest, BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int stepX = Math.max(1, w / 256);
        int stepY = Math.max(1, h / 256);
        int sw = (w + stepX - 1) / stepX;
        int sh = (h + stepY - 1) / stepY;

        int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
        int[] rArr = new int[sw * sh];
        int[] gArr = new int[sw * sh];
        int[] bArr = new int[sw * sh];
        for (int sy = 0; sy < sh; sy++) {
            int py = Math.min(h - 1, sy * stepY);
            for (int sx = 0; sx < sw; sx++) {
                int px = Math.min(w - 1, sx * stepX);
                int pixel = argb[py * w + px];
                int a = (pixel >>> 24) & 0xFF;
                int r = (pixel >>> 16) & 0xFF;
                int g = (pixel >>> 8) & 0xFF;
                int b = pixel & 0xFF;
                int idx = sy * sw + sx;
                rArr[idx] = (r * a + 255 * (255 - a)) / 255;
                gArr[idx] = (g * a + 255 * (255 - a)) / 255;
                bArr[idx] = (b * a + 255 * (255 - a)) / 255;
            }
        }

        // Step 1: If this is a webpage card screenshot (white outer margin / bottom swatch bar around a shaded photo box),
        // unwrap to the inner photo container first.
        int[] cardBox = unwrapCardContainer(rArr, gArr, bArr, sw, sh);
        int bx0 = cardBox[0], by0 = cardBox[1], bw = cardBox[2], bh = cardBox[3];

        // Step 2: Estimate container background color (ignoring corner badge/icon zones) and white-balance if light background
        // to mathematically invert CSS mix-blend-multiply (#F2F1EC / #F4F4F6 -> #FFFFFF).
        int[] bg = estimatePhotoBackground(rArr, gArr, bArr, sw, bx0, by0, bw, bh);
        boolean lightStudioBg = bg[3] == 1 && bg[0] >= 195 && bg[1] >= 195 && bg[2] >= 195;

        int[] nr = new int[bw * bh];
        int[] ng = new int[bw * bh];
        int[] nb = new int[bw * bh];
        for (int y = 0; y < bh; y++) {
            for (int x = 0; x < bw; x++) {
                int src = (by0 + y) * sw + (bx0 + x);
                int dst = y * bw + x;
                if (lightStudioBg) {
                    nr[dst] = Math.min(255, Math.round(rArr[src] * 255f / Math.max(1, bg[0])));
                    ng[dst] = Math.min(255, Math.round(gArr[src] * 255f / Math.max(1, bg[1])));
                    nb[dst] = Math.min(255, Math.round(bArr[src] * 255f / Math.max(1, bg[2])));
                } else {
                    nr[dst] = rArr[src];
                    ng[dst] = gArr[src];
                    nb[dst] = bArr[src];
                }
            }
        }

        int refBgR = lightStudioBg ? 255 : bg[0];
        int refBgG = lightStudioBg ? 255 : bg[1];
        int refBgB = lightStudioBg ? 255 : bg[2];
        boolean uniformBg = bg[3] == 1;

        FrameFeatures full = extractFeatures(nr, ng, nb, bw, bh, 0, 0, bw, bh, refBgR, refBgG, refBgB, uniformBg);
        FrameFeatures shoeBox = full;

        if (uniformBg && bw >= 12 && bh >= 12) {
            int[] isolated = isolateShoeConnectedComponent(nr, ng, nb, bw, bh, refBgR, refBgG, refBgB);
            if (isolated != null) {
                shoeBox = extractFeatures(nr, ng, nb, bw, bh,
                        isolated[0], isolated[1], isolated[2], isolated[3],
                        refBgR, refBgG, refBgB, true);
            }
        }
        return new VisualSignature(digest, full, shoeBox);
    }

    /**
     * Detects an inner shaded product-card photo container (e.g. #F2F1EC on HomePage or #F4F4F6 on ProductsPage)
     * surrounded by white card margins or followed by a white swatch/text footer bar.
     */
    private static int[] unwrapCardContainer(int[] rArr, int[] gArr, int[] bArr, int sw, int sh) {
        if (sw < 24 || sh < 24) return new int[]{0, 0, sw, sh};

        // Check row-by-row if there is an inner shaded container (#F2F1EC / #F4F4F6) whose LEFT and RIGHT background margins
        // are shaded (<= 249), distinguishing a tinted card container from a shoe sitting on a pure #FFFFFF studio canvas.
        boolean[] shadedRow = new boolean[sh];
        for (int y = 0; y < sh; y++) {
            int shadedLeft = 0, cntLeft = 0;
            for (int x = sw / 20; x < sw / 5; x++) {
                int idx = y * sw + x;
                cntLeft++;
                if ((rArr[idx] <= 249 || gArr[idx] <= 249 || bArr[idx] <= 249)
                        && rArr[idx] >= 210 && gArr[idx] >= 210 && bArr[idx] >= 205) {
                    shadedLeft++;
                }
            }
            int shadedRight = 0, cntRight = 0;
            for (int x = sw - sw / 5; x < sw - sw / 20; x++) {
                int idx = y * sw + x;
                cntRight++;
                if ((rArr[idx] <= 249 || gArr[idx] <= 249 || bArr[idx] <= 249)
                        && rArr[idx] >= 210 && gArr[idx] >= 210 && bArr[idx] >= 205) {
                    shadedRight++;
                }
            }
            if (cntLeft > 0 && cntRight > 0
                    && (double) shadedLeft / cntLeft >= 0.55
                    && (double) shadedRight / cntRight >= 0.55) {
                shadedRow[y] = true;
            }
        }

        // Find longest contiguous run of shaded rows (the photo container, excluding bottom white swatch/title bar)
        int bestY0 = 0, bestLen = 0, curY0 = -1, curLen = 0;
        for (int y = 0; y < sh; y++) {
            if (shadedRow[y]) {
                if (curLen == 0) curY0 = y;
                curLen++;
                if (curLen > bestLen) { bestLen = curLen; bestY0 = curY0; }
            } else {
                curLen = 0;
            }
        }

        if (bestLen < sh * 0.45 || bestLen >= sh * 0.97) {
            return new int[]{0, 0, sw, sh};
        }

        int y0 = bestY0;
        int y1 = bestY0 + bestLen - 1;

        // Similarly trim pure-white left/right card margins within [y0..y1]
        int x0 = 0;
        while (x0 < sw / 4 && isMostlyPureWhiteCol(rArr, gArr, bArr, sw, x0, y0, y1)) x0++;
        int x1 = sw - 1;
        while (x1 > sw - sw / 4 && isMostlyPureWhiteCol(rArr, gArr, bArr, sw, x1, y0, y1)) x1--;

        int rw = x1 - x0 + 1;
        int rh = y1 - y0 + 1;
        if (rw < sw * 0.50 || rh < sh * 0.45) return new int[]{0, 0, sw, sh};
        return new int[]{x0, y0, rw, rh};
    }

    private static boolean isMostlyPureWhiteCol(int[] rArr, int[] gArr, int[] bArr, int sw, int x, int y0, int y1) {
        int pureWhite = 0;
        int total = y1 - y0 + 1;
        for (int y = y0; y <= y1; y++) {
            int idx = y * sw + x;
            if (rArr[idx] >= 251 && gArr[idx] >= 251 && bArr[idx] >= 251) pureWhite++;
        }
        return total > 0 && ((double) pureWhite / total) >= 0.80;
    }

    private static int[] estimatePhotoBackground(int[] rArr, int[] gArr, int[] bArr, int stride,
                                                 int x0, int y0, int w, int h) {
        List<Integer> rs = new ArrayList<>();
        List<Integer> gs = new ArrayList<>();
        List<Integer> bs = new ArrayList<>();
        int insetX = Math.max(1, w / 25);
        int insetY = Math.max(1, h / 25);

        // Sample inner perimeter while skipping corner badge zones (top-left category/NEW, top-right heart, bottom-right arrow)
        for (int x = w / 3; x < (w * 4) / 5; x++) {
            int top = (y0 + insetY) * stride + (x0 + x);
            rs.add(rArr[top]); gs.add(gArr[top]); bs.add(bArr[top]);
        }
        for (int x = w / 5; x < (w * 4) / 5; x++) {
            int bot = (y0 + h - 1 - insetY) * stride + (x0 + x);
            rs.add(rArr[bot]); gs.add(gArr[bot]); bs.add(bArr[bot]);
        }
        for (int y = h / 4; y < (h * 4) / 5; y++) {
            int left = (y0 + y) * stride + (x0 + insetX);
            int right = (y0 + y) * stride + (x0 + w - 1 - insetX);
            rs.add(rArr[left]); gs.add(gArr[left]); bs.add(bArr[left]);
            rs.add(rArr[right]); gs.add(gArr[right]); bs.add(bArr[right]);
        }
        if (rs.isEmpty()) {
            int c = y0 * stride + x0;
            return new int[]{rArr[c], gArr[c], bArr[c], 0};
        }
        Collections.sort(rs);
        Collections.sort(gs);
        Collections.sort(bs);
        int mid = rs.size() / 2;
        int bgR = rs.get(mid), bgG = gs.get(mid), bgB = bs.get(mid);

        int close = 0;
        for (int i = 0; i < rs.size(); i++) {
            int d = Math.max(Math.abs(rs.get(i) - bgR), Math.max(Math.abs(gs.get(i) - bgG), Math.abs(bs.get(i) - bgB)));
            if (d <= 20) close++;
        }
        boolean uniform = ((double) close / rs.size()) >= 0.55;
        return new int[]{bgR, bgG, bgB, uniform ? 1 : 0};
    }

    /**
     * Sensitive 64x64 connected-component shoe isolator:
     * - Detects even white-on-white shoes (diff > 6.5 or local texture contrast > 7.5).
     * - Eliminates disconnected UI chrome ("GIÀY THỂ THAO" label, "MỚI" badge, heart button, arrow icon, color dots)
     *   by selecting the dominant central connected component.
     */
    private static int[] isolateShoeConnectedComponent(int[] rArr, int[] gArr, int[] bArr, int w, int h,
                                                       int bgR, int bgG, int bgB) {
        final int G = 64;
        boolean[] mask = new boolean[G * G];

        for (int gy = 0; gy < G; gy++) {
            int y0 = (gy * h) / G;
            int y1 = Math.max(y0 + 1, ((gy + 1) * h) / G);
            for (int gx = 0; gx < G; gx++) {
                int x0 = (gx * w) / G;
                int x1 = Math.max(x0 + 1, ((gx + 1) * w) / G);
                long sumDiff = 0;
                int minLum = 255, maxLum = 0, cnt = 0;
                for (int y = y0; y < y1 && y < h; y++) {
                    for (int x = x0; x < x1 && x < w; x++) {
                        int idx = y * w + x;
                        int r = rArr[idx], g = gArr[idx], b = bArr[idx];
                        int d = Math.max(Math.abs(r - bgR), Math.max(Math.abs(g - bgG), Math.abs(b - bgB)));
                        sumDiff += d;
                        int lum = (r * 77 + g * 150 + b * 29) >> 8;
                        if (lum < minLum) minLum = lum;
                        if (lum > maxLum) maxLum = lum;
                        cnt++;
                    }
                }
                if (cnt > 0) {
                    double avgDiff = (double) sumDiff / cnt;
                    int contrast = maxLum - minLum;
                    // Ignore 1-cell outermost frame border artifacts
                    if (gx > 0 && gx < G - 1 && gy > 0 && gy < G - 1 && (avgDiff > 6.5 || contrast > 9)) {
                        mask[gy * G + gx] = true;
                    }
                }
            }
        }

        // Light 1-step bridge across 1-cell gaps on white shoe uppers, but DO NOT bridge into top/bottom 12% badge bands
        boolean[] bridged = Arrays.copyOf(mask, mask.length);
        for (int gy = 9; gy < G - 8; gy++) {
            for (int gx = 4; gx < G - 4; gx++) {
                int idx = gy * G + gx;
                if (mask[idx]) continue;
                if ((mask[idx - 1] && mask[idx + 1]) || (mask[idx - G] && mask[idx + G])) {
                    bridged[idx] = true;
                }
            }
        }

        int[] compId = new int[G * G];
        Arrays.fill(compId, -1);
        List<int[]> comps = new ArrayList<>(); // [size, minX, minY, maxX, maxY, sumX, sumY]
        int[] queue = new int[G * G];

        for (int i = 0; i < G * G; i++) {
            if (!bridged[i] || compId[i] != -1) continue;
            int cid = comps.size();
            int head = 0, tail = 0;
            queue[tail++] = i;
            compId[i] = cid;
            int size = 0, minX = G, minY = G, maxX = -1, maxY = -1, sumX = 0, sumY = 0;
            while (head < tail) {
                int cur = queue[head++];
                int cx = cur % G, cy = cur / G;
                size++;
                sumX += cx; sumY += cy;
                if (cx < minX) minX = cx;
                if (cx > maxX) maxX = cx;
                if (cy < minY) minY = cy;
                if (cy > maxY) maxY = cy;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dy == 0) continue;
                        int nx = cx + dx, ny = cy + dy;
                        if (nx >= 0 && nx < G && ny >= 0 && ny < G) {
                            int nIdx = ny * G + nx;
                            if (bridged[nIdx] && compId[nIdx] == -1) {
                                compId[nIdx] = cid;
                                queue[tail++] = nIdx;
                            }
                        }
                    }
                }
            }
            comps.add(new int[]{size, minX, minY, maxX, maxY, sumX, sumY});
        }

        if (comps.isEmpty()) return null;

        int bestCid = -1;
        double bestScore = -1;
        for (int cid = 0; cid < comps.size(); cid++) {
            int[] c = comps.get(cid);
            int size = c[0];
            if (size < 12) continue;
            double cx = (double) c[5] / size;
            double cy = (double) c[6] / size;
            // Reject tiny corner/header badges (e.g. "GIÀY THỂ THAO" at top-left or swatch dots at bottom)
            if (c[4] < 12 || c[2] > 53) continue;
            double distFromCenter = Math.hypot((cx - 31.5) / 32.0, (cy - 33.0) / 32.0);
            double centrality = Math.max(0.2, 1.25 - distFromCenter);
            double score = size * centrality;
            if (score > bestScore) {
                bestScore = score;
                bestCid = cid;
            }
        }
        if (bestCid < 0) return null;

        int[] main = comps.get(bestCid);
        int minX = main[1], minY = main[2], maxX = main[3], maxY = main[4];

        // Merge any secondary shoe part (e.g. detached toe/sole highlight) that lies close to the main shoe body
        // and is NOT in the top/bottom UI badge zones.
        for (int cid = 0; cid < comps.size(); cid++) {
            if (cid == bestCid) continue;
            int[] c = comps.get(cid);
            if (c[0] < 8 || c[2] < 9 || c[4] > 56) continue;
            int gapX = Math.max(0, Math.max(minX - c[3], c[1] - maxX));
            int gapY = Math.max(0, Math.max(minY - c[4], c[2] - maxY));
            if (gapX <= 3 && gapY <= 3) {
                minX = Math.min(minX, c[1]);
                minY = Math.min(minY, c[2]);
                maxX = Math.max(maxX, c[3]);
                maxY = Math.max(maxY, c[4]);
            }
        }

        int px0 = (minX * w) / G;
        int py0 = (minY * h) / G;
        int px1 = Math.min(w, ((maxX + 1) * w) / G);
        int py1 = Math.min(h, ((maxY + 1) * h) / G);
        int boxW = px1 - px0;
        int boxH = py1 - py0;
        double areaRatio = (double) (boxW * boxH) / (w * h);
        if (boxW < 6 || boxH < 6 || areaRatio < 0.04 || areaRatio > 0.96) return null;

        int padX = Math.max(1, (int) Math.round(boxW * 0.03));
        int padY = Math.max(1, (int) Math.round(boxH * 0.03));
        int fx0 = Math.max(0, px0 - padX);
        int fy0 = Math.max(0, py0 - padY);
        int fx1 = Math.min(w, px1 + padX);
        int fy1 = Math.min(h, py1 + padY);
        return new int[]{fx0, fy0, fx1 - fx0, fy1 - fy0};
    }

    private static boolean isShoePixel(int r, int g, int b, int bgR, int bgG, int bgB) {
        int diff = Math.max(Math.abs(r - bgR), Math.max(Math.abs(g - bgG), Math.abs(b - bgB)));
        return diff > 7;
    }

    private static FrameFeatures extractFeatures(int[] rArr, int[] gArr, int[] bArr, int fullW, int fullH,
                                                 int x0, int y0, int rw, int rh,
                                                 int bgR, int bgG, int bgB, boolean uniformBg) {
        final int G = 36;
        float[] cellR = new float[G * G];
        float[] cellG = new float[G * G];
        float[] cellB = new float[G * G];
        float[] cellFg = new float[G * G];

        for (int cy = 0; cy < G; cy++) {
            int sy0 = y0 + (cy * rh) / G;
            int sy1 = Math.max(sy0 + 1, y0 + ((cy + 1) * rh) / G);
            for (int cx = 0; cx < G; cx++) {
                int sx0 = x0 + (cx * rw) / G;
                int sx1 = Math.max(sx0 + 1, x0 + ((cx + 1) * rw) / G);
                long sr = 0, sg = 0, sb = 0;
                int count = 0, fgCount = 0;
                for (int sy = sy0; sy < sy1 && sy < fullH; sy++) {
                    for (int sx = sx0; sx < sx1 && sx < fullW; sx++) {
                        int idx = sy * fullW + sx;
                        int r = rArr[idx], g = gArr[idx], b = bArr[idx];
                        sr += r; sg += g; sb += b;
                        count++;
                        if (!uniformBg || isShoePixel(r, g, b, bgR, bgG, bgB)) fgCount++;
                    }
                }
                int cIdx = cy * G + cx;
                if (count > 0) {
                    cellR[cIdx] = (sr / (float) count) / 255f;
                    cellG[cIdx] = (sg / (float) count) / 255f;
                    cellB[cIdx] = (sb / (float) count) / 255f;
                    cellFg[cIdx] = fgCount / (float) count;
                }
            }
        }

        // 18x18 luminance template (2x2 average of 36x36) for shift-tolerant 16x16 ZNCC correlation
        float[] lum18 = new float[18 * 18];
        for (int gy = 0; gy < 18; gy++) {
            for (int gx = 0; gx < 18; gx++) {
                float sum = 0f;
                for (int dy = 0; dy < 2; dy++) {
                    for (int dx = 0; dx < 2; dx++) {
                        int idx = (gy * 2 + dy) * G + (gx * 2 + dx);
                        sum += 0.299f * cellR[idx] + 0.587f * cellG[idx] + 0.114f * cellB[idx];
                    }
                }
                lum18[gy * 18 + gx] = sum * 0.25f;
            }
        }

        // 9x9 luminance grid (2x2 average of 18x18) for 128-bit horizontal + vertical gradient hash
        double[][] lum9 = new double[9][9];
        for (int gy = 0; gy < 9; gy++) {
            for (int gx = 0; gx < 9; gx++) {
                double sum = 0;
                for (int dy = 0; dy < 2; dy++) {
                    for (int dx = 0; dx < 2; dx++) {
                        sum += lum18[(gy * 2 + dy) * 18 + (gx * 2 + dx)];
                    }
                }
                lum9[gy][gx] = sum * 0.25;
            }
        }
        long hGrad = 0L;
        long vGrad = 0L;
        int bit = 0;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                if (lum9[y][x] > lum9[y][x + 1]) hGrad |= (1L << bit);
                if (lum9[y][x] > lum9[y + 1][x]) vGrad |= (1L << bit);
                bit++;
            }
        }

        // 8x8 mean luminance hash
        double[] lum8 = new double[64];
        double lumMean = 0;
        for (int gy = 0; gy < 8; gy++) {
            int cStartY = (gy * G) / 8;
            int cEndY = ((gy + 1) * G) / 8;
            for (int gx = 0; gx < 8; gx++) {
                int cStartX = (gx * G) / 8;
                int cEndX = ((gx + 1) * G) / 8;
                double sum = 0;
                int cnt = 0;
                for (int y = cStartY; y < cEndY; y++) {
                    for (int x = cStartX; x < cEndX; x++) {
                        int idx = y * G + x;
                        sum += 0.299 * cellR[idx] + 0.587 * cellG[idx] + 0.114 * cellB[idx];
                        cnt++;
                    }
                }
                double v = cnt > 0 ? sum / cnt : 0;
                lum8[gy * 8 + gx] = v;
                lumMean += v;
            }
        }
        lumMean /= 64.0;
        long aHash = 0L;
        for (int i = 0; i < 64; i++) {
            if (lum8[i] >= lumMean) aHash |= (1L << i);
        }

        // 4x4 foreground-weighted spatial RGB (each cell = 9x9 in 36x36)
        float[] spatialRgb = new float[48];
        for (int gy = 0; gy < 4; gy++) {
            for (int gx = 0; gx < 4; gx++) {
                float sr = 0, sg = 0, sb = 0, wSum = 0;
                for (int dy = 0; dy < 9; dy++) {
                    for (int dx = 0; dx < 9; dx++) {
                        int idx = (gy * 9 + dy) * G + (gx * 9 + dx);
                        float weight = 0.10f + 0.90f * cellFg[idx];
                        sr += cellR[idx] * weight;
                        sg += cellG[idx] * weight;
                        sb += cellB[idx] * weight;
                        wSum += weight;
                    }
                }
                int base = (gy * 4 + gx) * 3;
                if (wSum > 0) {
                    spatialRgb[base] = sr / wSum;
                    spatialRgb[base + 1] = sg / wSum;
                    spatialRgb[base + 2] = sb / wSum;
                }
            }
        }

        // 15-bin foreground HSV color histogram
        float[] hist = new float[15];
        float histSum = 0;
        for (int i = 0; i < G * G; i++) {
            float weight = uniformBg ? cellFg[i] : 1.0f;
            if (weight < 0.08f) continue;
            int bin = colorBin(cellR[i], cellG[i], cellB[i]);
            hist[bin] += weight;
            histSum += weight;
        }
        if (histSum <= 1e-5f) {
            for (int i = 0; i < G * G; i++) {
                int bin = colorBin(cellR[i], cellG[i], cellB[i]);
                hist[bin] += 1f;
                histSum += 1f;
            }
        }
        for (int i = 0; i < hist.length; i++) hist[i] /= histSum;

        double aspect = rh > 0 ? (double) rw / rh : 1.0;
        return new FrameFeatures(hGrad, vGrad, aHash, lum18, spatialRgb, hist, aspect);
    }

    private static int colorBin(float r, float g, float b) {
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;
        float sat = max <= 1e-5f ? 0f : delta / max;

        if (max < 0.20f) return 0; // Black
        if (sat < 0.12f) {
            if (max < 0.48f) return 1; // Dark grey
            if (max < 0.78f) return 2; // Light grey / silver
            return 3; // White
        }

        float hue;
        if (delta <= 1e-5f) hue = 0f;
        else if (max == r) hue = 60f * (((g - b) / delta) % 6f);
        else if (max == g) hue = 60f * (((b - r) / delta) + 2f);
        else hue = 60f * (((r - g) / delta) + 4f);
        if (hue < 0f) hue += 360f;

        if (sat < 0.26f && max >= 0.68f && hue >= 20f && hue <= 65f) return 4; // Cream / Beige
        if (hue >= 15f && hue <= 50f && max < 0.68f) return 5; // Brown / Tan
        if (hue < 15f || hue >= 345f) return 6; // Red
        if (hue < 42f) return 7; // Orange
        if (hue < 70f) return 8; // Yellow
        if (hue < 165f) return 9; // Green / Olive
        if (hue < 205f) return 10; // Cyan / Mint
        if (hue < 255f) return max < 0.45f ? 11 : 12; // Navy vs Blue
        if (hue < 295f) return 13; // Purple
        return 14; // Pink / Rose
    }

    private static Similarity compare(VisualSignature a, VisualSignature b) {
        if (Arrays.equals(a.sha256(), b.sha256())) {
            return new Similarity(1.0, 1.0, 1.0, 1.0, 0.0, true);
        }
        Similarity best = compareFrames(a.shoeBox(), b.shoeBox());
        for (Similarity candidate : List.of(
                compareFrames(a.full(), b.full()),
                compareFrames(a.shoeBox(), b.full()),
                compareFrames(a.full(), b.shoeBox()))) {
            if (candidate.combined() > best.combined()) best = candidate;
        }
        return best;
    }

    private static Similarity compareFrames(FrameFeatures a, FrameFeatures b) {
        double gradSim = 1.0 - (Long.bitCount(a.hGrad() ^ b.hGrad()) + Long.bitCount(a.vGrad() ^ b.vGrad())) / 128.0;
        double aSim = 1.0 - Long.bitCount(a.aHash() ^ b.aHash()) / 64.0;
        double hashSim = 0.70 * gradSim + 0.30 * aSim;
        double zncc = bestShiftedZncc(a.lum18(), b.lum18());
        double structSim = Math.max(hashSim, 0.35 * hashSim + 0.65 * zncc);

        double histSim = 0.0;
        for (int i = 0; i < a.fgColorHist().length; i++) {
            histSim += Math.min(a.fgColorHist()[i], b.fgColorHist()[i]);
        }
        double gridDiff = 0.0;
        for (int i = 0; i < a.spatialRgb().length; i++) {
            gridDiff += Math.abs(a.spatialRgb()[i] - b.spatialRgb()[i]);
        }
        double gridSim = 1.0 - (gridDiff / a.spatialRgb().length);
        double colorSim = 0.60 * histSim + 0.40 * gridSim;

        double aspectDiff = Math.abs(Math.log(Math.max(0.1, a.aspect()) / Math.max(0.1, b.aspect())));
        double aspectPenalty = aspectDiff <= 0.20 ? 1.0 : Math.max(0.70, 1.0 - (aspectDiff - 0.20) * 0.55);
        double combined = (0.60 * structSim + 0.40 * colorSim) * aspectPenalty;

        return new Similarity(combined, structSim, zncc, colorSim, aspectDiff, false);
    }

    /**
     * Shift-tolerant 16x16 Zero-Mean Normalized Cross-Correlation inside 18x18 grids:
     * invariant to linear brightness/contrast changes and up to +-1 cell crop jitter from manual screenshots.
     */
    private static double bestShiftedZncc(float[] a18, float[] b18) {
        double best = 0.0;
        for (int oaY = 0; oaY <= 2; oaY++) {
            for (int oaX = 0; oaX <= 2; oaX++) {
                // Compare window (oaX, oaY) in A against center window (1, 1) in B, and vice-versa via symmetry
                double corr1 = zncc16(a18, oaX, oaY, b18, 1, 1);
                if (corr1 > best) best = corr1;
                if (oaX != 1 || oaY != 1) {
                    double corr2 = zncc16(a18, 1, 1, b18, oaX, oaY);
                    if (corr2 > best) best = corr2;
                }
            }
        }
        return best;
    }

    private static double zncc16(float[] a, int ax0, int ay0, float[] b, int bx0, int by0) {
        double sumA = 0, sumB = 0;
        for (int y = 0; y < 16; y++) {
            int ra = (ay0 + y) * 18 + ax0;
            int rb = (by0 + y) * 18 + bx0;
            for (int x = 0; x < 16; x++) {
                sumA += a[ra + x];
                sumB += b[rb + x];
            }
        }
        double meanA = sumA / 256.0;
        double meanB = sumB / 256.0;
        double cov = 0, varA = 0, varB = 0;
        for (int y = 0; y < 16; y++) {
            int ra = (ay0 + y) * 18 + ax0;
            int rb = (by0 + y) * 18 + bx0;
            for (int x = 0; x < 16; x++) {
                double da = a[ra + x] - meanA;
                double db = b[rb + x] - meanB;
                cov += da * db;
                varA += da * da;
                varB += db * db;
            }
        }
        double denom = Math.sqrt(varA * varB);
        if (denom <= 1e-8) return 0.0;
        return Math.max(0.0, cov / denom);
    }

    private static boolean isExactMatch(Similarity sim) {
        if (sim.exactBytes()) return true;
        if (sim.aspectDiff() > MAX_ASPECT_LOG_DIFF) return false;
        boolean strongZncc = sim.zncc() >= EXACT_ZNCC_THRESHOLD && sim.colorSim() >= EXACT_COLOR_THRESHOLD;
        boolean strongStruct = sim.structSim() >= EXACT_STRUCT_THRESHOLD && sim.colorSim() >= EXACT_COLOR_THRESHOLD
                && sim.combined() >= EXACT_COMBINED_THRESHOLD;
        return strongZncc || strongStruct;
    }

    private static byte[] sha256(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
