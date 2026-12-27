package fr.zazac1.mp3musicdiscs;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class VorbisTest {
    @TempDir Path temp;

    private Path fixture(String name) throws IOException {
        Path path = temp.resolve(name);
        try (InputStream input = getClass().getResourceAsStream("/vorbis/" + name)) {
            Files.copy(input, path);
        }
        return path;
    }

    @Test void decodeOriginals() throws IOException {
        for (String name : new String[]{"mono.ogg", "stereo.ogg"}) {
            Path file = fixture(name);
            String hash = MusicProtocol.digest(file);
            assertEquals(1.25, AudioConversion.inspect(file).seconds(), .001);
            try (VorbisReader stream = new VorbisReader(file)) {
                assertEquals(44100, stream.rate());
                int peak = 0, crossings = 0, previous = 0;
                for (byte[] chunk; (chunk = stream.nextMono()) != null;) {
                    ByteBuffer buf = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN);
                    while (buf.hasRemaining()) {
                        int value = buf.getShort();
                        if (previous <= 0 && value > 0) crossings++;
                        previous = value;
                        peak = Math.max(peak, Math.abs(value));
                    }
                }
                assertEquals(550, crossings, 12);
                assertTrue(peak > 1000 && peak < 8000);
            }
            assertEquals(hash, MusicProtocol.digest(file));
        }
    }

    @Test void invalidAudio() throws IOException {
        Path opus = fixture("opus.ogg");
        assertThrows(IOException.class, () -> AudioConversion.inspect(opus));
        Path file = fixture("mono.ogg");
        byte[] bytes = Files.readAllBytes(file);
        bytes[bytes.length - 1] ^= 1;
        Files.write(file, bytes);
        assertThrows(IOException.class, () -> AudioConversion.inspect(file));
        Files.write(file, java.util.Arrays.copyOf(bytes, bytes.length - 2));
        assertThrows(IOException.class, () -> AudioConversion.inspect(file));
    }

    @Test void existingMp3() throws IOException {
        Path file = fixture("legacy.mp3");
        assertEquals(".mp3", VorbisReader.extension(file));
        assertTrue(AudioConversion.inspect(file).seconds() > 0);
    }

    @Test void sharePreservesOriginalFiles() throws IOException {
        DiscLibraryConfig config = new DiscLibraryConfig();
        for (String name : new String[]{"stereo.ogg", "legacy.mp3"}) {
            DiscDefinition disc = new DiscDefinition();
            disc.source_mp3 = fixture(name).toString();
            config.global_library.add(disc);
        }
        Path bundle = temp.resolve("mixed.zip");
        DiscShare.exportTo(config, bundle);
        DiscLibraryConfig copy = DiscShare.read(bundle).install(temp.resolve("installed"));
        assertEquals(2, copy.global_library.size());
        for (int i = 0; i < 2; i++) {
            Path before = Paths.get(config.global_library.get(i).source_mp3);
            Path after = Paths.get(copy.global_library.get(i).source_mp3);
            assertTrue(after.toString().endsWith(VorbisReader.extension(before)));
            assertArrayEquals(Files.readAllBytes(before), Files.readAllBytes(after));
        }
    }
}
