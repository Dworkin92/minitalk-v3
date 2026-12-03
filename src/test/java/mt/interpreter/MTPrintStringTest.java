package mt.interpreter;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import mt.bootstrap.MTBootstrap;
import mt.runtime.MTObject;
import mt.runtime.MTString;
import mt.runtime.exceptions.MTException;

/**
 * (03/12) printString GENERALISE : la forme SOURCE
 * re-evaluable de chaque objet (doctrine posee par
 * Symbol le 22/11). Le monde est PARTAGE : chaque
 * test seme des noms UNIQUES.
 */
public class MTPrintStringTest {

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

    @Test
    void chaineAvecQuotes() {
        assertEquals("'abc'",
            texte(run("'abc' printString.")));
    }

    @Test
    void entierNu() {
        assertEquals("42",
            texte(run("42 printString.")));
    }

    @Test
    void flottantNu() {
        assertEquals("3.14",
            texte(run("3.14 printString.")));
    }

    @Test
    void booleenNu() {
        assertEquals("true",
            texte(run("true printString.")));
    }

    @Test
    void nilSOffreSousSonNom() {
        assertEquals("nil",
            texte(run("nil printString.")));
    }

    @Test
    void caractereAvecDollar() {
        assertEquals("$a",
            texte(run("$a printString.")));
    }

    @Test
    void symboleAvecDiese() {
        assertEquals("#alpha",
            texte(run("#alpha printString.")));
    }

    @Test
    void tableauReevaluable() {
        assertEquals("#(1 2 3)",
            texte(run("#(1 2 3) printString.")));
    }

    @Test
    void tableauDeChaineQuote() {
        assertEquals("#('abc')",
            texte(run("#('abc') printString.")));
    }

    @Test
    void instanceAvecArticleDevantVoyelle() {
        run("Object subclass: #OngPs.");
        assertEquals("an OngPs",
            texte(run("OngPs new printString.")));
    }

    @Test
    void instanceAvecArticleDevantConsonne() {
        run("Object subclass: #PersonnePs.");
        assertEquals("a PersonnePs",
            texte(run("PersonnePs new printString.")));
    }

    @Test
    void laConsoleResteAuContenu() {
        // print/printLn ne parlent PAS la forme
        // source : c'est la doctrine (Transcript).
        assertEquals("abc",
            texte(run("'abc' printString."
                .replace("printString", "asString"))));
    }
}
