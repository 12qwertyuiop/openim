package io.openim.android.ouiconversation.util;

import com.google.zxing.LuminanceSource;

/**
 * 简单的 RGB -> 灰度 LuminanceSource 实现，用于 ZXing 解码 Bitmap 像素数组。
 */
public final class SimpleRGBLuminanceSource extends LuminanceSource {
    private final byte[] luminances;

    public SimpleRGBLuminanceSource(int width, int height, int[] pixels) {
        super(width, height);
        luminances = new byte[width * height];
        for (int y = 0; y < height; y++) {
            int offset = y * width;
            for (int x = 0; x < width; x++) {
                int pixel = pixels[offset + x];
                int r = (pixel >> 16) & 0xff;
                int g = (pixel >> 8) & 0xff;
                int b = pixel & 0xff;
                // 简单平均法转灰度
                luminances[offset + x] = (byte) ((r + g + b) / 3);
            }
        }
    }

    @Override
    public byte[] getRow(int y, byte[] row) {
        if (y < 0 || y >= getHeight()) throw new IllegalArgumentException("Requested row is outside the image: " + y);
        int width = getWidth();
        if (row == null || row.length < width) row = new byte[width];
        System.arraycopy(luminances, y * width, row, 0, width);
        return row;
    }

    @Override
    public byte[] getMatrix() {
        return luminances;
    }
}
