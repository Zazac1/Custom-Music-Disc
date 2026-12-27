package fr.zazac1.mp3musicdiscs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Keeps the source MP3 safely in the mod cache and produces Ogg Vorbis for Minecraft's native sound
 * pipeline.
 */
public final class AudioConversion {
    @com.github.bsideup.jabel.Desugar
    public record AudioInfo(String hash, long size, double seconds) {}

    public static AudioInfo inspect(Path file) throws IOException {
        long size = Files.size(file);
        if (size < 1 || size > MusicProtocol.MAX_AUDIO)
            throw new IOException("Audio must be between 1 byte and 64 MiB.");
        if (VorbisReader.ogg(file)) {
            double duration = VorbisReader.duration(file);
            if (!Double.isFinite(duration) || duration <= 0 || duration > 86400)
                throw new IOException("Vorbis duration must be between 0 and 86400 seconds.");
            return new AudioInfo(MusicProtocol.digest(file), size, duration);
        }
        double seconds = 0;
        try (var input = new java.io.BufferedInputStream(Files.newInputStream(file))) {
            var stream = new javazoom.jl.decoder.Bitstream(input);
            var decoder = new javazoom.jl.decoder.Decoder();
            javazoom.jl.decoder.Header header;
            while ((header = stream.readFrame()) != null) {
                decoder.decodeFrame(header, stream);
                seconds += header.ms_per_frame() / 1000.0;
                stream.closeFrame();
            }
        } catch (Exception error) {
            throw new IOException("This file does not contain decodable MP3 or Ogg Vorbis audio.", error);
        }
        if (!Double.isFinite(seconds) || seconds <= 0 || seconds > 86400)
            throw new IOException("MP3 duration is not supported.");
        return new AudioInfo(MusicProtocol.digest(file), size, seconds);
    }

    private AudioConversion() {}

    public static void importAndConvert(DiscDefinition disc, Path selectedMp3) {
        try {
            Path cachedMp3 = DiscLibrary.audioDirectory().resolve(disc.id + VorbisReader.extension(selectedMp3));
            Files.copy(selectedMp3, cachedMp3, StandardCopyOption.REPLACE_EXISTING);
            disc.source_mp3 = cachedMp3.toAbsolutePath().toString();
            disc.audio_ogg =
                    DiscLibrary.audioDirectory()
                            .resolve(disc.id + ".ogg")
                            .toAbsolutePath()
                            .toString();
            disc.audio_status = "converting";
            disc.audio_error = "";
            DiscLibrary.save();
            Thread converter = new Thread(() -> convert(disc), "mp3musicdiscs-ogg-converter");
            converter.setDaemon(true);
            converter.start();
        } catch (IOException error) {
            disc.audio_status = "import_failed";
            disc.audio_error =
                    error.getMessage() == null ? "Could not copy audio" : error.getMessage();
            DiscLibrary.save();
        }
    }

    private static void convert(DiscDefinition disc) {
        try {
            // Validate with the bundled decoder before considering a local-playback fallback.
            // An invalid file must not become a selectable but permanently silent disc.
            try {
                var info = inspect(java.nio.file.Paths.get(disc.source_mp3));
                disc.audio_hash = info.hash();
                disc.audio_size = info.size();
                disc.duration_seconds = info.seconds();
                if (disc.source_mp3.endsWith(".ogg")) {
                    disc.audio_ogg = disc.source_mp3;
                    disc.audio_status = "ready";
                    DiscLibrary.audioCompleted(disc);
                    return;
                }
            } catch (Exception invalid) {
                disc.audio_status = "import_failed";
                disc.audio_error = "This file does not contain decodable MP3 or Ogg Vorbis audio.";
                DiscLibrary.audioCompleted(disc);
                return;
            }
            Process process =
                    new ProcessBuilder(
                                    fr.zazac1.mp3musicdiscs.Java8.list(
                                            "ffmpeg",
                                            "-y",
                                            "-v",
                                            "error",
                                            "-i",
                                            disc.source_mp3,
                                            "-map_metadata",
                                            "-1",
                                            "-vn",
                                            "-c:a",
                                            "libvorbis",
                                            "-q:a",
                                            "5",
                                            disc.audio_ogg))
                            .redirectErrorStream(true)
                            .start();
            String output = new String(fr.zazac1.mp3musicdiscs.Java8.readAllBytes(process.getInputStream()));
            if (process.waitFor() == 0 && Files.isRegularFile(java.nio.file.Paths.get(disc.audio_ogg))) {
                disc.audio_status = "ready";
                disc.audio_error = "";
            } else {
                disc.audio_status = "mp3_fallback";
                disc.audio_error =
                        fr.zazac1.mp3musicdiscs.Java8.isBlank(output)
                                ? "Ogg encoder unavailable; using local MP3 playback."
                                : fr.zazac1.mp3musicdiscs.Java8.strip(output);
            }
        } catch (Exception error) {
            // The embedded Java decoder still lets an imported MP3 play while the release encoder
            // is unavailable.
            disc.audio_status = "mp3_fallback";
            disc.audio_error = "Ogg encoder unavailable; using local MP3 playback.";
        }
        DiscLibrary.audioCompleted(disc);
    }
}
