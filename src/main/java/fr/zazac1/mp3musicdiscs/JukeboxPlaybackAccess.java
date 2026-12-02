package fr.zazac1.mp3musicdiscs;
/** Playback clock supplied by the port where vanilla has no ticking jukebox. */
public interface JukeboxPlaybackAccess {
 long custommusicdisc$ticks(); long custommusicdisc$start();
 boolean custommusicdisc$isPlaying(); void custommusicdisc$setPlaying(boolean value);
}
