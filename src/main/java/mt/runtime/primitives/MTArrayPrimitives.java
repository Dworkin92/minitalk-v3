package mt.runtime.primitives;

import java.util.ArrayList;
import java.util.List;

import mt.runtime.MTArray;
import mt.runtime.MTBoolean;
import mt.runtime.MTContext;
import mt.runtime.MTInteger;
import mt.runtime.MTMethod;
import mt.runtime.MTObject;
import mt.runtime.MTSymbol;
import mt.runtime.exceptions.MTException;

public final class MTArrayPrimitives {

    // Cache : le selecteur de comparaison, interne au runtime.
    private static final MTSymbol EQUALS =
        MTSymbol.intern("=");

    private static final MTSymbol LESS =
        MTSymbol.intern("<");

    private MTArrayPrimitives() {
    }

    private static MTContext context(MTObject receiver) {
        return receiver.getMTClass().getContext();
    }

    /** Cast durci : l'indice doit etre un Integer */
    private static MTInteger asInteger(
            MTObject value,
            String selector) {

        if (value instanceof MTInteger i) {
            return i;
        }

        throw new MTException(
            value + " n'est pas un Integer (" + selector + ")");
    }

    /** Cast durci (02/11) : l'argument doit etre un bloc */
    private static MTMethod asBlock(
            MTObject argument,
            String selector) {

        if (!(argument instanceof MTMethod method)) {
            throw new MTException(
                argument + " n'est pas un Block ("
                + selector + ")");
        }

        return method;
    }

    @Primitive("size")
    public static MTObject size(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;

        return context(self).newInteger(
            self.javaValue().size());
    }

    @Primitive("isEmpty")
    public static MTObject isEmpty(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;

        return context(self).newBoolean(
            self.javaValue().isEmpty());
    }

    /** Acces 1-based, comme String>>at: */
    @Primitive("at:")
    public static MTObject at(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        int index =
            asInteger(arguments[0], "at:").javaValue();

        if (index < 1 || index > self.javaValue().size()) {
            throw new MTException(
                "Index hors bornes : " + self
                + " at: " + index);
        }

        return self.javaValue().get(index - 1);
    }

    /**
     * Egalite de valeur : meme taille, puis chaque
     * element compare par son propre message '='.
     * Les tableaux imbriques sont donc couverts.
     */
    @Primitive("=")
    public static MTObject equals(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;

        if (!(arguments[0] instanceof MTArray other)
                || self.javaValue().size()
                    != other.javaValue().size()) {
            return context(receiver).newBoolean(false);
        }

        for (int i = 0; i < self.javaValue().size(); i++) {
            if (!elementEquals(
                    self.javaValue().get(i),
                    other.javaValue().get(i))) {
                return context(receiver).newBoolean(false);
            }
        }

        return context(receiver).newBoolean(true);
    }

    /**
     * do: parcours le tableau, invoque le bloc avec
     * chaque element. Retourne le recepteur.
     */
    @Primitive("do:")
    public static MTObject do_(MTObject receiver, MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTMethod block = asBlock(arguments[0], "do:");

        for (MTObject element : self.javaValue()) {
            block.invoke(null, element);
        }

        return self;
    }

    /** collect: retourne le tableau des valeurs du bloc */
    @Primitive("collect:")
    public static MTObject collect(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTMethod block = asBlock(arguments[0], "collect:");

        List<MTObject> results = new ArrayList<>();

        for (MTObject element : self.javaValue()) {
            results.add(block.invoke(null, element));
        }

        return context(receiver).newArray(results);
    }

    /**
     * select: garde les elements pour lesquels le bloc
     * retourne vrai. Conditions strictement booleennes
     * (decision du 24/10) : un bloc qui retourne autre
     * chose qu'un booleen leve une MTException.
     */
    @Primitive("select:")
    public static MTObject select(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTMethod block = asBlock(arguments[0], "select:");

        List<MTObject> kept = new ArrayList<>();

        for (MTObject element : self.javaValue()) {
            MTObject verdict = block.invoke(null, element);

            if (!(verdict instanceof MTBoolean b)) {
                throw new MTException(
                    "select: attend un bloc"
                    + " strictement booleen, pas "
                    + verdict);
            }

            if (b.javaValue()) {
                kept.add(element);
            }
        }

        return context(receiver).newArray(kept);
    }

