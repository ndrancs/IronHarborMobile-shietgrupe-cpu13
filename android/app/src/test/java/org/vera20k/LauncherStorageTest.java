package org.vera20k;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class LauncherStorageTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test public void directSelectionAtomicallyUpdatesConfigWithoutCopyingGameFiles() throws Exception {
        File files = temporary.newFolder("files");
        Path install = temporary.newFolder("original-game").toPath();
        Files.write(install.resolve("ra2.mix"), new byte[] {1});
        Files.write(install.resolve("ra2md.mix"), new byte[] {2});
        Path legacyConfig = files.toPath().resolve("config.toml");
        Files.write(legacyConfig, "[paths]\nra2_dir = \"old\"\n".getBytes(StandardCharsets.UTF_8));
        Path config = files.toPath().resolve("Config/config.toml");

        LauncherConfigPublisher.publish(files,
                "[paths]\nra2_dir = \"" + install.toString().replace("\\", "\\\\") + "\"\n");

        assertTrue(new String(Files.readAllBytes(config), StandardCharsets.UTF_8).contains(install.toString()));
        assertTrue(new String(Files.readAllBytes(legacyConfig), StandardCharsets.UTF_8).contains("ra2_dir = \"old\""));
        assertTrue(Files.exists(install.resolve("ra2.mix")));
        assertEquals(2, install.toFile().listFiles().length);
        assertEquals(2, files.listFiles().length);
    }

    @Test public void publishesConfigUnderDocumentsCompatibilityDirectoryWhenNoRootConfigExists() throws Exception {
        File dataRoot = temporary.newFolder("data-root");
        File config = new File(dataRoot, "Config/config.toml");

        LauncherConfigPublisher.publish(dataRoot, "[paths]\nra2_dir = 'game'\n");

        assertTrue(config.isFile());
        assertFalse(new File(dataRoot, "config.toml").exists());
        assertTrue(new String(Files.readAllBytes(config.toPath()), StandardCharsets.UTF_8).contains("ra2_dir = 'game'"));
    }

    @Test public void dataRootPointerIsAtomicallyCreatedAndCanReturnToPrivateStorage() throws Exception {
        File files = temporary.newFolder("files");
        File shared = temporary.newFolder("shared");
        File pointer = new File(files, "launcher-data-root.txt");

        LauncherDataRootPointer.publish(files, shared);
        assertEquals(shared.getCanonicalPath(), new String(Files.readAllBytes(pointer.toPath()), StandardCharsets.UTF_8));
        LauncherDataRootPointer.clear(files);
        assertFalse(pointer.exists());
    }
}
