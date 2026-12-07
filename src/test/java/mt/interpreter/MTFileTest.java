package mt.interpreter;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import mt.bootstrap.MTBootstrap;
import mt.runtime.MTFileObject;
import mt.runtime.MTObject;
import mt.runtime.MTSymbol;
import mt.runtime.exceptions.MTException;

/**
 * (07/12) File TEXTE : ouverture par mode, lectures,
 * ecritures, fermeture, gardes de contrat. La fin de
 * fichier rend nil. Les chemins de test sont en
 * barres obliques : le backslash est un echappement
 * dans les chaines miniTalk. Tout fichier ouvert est
 * FERME par le test -- Windows ne supprime pas un
 * fichier ouvert.
 */
public class MTFileTest {

    private static MTBootstrap bootstrap;

    private static MTObject run(String source) {
        return new MTInterpreter(
            bootstrap.getContext()).evaluate(source);
    }

    @BeforeAll
    static void setup() {
        bootstrap = new MTBootstrap();
        bootstrap.initialize();
    }

    private static String chemin(Path dir, String nom) {
        return dir.resolve(nom).toString()
            .replace('\\', '/');
    }

    private static void ecrire(Path fichier, String texte)
            throws Exception {
        Files.writeString(fichier, texte,
            StandardCharsets.UTF_8);
    }

    private static String lire(Path fichier)
            throws Exception {
        return Files.readString(fichier,
            StandardCharsets.UTF_8);
    }

    @Test
    void ecriturePuisFermeture(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("ecrit.txt");

        run("| f | f := File openWrite: '"
            + chemin(dir, "ecrit.txt")
            + "'. f write: 'bonjour'. f close.");

        assertEquals("bonjour", lire(cible));
    }

    @Test
    void writeLnUtiliseLaFinDeLigneNative(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("ligne.txt");

        run("| f | f := File openWrite: '"
            + chemin(dir, "ligne.txt")
            + "'. f writeLn: 'a'. f writeLn: 'b'."
            + " f close.");

        assertEquals("a" + System.lineSeparator()
            + "b" + System.lineSeparator(),
            lire(cible));
    }

    @Test
    void lectureLigneALignePuisNil(@TempDir Path dir)
            throws Exception {

        Path source = dir.resolve("lignes.txt");
        ecrire(source, "un\ndeux\n");

        // Le fichier est FERME, la seconde lecture
        // tient dans l'expression complete.
        assertEquals("deux",
            run("| f a b | f := File openRead: '"
                + chemin(dir, "lignes.txt")
                + "'. a := f readLine."
                + " b := f readLine. f close. b")
                .toString());
    }

    @Test
    void readAllRendTout(@TempDir Path dir)
            throws Exception {

        Path source = dir.resolve("tout.txt");
        ecrire(source, "un\ndeux");

        assertEquals("un\ndeux",
            run("| f t | f := File openRead: '"
                + chemin(dir, "tout.txt")
                + "'. t := f readAll. f close. t")
                .toString());
    }

    @Test
    void atEndAvantEtApres(@TempDir Path dir)
            throws Exception {

        Path source = dir.resolve("fin.txt");
        ecrire(source, "x");

        assertEquals("false",
            run("| f v | f := File openRead: '"
                + chemin(dir, "fin.txt")
                + "'. v := f atEnd. f close. v")
                .toString());

        assertEquals("true",
            run("| f v | f := File openRead: '"
                + chemin(dir, "fin.txt")
                + "'. v := f readLine."
                + " v := f atEnd. f close. v")
                .toString());
    }

    @Test
    void finDeFichierRendNil(@TempDir Path dir)
            throws Exception {

        Path source = dir.resolve("vide.txt");
        ecrire(source, "seule\n");

        MTObject resultat = run(
            "| f l | f := File openRead: '"
            + chemin(dir, "vide.txt")
            + "'. l := f readLine. l := f readLine."
            + " f close. l");

        // nil n'a pas de toString : l'identite parle
        assertSame(bootstrap.getContext().nil(),
            resultat);
    }

    @Test
    void fichierAbsentRefuse(@TempDir Path dir) {
        assertThrows(MTException.class,
            () -> run("File openRead: '"
                + chemin(dir, "fantome.txt")
                + "'."));
    }

    @Test
    void ecritureSurFichierEnLectureRefusee(
            @TempDir Path dir) throws Exception {

        Path source = dir.resolve("garde.txt");
        ecrire(source, "x");

        // Le fichier est tenu par le test, ferme par
        // le test : Windows garde le loquet sinon.
        MTFileObject f = (MTFileObject) run(
            "File openRead: '"
            + chemin(dir, "garde.txt") + "'");

        assertThrows(MTException.class,
            () -> f.send(MTSymbol.intern("write:"),
                bootstrap.getContext()
                    .newString("non")));

        f.fermer();
    }

    @Test
    void lectureSurFichierEnEcritureRefusee(
            @TempDir Path dir) throws Exception {

        MTFileObject f = (MTFileObject) run(
            "File openWrite: '"
            + chemin(dir, "garde2.txt") + "'");

        assertThrows(MTException.class,
            () -> f.send(MTSymbol.intern("readLine")));

        f.fermer();
    }

    @Test
    void operationApresFermetureRefusee(
            @TempDir Path dir) {

        assertThrows(MTException.class,
            () -> run("| f | f := File openWrite: '"
                + chemin(dir, "garde3.txt")
                + "'. f write: 'x'. f close."
                + " f write: 'y'."));
    }

    @Test
    void appendAjouteALaFin(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("ajout.txt");
        ecrire(cible, "ab");

        run("| f | f := File openAppend: '"
            + chemin(dir, "ajout.txt")
            + "'. f write: 'cd'. f close.");

        assertEquals("abcd", lire(cible));
    }
}
