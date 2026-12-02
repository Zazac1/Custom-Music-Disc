package fr.zazac1.mp3musicdiscs.client.input;
@com.github.bsideup.jabel.Desugar
public record KeyEvent(int key, int scanCode, int modifiers) {
    public boolean hasControlDown() { return (modifiers & (2 | 8)) != 0; }
    public boolean hasShiftDown() { return (modifiers & 1) != 0; }
    public boolean hasAltDown() { return (modifiers & 4) != 0; }
}
