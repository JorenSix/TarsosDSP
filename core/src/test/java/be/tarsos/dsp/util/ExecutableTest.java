package be.tarsos.dsp.util;

import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings("deprecation")
class ExecutableTest {
    @Test void absentExecutableDoesNotDownload(@org.junit.jupiter.api.io.TempDir Path empty) {
        assertNull(FFMPEGDownloader.findExecutable(empty.toString()));
        assertNull(FFMPEGDownloader.findExecutable(null));
        assertEquals(0, empty.toFile().list().length);
    }
}
