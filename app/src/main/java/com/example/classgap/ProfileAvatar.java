package com.example.classgap;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.util.AtomicFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

final class ProfileAvatar {
    private static final int MAX_EDGE = 384;

    private ProfileAvatar() {}

    static synchronized Bitmap read(Context context) {
        AtomicFile avatar = file(context);
        try (FileInputStream input = avatar.openRead()) {
            return BitmapFactory.decodeStream(input);
        } catch (IOException exception) {
            return null;
        }
    }

    static void save(Context context, Uri source) throws IOException {
        Bitmap decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(), source),
                (decoder, info, original) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int width = info.getSize().getWidth();
                    int height = info.getSize().getHeight();
                    float ratio = Math.min(1f, (float) MAX_EDGE / Math.max(width, height));
                    decoder.setTargetSize(Math.max(1, Math.round(width * ratio)),
                            Math.max(1, Math.round(height * ratio)));
                });
        try {
            int square = Math.min(decoded.getWidth(), decoded.getHeight());
            Bitmap cropped = Bitmap.createBitmap(decoded, (decoded.getWidth() - square) / 2,
                    (decoded.getHeight() - square) / 2, square, square);
            try {
                write(context, cropped);
            } finally {
                if (cropped != decoded) cropped.recycle();
            }
        } finally {
            decoded.recycle();
        }
    }

    private static synchronized void write(Context context, Bitmap avatarImage) throws IOException {
        AtomicFile avatar = file(context);
        FileOutputStream output = avatar.startWrite();
        try {
            if (!avatarImage.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                throw new IOException("Image could not be saved.");
            }
            avatar.finishWrite(output);
        } catch (IOException | RuntimeException exception) {
            avatar.failWrite(output);
            throw exception;
        }
    }

    static synchronized void reset(Context context) {
        file(context).delete();
    }

    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getFilesDir(), "classgap_profile_avatar.png"));
    }
}
