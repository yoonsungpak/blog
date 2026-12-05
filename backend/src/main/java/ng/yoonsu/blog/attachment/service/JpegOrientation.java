package ng.yoonsu.blog.attachment.service;

import javax.imageio.stream.ImageInputStream;
import java.awt.geom.AffineTransform;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

final class JpegOrientation {
    private JpegOrientation() {}

    static int read(ImageInputStream input) throws IOException {
        try {
            if (input.readUnsignedShort() != 0xffd8) return 1;

            while (input.readUnsignedByte() == 0xff) {
                int marker;
                do {
                    marker = input.readUnsignedByte();
                } while (marker == 0xff);

                if (marker == 0xda || marker == 0xd9) break;
                if (marker == 0x01 || marker >= 0xd0 && marker <= 0xd7) continue;
                int length = input.readUnsignedShort() - 2;
                if (length < 0) break;
                if (marker == 0xe1) {
                    byte[] segment = new byte[length];
                    input.readFully(segment);
                    int value = readExif(segment);
                    if (value != 0) return value;
                } else if (input.skipBytes(length) != length) {
                    break;
                }
            }
        } catch (EOFException ignored) {
            // ImageIO handles incomplete image data when it decodes the raster.
        } finally {
            input.seek(0);
        }
        return 1;
    }

    private static int readExif(byte[] segment) {
        if (segment.length < 14 || segment[0] != 'E' || segment[1] != 'x'
                || segment[2] != 'i' || segment[3] != 'f' || segment[4] != 0 || segment[5] != 0) return 0;

        var tiff = ByteBuffer.wrap(segment, 6, segment.length - 6).slice();
        int order = tiff.getShort(0);
        if (order == 0x4949) tiff.order(ByteOrder.LITTLE_ENDIAN);
        else if (order != 0x4d4d) return 0;
        if (tiff.getShort(2) != 42) return 0;

        int directory = tiff.getInt(4);
        if (directory < 8 || directory > tiff.limit() - 2) return 0;
        int count = Short.toUnsignedInt(tiff.getShort(directory));
        int firstEntry = directory + 2;
        if (count > (tiff.limit() - firstEntry) / 12) return 0;

        for (int index = 0; index < count; index++) {
            int entry = firstEntry + index * 12;
            if (tiff.getShort(entry) == 0x0112 && tiff.getShort(entry + 2) == 3 && tiff.getInt(entry + 4) == 1) {
                int orientation = tiff.getShort(entry + 8);
                return orientation >= 1 && orientation <= 8 ? orientation : 0;
            }
        }
        return 0;
    }

    static AffineTransform transform(int orientation, int width, int height) {
        return switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, width, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, width, height);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, height);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, height, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, height, width);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, width);
            default -> new AffineTransform();
        };
    }
}
