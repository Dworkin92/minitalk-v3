package mt.runtime.primitives;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

import mt.runtime.MTClass;
import mt.runtime.MTContext;
import mt.runtime.MTFileObject;
import mt.runtime.MTObject;
import mt.runtime.MTString;
import mt.runtime.exceptions.MTException;

/**
 * (07/12) File, cote classe (les ouvertures) et
 * cote instance (lectures et ecritures).
 * Doctrine : un mode, un selecteur ; le fichier
 * absent est une erreur explicite ; la fin de
 * fichier rend nil (ifNil: fait le reste).
 */
public final class MTFilePrimitives {

    private MTFilePrimitives() {
    }

    private static MTContext context(MTObject receiver) {
        return receiver.getMTClass().getContext();
    }

    /** Cast durci : le receveur doit etre un File */
    private static MTFileObject asFile(
            MTObject value,
            String selector) {

        if (value instanceof MTFileObject f) {
            return f;
        }

        throw new MTException(
            value + " n'est pas un File (" + selector
            + ")");
    }

    /** Cast durci : l'argument doit etre une String */
    private static MTString asString(
            MTObject value,
            String selector) {

        if (value instanceof MTString s) {
            return s;
        }

        throw new MTException(
            value + " n'est pas une String ("
            + selector + ")");
    }

    //
    // Ouvertures -- cote CLASSE : File openRead: ...
    //

    @Primitive(value = "openRead:", classSide = true)
    public static MTObject openRead(
            MTObject receiver,
            MTObject... arguments) {

        return ouvrir(context(receiver),
            MTFileObject.Mode.READ,
            asString(arguments[0], "openRead:")
                .javaValue(),
            "openRead:");
    }

    @Primitive(value = "openWrite:", classSide = true)
    public static MTObject openWrite(
            MTObject receiver,
            MTObject... arguments) {

        return ouvrir(context(receiver),
            MTFileObject.Mode.WRITE,
            asString(arguments[0], "openWrite:")
                .javaValue(),
            "openWrite:");
    }

    @Primitive(value = "openAppend:", classSide = true)
    public static MTObject openAppend(
            MTObject receiver,
            MTObject... arguments) {

        return ouvrir(context(receiver),
            MTFileObject.Mode.APPEND,
            asString(arguments[0], "openAppend:")
                .javaValue(),
            "openAppend:");
    }

    /** Fabrique privee : les trois ouvertures partagent tout */
    private static MTObject ouvrir(
            MTContext world,
            MTFileObject.Mode mode,
            String path,
            String selector) {

        try {
            switch (mode) {

                case READ: {
                    if (!java.nio.file.Files.exists(
                            java.nio.file.Path.of(path))) {
                        throw new MTException(
                            "Fichier introuvable ("
                            + selector + ") : " + path);
                    }

                    BufferedReader reader =
                        new BufferedReader(
                            new InputStreamReader(
                                new FileInputStream(path),
                                StandardCharsets.UTF_8));

                    return new MTFileObject(
                        world.getFileClass(), mode,
                        path, reader, null);
                }

                default: {
                    boolean ajout =
                        mode == MTFileObject.Mode.APPEND;

                    BufferedWriter writer =
                        new BufferedWriter(
                            new OutputStreamWriter(
                                new FileOutputStream(
                                    path, ajout),
                                StandardCharsets.UTF_8));

                    return new MTFileObject(
                        world.getFileClass(), mode,
                        path, null, writer);
                }
            }
        }
        catch (IOException e) {
            throw new MTException(
                "Ouverture impossible (" + selector
                + ") : " + path + " -- "
                + e.getMessage());
        }
    }

    //
    // Lectures -- cote INSTANCE
    //

    /**
     * readLine : la ligne SANS sa fin, ou nil en fin
     * de fichier (doctrine).
     */
    @Primitive("readLine")
    public static MTObject readLine(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver, "readLine");
        self.exigerOuvert("readLine");

        if (self.mode() != MTFileObject.Mode.READ) {
            throw new MTException(
                "Fichier ouvert en ecriture,"
                + " pas en lecture (readLine) : "
                + self.path());
        }

        try {
            String ligne = self.reader().readLine();

            if (ligne == null) {
                return context(receiver).nil();
            }

            return context(receiver).newString(ligne);
        }
        catch (IOException e) {
            throw new MTException(
                "Echec de lecture (readLine) : "
                + e.getMessage());
        }
    }

    /** atEnd : vrai quand il n'y a plus rien a lire */
    @Primitive("atEnd")
    public static MTObject atEnd(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver, "atEnd");
        self.exigerOuvert("atEnd");

        if (self.mode() != MTFileObject.Mode.READ) {
            throw new MTException(
                "Fichier ouvert en ecriture,"
                + " pas en lecture (atEnd) : "
                + self.path());
        }

        try {
            self.reader().mark(1);
            int premier = self.reader().read();
            self.reader().reset();

            return context(receiver).newBoolean(
                premier < 0);
        }
        catch (IOException e) {
            throw new MTException(
                "Echec de lecture (atEnd) : "
                + e.getMessage());
        }
    }

    /** readAll : tout le fichier en une String */
    @Primitive("readAll")
    public static MTObject readAll(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver, "readAll");
        self.exigerOuvert("readAll");

        if (self.mode() != MTFileObject.Mode.READ) {
            throw new MTException(
                "Fichier ouvert en ecriture,"
                + " pas en lecture (readAll) : "
                + self.path());
        }

        try {
            StringBuilder tout = new StringBuilder();
            char[] tampon = new char[8192];
            int lus;

            while ((lus = self.reader().read(tampon))
                    >= 0) {
                tout.append(tampon, 0, lus);
            }

            return context(receiver).newString(
                tout.toString());
        }
        catch (IOException e) {
            throw new MTException(
                "Echec de lecture (readAll) : "
                + e.getMessage());
        }
    }

    //
    // Ecritures -- cote INSTANCE. Chaque ecriture
    // est FLUSHEE : ce qui est ecrit est visible,
    // meme si le programme meurt avant le close.
    //

    @Primitive("write:")
    public static MTObject write(
            MTObject receiver,
            MTObject... arguments) {

        return ecrire(receiver, arguments, "",
            "write:");
    }

    @Primitive("writeLn:")
    public static MTObject writeLn(
            MTObject receiver,
            MTObject... arguments) {

        return ecrire(receiver, arguments,
            System.lineSeparator(), "writeLn:");
    }

    private static MTObject ecrire(
            MTObject receiver,
            MTObject[] arguments,
            String finDeLigne,
            String selector) {

        MTFileObject self = asFile(receiver, selector);
        self.exigerOuvert(selector);

        if (self.mode() == MTFileObject.Mode.READ) {
            throw new MTException(
                "Fichier ouvert en lecture,"
                + " pas en ecriture (" + selector
                + ") : " + self.path());
        }

        MTString texte = asString(arguments[0], selector);

        try {
            self.writer().write(texte.javaValue());
            self.writer().write(finDeLigne);
            self.writer().flush();
        }
        catch (IOException e) {
            throw new MTException(
                "Echec d'ecriture (" + selector
                + ") : " + e.getMessage());
        }

        return self;
    }

    //
    // Fermeture -- le fichier se ferme, pas le monde
    //

    /** close : rend le fichier lui-meme (convention do:) */
    @Primitive("close")
    public static MTObject close(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver, "close");

        try {
            self.fermer();
        }
        catch (IOException e) {
            throw new MTException(
                "Echec de fermeture (close) : "
                + e.getMessage());
        }

        return self;
    }
}
