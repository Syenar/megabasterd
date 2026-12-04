package com.tonikelope.megabasterd;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Run with isolated user.home and java.io.tmpdir directories. */
public final class ForkUpdaterSmoke {

    private static final byte[] INSTALLER = {'M', 'Z', 4, 7};

    public static void main(String[] args) throws Exception {
        ObjectMapper json = new ObjectMapper();
        ObjectNode metadata = json.createObjectNode();
        metadata.put("tag_name", "v8.100");
        metadata.put("draft", false);
        metadata.put("prerelease", false);
        ObjectNode asset = metadata.putArray("assets").addObject();
        String name = "MegaBasterd-Syenar-8.100-Windows-x64-Setup.exe";
        String url = "https://github.com/Syenar/megabasterd/releases/download/v8.100/" + name;
        StringBuilder hash = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(INSTALLER)) {
            hash.append(String.format("%02x", b & 0xff));
        }
        asset.put("name", name);
        asset.put("browser_download_url", url);
        asset.put("state", "uploaded");
        asset.put("digest", "sha256:" + hash);
        asset.put("size", INSTALLER.length);

        ForkUpdater.Release available = ForkUpdater.parseRelease(metadata, "8.99");
        require(available != null && URI.create(url).equals(available.installer), "numeric newer release");
        require(ForkUpdater.parseRelease(metadata, "8.100") == null, "current release");
        require(ForkUpdater.parseRelease(metadata, "8.101") == null, "downgrade");
        require(ForkUpdater.parseRelease(metadata.deepCopy().put("prerelease", true), "8.66") == null, "prerelease");
        require(ForkUpdater.parseRelease(metadata.deepCopy().put("draft", true), "8.66") == null, "draft");
        require(ForkUpdater.parseRelease(metadata.deepCopy().put("tag_name", "v8.65"), "8.64").installer == null,
                "legacy installer fallback");

        asset.put("browser_download_url", url.replace("/Syenar/", "/SomeoneElse/"));
        require(ForkUpdater.parseRelease(metadata, "8.99").installer == null, "unrelated repository");
        asset.put("browser_download_url", url);
        asset.remove("digest");
        require(ForkUpdater.parseRelease(metadata, "8.99").installer == null, "missing digest");
        asset.put("digest", "sha256:abc");
        require(ForkUpdater.parseRelease(metadata, "8.99").installer == null, "invalid digest");
        asset.put("digest", "sha256:" + hash);
        asset.put("size", 0);
        require(ForkUpdater.parseRelease(metadata, "8.99").installer == null, "zero size");
        asset.put("size", INSTALLER.length);
        metadata.withArray("assets").add(asset.deepCopy());
        require(ForkUpdater.parseRelease(metadata, "8.99").installer == null, "duplicate matching installer");

        require(ForkUpdater.allowedAssetRedirect(URI.create("https://release-assets.githubusercontent.com/example")),
                "release asset CDN");
        require(!ForkUpdater.allowedAssetRedirect(URI.create("http://release-assets.githubusercontent.com/example")),
                "insecure asset redirect");
        require(!ForkUpdater.allowedAssetRedirect(URI.create("https://release-assets.githubusercontent.com.evil.test/example")),
                "lookalike asset redirect");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ForkUpdater.copyVerified(new ByteArrayInputStream(INSTALLER), out, available, new AtomicBoolean(), ignored -> {});
        require(Arrays.equals(INSTALLER, out.toByteArray()), "verified payload");
        rejectPayload(available, new byte[]{'M', 'Z', 4, 8});
        rejectPayload(available, new byte[]{'M', 'Z', 4});
        rejectPayload(available, new byte[]{'M', 'Z', 4, 7, 0});
        try {
            ForkUpdater.copyVerified(new ByteArrayInputStream(INSTALLER), out, available, new AtomicBoolean(true), ignored -> {});
            throw new AssertionError("Cancelled download was accepted");
        } catch (CancellationException expected) {
        }

        Path staging = Files.createTempDirectory("MegaBasterd-update-");
        Path installer = Files.write(staging.resolve("MegaBasterd-Setup.exe"), INSTALLER);
        Path sibling = Files.write(staging.resolve("leave-me.txt"), INSTALLER);
        ForkUpdater.cleanupInstalledSetup(sibling.toString());
        require(Files.isRegularFile(sibling), "cleanup was limited to staged installer");
        Files.delete(sibling);
        ForkUpdater.cleanupInstalledSetup(installer.toString());
        require(!Files.exists(staging), "cleanup removed staged setup and its directory");

        Path installation = Paths.get("C:/example folder/MegaBasterd");
        ForkUpdater.Installation instance = new ForkUpdater.Installation(installation, 123, 456);
        require(instance.setupCommand(installer).containsAll(Arrays.asList(installer.toString(),
                "/DIR=" + installation, "/MBUPDATEPID=123", "/MBUPDATEPARENT=456", "/NORESTART")),
                "exact path and process handoff");

        verifyQueueTransaction();
        System.out.println("PASS release selection, asset trust, payload verification, cancellation, staging cleanup, launch arguments and queue rollback");
    }

    private static void verifyQueueTransaction() throws Exception {
        String fixtureHome = System.getProperty("forkUpdater.testHome");
        require(fixtureHome != null && Paths.get(fixtureHome).toRealPath()
                .equals(Paths.get(System.getProperty("user.home")).toRealPath()), "isolated test home required");
        require(!Files.exists(Paths.get(fixtureHome).resolve(".megabasterd" + MainPanel.PROFILE_VERSION)),
                "fresh isolated test profile required");

        DBTools.setupSqliteTables();
        ArrayList<String> downloads = new ArrayList<>(Arrays.asList("first", "second"));
        ArrayList<String> uploads = new ArrayList<>(Arrays.asList("old-upload"));
        DBTools.replaceTransferQueues(downloads, uploads);
        require(DBTools.selectDownloadsQueue().equals(downloads), "successful queue persistence");

        try (Connection connection = SqliteSingleton.getInstance().getConn(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER fail_test_upload BEFORE INSERT ON uploads_queue "
                    + "BEGIN SELECT RAISE(ABORT, 'fixture write failure'); END");
        }
        try {
            DBTools.replaceTransferQueues(new ArrayList<>(Arrays.asList("new-download")),
                    new ArrayList<>(Arrays.asList("new-upload")));
            throw new AssertionError("Fixture did not trigger failure");
        } catch (SQLException expected) {
            require(DBTools.selectDownloadsQueue().equals(downloads), "failed write preserved previous download queue");
            require(DBTools.selectUploadsQueue().equals(uploads), "failed write preserved previous upload queue");
        }
        SqliteSingleton.getInstance().shutdown();
    }

    private static void rejectPayload(ForkUpdater.Release release, byte[] bytes) throws Exception {
        try {
            ForkUpdater.copyVerified(new ByteArrayInputStream(bytes), new ByteArrayOutputStream(),
                    release, new AtomicBoolean(), ignored -> {});
            throw new AssertionError("Invalid installer accepted");
        } catch (IOException expected) {
        }
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