    /**
     * (04/12) detect:ifNone: rend le premier element
     * pour lequel le bloc dit vrai ; si aucun, rend
     * la valeur du bloc ifNone (sans argument).
     * Conditions strictement booleennes, comme
     * select: (24/10).
     */
    @Primitive("detect:ifNone:")
    public static MTObject detectIfNone(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTMethod block =
            asBlock(arguments[0], "detect:ifNone:");
        MTMethod ifNone =
            asBlock(arguments[1], "detect:ifNone:");

        for (MTObject element : self.javaValue()) {

            MTObject verdict =
                block.invoke(null, element);

            if (!(verdict instanceof MTBoolean b)) {
                throw new MTException(
                    "detect:ifNone: attend un bloc"
                    + " strictement booleen, pas "
                    + verdict);
            }

            if (b.javaValue()) {
                return element;
            }
        }

        return ifNone.invoke(null);
    }

    /**
     * (04/12) inject:into: : le pli gauche.
     * #(1 2 3) inject: 0 into: [:acc :e | acc + e]
     * -> 6. Le bloc recoit l'accumulateur puis
     * l'element ; tableau vide -> graine intacte.
     */
    @Primitive("inject:into:")
    public static MTObject injectInto(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTObject accumulator = arguments[0];
        MTMethod block =
            asBlock(arguments[1], "inject:into:");

        for (MTObject element : self.javaValue()) {
            accumulator = block.invoke(null,
                accumulator, element);
        }

        return accumulator;
    }

    /**
     * (07/12) reject: : le miroir exact de select: --
     * garde les elements pour lesquels le bloc dit
     * FAUX. Conditions strictement booleennes
     * (24/10), comme toute la famille.
     */
    @Primitive("reject:")
    public static MTObject reject(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTMethod block = asBlock(arguments[0], "reject:");

        List<MTObject> kept = new ArrayList<>();

        for (MTObject element : self.javaValue()) {

            MTObject verdict = block.invoke(null, element);

            if (!(verdict instanceof MTBoolean b)) {
                throw new MTException(
                    "reject: attend un bloc"
                    + " strictement booleen, pas "
                    + verdict);
            }

            if (!b.javaValue()) {
                kept.add(element);
            }
        }

        return context(receiver).newArray(kept);
    }

    /**
     * (07/12) detect: seul : le PREMIER element qui
     * convient, ou une erreur explicite -- la voie
     * douce existe, c'est detect:ifNone:.
     */
    @Primitive("detect:")
    public static MTObject detect(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTMethod block = asBlock(arguments[0], "detect:");

        for (MTObject element : self.javaValue()) {

            MTObject verdict = block.invoke(null, element);

            if (!(verdict instanceof MTBoolean b)) {
                throw new MTException(
                    "detect: attend un bloc"
                    + " strictement booleen, pas "
                    + verdict);
            }

            if (b.javaValue()) {
                return element;
            }
        }

        throw new MTException(
            "detect: n'a trouve aucun element");
    }

    /**
     * (07/12) reversed : l'ordre inverse des
     * elements. Rend un NOUVEAU tableau, le
     * receveur reste intact.
     */
    @Primitive("reversed")
    public static MTObject reversed(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;

        List<MTObject> copie =
            new ArrayList<>(self.javaValue());
        java.util.Collections.reverse(copie);

        return context(receiver).newArray(copie);
    }

    /**
     * (07/12) sorted : tri STABLE par le message <
     * du LANGAGE -- tout element qui parle < peut
     * etre trie. Rend un nouveau tableau.
     */
    @Primitive("sorted")
    public static MTObject sorted(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;

        List<MTObject> copie =
            new ArrayList<>(self.javaValue());
        copie.sort(MTArrayPrimitives::parLangage);

        return context(receiver).newArray(copie);
    }

