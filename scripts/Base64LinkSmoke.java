package com.tonikelope.megabasterd;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Offline checks for Base64 links pasted into the link grabber. All links are made up. */
public class Base64LinkSmoke {

    private static final String F1 = "https://mega.nz/file/AbCdEfGh#0123456789abcdefghijklmnopqrstuvwxyzABCDEFG";
    private static final String F2 = "https://mega.nz/file/ZyXwVuTs#GFEDCBAzyxwvutsrqponmlkjihgfedcba9876543210";
    private static final String D1 = "https://mega.nz/folder/QwErTyUi#abcdefghijklmnopqrstuv";
    private static final String L1 = "https://mega.nz/#!AbCdEfGh!0123456789abcdefghijklmnopqrstuvwxyzABCDEFG";
    private static final String L2 = "https://mega.nz/#!ZyXwVuTs!GFEDCBAzyxwvutsrqponmlkjihgfedcba9876543210";
    private static final String LD = "https://mega.nz/#F!QwErTyUi!abcdefghijklmnopqrstuv";
    private static int failures;

    private static String b64(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String wrap(String s, int width, String eol) {
        return s.replaceAll("(.{" + width + "})(?!$)", "$1" + eol);
    }

    private static void check(String name, String input, String... expected) {
        String want = String.join("\n", expected);
        String got = MiscTools.extractMegaLinksFromString(input);
        boolean ok = want.equals(got);
        if (!ok) {
            failures++;
        }
        System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "\n  want: " + want.replace("\n", " | ") + "\n  got:  " + got.replace("\n", " | ")));
    }

    public static void main(String[] args) {
        check("plain link", F1, L1);
        check("no links", "Just some ordinary words, internationalization included", "");
        check("single link", b64(F1), L1);
        check("no padding", b64(F1).replace("=", ""), L1);
        check("percent-encoded padding", b64(F1).replace("=", "%3D"), L1);
        check("label before it", "Link: " + b64(F1), L1);
        check("two links in one block", b64(F1 + "\n" + F2), L1, L2);
        check("two links, CRLF", b64(F1 + "\r\n" + D1), L1, LD);
        check("one block per line", b64(F1) + "\n" + b64(F2), L1, L2);
        check("folder links, one block per line", b64(D1) + "\n" + b64(F1), LD, L1);

        // "~~>" and "???" force '+' and '/' into the encoded text.
        String plus = b64("~~>~~> name\n" + F1);
        String slash = b64("??????\n" + F1);
        if (!plus.contains("+") || !slash.contains("/")) {
            throw new IllegalStateException("bad fixtures");
        }
        check("contains +", plus, L1);
        check("contains /", slash, L1);
        check("URL-safe -", plus.replace('+', '-'), L1);
        check("URL-safe _", slash.replace('/', '_'), L1);

        check("wrapped at 76", wrap(b64(F1), 76, "\r\n"), L1);
        check("wrapped at 64, two links", wrap(b64(F1 + "\n" + F2), 64, "\n"), L1, L2);
        check("word on the next line", b64(D1) + "\nPassword", LD);
        check("encoded twice", b64(b64(F1)), L1);
        check("encoded mega://enc link", b64("mega://enc?abcDEF123"), "mega://enc?abcDEF123");
        check("plain and encoded together", F2 + "\n" + b64(F1), L1, L2);
        check("same link twice", F1 + "\n" + b64(F1), L1);

        String first = MiscTools.extractFirstMegaLinkFromString(b64(F1));
        if (!L1.equals(first)) {
            failures++;
            System.out.println("FAIL streamer: " + first);
        } else {
            System.out.println("PASS streamer");
        }

        System.out.println(failures + " failures");
        System.exit(failures == 0 ? 0 : 1);
    }
}
