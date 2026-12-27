package fr.zazac1.mp3musicdiscs.client;

import javazoom.jl.decoder.*;

import net.minecraft.client.audio.IAudioStream;

import org.lwjgl.system.MemoryUtil;

import java.io.*;
import java.nio.*;
import java.nio.file.*;

import javax.sound.sampled.AudioFormat;

/** Incremental PCM decoding for Minecraft's native streaming/positional sound engine. */
final class Mp3AudioStream implements IAudioStream {
    private final Bitstream stream;
    private final fr.zazac1.mp3musicdiscs.VorbisReader vorbis;
    private final Decoder decoder = new Decoder();
    private AudioFormat format;
    private byte[] frame = new byte[0];
    private int position;
    private boolean ended;

    Mp3AudioStream(Path file, double skipSeconds) throws IOException {
        vorbis = fr.zazac1.mp3musicdiscs.VorbisReader.ogg(file)
                ? new fr.zazac1.mp3musicdiscs.VorbisReader(file) : null;
        stream = vorbis == null ? new Bitstream(new BufferedInputStream(Files.newInputStream(file))) : null;
        if (vorbis != null) format = new AudioFormat(vorbis.rate(), 16, 1, true, false);
        try {
            if (!next()) throw new IOException("Empty audio stream");
            long skip =
                    (long) (Math.max(0, skipSeconds) * format.getFrameRate())
                            * format.getFrameSize();
            while (skip > 0) {
                int count = (int) Math.min(skip, frame.length - position);
                position += count;
                skip -= count;
                if (position == frame.length && !next()) break;
            }
        } catch (IOException error) {
            close();
            throw error;
        }
    }

    private boolean next() throws IOException {
        if (ended) return false;
        if (vorbis != null) {
            byte[] decoded = vorbis.nextMono();
            if (decoded == null) {
                ended = true;
                return false;
            }
            frame = decoded;
            position = 0;
            return true;
        }
        try {
            Header header = stream.readFrame();
            if (header == null) {
                ended = true;
                return false;
            }
            SampleBuffer samples = (SampleBuffer) decoder.decodeFrame(header, stream);
            if (format == null)
                format = new AudioFormat(samples.getSampleFrequency(), 16, 1, true, false);
            int channels = samples.getChannelCount(), frames = samples.getBufferLength() / channels;
            frame = new byte[frames * 2];
            var pcm = ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < frames; i++) {
                int mixed = 0;
                for (int channel = 0; channel < channels; channel++)
                    mixed += samples.getBuffer()[i * channels + channel];
                pcm.putShort((short) (mixed / channels));
            }
            position = 0;
            stream.closeFrame();
            return true;
        } catch (Exception error) {
            throw new IOException("MP3 decoding failed", error);
        }
    }

    public AudioFormat getFormat() {
        return format;
    }

    public ByteBuffer read(int size) throws IOException {
        ByteBuffer output = MemoryUtil.memAlloc(size);
        try {
            while (output.hasRemaining()) {
                if (position == frame.length && !next()) break;
                int count = Math.min(output.remaining(), frame.length - position);
                output.put(frame, position, count);
                position += count;
            }
            output.flip(); return output;
        } catch (IOException error) {
            MemoryUtil.memFree(output);
            throw error;
        }
    }

    public void close() throws IOException {
        ended = true;
        try {
            if (vorbis != null) vorbis.close();
            else stream.close();
        } catch (Exception error) {
            throw new IOException(error);
        }
    }
}
