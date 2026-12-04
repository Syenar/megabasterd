package com.tonikelope.megabasterd;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.Component;
import java.awt.Window;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

final class ForkUpdater {

    private static final String REPO_PATH = "/Syenar/megabasterd/releases/download/";
    private static final String MIN_SETUP_VERSION = "8.66";
    private static final long MAX_INSTALLER_SIZE = 512L * 1024 * 1024;
    private static final Logger LOG = Logger.getLogger(ForkUpdater.class.getName());
    private final AtomicBoolean downloading = new AtomicBoolean();

    static final class Release {
        final String version;
        final URI installer;
        final String sha256;
        final long size;

        Release(String version, URI installer, String sha256, long size) {
            this.version = version;
            this.installer = installer;
            this.sha256 = sha256;
            this.size = size;
        }
    }

    static final class Installation {
        final Path directory;
        final long pid;
        final long parentPid;

        Installation(Path directory, long pid, long parentPid) {
            this.directory = directory;
            this.pid = pid;
            this.parentPid = parentPid;
        }

        List<String> setupCommand(Path setup) {
            List<String> command = new ArrayList<>(Arrays.asList(setup.toString(), "/SILENT",
                    "/NOCANCEL", "/NOCLOSEAPPLICATIONS", "/NORESTART", "/DIR=" + directory,
                    "/MBUPDATEPID=" + pid));
            if (parentPid > 0) {
                command.add("/MBUPDATEPARENT=" + parentPid);
            }
            return command;
        }
    }

    static Release check() throws IOException {
        HttpURLConnection connection = open(URI.create(AboutDialog.RELEASE_API_URL));
        try {
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            requireOk(connection);
            try (InputStream stream = connection.getInputStream()) {
                return parseRelease(new ObjectMapper().readTree(stream), MainPanel.RELEASE_VERSION);
            }
        } finally {
            connection.disconnect();
        }
    }

    static Release parseRelease(JsonNode release, String currentVersion) throws IOException {
        if (release == null || !release.path("draft").isBoolean() || !release.path("prerelease").isBoolean()) {
            throw new IOException("Invalid GitHub release metadata");
        }
        if (release.path("draft").booleanValue() || release.path("prerelease").booleanValue()) {
            return null;
        }

        String tag = release.path("tag_name").asText();
        String version = MiscTools.newerForkRelease(tag, currentVersion);
        if (version == null) {
            return null;
        }
        Release manual = new Release(version, null, null, 0);
        if (!tag.matches("v[0-9]+\\.[0-9]+")
                || !(MIN_SETUP_VERSION.equals(version) || MiscTools.newerForkRelease(tag, MIN_SETUP_VERSION) != null)) {
            return manual;
        }

        String name = "MegaBasterd-Syenar-" + version + "-Windows-x64-Setup.exe";
        URI url = URI.create("https://github.com" + REPO_PATH + tag + "/" + name);
        JsonNode matchingAsset = null;
        for (JsonNode asset : release.path("assets")) {
            if (name.equals(asset.path("name").asText())) {
                if (matchingAsset != null) {
                    return manual;
                }
                matchingAsset = asset;
            }
        }
        if (matchingAsset == null || !"uploaded".equals(matchingAsset.path("state").asText())
                || !url.toString().equals(matchingAsset.path("browser_download_url").asText())) {
            return manual;
        }

        String digest = matchingAsset.path("digest").asText();
        JsonNode sizeNode = matchingAsset.path("size");
        long size = sizeNode.isIntegralNumber() && sizeNode.canConvertToLong() ? sizeNode.longValue() : -1;
        if (!digest.matches("sha256:[0-9a-fA-F]{64}") || size <= 0 || size > MAX_INSTALLER_SIZE) {
            return manual;
        }
        return new Release(version, url, digest.substring("sha256:".length()).toLowerCase(Locale.ROOT), size);
    }

