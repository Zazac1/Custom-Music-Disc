package fr.zazac1.mp3musicdiscs;

import de.jarnbjo.vorbis.VorbisStream;
import java.io.*;
import java.nio.*;
import java.nio.file.*;

/** Single logical Vorbis stream. Validate pages and decode incrementally on both sides. */
public final class VorbisReader implements Closeable {
    private final DataInputStream input;
    private final VorbisStream decoder = new VorbisStream();
    private final ByteArrayOutputStream packet = new ByteArrayOutputStream();
    private final byte[] page = new byte[65307];
    private int sequence, serial, segments, index, offset, channels, rate;
    private long frames, end = -1;
    private boolean last;
    private static final int[] CRC = new int[256];

    static {
        for (int i = 0; i < 256; i++) {
            int v = i << 24;
            for (int n = 0; n < 8; n++) v = (v << 1) ^ (v < 0 ? 0x04c11db7 : 0);
            CRC[i] = v;
        }
    }

    public static Path cached(Path folder, String hash) {
        Path ogg = folder.resolve(hash + ".ogg");
        return Files.isRegularFile(ogg) ? ogg : folder.resolve(hash + ".mp3");
    }

    public static boolean ogg(Path path) throws IOException {
        try (DataInputStream in = new DataInputStream(Files.newInputStream(path))) {
            return Files.size(path) >= 4 && in.readInt() == 0x4f676753;
        }
    }

    static String extension(byte[] b) {
        return b.length >= 4 && b[0] == 'O' && b[1] == 'g' && b[2] == 'g' && b[3] == 'S' ? ".ogg" : ".mp3";
    }

    public static String extension(Path path) throws IOException {
        return ogg(path) ? ".ogg" : ".mp3";
    }

    public VorbisReader(Path path) throws IOException {
        input = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)));
        try {
            for (int i = 0; i < 3; i++) {
                byte[] b = packet();
                if (b == null || b.length < 7 || b[0] != 1 + i * 2 || b[1] != 'v' || b[2] != 'o'
                        || b[3] != 'r' || b[4] != 'b' || b[5] != 'i' || b[6] != 's')
                    throw new IOException("Expected Ogg Vorbis headers");
                if (i == 0) {
                    if (b.length != 30) throw new IOException("Invalid Vorbis identification");
                    channels = b[11] & 255;
                    rate = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).getInt(12);
                    int small = b[28] & 15, large = (b[28] & 255) >>> 4;
                    if (channels < 1 || channels > 2 || rate < 8000 || rate > 192000
                            || small < 6 || large > 13 || large < small || b[29] != 1)
                        throw new IOException("Unsupported Vorbis format");
                }
                // Metadata is not used for playback. Never allocate from user-supplied tag lengths.
                if (i == 1) b = new byte[]{3,'v','o','r','b','i','s',0,0,0,0,0,0,0,0,1};
                decoder.processPacket(b);
            }
        } catch (IOException | RuntimeException e) {
            input.close();
            throw new IOException("Invalid Ogg Vorbis stream", e);
        }
    }

    private void page() throws IOException {
        input.readFully(page, 0, 27);
        ByteBuffer h = ByteBuffer.wrap(page).order(ByteOrder.LITTLE_ENDIAN);
        int flags = page[5] & 255;
        if (sequence == 0) serial = h.getInt(14);
        if (h.getInt(0) != 0x5367674f || page[4] != 0 || flags > 7 || h.getInt(14) != serial
                || h.getInt(18) != sequence || ((flags & 2) != 0) != (sequence == 0)
                || ((flags & 1) != 0) != (packet.size() > 0))
            throw new IOException("Invalid Ogg page sequence");
        sequence++;
        last = (flags & 4) != 0;
        if (last) {
            end = h.getLong(6);
            if (end <= 0 || end < frames) throw new IOException("Invalid Vorbis duration");
        }
        segments = page[26] & 255;
        index = 0;
        offset = 27 + segments;
        input.readFully(page, 27, segments);
        int length = offset;
        for (int i = 27; i < offset; i++) length += page[i] & 255;
        input.readFully(page, offset, length - offset);
        int expected = h.getInt(22), crc = 0;
        h.putInt(22, 0);
        for (int i = 0; i < length; i++)
            crc = (crc << 8) ^ CRC[(crc >>> 24) ^ (page[i] & 255)];
        if (crc != expected) throw new IOException("Ogg checksum mismatch");
    }

    private byte[] packet() throws IOException {
        while (true) {
            while (index == segments) {
                if (last) {
                    if (packet.size() != 0 || input.read() != -1 || frames != end)
                        throw new IOException("Incomplete or chained Vorbis stream");
                    return null;
                }
                page();
            }
            int size = page[27 + index++] & 255;
            if (packet.size() + size > 4194304) throw new IOException("Oversized Vorbis packet");
            packet.write(page, offset, size);
            offset += size;
            if (size < 255) {
                byte[] b = packet.toByteArray();
                packet.reset();
                return b;
            }
        }
    }

    public int rate() { return rate; }

    public byte[] nextMono() throws IOException {
        for (;;) {
            byte[] b = packet();
            if (b == null) return null;
            if (b.length == 0 || (b[0] & 1) != 0) throw new IOException("Invalid audio packet");
            byte[] pcm;
            try { pcm = decoder.processPacket(b); }
            catch (RuntimeException e) { throw new IOException("Invalid Vorbis audio", e); }
            if (pcm == null) continue;
            int samples = pcm.length / (2 * channels);
            if (last) samples = (int) Math.min(samples, end - frames);
            frames += samples;
            if (frames > 86400L * rate) throw new IOException("Audio exceeds 24 hours");
            if (samples == 0) continue;
            ByteBuffer src = ByteBuffer.wrap(pcm);
            ByteBuffer mono = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < samples; i++) {
                int value = src.getShort();
                if (channels == 2) value = (value + src.getShort()) / 2;
                mono.putShort((short) value);
            }
            return mono.array();
        }
    }

    public static double duration(Path file) throws IOException {
        try (VorbisReader stream = new VorbisReader(file)) {
            while (stream.nextMono() != null) { /* validate the entire upload */ }
            return (double) stream.frames / stream.rate;
        }
    }

    public void close() throws IOException { input.close(); }
}
