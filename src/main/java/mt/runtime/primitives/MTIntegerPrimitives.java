package mt.runtime.primitives;

import java.util.ArrayList;
import java.util.List;

import mt.runtime.MTArray;
import mt.runtime.MTBoolean;
import mt.runtime.MTContext;
import mt.runtime.MTFloat;
import mt.runtime.MTInteger;
import mt.runtime.MTObject;
import mt.runtime.MTMethod;
import mt.runtime.exceptions.MTException;

public final class MTIntegerPrimitives {

    private MTIntegerPrimitives() {
    }

    private static MTContext context(MTObject receiver) {
        return receiver.getMTClass().getContext();
    }

    /**
     * Cast durci (02/11) : un argument doit etre un
     * Integer, sinon MTException explicite au format
     * uniforme <valeur> n'est pas un Integer (<selecteur>).
     * Remplace les casts nus qui remontaient un
     * ClassCastException brut.
     */
    private static MTInteger asInteger(
            MTObject value,
            String selector) {

        if (value instanceof MTInteger i) {
            return i;
        }

        throw new MTException(
            value + " n'est pas un Integer (" + selector + ")");
    }

    /** Cast durci : l'argument doit etre un bloc */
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

    //
    // Arithmetique
    //

    @Primitive("+")
    public static MTObject plus(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        // Promotion locale : un Float a droite fait
        // passer le resultat en Float (decision 29/10).
        if (other instanceof MTFloat f) {
            return context(self).newFloat(
                self.javaValue() + f.javaValue());
        }

        MTInteger o = asInteger(other, "+");
        return context(self).newInteger(
            self.javaValue() + o.javaValue());
    }

    @Primitive("-")
    public static MTObject minus(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        if (other instanceof MTFloat f) {
            return context(self).newFloat(
                self.javaValue() - f.javaValue());
        }

        MTInteger o = asInteger(other, "-");
        return context(self).newInteger(
            self.javaValue() - o.javaValue());
    }

    @Primitive("*")
    public static MTObject times(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        if (other instanceof MTFloat f) {
            return context(self).newFloat(
                self.javaValue() * f.javaValue());
        }

        MTInteger o = asInteger(other, "*");
        return context(self).newInteger(
            self.javaValue() * o.javaValue());
    }

    /**
     * Division entiere (quotient) quand les deux
     * operandes sont entiers : 7 / 3 = 2.
     * Promotion en Float si l'argument est un Float :
     * 7 / 3.0 = 2.333... -- c'est au developpeur d'ecrire
     * 7 asFloat / 3 s'il veut le quotient reel d'une
     * division d'entiers (promotion LOCALE, 29/10).
     */
    @Primitive("/")
    public static MTObject divide(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        if (other instanceof MTFloat f) {
            if (f.javaValue() == 0.0) {
                throw new MTException(
                    "Division par zero : " + self + " / 0.0");
            }
            return context(self).newFloat(
                self.javaValue() / f.javaValue());
        }

        MTInteger o = asInteger(other, "/");

        if (o.javaValue() == 0) {
            throw new MTException(
                "Division par zero : " + self + " / 0");
        }

        return context(self).newInteger(
            self.javaValue() / o.javaValue());
    }

    /** Modulo : reste de la division (promotion Float idem) */
    @Primitive("%")
    public static MTObject modulo(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        if (other instanceof MTFloat f) {
            if (f.javaValue() == 0.0) {
                throw new MTException(
                    "Division par zero : " + self + " % 0.0");
            }
            return context(self).newFloat(
                self.javaValue() % f.javaValue());
        }

        MTInteger o = asInteger(other, "%");

        if (o.javaValue() == 0) {
            throw new MTException(
                "Division par zero : " + self + " % 0");
        }

        return context(self).newInteger(
            self.javaValue() % o.javaValue());
    }

    /**
     * Puissance : 2 ** 7 en Integer ; 2 ** 0.5 en Float
     * (racine carree) des qu'un Float est present -- pas
     * de cast (int) Math.pow dans ce cas (decision 29/10).
     */
    @Primitive("**")
    public static MTObject power(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        if (other instanceof MTFloat f) {
            return context(self).newFloat(
                Math.pow(self.javaValue(), f.javaValue()));
        }

        MTInteger o = asInteger(other, "**");
        return context(self).newInteger(
            (int) Math.pow(self.javaValue(), o.javaValue()));
    }

