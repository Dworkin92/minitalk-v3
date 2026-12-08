package mt.interpreter;

import static org.junit.jupiter.api.Assertions.*;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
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
 * (08/12) File BINAIRE : lectures et ecritures
 * typees big-endian, chaînes fixes bourrees de
 * nuls, deplacement en octets. La fin rend nil ;
 * un enregistrement TRONQUE est une erreur. Les
 * croises Java (DataInputStream) verifient le
 * big-endian. Tout fichier ouvert est FERME.
 */
public class MTFileBinaireTest {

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

    @Test
    void octetsEcritsPuisRelus(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("octets.bin");

        run("| f | f := File openBinaryWrite: '"
            + chemin(dir, "octets.bin")
            + "'. f writeByte: 7. f writeByte: 9."
            + " f close.");

        assertEquals(2, Files.size(cible));

        assertEquals("7",
            run("| f v | f := File openBinaryRead: '"
                + chemin(dir, "octets.bin")
                + "'. v := f readByte. f close. v")
                .toString());
    }

    @Test
    void readByteRendNilALaFin(@TempDir Path dir)
            throws Exception {

        // Le fichier doit EXISTER : on l'ecrit d'abord
        run("| f | f := File openBinaryWrite: '"
            + chemin(dir, "fin.bin")
            + "'. f writeByte: 5. f close.");

        MTObject resultat = run(
            "| f v | f := File openBinaryRead: '"
            + chemin(dir, "fin.bin")
            + "'. v := f readByte. v := f readByte."
            + " f close. v");

        assertSame(bootstrap.getContext().nil(),
            resultat);
    }

    @Test
    void bigEndianSurHuitOctets(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("long.bin");

        run("| f | f := File openBinaryWrite: '"
            + chemin(dir, "long.bin")
            + "'. f writeLong: 258. f close.");

        // Croise Java : 258 = 8 octets big-endian
        try (DataInputStream en =
                new DataInputStream(
                    new FileInputStream(cible.toFile()))) {
            assertEquals(258L, en.readLong());
        }
    }

    @Test
    void longHorsBornesRefuse(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("immense.bin");

        try (DataOutputStream hors =
                new DataOutputStream(
                    new FileOutputStream(
                        cible.toFile()))) {
            hors.writeLong(1L << 40);
        }

        MTFileObject f = (MTFileObject) run(
            "File openBinaryRead: '"
            + chemin(dir, "immense.bin") + "'");

        assertThrows(MTException.class,
            () -> f.send(MTSymbol.intern("readLong")));

        f.fermer();
    }

    @Test
    void doubleCroiseAvecJava(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("reel.bin");

        run("| f | f := File openBinaryWrite: '"
            + chemin(dir, "reel.bin")
            + "'. f writeDouble: 1.5. f close.");

        try (DataInputStream en =
                new DataInputStream(
                    new FileInputStream(cible.toFile()))) {
            assertEquals(1.5, en.readDouble(), 0.0);
        }
    }

    @Test
    void floatCroiseAvecJava(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("flottant.bin");

        run("| f | f := File openBinaryWrite: '"
            + chemin(dir, "flottant.bin")
            + "'. f writeFloat: 2.5. f close.");

        try (DataInputStream en =
                new DataInputStream(
                    new FileInputStream(cible.toFile()))) {
            assertEquals(2.5f, en.readFloat(), 0.0f);
        }
    }

    @Test
    void fixedStringBourreeDeNuls(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("nom.bin");

        run("| f | f := File openBinaryWrite: '"
            + chemin(dir, "nom.bin")
            + "'. f writeFixedString: 'ab' octets: 4."
            + " f close.");

        // 4 octets exactement : 'a' 'b' 0 0
        byte[] octets = Files.readAllBytes(cible);
        assertEquals(4, octets.length);
        assertArrayEquals(
            new byte[] { 'a', 'b', 0, 0 }, octets);

        assertEquals("ab",
            run("| f v | f := File openBinaryRead: '"
                + chemin(dir, "nom.bin")
                + "'. v := f readFixedString: 4."
                + " f close. v").toString());
    }