    /** a < b -> -1, b < a -> 1, sinon 0 */
    private static int parLangage(
            MTObject a, MTObject b) {

        if (estAvant(a, b)) {
            return -1;
        }

        return estAvant(b, a) ? 1 : 0;
    }

    /** Envoie < et exige un booleen strict */
    private static boolean estAvant(
            MTObject a, MTObject b) {

        MTObject verdict = a.send(LESS, b);

        if (!(verdict instanceof MTBoolean v)) {
            throw new MTException(
                "< doit rendre un booleen strict"
                + " pour trier, pas " + verdict);
        }

        return v.javaValue();
    }

    /**
     * (07/12) sorted: : tri par bloc COMPARATEUR a
     * deux arguments, qui rend un Integer -- negatif
     * si le premier va avant, positif s'il va
     * apres, nul s'ils se valent (contrat du
     * comparateur Java). Deux triers, deux
     * selecteurs (doctrine).
     */
    @Primitive("sorted:")
    public static MTObject sortedBloc(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTMethod comparateur =
            asBlock(arguments[0], "sorted:");

        List<MTObject> copie =
            new ArrayList<>(self.javaValue());

        copie.sort((a, b) -> {

            MTObject verdict =
                comparateur.invoke(null, a, b);

            if (!(verdict instanceof MTInteger i)) {
                throw new MTException(
                    "sorted: attend un bloc qui rend"
                    + " un Integer (negatif, nul ou"
                    + " positif), pas " + verdict);
            }

            return i.javaValue();
        });

        return context(receiver).newArray(copie);
    }

    /**
     * (07/12) anySatisfy: vrai si AU MOINS un
     * element dit vrai. Booleen strict.
     */
    @Primitive("anySatisfy:")
    public static MTObject anySatisfy(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTMethod block = asBlock(arguments[0], "anySatisfy:");

        for (MTObject element : self.javaValue()) {

            MTObject verdict = block.invoke(null, element);

            if (!(verdict instanceof MTBoolean b)) {
                throw new MTException(
                    "anySatisfy: attend un bloc"
                    + " strictement booleen, pas "
                    + verdict);
            }

            if (b.javaValue()) {
                return context(receiver).newBoolean(true);
            }
        }

        return context(receiver).newBoolean(false);
    }

    /**
     * (07/12) allSatisfy: vrai si TOUS les elements
     * disent vrai. Booleen strict.
     */
    @Primitive("allSatisfy:")
    public static MTObject allSatisfy(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTMethod block = asBlock(arguments[0], "allSatisfy:");

        for (MTObject element : self.javaValue()) {

            MTObject verdict = block.invoke(null, element);

            if (!(verdict instanceof MTBoolean b)) {
                throw new MTException(
                    "allSatisfy: attend un bloc"
                    + " strictement booleen, pas "
                    + verdict);
            }

            if (!b.javaValue()) {
                return context(receiver).newBoolean(false);
            }
        }

        return context(receiver).newBoolean(true);
    }

    /**
     * includes: vrai si un element est egal a
     * l'argument, par son propre message '=' -- la
     * meme egalite profonde que pour l'egalite des
     * tableaux, reutilisee telle quelle.
     */
    @Primitive("includes:")
    public static MTObject includes(
            MTObject receiver,
            MTObject... arguments) {

        MTArray self = (MTArray) receiver;
        MTObject sought = arguments[0];

        for (MTObject element : self.javaValue()) {
            if (elementEquals(element, sought)) {
                return context(receiver).newBoolean(true);
            }
        }

        return context(receiver).newBoolean(false);
    }

    private static boolean elementEquals(
            MTObject left,
            MTObject right) {

        if (left.identityEquals(right)) {
            return true;
        }

        MTObject result = left.send(EQUALS, right);

        return result instanceof MTBoolean b
            && b.javaValue();
    }
}