    @Primitive("negated")
    public static MTObject negated(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;

        return context(self).newInteger(-self.javaValue());
    }

    //
    // min:, max:
    //

    @Primitive ("min:")
    public static MTObject min(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTInteger other = asInteger(arguments[0], "min:");

        return context(self).newInteger(
            Math.min(self.javaValue(), other.javaValue()));
    }

    @Primitive ("max:")
    public static MTObject max(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTInteger other = asInteger(arguments[0], "max:");

        return context(self).newInteger(
            Math.max(self.javaValue(), other.javaValue()));
    }

    //
    // Intervalles
    //

    /**
     * 1 to: 10 -> #(1 2 ... 10), inclusif.
     * "Tout est message" : pas de syntaxe dediee (decision
     * du 25/10). 5 to: 1 donne un tableau vide.
     */
    @Primitive("to:")
    public static MTObject to(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTInteger last = asInteger(arguments[0], "to:");

        List<MTObject> elements = new ArrayList<>();

        for (int i = self.javaValue();
                i <= last.javaValue(); i++) {
            elements.add(
                context(receiver).newInteger(i));
        }

        return context(receiver).newArray(elements);
    }

    /**
     * 1 to: 10 do: [:i | ...] : itere par bloc SANS
     * fabriquer de tableau -- la version fluide de
     * to: (10/11). Retourne le recepteur (convention
     * do:, comme Array). Bornes inclusives ; des
     * bornes mal orientees n'invoquent jamais le
     * bloc, comme 5 to: 1 rend #().
     */
    @Primitive("to:do:")
    public static MTObject toDo(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTInteger last = asInteger(arguments[0], "to:do:");
        MTMethod block = asBlock(arguments[1], "to:do:");

        for (int i = self.javaValue();
                i <= last.javaValue(); i++) {
            block.invoke(null,
                context(receiver).newInteger(i));
        }

        return self;
    }

    /**
     * (04/12) 3 timesRepeat: [...] : itere le bloc
     * SANS argument, n fois. Convention do: :
     * retourne le recepteur. Refus propre du compte
     * negatif, comme la repetition * des chaines.
     */
    @Primitive("timesRepeat:")
    public static MTObject timesRepeat(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        int count = self.javaValue();
        MTMethod block =
            asBlock(arguments[0], "timesRepeat:");

        if (count < 0) {
            throw new MTException(
                "Repetition negative : " + count);
        }

        for (int i = 0; i < count; i++) {
            block.invoke(null);
        }

        return self;
    }

    /**
     * 1 to: 10 by: 2 -> #(1 3 5 7 9). Le sens de
     * parcours est donne par le signe du pas ; des
     * bornes mal orientees donnent un tableau vide
     * (1 to: 10 by: -2 -> #()), comme en Smalltalk.
     * Un pas nul est une erreur explicite.
     */
    @Primitive("to:by:")
    public static MTObject toBy(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTInteger last = asInteger(arguments[0], "to:by:");
        MTInteger step = asInteger(arguments[1], "to:by:");

        int from = self.javaValue();
        int to = last.javaValue();
        int by = step.javaValue();

        if (by == 0) {
            throw new MTException(
                "Pas nul : " + self + " to: " + to + " by: 0");
        }

        List<MTObject> elements = new ArrayList<>();

        if (by > 0) {
            for (int i = from; i <= to; i += by) {
                elements.add(
                    context(receiver).newInteger(i));
            }
        } else {
            for (int i = from; i >= to; i += by) {
                elements.add(
                    context(receiver).newInteger(i));
            }
        }

        return context(receiver).newArray(elements);
    } 

