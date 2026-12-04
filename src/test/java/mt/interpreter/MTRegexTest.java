package mt.interpreter;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import mt.bootstrap.MTBootstrap;
import mt.runtime.MTObject;
import mt.runtime.MTString;
import mt.runtime.exceptions.MTException;

/**
 * (04/12) REGEX : motif Java, remplacement
 * LITTERAL (doctrine 22/11, pas de groupes $1 --
 * porte ouverte). Le monde est PARTAGE : noms
 * uniques par test.
 */
public class MTRegexTest {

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
    void correspondanceVraie() {
        assertEquals("true",
            run("'abc123' matchesRegex: '[a-z]+[0-9]+'.")
                .toString());
    }

    @Test
    void correspondanceFausse() {
        assertEquals("false",
            run("'abc' matchesRegex: '[0-9]+'.")
                .toString());
    }

    @Test
    void laCorrespondancePrendLaChaineEntiere() {
        // 'abcX' ne correspond PAS a 'abc' : le
        // motif ancre la CHAINE ENTIERE.
        assertEquals("false",
            run("'abcX' matchesRegex: 'abc'.")
                .toString());
    }

    @Test
    void remplacementToutesOccurrences() {
        assertEquals("abNcdN",
            texte(run("'ab12cd34'"
                + " replaceAllRegex: '[0-9]+' with: 'N'.")));
    }

    @Test
    void leRemplacementEstLitteral() {
        // $1 n'est PAS un groupe : c'est du texte.
        assertEquals("a$1b",
            texte(run("'a1b'"
                + " replaceAllRegex: '[0-9]' with: '$1'.")));
    }

    @Test
    void remplacementPremiereOccurrence() {
        assertEquals("Xaa",
            texte(run("'aaa'"
                + " replaceFirstRegex: 'a' with: 'X'.")));
    }

    @Test
    void motifAbsentRecepteurInchange() {
        assertEquals("abc",
            texte(run("'abc'"
                + " replaceAllRegex: '[0-9]' with: 'X'.")));
    }

    @Test
    void motifVideRefuse() {
        assertThrows(MTException.class,
            () -> run("'abc'"
                + " replaceAllRegex: '' with: 'X'."));
    }

    @Test
    void motifInvalideRefuseProprement() {
        assertThrows(MTException.class,
            () -> run("'abc'"
                + " replaceAllRegex: '[' with: 'X'."));
    }
}