    private static HttpURLConnection open(URI uri) throws IOException {
        HttpURLConnection connection;
        if (MainPanel.isUse_proxy()) {
            Proxy proxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress(MainPanel.getProxy_host(), MainPanel.getProxy_port()));
            connection = (HttpURLConnection) uri.toURL().openConnection(proxy);
            if (MainPanel.getProxy_user() != null && !MainPanel.getProxy_user().isEmpty()) {
                String credentials = MainPanel.getProxy_user() + ":" + MainPanel.getProxy_pass();
                connection.setRequestProperty("Proxy-Authorization",
                        "Basic " + MiscTools.Bin2BASE64(credentials.getBytes(StandardCharsets.UTF_8)));
            }
        } else {
            connection = (HttpURLConnection) uri.toURL().openConnection();
        }
        connection.setRequestProperty("User-Agent", "MegaBasterd-Syenar/" + MainPanel.RELEASE_VERSION);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(15_000);
        return connection;
    }

    private static void requireOk(HttpURLConnection connection) throws IOException {
        int status = connection.getResponseCode();
        if (status != HttpURLConnection.HTTP_OK) {
            throw new IOException("GitHub HTTP status " + status);
        }
    }

    static boolean allowedAssetRedirect(URI uri) {
        return "https".equals(uri.getScheme()) && uri.getRawUserInfo() == null && uri.getPort() == -1
                && ("release-assets.githubusercontent.com".equals(uri.getHost())
                || "objects.githubusercontent.com".equals(uri.getHost()));
    }

    private static Path download(Release release, AtomicBoolean cancelled, IntConsumer progress) throws IOException {
        Path directory = Files.createTempDirectory("MegaBasterd-update-");
        Path partial = directory.resolve("Setup.part");
        Path setup = directory.resolve("MegaBasterd-Setup.exe");
        boolean verified = false;
        try {
            URI url = release.installer;
            for (int redirect = 0; redirect <= 3; redirect++) {
                if (cancelled.get()) {
                    throw new CancellationException();
                }
                HttpURLConnection connection = open(url);
                try {
                    int status = connection.getResponseCode();
                    if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                        String location = connection.getHeaderField("Location");
                        if (location == null) {
                            throw new IOException("GitHub installer redirect has no location");
                        }
                        URI redirected = url.resolve(location);
                        if (!allowedAssetRedirect(redirected)) {
                            throw new IOException("Unexpected GitHub installer redirect");
                        }
                        url = redirected;
                        continue;
                    }
                    requireOk(connection);
                    try (InputStream stream = connection.getInputStream();
                            OutputStream output = Files.newOutputStream(partial)) {
                        copyVerified(stream, output, release, cancelled, progress);
                    }
                    Files.move(partial, setup);
                    verified = true;
                    return setup;
                } finally {
                    connection.disconnect();
                }
            }
            throw new IOException("Too many GitHub installer redirects");
        } finally {
            if (!verified) {
                deleteStaging(partial);
            }
        }
    }

    static void copyVerified(InputStream stream, OutputStream output, Release release,
            AtomicBoolean cancelled, IntConsumer progress) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IOException(ex);
        }
        byte[] buffer = new byte[64 * 1024];
        byte[] header = new byte[2];
        long total = 0;
        int lastProgress = -1;
        while (true) {
            if (cancelled.get()) {
                throw new CancellationException();
            }
            int count = stream.read(buffer);
            if (count < 0) {
                break;
            }
            if (total < header.length) {
                System.arraycopy(buffer, 0, header, (int) total, Math.min(count, header.length - (int) total));
            }
            total += count;
            if (total > release.size) {
                throw new IOException("GitHub installer exceeded its stated size");
            }
            digest.update(buffer, 0, count);
            output.write(buffer, 0, count);
            int currentProgress = (int) (total * 100 / release.size);
            if (currentProgress != lastProgress) {
                progress.accept(currentProgress);
                lastProgress = currentProgress;
            }
        }
        StringBuilder hex = new StringBuilder(64);
        for (byte value : digest.digest()) {
            hex.append(Character.forDigit((value & 0xf0) >>> 4, 16));
            hex.append(Character.forDigit(value & 0xf, 16));
        }
        if (total != release.size || header[0] != 'M' || header[1] != 'Z' || !release.sha256.contentEquals(hex)) {
            throw new IOException("GitHub installer failed size, executable header, or SHA-256 verification");
        }
    }

    private static Installation installation() {
        if (!System.getProperty("os.name", "").startsWith("Windows") || !System.getProperty("os.arch", "").equals("amd64")
                || System.getProperty("jpackage.app-version") == null) {
            return null;
        }
        // The Windows package includes Java 21. Reflection keeps the standalone Java 8 JAR compatible.
        try {
            Class<?> handleClass = Class.forName("java.lang.ProcessHandle");
            Class<?> infoClass = Class.forName("java.lang.ProcessHandle$Info");
            Object current = handleClass.getMethod("current").invoke(null);
            Object info = handleClass.getMethod("info").invoke(current);
            String command = (String) ((Optional<?>) infoClass.getMethod("command").invoke(info)).orElse(null);
            if (command == null) {
                return null;
            }

            Path launcher = Paths.get(command).toRealPath();
            Path directory = launcher.getParent();
            Path runtime = Paths.get(System.getProperty("java.home")).toRealPath();
            if (!launcher.getFileName().toString().equalsIgnoreCase("MegaBasterd.exe")
                    || !Files.isSameFile(runtime, directory.resolve("runtime"))
                    || !Files.isRegularFile(directory.resolve("app").resolve("MegaBasterd.cfg"))
                    || !Files.isRegularFile(directory.resolve("unins000.exe"))
                    || !Files.isRegularFile(directory.resolve("unins000.dat"))) {
                return null;
            }

            long pid = (Long) handleClass.getMethod("pid").invoke(current);
            long parentPid = 0;
            Optional<?> parent = (Optional<?>) handleClass.getMethod("parent").invoke(current);
            if (parent.isPresent()) {
                Object parentInfo = handleClass.getMethod("info").invoke(parent.get());
                String parentCommand = (String) ((Optional<?>) infoClass.getMethod("command").invoke(parentInfo)).orElse(null);
                if (parentCommand != null && launcher.equals(Paths.get(parentCommand).toAbsolutePath().normalize())) {
                    parentPid = (Long) handleClass.getMethod("pid").invoke(parent.get());
                }
            }
            return new Installation(directory, pid, parentPid);
        } catch (ReflectiveOperationException | IOException | RuntimeException ex) {
            LOG.log(Level.FINE, "Could not identify a Windows installation", ex);
            return null;
        }
    }

    void offer(MainPanel app, Component owner, Release release) {
        if (app.isExit() || downloading.get()) {
            return;
        }
        Installation installation = release.installer == null ? null : installation();
        String action = I18n.tr(installation == null ? "ui.update.open_release" : "ui.update.install");
        String message = I18n.tr(installation == null ? "ui.update.available" : "ui.update.confirm", release.version);
        String later = I18n.tr("ui.update.later");
        int selected = JOptionPane.showOptionDialog(owner, message, I18n.tr("ui.update.title"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, new Object[]{action, later}, later);
        if (selected == 0 && !app.isExit()) {
            if (installation == null) {
                MiscTools.openBrowserURL(AboutDialog.MEGABASTERD_URL);
            } else if (downloading.compareAndSet(false, true)) {
                downloadWithProgress(app, owner, release, installation);
            }
        }
    }

    private void downloadWithProgress(MainPanel app, Component owner, Release release, Installation installation) {
        AtomicBoolean cancelled = new AtomicBoolean();
        Window window = owner instanceof Window ? (Window) owner : SwingUtilities.getWindowAncestor(owner);
        JOptionPane progress = new JOptionPane(I18n.tr("ui.update.downloading", release.version),
                JOptionPane.INFORMATION_MESSAGE);
        JProgressBar bar = new JProgressBar(0, 100);
        bar.setStringPainted(true);
        progress.setMessage(new Object[]{progress.getMessage(), bar});
        JButton cancel = new JButton(I18n.tr("ui.update.cancel"));
        progress.setOptions(new Object[]{cancel});
        JDialog dialog = progress.createDialog(window, I18n.tr("ui.update.title"));
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        cancel.addActionListener(event -> {
            cancelled.set(true);
            dialog.dispose();
        });
        MainPanel.THREAD_POOL.execute(() -> {
            Path setup = null;
            try {
                setup = download(release, cancelled, value -> MiscTools.GUIRun(() -> bar.setValue(value)));
                Path verifiedSetup = setup;
                MiscTools.GUIRun(() -> {
                    dialog.dispose();
                    try {
                        if (!cancelled.get() && app.exitForUpdate(installation.setupCommand(verifiedSetup))) {
                            return;
                        }
                    } catch (IOException ex) {
                        showFailure(owner, ex);
                    }
                    deleteStaging(verifiedSetup);
                    downloading.set(false);
                });
            } catch (IOException | RuntimeException ex) {
                if (setup != null) {
                    deleteStaging(setup);
                }
                MiscTools.GUIRun(() -> {
                    downloading.set(false);
                    dialog.dispose();
                    if (!cancelled.get()) {
                        showFailure(owner, ex);
                    }
                });
            }
        });
        dialog.setVisible(true);
    }

    private static void showFailure(Component owner, Exception ex) {
        LOG.log(Level.WARNING, "Could not prepare the fork update", ex);
        JOptionPane.showMessageDialog(owner, I18n.tr("ui.update.failed"),
                I18n.tr("ui.update.title"), JOptionPane.ERROR_MESSAGE);
    }

    static void cleanupInstalledSetup(String argument) {
        try {
            Path temporary = Paths.get(System.getProperty("java.io.tmpdir")).toRealPath();
            Path file = Paths.get(argument).toAbsolutePath().normalize();
            Path staging = file.getParent();
            if (staging == null || !staging.getFileName().toString().matches("MegaBasterd-update-[0-9]+")
                    || !"MegaBasterd-Setup.exe".equals(file.getFileName().toString())
                    || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                    || !temporary.equals(staging.toRealPath().getParent())) {
                return;
            }
            for (int attempt = 0; attempt < 30; attempt++) {
                try {
                    Files.deleteIfExists(file);
                    Files.deleteIfExists(staging);
                    return;
                } catch (IOException ex) {
                    // Windows may retain the installer image until the Setup process exits.
                    Thread.sleep(1_000L);
                }
            }
            LOG.fine("Windows retained the staged installer after update");
        } catch (IOException | RuntimeException ex) {
            LOG.log(Level.FINE, "Could not remove the staged installer after update", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private static void deleteStaging(Path file) {
        try {
            Files.deleteIfExists(file);
            Files.deleteIfExists(file.getParent());
        } catch (IOException ex) {
            LOG.log(Level.FINE, "Could not remove installer staging files", ex);
        }
    }
}
