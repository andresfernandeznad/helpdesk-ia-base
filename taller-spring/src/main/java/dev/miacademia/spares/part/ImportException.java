package dev.miacademia.spares.part;

/** A line of the file that cannot be imported. */
public class ImportException extends Exception {

    private final int line;

    public ImportException(int line, String message) {
        super(message);
        this.line = line;
    }

    public int getLine() {
        return line;
    }
}
