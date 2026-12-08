package mt.runtime;

import mt.runtime.exceptions.MTException;

/**
 * (07/12) Fichier TEXTE ouvert : l'unique objet du
 * monde qui porte une ressource externe vivante
 * (un flux), donc le seul qui se FERME.
 *
 * Modes : lecture (BufferedReader, UTF-8) ou
 * ecriture (Writer, UTF-8, ajout ou troncature).
 * Le binaire, le mode mixte et le deplacement
 * viendront en v2 -- en octets, ou ils sont exacts.
 */
public final class MTFileObject
        implements MTObject {

    /** Le mode, pour les gardes de contrat */
    public enum Mode {
        READ, WRITE, APPEND,
        BINARY_READ, BINARY_WRITE, BINARY_READ_WRITE
    }

    private final MTClass mtClass;
    private final Mode mode;
    private final String path;
    private final java.io.BufferedReader reader;
    private final java.io.Writer writer;
    private final java.io.RandomAccessFile raf;

    private boolean closed = false;

    public MTFileObject(
            MTClass mtClass,
            Mode mode,
            String path,
            java.io.BufferedReader reader,
            java.io.Writer writer) {

        this.mtClass = mtClass;
        this.mode = mode;
        this.path = path;
        this.reader = reader;
        this.writer = writer;
        this.raf = null;
    }

    /** (08/12) Constructeur BINAIRE : octets exacts */
    public MTFileObject(
            MTClass mtClass,
            Mode mode,
            String path,
            java.io.RandomAccessFile raf) {

        this.mtClass = mtClass;
        this.mode = mode;
        this.path = path;
        this.reader = null;
        this.writer = null;
        this.raf = raf;
    }

    public Mode mode() {
        return mode;
    }

    public String path() {
        return path;
    }

    public java.io.BufferedReader reader() {
        return reader;
    }

    public java.io.Writer writer() {
        return writer;
    }

    public java.io.RandomAccessFile raf() {
        return raf;
    }

    /** Garde : le fichier doit etre ouvert */
    public void exigerOuvert(String selector) {
        if (closed) {
            throw new MTException(
                "Fichier deja ferme (" + selector
                + ") : " + path);
        }
    }

    /** Ferme le flux sous-jacent, une seule fois */
    public void fermer() throws java.io.IOException {
        if (!closed) {
            closed = true;
            if (reader != null) {
                reader.close();
            }
            if (writer != null) {
                writer.close();
            }
            if (raf != null) {
                raf.close();
            }
        }
    }

    @Override
    public MTClass getMTClass() {
        return mtClass;
    }

    @Override
    public MTObject send(
            MTSymbol selector,
            MTObject... arguments) {

        MTMethod method =
            mtClass.lookupInstanceMethod(selector);

        if (method == null) {
            throw new MTException(
                "Message non compris : File >> "
                + selector);
        }

        return method.invoke(this, arguments);
    }

    @Override
    public MTString asString() {
        // Le chemin, nu -- la doctrine du contenu
        return mtClass.getContext()
            .newString(path);
    }

    @Override
    public String toString() {
        return "aFile: " + path;
    }
}
