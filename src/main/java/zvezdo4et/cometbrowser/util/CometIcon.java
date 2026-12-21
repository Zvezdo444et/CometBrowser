package zvezdo4et.cometbrowser.util;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BaseMultiResolutionImage;
import java.util.List;

public final class CometIcon {
    private static final List<Image> IMAGES = List.of(16, 20, 24, 28, 32, 40, 48, 56, 64, 96, 128, 256)
            .stream().map(n -> new ImageIcon(CometIcon.class.getResource("/icons/comet-" + n + ".png")).getImage())
            .toList();

    private CometIcon() {}

    public static List<Image> images() { return IMAGES; }

    public static ImageIcon at(int size) {
        Image[] variants = IMAGES.stream().filter(image -> image.getWidth(null) >= size).toArray(Image[]::new);
        return new ImageIcon(new BaseMultiResolutionImage(variants));
    }
}