    @Test
    void fixedStringTropLongueRefusee(
            @TempDir Path dir) throws Exception {

        MTFileObject f = (MTFileObject) run(
            "File openBinaryWrite: '"
            + chemin(dir, "trop.bin") + "'");

        assertThrows(MTException.class,
            () -> f.send(
                MTSymbol.intern(
                    "writeFixedString:octets:"),
                bootstrap.getContext()
                    .newString("abc"),
                bootstrap.getContext().newInteger(2)));

        f.fermer();
    }

    @Test
    void enregistrementTronqueRefuse(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("coupe.bin");
        Files.write(cible, new byte[] { 1, 2 });

        MTFileObject f = (MTFileObject) run(
            "File openBinaryRead: '"
            + chemin(dir, "coupe.bin") + "'");

        assertThrows(MTException.class,
            () -> f.send(
                MTSymbol.intern("readFixedString:"),
                bootstrap.getContext().newInteger(4)));

        f.fermer();
    }

    @Test
    void deplacementEnOctets(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("saut.bin");

        run("| f | f := File openBinaryWrite: '"
            + chemin(dir, "saut.bin")
            + "'. f writeByte: 7. f writeByte: 9."
            + " f close.");

        assertEquals("9",
            run("| f v | f := File openBinaryRead: '"
                + chemin(dir, "saut.bin")
                + "'. f position: 1. v := f readByte."
                + " f close. v").toString());
    }

    @Test
    void positionRendLOctetCourant(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("curseur.bin");

        run("| f | f := File openBinaryWrite: '"
            + chemin(dir, "curseur.bin")
            + "'. f writeByte: 7. f writeByte: 9."
            + " f close.");

        assertEquals("1",
            run("| f v | f := File openBinaryRead: '"
                + chemin(dir, "curseur.bin")
                + "'. v := f readByte. v := f position."
                + " f close. v").toString());
    }

    @Test
    void positionAuDelaDeLaFinRefusee(
            @TempDir Path dir) throws Exception {

        Path cible = dir.resolve("court.bin");
        Files.write(cible, new byte[] { 1 });

        MTFileObject f = (MTFileObject) run(
            "File openBinaryRead: '"
            + chemin(dir, "court.bin") + "'");

        assertThrows(MTException.class,
            () -> f.send(MTSymbol.intern("position:"),
                bootstrap.getContext().newInteger(99)));

        f.fermer();
    }

    @Test
    void readWriteConserveEtComplete(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("melange.bin");
        Files.write(cible, new byte[] { 7 });

        run("| f | f := File openBinaryReadWrite: '"
            + chemin(dir, "melange.bin")
            + "'. f position: 1. f writeByte: 9."
            + " f close.");

        assertArrayEquals(new byte[] { 7, 9 },
            Files.readAllBytes(cible));
    }

    @Test
    void binaryWriteVideLeFichier(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("vide.bin");
        Files.write(cible, new byte[] { 1, 2, 3 });

        run("| f | f := File openBinaryWrite: '"
            + chemin(dir, "vide.bin")
            + "'. f writeByte: 4. f close.");

        assertArrayEquals(new byte[] { 4 },
            Files.readAllBytes(cible));
    }

    @Test
    void gardeTexteSurBinaire(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("garde.bin");
        Files.write(cible, new byte[] { 1 });

        MTFileObject f = (MTFileObject) run(
            "File openBinaryRead: '"
            + chemin(dir, "garde.bin") + "'");

        assertThrows(MTException.class,
            () -> f.send(
                MTSymbol.intern("readLine")));

        f.fermer();
    }

    @Test
    void gardeBinaireSurTexte(@TempDir Path dir)
            throws Exception {

        Path cible = dir.resolve("garde.txt");
        Files.writeString(cible, "x",
            StandardCharsets.UTF_8);

        MTFileObject f = (MTFileObject) run(
            "File openRead: '"
            + chemin(dir, "garde.txt") + "'");

        assertThrows(MTException.class,
            () -> f.send(
                MTSymbol.intern("readByte")));

        f.fermer();
    }
}
