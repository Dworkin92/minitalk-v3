package mt.runtime.primitives;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import mt.runtime.MTContext;
import mt.runtime.MTObject;
import mt.runtime.MTString;
import mt.runtime.exceptions.MTException;

/**
 * (07/12) Console : les canaux standard. Jamais
 * ouverte, jamais fermee -- elle existe, le langage
 * s'y adresse. print/printLn restent chez Object ;
 * Console ajoute la sortie d'ERREUR et l'ENTREE.
 *
 * L'entree est unique au PROCESSUS (stdin), comme
 * la sortie -- ce n'est pas un etat du monde.
 */
public final class MTConsolePrimitives {

    /** Le clavier, partage par tout le processus */
    private static BufferedReader entree;

    private MTConsolePrimitives() {
    }

    private static MTContext context(MTObject receiver) {
        return receiver.getMTClass().getContext();
    }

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

    /**
     * Console readLine : la ligne tapee, SANS sa
     * fin ; nil en fin de flux (doctrine File).
     */
    @Primitive(value = "readLine", classSide = true)
    public static MTObject readLine(
            MTObject receiver,
            MTObject... arguments) {

        if (entree == null) {
            entree = new BufferedReader(
                new InputStreamReader(System.in,
                    StandardCharsets.UTF_8));
        }

        String ligne;
        try {
            ligne = entree.readLine();
        }
        catch (IOException e) {
            throw new MTException(
                "Echec de lecture clavier : "
                + e.getMessage());
        }

        if (ligne == null) {
            return context(receiver).nil();
        }

        return context(receiver).newString(ligne);
    }

    /** Console error: -- la sortie d'erreur, sans fin */
    @Primitive(value = "error:", classSide = true)
    public static MTObject error(
            MTObject receiver,
            MTObject... arguments) {

        System.err.print(
            arguments[0].asString().javaValue());

        return receiver;
    }

    /** Console errorLn: -- avec la fin de ligne native */
    @Primitive(value = "errorLn:", classSide = true)
    public static MTObject errorLn(
            MTObject receiver,
            MTObject... arguments) {

        System.err.println(
            arguments[0].asString().javaValue());

        return receiver;
    }
}
