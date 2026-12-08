package mt.runtime.primitives;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.io.EOFException;
import java.io.OutputStreamWriter;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

import mt.runtime.MTClass;
import mt.runtime.MTContext;
import mt.runtime.MTFileObject;
import mt.runtime.MTObject;
import mt.runtime.MTString;
import mt.runtime.MTInteger;
import mt.runtime.MTFloat;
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

    /** Garde : le fichier doit etre binaire et lisible */
    private static void exigerBinaireLisible(
            MTFileObject self,
            String selector) {

        if (self.mode()
                != MTFileObject.Mode.BINARY_READ
            && self.mode()
                != MTFileObject.Mode.BINARY_READ_WRITE) {

            throw new MTException(
                selector + " lit un fichier BINAIRE"
                + " en lecture : " + self.path()
                + " est en mode " + self.mode());
        }
    }

    /** Garde : le fichier doit etre binaire et ecrivable */
    private static void exigerBinaireEcrivable(
            MTFileObject self,
            String selector) {

        if (self.mode()
                != MTFileObject.Mode.BINARY_WRITE
            && self.mode()
                != MTFileObject.Mode.BINARY_READ_WRITE) {

            throw new MTException(
                selector + " ecrit dans un fichier"
                + " BINAIRE : " + self.path()
                + " est en mode " + self.mode());
        }
    }

    /** Garde : le fichier doit etre binaire --
     * lecture OU ecriture : deplacer le curseur
     * n'ecrit rien. */
    private static void exigerBinaire(
            MTFileObject self,
            String selector) {

        if (self.raf() == null) {
            throw new MTException(
                selector + " deplace un fichier"
                + " BINAIRE : " + self.path()
                + " est en mode " + self.mode());
        }
    }

    /** Cast durci : l'argument doit etre un Integer */
    private static MTInteger asInteger(
            MTObject value,
            String selector) {

        if (value instanceof MTInteger i) {
            return i;
        }

        throw new MTException(
            value + " n'est pas un Integer ("
            + selector + ")");
    }

    /** Cast durci : l'argument doit etre un Float */
    private static MTFloat asFloat(
            MTObject value,
            String selector) {

        if (value instanceof MTFloat f) {
            return f;
        }

        throw new MTException(
            value + " n'est pas un Float ("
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

    //
    // (08/12) Ouvertures BINAIRES -- un mode, un
    // selecteur. Octets exacts ; la FIN de fichier
    // rend nil, comme le texte.
    //

    @Primitive(value = "openBinaryRead:", classSide = true)
    public static MTObject openBinaryRead(
            MTObject receiver,
            MTObject... arguments) {

        return ouvrirBinaire(context(receiver),
            asString(arguments[0], "openBinaryRead:")
                .javaValue(),
            false, false, "openBinaryRead:");
    }

    /** Vide le fichier existant, comme openWrite: */
    @Primitive(value = "openBinaryWrite:", classSide = true)
    public static MTObject openBinaryWrite(
            MTObject receiver,
            MTObject... arguments) {

        return ouvrirBinaire(context(receiver),
            asString(arguments[0], "openBinaryWrite:")
                .javaValue(),
            true, true, "openBinaryWrite:");
    }

    /** Conserve le contenu ; position initiale : 0 */
    @Primitive(value = "openBinaryReadWrite:", classSide = true)
    public static MTObject openBinaryReadWrite(
            MTObject receiver,
            MTObject... arguments) {

        return ouvrirBinaire(context(receiver),
            asString(arguments[0], "openBinaryReadWrite:")
                .javaValue(),
            false, true, "openBinaryReadWrite:");
    }

    private static MTObject ouvrirBinaire(
            MTContext world,
            String path,
            boolean vider,
            boolean ecrire,
            String selector) {

        if (!ecrire && !java.nio.file.Files.exists(
                java.nio.file.Path.of(path))) {
            throw new MTException(
                "Fichier introuvable (" + selector
                + ") : " + path);
        }

        try {
            RandomAccessFile raf =
                new RandomAccessFile(path, "rw");

            // openBinaryWrite: vide l'existant ; les
            // autres modes conservent le contenu.
            if (vider) {
                raf.setLength(0);
            }

            return new MTFileObject(
                world.getFileClass(),
                ecrire
                    ? (vider
                        ? MTFileObject.Mode.BINARY_WRITE
                        : MTFileObject.Mode
                            .BINARY_READ_WRITE)
                    : MTFileObject.Mode.BINARY_READ,
                path, raf);
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Ouverture impossible (" + selector
                + ") : " + path + " -- "
                + e.getMessage());
        }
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

        // (08/12) Garde d'honnetete : le binaire
        // n'entre pas ici, et le message le dit.
        if (self.raf() != null) {
            throw new MTException(
                "readLine travaille en TEXTE : "
                + self.path() + " est un fichier"
                + " binaire");
        }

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

    /**
     * atEnd : vrai quand il ne reste rien a lire.
     * (08/12) Les deux mondes : le BINAIRE juge par
     * la position, le TEXTE par mark/reset.
     */
    @Primitive("atEnd")
    public static MTObject atEnd(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver, "atEnd");
        self.exigerOuvert("atEnd");

        // BINAIRE : la position parle en octets
        if (self.raf() != null) {
            try {
                return context(receiver).newBoolean(
                    self.raf().getFilePointer()
                    >= self.raf().length());
            }
            catch (java.io.IOException e) {
                throw new MTException(
                    "Echec de lecture (atEnd) : "
                    + e.getMessage());
            }
        }

        if (self.mode() != MTFileObject.Mode.READ) {
            throw new MTException(
                "atEnd lit le TEXTE : " + self.path()
                + " est en mode " + self.mode());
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

        // (08/12) Garde d'honnetete : le binaire
        // n'entre pas ici, et le message le dit.
        if (self.raf() != null) {
            throw new MTException(
                "readAll travaille en TEXTE : "
                + self.path() + " est un fichier"
                + " binaire");
        }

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

        // (08/12) Garde d'honnetete : le binaire
        // n'entre pas ici, et le message le dit.
        if (self.raf() != null) {
            throw new MTException(
                selector + " travaille en TEXTE : "
                + self.path() + " est un fichier"
                + " binaire");
        }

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
    // (08/12) Lectures BINAIRES typees, big-endian
    // (convention Java/reseau, decision du 07/12).
    // Fin de fichier : nil. Fichier TRONQUE au
    // milieu d'une valeur : erreur explicite -- un
    // enregistrement coupe en deux ne se murmure
    // pas, il se crie.
    //

    /** Vrai si la position est a la fin du flux */
    private static boolean auBout(MTFileObject self)
            throws java.io.IOException {

        return self.raf().getFilePointer()
            >= self.raf().length();
    }

    @Primitive("readByte")
    public static MTObject readByte(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver, "readByte");
        self.exigerOuvert("readByte");
        exigerBinaireLisible(self, "readByte");

        try {
            if (auBout(self)) {
                return context(receiver).nil();
            }

            return context(receiver).newInteger(
                self.raf().read());
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec de lecture (readByte) : "
                + e.getMessage());
        }
    }

    /**
     * 8 octets, big-endian. La valeur doit tenir
     * dans l'Integer du langage (32 bits) :
     * hors bornes -> erreur explicite, pas un
     * mensonge silencieux.
     */
    @Primitive("readLong")
    public static MTObject readLong(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver, "readLong");
        self.exigerOuvert("readLong");
        exigerBinaireLisible(self, "readLong");

        try {
            if (auBout(self)) {
                return context(receiver).nil();
            }

            long valeur = self.raf().readLong();

            if (valeur < Integer.MIN_VALUE
                    || valeur > Integer.MAX_VALUE) {
                throw new MTException(
                    "Valeur 64 bits hors bornes de"
                    + " l'Integer du langage (readLong)"
                    + " : " + valeur);
            }

            return context(receiver)
                .newInteger((int) valeur);
        }
        catch (EOFException e) {
            throw new MTException(
                "Fichier tronque (readLong) : il"
                + " faut 8 octets, il en manque -- "
                + self.path());
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec de lecture (readLong) : "
                + e.getMessage());
        }
    }

    /** 8 octets, big-endian, IEEE 754 */
    @Primitive("readDouble")
    public static MTObject readDouble(
            MTObject receiver,
            MTObject... arguments) {

        return lireFlottant(receiver, 8, "readDouble");
    }

    /** 4 octets, big-endian, IEEE 754 simple */
    @Primitive("readFloat")
    public static MTObject readFloat(
            MTObject receiver,
            MTObject... arguments) {

        return lireFlottant(receiver, 4, "readFloat");
    }

    private static MTObject lireFlottant(
            MTObject receiver,
            int octets,
            String selector) {

        MTFileObject self = asFile(receiver, selector);
        self.exigerOuvert(selector);
        exigerBinaireLisible(self, selector);

        try {
            if (auBout(self)) {
                return context(receiver).nil();
            }

            double valeur =
                octets == 8
                    ? self.raf().readDouble()
                    : (double) self.raf().readFloat();

            return context(receiver).newFloat(valeur);
        }
        catch (EOFException e) {
            throw new MTException(
                "Fichier tronque (" + selector
                + ") : il faut " + octets + " octets,"
                + " il en manque -- " + self.path());
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec de lecture (" + selector + ") : "
                + e.getMessage());
        }
    }

    /**
     * n octets, bourres de nuls : la chaîne
     * s'arrete au premier octet nul.
     */
    @Primitive("readFixedString:")
    public static MTObject readFixedString(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self =
            asFile(receiver, "readFixedString:");
        self.exigerOuvert("readFixedString:");
        exigerBinaireLisible(self, "readFixedString:");

        int n = asInteger(arguments[0],
            "readFixedString:").javaValue();

        if (n <= 0) {
            throw new MTException(
                "readFixedString: attend une taille"
                + " positive, pas " + n);
        }

        try {
            if (auBout(self)) {
                return context(receiver).nil();
            }

            byte[] octetsBruts = new byte[n];
            int lus = self.raf()
                .read(octetsBruts);

            if (lus < n) {
                throw new MTException(
                    "Fichier tronque (readFixedString:)"
                    + " : il faut " + n + " octets, "
                    + lus + " lus -- " + self.path());
            }

            // La chaîne s'arrete au premier nul
            int longueur = 0;
            while (longueur < n
                    && octetsBruts[longueur] != 0) {
                longueur++;
            }

            return context(receiver).newString(
                new String(octetsBruts, 0, longueur,
                    StandardCharsets.UTF_8));
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec de lecture (readFixedString:) : "
                + e.getMessage());
        }
    }

    //
    // (08/12) Ecritures BINAIRES typees, big-endian.
    //

    @Primitive("writeByte:")
    public static MTObject writeByte(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self =
            asFile(receiver, "writeByte:");
        self.exigerOuvert("writeByte:");
        exigerBinaireEcrivable(self, "writeByte:");

        int valeur = asInteger(arguments[0],
            "writeByte:").javaValue();

        if (valeur < 0 || valeur > 255) {
            throw new MTException(
                "writeByte: attend un octet (0 a 255),"
                + " pas " + valeur);
        }

        try {
            self.raf().write(valeur);
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec d'ecriture (writeByte:) : "
                + e.getMessage());
        }

        return self;
    }

    /** 8 octets, big-endian */
    @Primitive("writeLong:")
    public static MTObject writeLong(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self =
            asFile(receiver, "writeLong:");
        self.exigerOuvert("writeLong:");
        exigerBinaireEcrivable(self, "writeLong:");

        int valeur = asInteger(arguments[0],
            "writeLong:").javaValue();

        try {
            self.raf().writeLong((long) valeur);
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec d'ecriture (writeLong:) : "
                + e.getMessage());
        }

        return self;
    }

    /** 8 octets, big-endian, IEEE 754 */
    @Primitive("writeDouble:")
    public static MTObject writeDouble(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self =
            asFile(receiver, "writeDouble:");
        self.exigerOuvert("writeDouble:");
        exigerBinaireEcrivable(self, "writeDouble:");

        double valeur = asFloat(arguments[0],
            "writeDouble:").javaValue();

        try {
            self.raf().writeDouble(valeur);
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec d'ecriture (writeDouble:) : "
                + e.getMessage());
        }

        return self;
    }

    /** 4 octets, big-endian, IEEE 754 simple */
    @Primitive("writeFloat:")
    public static MTObject writeFloat(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self =
            asFile(receiver, "writeFloat:");
        self.exigerOuvert("writeFloat:");
        exigerBinaireEcrivable(self, "writeFloat:");

        double valeur = asFloat(arguments[0],
            "writeFloat:").javaValue();

        try {
            self.raf().writeFloat((float) valeur);
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec d'ecriture (writeFloat:) : "
                + e.getMessage());
        }

        return self;
    }

    /**
     * La chaîne en n octets exactement, bourree de
     * nuls ; trop longue -> erreur explicite.
     */
    @Primitive("writeFixedString:octets:")
    public static MTObject writeFixedString(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver,
            "writeFixedString:octets:");
        self.exigerOuvert("writeFixedString:octets:");
        exigerBinaireEcrivable(self,
            "writeFixedString:octets:");

        byte[] octets = asString(arguments[0],
            "writeFixedString:octets:")
            .javaValue()
            .getBytes(StandardCharsets.UTF_8);

        int n = asInteger(arguments[1],
            "writeFixedString:octets:").javaValue();

        if (n <= 0) {
            throw new MTException(
                "writeFixedString:octets: attend une"
                + " taille positive, pas " + n);
        }

        if (octets.length > n) {
            throw new MTException(
                "Chaine trop longue (writeFixedString:"
                + "octets:) : " + octets.length
                + " octets pour " + n + " places -- "
                + self.path());
        }

        try {
            self.raf().write(octets);

            for (int i = octets.length; i < n; i++) {
                self.raf().write(0);
            }
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec d'ecriture (writeFixedString:"
                + "octets:) : " + e.getMessage());
        }

        return self;
    }

    //
    // (08/12) Deplacement -- en OCTETS, ou il est
    // exact. Binaire seulement : en UTF-8, un
    // codepoint ne fait pas toujours un octet.
    //

    @Primitive("position")
    public static MTObject position(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver, "position");
        self.exigerOuvert("position");
        exigerBinaire(self, "position");

        try {
            return context(receiver).newInteger(
                (int) self.raf().getFilePointer());
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec de lecture (position) : "
                + e.getMessage());
        }
    }

    @Primitive("position:")
    public static MTObject positionSet(
            MTObject receiver,
            MTObject... arguments) {

        MTFileObject self = asFile(receiver, "position:");
        self.exigerOuvert("position:");
        exigerBinaire(self, "position:");

        int n = asInteger(arguments[0], "position:")
            .javaValue();

        if (n < 0) {
            throw new MTException(
                "position: attend un octet positif"
                + " ou nul, pas " + n);
        }

        try {
            if (n > self.raf().length()) {
                throw new MTException(
                    "position: " + n + " est au-dela de"
                    + " la fin du fichier (" + self.raf()
                    .length() + " octets) -- " + self.path());
            }

            self.raf().seek(n);
        }
        catch (java.io.IOException e) {
            throw new MTException(
                "Echec de deplacement (position:) : "
                + e.getMessage());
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
