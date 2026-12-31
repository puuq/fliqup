package com.quupstudios.fliqup;

final class PreviewSize {
    final int width, height;

    // Fit the actual card without enlarging small originals. Bound tablet-sized decodes.
    PreviewSize(int sourceWidth, int sourceHeight, int cardWidth, int cardHeight) {
        double scale = Math.min(1.0, Math.min((double)cardWidth / sourceWidth,
                                            (double)cardHeight / sourceHeight));
        scale = Math.min(scale, Math.sqrt(4_000_000.0 / sourceWidth / sourceHeight));
        width = Math.max(1, (int)Math.round(sourceWidth * scale));
        height = Math.max(1, (int)Math.round(sourceHeight * scale));
    }
}
