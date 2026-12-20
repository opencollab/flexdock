package org.flexdock.perspective.persist;

import org.flexdock.perspective.Perspective;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.abort;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class FilePersistenceHandlerTest {

    private static PerspectiveModel createModel() {
        Perspective perspective = new Perspective("one", "First perspective");

        return new PerspectiveModel("one", "one", new Perspective[] {perspective});
    }

    // Writes part of a layout, then fails, as a serializer error would
    private static Persister createFailingPersister() {
        return new Persister() {
            @Override
            public boolean store(OutputStream os, PerspectiveModel model) throws IOException {
                os.write("<PerspectiveModel".getBytes(StandardCharsets.UTF_8));
                throw new IOException("store failed");
            }

            @Override
            public PerspectiveModel load(InputStream is) {
                return null;
            }
        };
    }

    @Test
    void testNullKeyUsesDefaultFile(@TempDir File dir) throws Exception {
        File defaultFile = new File(dir, "default.xml");
        FilePersistenceHandler handler = new FilePersistenceHandler(defaultFile);

        assertEquals(defaultFile, handler.getPerspectiveFile(null));

        handler.store(null, createModel());

        assertTrue(defaultFile.isFile());
        assertTrue(defaultFile.length() > 0);
    }

    @Test
    void testKeyWithSeparatorIsUsedAsPath(@TempDir File dir) throws Exception {
        FilePersistenceHandler handler = new FilePersistenceHandler(new File(dir, "default.xml"));
        File keyFile = new File(dir, "sub/key.xml");

        assertEquals(keyFile, handler.getPerspectiveFile(keyFile.getPath()));

        handler.store(keyFile.getPath(), createModel());

        // The missing directory is created and the default file is left alone
        assertTrue(keyFile.isFile());
        assertFalse(new File(dir, "default.xml").exists());
    }

    @Test
    void testKeyWithoutSeparatorIsFileInDefaultDirectory(@TempDir File dir) {
        FilePersistenceHandler handler = new FilePersistenceHandler(new File(dir, "default.xml"));

        File file = handler.getPerspectiveFile("name.xml");

        // Only the path is checked: storing would write to the user's home directory
        assertEquals("name.xml", file.getName());
        assertEquals(FilePersistenceHandler.DEFAULT_PERSPECTIVE_DIR.getAbsoluteFile(),
                     file.getAbsoluteFile().getParentFile());
    }

    @Test
    void testLoadOfMissingFileGivesNull(@TempDir File dir) throws Exception {
        FilePersistenceHandler handler = new FilePersistenceHandler(new File(dir, "default.xml"));

        assertNull(handler.load(null));
        assertNull(handler.load(new File(dir, "missing.xml").getPath()));
        assertFalse(new File(dir, "default.xml").exists());
    }

    @Test
    void testStoredModelIsLoadedBack(@TempDir File dir) throws Exception {
        FilePersistenceHandler handler = new FilePersistenceHandler(new File(dir, "default.xml"));

        handler.store(null, createModel());
        PerspectiveModel result = handler.load(null);

        assertNotNull(result);
        assertEquals("one", result.getDefaultPerspective());
        assertEquals("one", result.getCurrentPerspective());
        assertEquals(1, result.getPerspectives().length);
        assertEquals("First perspective", result.getPerspectives()[0].getName());
    }

    @Test
    void testFailedStoreKeepsPreviousFile(@TempDir File dir) throws Exception {
        File file = new File(dir, "default.xml");
        new FilePersistenceHandler(file).store(null, createModel());
        byte[] stored = Files.readAllBytes(file.toPath());
        FilePersistenceHandler handler = new FilePersistenceHandler(file, createFailingPersister());

        assertThrows(IOException.class, () -> handler.store(null, createModel()));

        assertArrayEquals(stored, Files.readAllBytes(file.toPath()));
        // No other file is left behind
        assertArrayEquals(new String[] {"default.xml"}, dir.list());
    }

    @Test
    void testStoreKeepsHardLink(@TempDir File dir) throws Exception {
        File file = new File(dir, "default.xml");
        Files.write(file.toPath(), "old".getBytes(StandardCharsets.UTF_8));
        File link = Files.createLink(new File(dir, "link.xml").toPath(), file.toPath()).toFile();

        new FilePersistenceHandler(link).store(null, createModel());

        assertTrue(Files.isSameFile(file.toPath(), link.toPath()));
        assertEquals("one", new FilePersistenceHandler(file).load(null).getDefaultPerspective());
    }

    @Test
    void testStoreKeepsSymbolicLink(@TempDir File dir) throws Exception {
        File file = new File(dir, "default.xml");
        Files.write(file.toPath(), "old".getBytes(StandardCharsets.UTF_8));
        Path link;
        try {
            link = Files.createSymbolicLink(new File(dir, "link.xml").toPath(), file.toPath());
        } catch (UnsupportedOperationException | FileSystemException e) {
            // Windows needs Developer Mode or admin rights to create symbolic links
            abort("Symbolic links are not supported: " + e.getMessage());
            return;
        }

        new FilePersistenceHandler(link.toFile()).store(null, createModel());

        assertTrue(Files.isSymbolicLink(link));
        assertEquals("one", new FilePersistenceHandler(file).load(null).getDefaultPerspective());
    }

    @Test
    void testStoreRefusesReadOnlyFile(@TempDir File dir) throws Exception {
        File file = new File(dir, "default.xml");
        Files.write(file.toPath(), "old".getBytes(StandardCharsets.UTF_8));
        assertTrue(file.setWritable(false));
        try {
            // Root (e.g. in a container) can write to a read-only file
            assumeFalse(file.canWrite(), "Read-only file is writable by this user");
            FilePersistenceHandler handler = new FilePersistenceHandler(file);

            assertThrows(IOException.class, () -> handler.store(null, createModel()));

            assertEquals("old", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } finally {
            file.setWritable(true);
        }
    }

    @Test
    void testFailedFirstStoreLeavesNoFile(@TempDir File dir) {
        FilePersistenceHandler handler = new FilePersistenceHandler(new File(dir, "default.xml"),
                createFailingPersister());

        assertThrows(IOException.class, () -> handler.store(null, createModel()));

        assertEquals(0, dir.list().length);
    }

    @Test
    void testRelativeFileWithoutDirectoryIsValid(@TempDir File dir) throws Exception {
        FilePersistenceHandler handler = new FilePersistenceHandler(new File(dir, "default.xml"));

        // Validated only: storing would write to the working directory
        assertDoesNotThrow(() -> handler.validatePerspectiveFile(new File("relative.xml")));
    }

}
