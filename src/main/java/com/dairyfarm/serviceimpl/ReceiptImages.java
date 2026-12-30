package com.dairyfarm.serviceimpl;

import com.dairyfarm.entity.PaymentScreenshot;
import com.dairyfarm.exception.ApiException;

import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

final class ReceiptImages {
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    private ReceiptImages() {}

    static PaymentScreenshot read(Long paymentId, MultipartFile file) {
        if (file.isEmpty() || file.getSize() > MAX_BYTES)
            throw new ApiException("Choose a non-empty screenshot up to 2 MB");

        // Inspect dimensions before decoding. Only keep re-encoded pixels, without file metadata.
        try (var input = ImageIO.createImageInputStream(file.getInputStream())) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalidImage();
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                if (!format.equals("png") && !format.equals("jpeg")) throw invalidImage();
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 8_000_000)
                    throw new ApiException("Resize the screenshot to at most 8 megapixels");
                var buffer = new ByteArrayOutputStream();
                if (!ImageIO.write(reader.read(0), format, buffer)) throw invalidImage();
                if (buffer.size() > MAX_BYTES)
                    throw new ApiException("Please upload a smaller screenshot");
                return new PaymentScreenshot(paymentId, "image/" + format, buffer.toByteArray());
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw invalidImage();
        }
    }

    private static ApiException invalidImage() {
        return new ApiException("Upload a valid PNG or JPEG screenshot");
    }
}
