package com.smartmart.auth.service;

import java.util.Arrays;

/**
 * The rules a staff photo meets (FR-AUTH-10): a JPEG, PNG or WebP image of at
 * most 2 MB. The type is read from the file's first bytes, never from its name
 * or from what the browser says, so a page or script cannot pass as a photo.
 */
final class PhotoRules {

    static final int MAX_BYTES = 2 * 1024 * 1024;

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP = {'W', 'E', 'B', 'P'};

    private PhotoRules() {
    }

    /**
     * @return the image's content type
     * @throws UserRuleException on the {@code photo} field if the file breaks a rule
     */
    static String contentTypeOf(byte[] bytes) {
        if (bytes.length > MAX_BYTES) {
            throw new UserRuleException("photo", "The photo must be at most 2 MB");
        }
        if (startsWith(bytes, 0, JPEG)) {
            return "image/jpeg";
        }
        if (startsWith(bytes, 0, PNG)) {
            return "image/png";
        }
        if (startsWith(bytes, 0, RIFF) && startsWith(bytes, 8, WEBP)) {
            return "image/webp";
        }
        throw new UserRuleException("photo", "The photo must be a JPEG, PNG or WebP image");
    }

    private static boolean startsWith(byte[] bytes, int offset, byte[] prefix) {
        return bytes.length >= offset + prefix.length
                && Arrays.equals(bytes, offset, offset + prefix.length, prefix, 0, prefix.length);
    }
}
