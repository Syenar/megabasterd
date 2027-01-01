package com.tonikelope.megabasterd;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds Base64 text that hides MEGA links. Accepts the standard and URL-safe
 * alphabets, with or without padding, blocks wrapped over several lines, several
 * links per block, and text that was encoded more than once.
 */
final class Base64LinkDecoder {

    /** Links found in the lines first_line..last_line (0-based, inclusive). */
    static final class Block {

        final int first_line;
        final int last_line;
        final List<String> links;

        private Block(int first_line, int last_line, List<String> links) {
            this.first_line = first_line;
            this.last_line = last_line;
            this.links = links;
        }
    }

    private static final int MAX_DEPTH = 4;

    private static final Pattern CHUNK = Pattern.compile("[A-Za-z0-9+/_-]{16,}=*");

    private static final Pattern CHUNK_LINE = Pattern.compile("[A-Za-z0-9+/_-]+=*");

    private static final Pattern STARTS_WITH_LINK = Pattern.compile("^\\s*(?:https?://|mega://|mega(?:\\.co)?\\.nz)");

    static List<Block> findBlocks(String text) {

        return findBlocks(text, MAX_DEPTH);
    }

    private static List<Block> findBlocks(String text, int depth) {

        List<Block> blocks = new ArrayList<>();

        if (text == null || depth == 0) {
            return blocks;
        }

        String[] lines = text.split("\\R", -1);

        for (int i = 0; i < lines.length; i++) {
            lines[i] = percentDecode(lines[i]).trim();
        }

        for (int i = 0; i < lines.length; i++) {

            if (CHUNK_LINE.matcher(lines[i]).matches()) {

                int last = findWrappedEnd(lines, i);

                if (last > i) {

                    List<String> links = decodeLinks(String.join("", java.util.Arrays.copyOfRange(lines, i, last + 1)), depth);

                    if (!links.isEmpty()) {
                        blocks.add(new Block(i, last, links));
                        i = last;
                        continue;
                    }
                }
            }

            LinkedHashSet<String> links = new LinkedHashSet<>();

            Matcher matcher = CHUNK.matcher(lines[i]);

            while (matcher.find()) {
                links.addAll(decodeLinks(matcher.group(), depth));
            }

            if (!links.isEmpty()) {
                blocks.add(new Block(i, i, new ArrayList<>(links)));
            }
        }

        return blocks;
    }

    /**
     * Last line of the wrapped block that starts at {@code first}, or
     * {@code first} if it isn't wrapped. Every line but the last must have the
     * same width, and the joined lines must decode to readable text, so an
     * unrelated word under a link is never glued onto its key.
     */
    private static int findWrappedEnd(String[] lines, int first) {

        int width = lines[first].length();

        int end = first;

        if (width < 16) {
            return end;
        }

        StringBuilder joined = new StringBuilder(lines[first]);

        for (int i = first + 1; i < lines.length; i++) {

            if (lines[i - 1].length() != width || lines[i - 1].endsWith("=") || lines[i].length() > width
                    || !CHUNK_LINE.matcher(lines[i]).matches() || startsWithLink(lines[i])) {
                break;
            }

            joined.append(lines[i]);

            if (isReadable(decode(joined.toString()))) {
                end = i;
            }
        }

        return end;
    }

    private static boolean startsWithLink(String chunk) {

        byte[] decoded = decode(chunk);

        // Look through nested encodings: each line may be its own block there too.
        for (int i = 0; decoded != null && i < MAX_DEPTH; i++) {

            String text = new String(decoded, StandardCharsets.UTF_8);

            if (STARTS_WITH_LINK.matcher(text).find()) {
                return true;
            }

            decoded = CHUNK_LINE.matcher(text.trim()).matches() ? decode(text.trim()) : null;
        }

        return false;
    }

    private static List<String> decodeLinks(String chunk, int depth) {

        byte[] decoded = decode(chunk);

        if (decoded == null) {
            return new ArrayList<>();
        }

        String text = new String(decoded, StandardCharsets.UTF_8);

        LinkedHashSet<String> links = new LinkedHashSet<>(MiscTools.findMegaLinks(text));

        if (links.isEmpty()) {
            for (Block block : findBlocks(text, depth - 1)) {
                links.addAll(block.links);
            }
        }

        return new ArrayList<>(links);
    }

    private static byte[] decode(String chunk) {

        try {
            return Base64.getDecoder().decode(chunk.replaceAll("=+$", "").replace('-', '+').replace('_', '/'));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static boolean isReadable(byte[] data) {

        if (data == null) {
            return false;
        }

        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).chars()
                    .noneMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t');
        } catch (CharacterCodingException ex) {
            return false;
        }
    }

    /** URL-decodes %XX escapes but keeps '+', which is a Base64 character. */
    private static String percentDecode(String text) {

        try {
            return java.net.URLDecoder.decode(text.replace("+", "%2B"), "UTF-8");
        } catch (Exception ex) {
            return text;
        }
    }

    private Base64LinkDecoder() {
    }
}
