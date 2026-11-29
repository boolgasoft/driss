package boolgasoft.driss.ui;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * The server's icon, in every size drawn for it (/img/driss-N.png): the small ones are not
 * mere reductions. For the notification area and the windows.
 */
public final class AppIcons {

    private static final int[] SIZES = { 16, 24, 32, 48, 64, 128, 256, 512 };

    private static List<BufferedImage> sImages;

    private AppIcons() {
        //noop
    }

    /** Every size, the smallest first; read once. */
    public static synchronized List<BufferedImage> all() {
        if (sImages == null) {
            BufferedImage[] lImages = new BufferedImage[SIZES.length];
            for (int lIdx = 0; lIdx < SIZES.length; lIdx++) {
                String lPath = "/img/driss-" + SIZES[lIdx] + ".png";
                // From the jar or from the build's folders (:server:run), the class path finds it
                URL lUrl = AppIcons.class.getResource(lPath);
                try {
                    if (lUrl == null) {
                        throw new IOException("Icon image not found: " + lPath);
                    }
                    lImages[lIdx] = ImageIO.read(lUrl);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            sImages = List.of(lImages);
        }
        return sImages;
    }

    /**
     * The image at a size in pixels: the size drawn for it, or the next larger one reduced
     * (the largest one past 512).
     */
    public static BufferedImage at(int pSize) {
        List<BufferedImage> lImages = all();
        int lIdx = 0;
        while (lIdx < SIZES.length - 1 && SIZES[lIdx] < pSize) {
            lIdx++;
        }
        BufferedImage lSource = lImages.get(lIdx);
        if (lSource.getWidth() == pSize && lSource.getHeight() == pSize
                && lSource.getType() == BufferedImage.TYPE_INT_ARGB) {
            return lSource;
        }
        BufferedImage lImage = new BufferedImage(pSize, pSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D lGraphics = lImage.createGraphics();
        lGraphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        lGraphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        lGraphics.drawImage(lSource, 0, 0, pSize, pSize, null);
        lGraphics.dispose();
        return lImage;
    }
}
