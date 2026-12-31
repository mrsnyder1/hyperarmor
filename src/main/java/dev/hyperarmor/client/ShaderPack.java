package dev.hyperarmor.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Makes shaderpacks/Hyperarmor-Advanced.zip on the player's computer: the Advanced pack from their own copy of Radiance,
 * plus the files this mod adds or changes (pack/ in the jar). Nothing else of Radiance is shipped with the mod.
 */
final class ShaderPack {
    private static final Logger LOG = LoggerFactory.getLogger("hyperarmor");
    private static final String NAME = "Hyperarmor-Advanced.zip", STAMP = "hyperarmor.txt", BASE = "shaders/world/ray_tracing/advanced.zip";
    /** SHA-256 over names and contents of the Advanced pack in Radiance 0.1.6-alpha, the one the changes were made for. */
    private static final String BASE_DIGEST = "cf3a4c75bac8b687a9218bacaa8ab95902abe7247fa2f9fe4373bf80181a15dc";
    private static String problem;

    private ShaderPack() {}

    static void register() {
        FabricLoader loader = FabricLoader.getInstance();
        if (!loader.isModLoaded("radiance")) problem = "hyperarmor.setup.no_radiance";
        else {
            try {
                install(loader);
            } catch (IOException | NoSuchAlgorithmException e) {
                LOG.error("Could not create {}", NAME, e);
                problem = "hyperarmor.setup.failed";
            }
        }
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            String message = problem != null ? problem : isSelected(loader) ? null : "hyperarmor.setup.select";
            if (message != null) client.execute(() -> {
                if (client.player != null) client.player.sendMessage(Text.translatable(message).formatted(Formatting.GOLD), false);
            });
        });
    }

    private static void install(FabricLoader loader) throws IOException, NoSuchAlgorithmException {
        ModContainer self = loader.getModContainer("hyperarmor").orElseThrow();
        Path target = loader.getGameDir().resolve("shaderpacks").resolve(NAME);
        String version = self.getMetadata().getVersion().getFriendlyString();
        if (version.equals(installedVersion(target))) return;

        Path base = loader.getModContainer("radiance").orElseThrow().findPath(BASE).orElse(null);
        TreeMap<String, byte[]> files = base == null ? new TreeMap<>() : read(base);
        if (!BASE_DIGEST.equals(digest(files))) {
            LOG.warn("This Radiance does not contain the Advanced shader pack of 0.1.6-alpha, so {} was not created", NAME);
            problem = "hyperarmor.setup.wrong_radiance";
            return;
        }
        files.putAll(read(self.findPath("pack.zip").orElseThrow(() -> new IOException("pack.zip is missing from the mod"))));
        files.put(STAMP, version.getBytes(StandardCharsets.UTF_8));
        Files.createDirectories(target.getParent());
        Path temporary = target.resolveSibling(NAME + ".tmp");
        try (OutputStream out = Files.newOutputStream(temporary); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, byte[]> file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue());
                zip.closeEntry();
            }
        }
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        LOG.info("Created {}", target);
    }

    private static String installedVersion(Path pack) {
        if (!Files.isRegularFile(pack)) return null;
        try (ZipFile zip = new ZipFile(pack.toFile())) {
            ZipEntry stamp = zip.getEntry(STAMP);
            if (stamp == null) return null;
            try (InputStream in = zip.getInputStream(stamp)) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            return null;
        }
    }

    private static TreeMap<String, byte[]> read(Path pack) throws IOException {
        TreeMap<String, byte[]> files = new TreeMap<>();
        try (InputStream in = Files.newInputStream(pack); ZipInputStream zip = new ZipInputStream(in)) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) if (!entry.isDirectory()) files.put(entry.getName(), zip.readAllBytes());
        }
        return files;
    }

    private static String digest(TreeMap<String, byte[]> files) throws NoSuchAlgorithmException {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        files.forEach((name, data) -> {
            sha.update(name.getBytes(StandardCharsets.UTF_8));
            sha.update((byte) 0);
            sha.update(data);
        });
        return HexFormat.of().formatHex(sha.digest());
    }

    /** Radiance writes the chosen pack into its pipeline file. */
    private static boolean isSelected(FabricLoader loader) {
        try {
            return Files.readString(loader.getGameDir().resolve("radiance/pipeline.yaml")).contains(NAME);
        } catch (IOException e) {
            return false;
        }
    }
}
