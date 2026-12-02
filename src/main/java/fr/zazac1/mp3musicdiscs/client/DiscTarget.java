package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscLibrary;

import java.util.List;

@com.github.bsideup.jabel.Desugar

record DiscTarget(String id, String name) {
    static final DiscTarget GLOBAL = new DiscTarget("global", "");

    boolean isWorld() {
        return !id.equals("global");
    }

    List<DiscDefinition> discs() {
        return DiscLibrary.config().library(id, name);
    }

    String displayName() {
        return isWorld() ? name : MusicScreen.text("global_library").getString();
    }
}