    /**
     * 1 to: 10 by: 2 do: [:i | ...] : la version
     * fluide de to:by: -- meme sens de parcours, memes
     * lois (pas nul explicite, bornes mal orientees
     * n'invoquent JAMAIS le bloc). Retourne le
     * recepteur (convention do:).
     */
    @Primitive("to:by:do:")
    public static MTObject toByDo(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTInteger last =
            asInteger(arguments[0], "to:by:do:");
        MTInteger step =
            asInteger(arguments[1], "to:by:do:");
        MTMethod block =
            asBlock(arguments[2], "to:by:do:");

        int from = self.javaValue();
        int to = last.javaValue();
        int by = step.javaValue();

        if (by == 0) {
            throw new MTException(
                "Pas nul : " + self
                + " to: " + to + " by: 0");
        }

        if (by > 0) {
            for (int i = from; i <= to; i += by) {
                block.invoke(null,
                    context(receiver).newInteger(i));
            }
        } else {
            for (int i = from; i >= to; i += by) {
                block.invoke(null,
                    context(receiver).newInteger(i));
            }
        }

        return self;
    }

    @Primitive("=")
    public static MTObject equals(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        // Egalite numerique : 2 = 2.0 est vrai
        // (decision du 29/10, comme Smalltalk).
        if (other instanceof MTFloat f) {
            return context(self).newBoolean(
                self.javaValue() == f.javaValue());
        }

        MTInteger o = asInteger(other, "=");
        return context(self).newBoolean(
            self.javaValue() == o.javaValue());
    }

    @Primitive("<")
    public static MTObject lessThan(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        if (other instanceof MTFloat f) {
            return context(self).newBoolean(
                self.javaValue() < f.javaValue());
        }

        MTInteger o = asInteger(other, "<");
        return context(self).newBoolean(
            self.javaValue() < o.javaValue());
    }

    @Primitive(">")
    public static MTObject greaterThan(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        if (other instanceof MTFloat f) {
            return context(self).newBoolean(
                self.javaValue() > f.javaValue());
        }

        MTInteger o = asInteger(other, ">");
        return context(self).newBoolean(
            self.javaValue() > o.javaValue());
    }

    @Primitive("<=")
    public static MTObject lessOrEqual(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        if (other instanceof MTFloat f) {
            return context(self).newBoolean(
                self.javaValue() <= f.javaValue());
        }

        MTInteger o = asInteger(other, "<=");
        return context(self).newBoolean(
            self.javaValue() <= o.javaValue());
    }

    @Primitive(">=")
    public static MTObject greaterOrEqual(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;
        MTObject other = arguments[0];

        if (other instanceof MTFloat f) {
            return context(self).newBoolean(
                self.javaValue() >= f.javaValue());
        }

        MTInteger o = asInteger(other, ">=");
        return context(self).newBoolean(
            self.javaValue() >= o.javaValue());
    }

    /**
     * Vérifie si l'entier est pair.
     * @param receiver
     * @param arguments
     * @return
     */
    @Primitive("even")
    public static MTObject even(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;

        return context(self).newBoolean(
            self.javaValue() % 2 == 0);
    }

    /**
     * Vérifie si l'entier est impair.
     * @param receiver
     * @param arguments
     * @return
     */
    @Primitive("odd")
    public static MTObject odd(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;

        return context(self).newBoolean(
            self.javaValue() % 2 != 0);
    }

    //
    // Conversions
    //

    /**
     * Valeur absolue : -7 abs = 7, 7 abs = 7.
     * @param receiver
     * @param arguments
     * @return
     */
    @Primitive("abs")
    public static MTObject abs(
            MTObject receiver,
            MTObject... arguments) {

        MTInteger self = (MTInteger) receiver;

        return context(self).newInteger(
            Math.abs(self.javaValue()));
    }

    @Primitive("asString")
    public static MTObject asString(
            MTObject receiver,
            MTObject... arguments) {

        return ((MTInteger) receiver).asString();
    }

    /**
     * Conversion explicite : 7 asFloat = 7.0.
     * C'est LE message pour demander une division
     * reelle d'entiers : a asFloat / b.
     */
    @Primitive("asFloat")
    public static MTObject asFloat(
            MTObject receiver,
            MTObject... arguments) {

        return context(receiver).newFloat(
            ((MTInteger) receiver).javaValue());
    }

    /**
     * ramasse-miettes prevu pour plus tard ; retourne le
     * recepteur pour l'instant.
     */
    @Primitive("yourself")
    public static MTObject yourself(
            MTObject receiver,
            MTObject... arguments) {

        return receiver;
    }
}
