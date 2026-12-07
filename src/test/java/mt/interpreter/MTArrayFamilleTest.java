package mt.interpreter;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import mt.bootstrap.MTBootstrap;
import mt.runtime.MTObject;
import mt.runtime.exceptions.MTException;

/**
 * (07/12) La famille Array s'elargit : reject:,
 * detect:, reversed, sorted, sorted:,
 * anySatisfy:, allSatisfy:. Le monde est
 * PARTAGE : noms uniques par test.
 */
public class MTArrayFamilleTest {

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

    //
    // reject: -- le miroir de select:
    //

    @Test
    void rejectGardeLesNonConvenants() {
        assertEquals("#(1 3)",
            run("#(1 2 3 4) reject: [:e | e even].")
                .toString());
    }

    @Test
    void rejectExigeUnBooleenStrict() {
        assertThrows(MTException.class,
            () -> run("#(1) reject: [:e | e]."));
    }

    //
    // detect: seul -- l'erreur est explicite
    //

    @Test
    void detectTrouveLePremier() {
        assertEquals("2",
            run("#(1 2 3) detect: [:e | e > 1].")
                .toString());
    }

    @Test
    void detectAbsentHurle() {
        // detect: dit "je sais qu'il y en a un" ;
        // le monde le contredit -> erreur explicite.
        assertThrows(MTException.class,
            () -> run("#(1 2 3) detect: [:e | e > 9]."));
    }

    //
    // reversed
    //

    @Test
    void reversedRenverseLOrdre() {
        assertEquals("#(3 2 1)",
            run("#(1 2 3) reversed.").toString());
    }

    //
    // sorted -- par le < du langage
    //

    @Test
    void sortedRangeLesNombres() {
        assertEquals("#(1 2 3)",
            run("#(3 1 2) sorted.").toString());
    }

    @Test
    void sortedNeTouchePasLeReceveur() {
        assertEquals("#(3 1 2)",
            run("| a | a := #(3 1 2). a sorted."
                + " a").toString());
    }

    //
    // sorted: -- le comparateur a deux arguments
    //

    @Test
    void sortedCroissantParBloc() {
        // a - b : negatif si a va avant.
        assertEquals("#(1 2 3)",
            run("#(3 1 2) sorted: [:a :b | a - b].")
                .toString());
    }

    @Test
    void sortedDecroissantParBloc() {
        assertEquals("#(3 2 1)",
            run("#(1 2 3) sorted: [:a :b | b - a].")
                .toString());
    }

    @Test
    void sortedExigeUnInteger() {
        assertThrows(MTException.class,
            () -> run("#(1 2) sorted: [:a :b | true]."));
    }

    //
    // anySatisfy: / allSatisfy:
    //

    @Test
    void anySatisfyVraiSiUnSeulConvient() {
        assertEquals("true",
            run("#(1 2 5) anySatisfy: [:e | e even].")
                .toString());
    }

    @Test
    void anySatisfyFauxSiAucun() {
        assertEquals("false",
            run("#(1 3 5) anySatisfy: [:e | e > 9].")
                .toString());
    }

    @Test
    void allSatisfyVraiSiTousConviennent() {
        assertEquals("true",
            run("#(2 4 6) allSatisfy: [:e | e even].")
                .toString());
    }

    @Test
    void allSatisfyFauxSiUnSeulManque() {
        assertEquals("false",
            run("#(2 4 5) allSatisfy: [:e | e even].")
                .toString());
    }
}
