package mt.interpreter;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import mt.bootstrap.MTBootstrap;
import mt.runtime.MTInteger;
import mt.runtime.MTObject;
import mt.runtime.MTString;
import mt.runtime.exceptions.MTException;

/**
 * (04/12) Confort : timesRepeat: (Integer),
 * detect:ifNone: et inject:into: (Array).
 * Le monde est PARTAGE : noms uniques par test.
 */
public class MTConfortTest {

    private static MTBootstrap bootstrap;

    private static MTObject run(String source) {
        return new MTInterpreter(
            bootstrap.getContext()).evaluate(source);
    }

    private static String texte(MTObject r) {
        return ((MTString) r).javaValue();
    }

    @BeforeAll
    static void setup() {
        bootstrap = new MTBootstrap();
        bootstrap.initialize();
    }

    //
    // timesRepeat: -- l'astuce du s := s , 'o'
    // pour VOIR les tours, comme pour to:do:.
    //

    @Test
    void troisTours() {
        assertEquals("xooo",
            texte(run("| s | s := 'x'."
                + " 3 timesRepeat: [s := s , 'o']. s")));
    }

    @Test
    void zeroTourEtRetourAuReceveur() {
        // 0 fois n'invoque jamais le bloc ; le
        // message rend son receveur (convention do:).
        assertEquals("0",
            run("0 timesRepeat: [42]."
                + " 0 timesRepeat: [42]").toString());
    }

    @Test
    void compteNegatifRefuse() {
        assertThrows(MTException.class,
            () -> run("(-1) timesRepeat: [42]."));
    }

    //
    // detect:ifNone:
    //

    @Test
    void detectTrouveLePremier() {
        assertEquals("2",
            run("#(1 2 3) detect: [:e | e > 1]"
                + " ifNone: [0].").toString());
    }

    @Test
    void detectAbsentConsulteIfNone() {
        assertEquals("42",
            run("#(1 2 3) detect: [:e | e > 9]"
                + " ifNone: [42].").toString());
    }

    @Test
    void detectExigeUnBooleenStrict() {
        assertThrows(MTException.class,
            () -> run("#(1) detect: [:e | e]"
                + " ifNone: [0]."));
    }

    //
    // inject:into:
    //

    @Test
    void injectFaitLaSomme() {
        assertEquals("6",
            run("#(1 2 3) inject: 0"
                + " into: [:acc :e | acc + e].").toString());
    }

    @Test
    void injectFaitLeProduit() {
        assertEquals("24",
            run("#(1 2 3 4) inject: 1"
                + " into: [:acc :e | acc * e].").toString());
    }

    @Test
    void injectSurTableauVideRendLaGraine() {
        assertEquals("99",
            run("#() inject: 99"
                + " into: [:acc :e | acc + e].").toString());
    }
}
