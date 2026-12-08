# MiniTalk V3 — Référence du langage et du runtime

"La  carte n'est pas le territoire"
   Le Monde du non-A, A.E. Van Vogt

MiniTalk est un Smalltalk-like :
- tout est objet,
- tout calcul est un message,
- les blocs sont des fermetures.
- les sélecteurs ne sont pas les méthodes

Cette page décrit la syntaxe supportée par
l'interpréteur, la sémantique, puis les classes Java du
runtime.

## 1. Syntaxe

### 1.1 Unités lexicales

L'analyseur lexical (généré par ANTLR) produit les unités
suivantes. Les blancs (espaces, tabulations, retours à la
ligne) séparent les unités et sont ignorés ; il n'y a pas
de signification particulière aux fins de ligne.

#### Nombres

    INTEGER    suite de chiffres : [0-9]+
    FLOAT      chiffres, point, chiffres : [0-9]+ '.' [0-9]+

Un entier est toujours positif ; il n'existe pas de
littéral négatif (écrire `0 - 5`). Un flottant littéral
est un `double` IEEE 754 (`3.5`, `2.0`) ; le point est
décimal, il n'y a pas de notation exposante pour l'instant.

#### Chaînes, caractères et commentaires

    STRING     '...' ; le guillemet simple est
              échappé en le doublant : 'l''eau'
    CHARACTER  '$' suivi d'un caractère pris tel
              quel : $h, $$, $' ($ seul prend le
              caractère suivant, même un espace)

Une chaîne tient sur une ligne. Le guillemet double est
réservé aux commentaires :

    COMMENT    " ... " — ignoré

#### Mots-clés

    nil, true, false

Contrairement à Smalltalk, ce sont de **vrais mots-clés**
(tokens NIL, TRUE, FALSE), pas des variables
d'environnement : ils ne peuvent être ni masqués ni
réaffectés.

#### Identifiants

    IDENTIFIER  lettre puis lettres, chiffres, ou
               underscore : [a-zA-Z_][a-zA-Z0-9_]*

Les noms de messages (`value`, `size`) ne sont pas des
mots-clés du langage : de simples identifiants.

#### Sélecteurs binaires

    BINARY     suite d'au moins un caractère pris
               parmi : + - * / = < > % ~ , &

` ` et `:` n'en font pas partie (réservés : voir les
signes de ponctuation).

#### Signes de ponctuation

    :=  et  <-    affectation (synonymes)
    :              deux-points des mots-clés (`max:`)
 |              barre des paramètres `[:x | ...]`
                   et des temporaires `[| t | ...]`
    [  ]           crochets des blocs
    (  )           parenthèses de groupement :
                   `(3 + 4) * 2`
    .              point de séquence (et point décimal
                   dans un littéral flottant)
    #              marque des littéraux tableau `#( )`
                   et symbole `#ident`
    $              marque d'un littéral caractère

### 1.2 Littéraux

    42              entier
    3.5             flottant (double)
    'hello'         chaîne ; '' échappe un guillemet :
                    'l''eau' -> l'eau
    $h              caractère (codepoint Unicode)
    nil             l'objet vide
    true / false    booléens
    #(1 2 3)        tableau ; un élément est un littéral,
                    une variable, un symbole ou un tableau
                    imbriqué — rien d'autre (voir 2)
    #abc            symbole (voir 2)

Les littéraux tableaux et symboles sont détaillés dans la
section « Tableaux et symboles » : leur sémantique est
une divergence assumée avec Smalltalk.

Les commentaires vont de `"` jusqu'au `"` suivant :

    " ceci est un commentaire "

### 1.3 Messages

Trois formes, par priorité décroissante (comme en
Smalltalk) :

    size                    unaire  (aucun argument)
    3 + 4                   binaire (un argument)
    x max: y                clé    (n arguments)


#### cas du calcul arithmetique

Dans le cas du calcul arithmétique, l'évaluation des priorités
suit l'A.O.S qui est la suivante :

1. messages unaires
2. signe unaire `-`, `+` (sur l'expression entière :
   `-2 ** 2` = `(-2) ** 2` = 4)
3. `**`
4. `*`, `/`, `%`
5. `+`, `-` et autres messages binaires

Exemples :

    3 + 4 * 2        = 3 + (4 * 2)       = 11
    'abc' size + 1   = ('abc' size) + 1 = 4

Quand deux opérateurs ont la même priorité : **évaluation de gauche à droite**

    10 - 4 - 3     = (10 - 4) - 3     = 3
    'a' , 'b' , 'c' = ('a' , 'b') , 'c'

**Exception : la puissance `**` est droite associative**
(comme en mathématiques et en Python) :

    2 ** 3 ** 2    = 2 ** (3 ** 2)    = 2 ** 9 = 512

et non (2 ** 3) ** 2 = 64. C'est l'unique opérateur
qui se groupe depuis la droite — les parenthèses
restent la parade en cas de doute : (2 ** 3) ** 2.

Le signe unaire est unique : `--3` est refusé par la
grammaire. La double négation s'écrit `-(-3)`, à la
manière mathématique.


#### précédence des messages en général

Tout comme pour l'AOS :

* les messages unaires sont de la priorité la plus haute et sont évalués en premier.
* les messages de type opérateurs binaires
* les messages à mots-clés sont évalués ensuite

Ainsi : `File openRead: 'x' readAll`
se lit `File openRead: ('x' readAll)`. Pour
enchaîner sur le résultat, nommez-le dans une
variable locale, ou mettez des parenthèses :
`(File openRead: 'x') readAll`.

Autre exemple :
   `'hello' at: 1 = $h `    se lit :  `'hello' at: (1 = $h)` 

Pour comparer le caractère rendu par `at:`, il faut
parenthéser :
    `('hello' at: 1) = $h `

C'est le comportement Smalltalk standard ; la grammaire
est saine, mais l'oubli des parenthèses est l'erreur
classique ici.

Sélecteurs binaires : `+ - * / = ~= < > <= >= ,` et
combinaisons des caractères `+ - * / = < > % ~ , &`.

Sont interdits : `|` (réservé aux paramètres et
temporaires, comme en Smalltalk-80), et `:`.

### 1.4 Blocs et fermetures

    [ corps ]                      sans paramètre
    [:x | x + 1]                   avec paramètre
    [:x :y | x max: y]             plusieurs paramètres
    [:x | | t | t := x. t]         avec temporaires

- Un bloc capture la **portée de définition** : il voit
  les variables vivantes là où il est écrit.
- Les temporaires sont initialisées à `nil`.
- Invocation par message unaire : `[41] value`,
  `[:x | x + 1] value: 41`.

### 1.5 Affectation

    var := expression
    var <- expression        (synonyme)

L'affectation est une **instruction** dont le résultat est l'évaluation de l'expression affectée.

La variable dans laquelle sera stocké ce résultat doit impérativement être déclarée avant son utilisation.
Deux formes de déclaration possible :

Soit un paramètre de bloc. Par exemple : 
```smalltalk 
[ :var ... |
   ...
   var <- expression.
   ...].
```
soit une variable temporaire préalablement déclarée dans un bloc normal ou en en-tête du corps du programme.
Par exemple :
```smalltalk
| var ... |
...
var <- expression.
...
```

La seule exception à la déclaration de variables est la variable contenant une classe, car celle-ci est
automatiquement créée par la méthode `#subclass:`.

L'affectation est une **instruction**. La variable doit
être déclarée (paramètre ou temporaire) ; sinon

`Variable non déclarée`. L'affectation vaut l'expression
affectée. Il n'existe pas encore de déclaration de
variables au niveau du programme : seuls les blocs
déclarent (paramètres et temporaires).

### 1.6 Séquences et programmes

Les instructions se séparent par des points :

    i := 1. total := 0. total := total + i

Une séquence vaut sa dernière instruction. Un programme
est une séquence ; vide, il vaut `nil`.

### 1.7 Boucles

    [condition] whileTrue: [corps]

La condition est un bloc, réévaluée à chaque tour ; elle
doit produire un **booléen** (pas de vérité à la C :
`[3] whileTrue:` est une erreur).

La boucle est réitérée tant que la condition est vérifiée
(tant qu'elle est vraie).

Valeur de retour : le
**nombre d'itérations** (divergence MiniTalk, utile au
débogage).

    [condition] whileFalse: [corps]

Symétrique : réitéré tant que la condition n'est pas
vérifiée (tant qu'elle est fausse), même sémantique
strictement booléenne, même valeur de retour (nombre
d'itérations).

### 1.8 Le retour anticipé ^

```smalltalk
    ^ expression
    ^ var := expression      (rend la valeur affectée)
```

Le `^` sort **du bloc courant** avec la valeur de
l'expression. Ce qui suit n'est jamais évalué.

Divergence assumée avec Smalltalk : le `^` de miniTalk
s'arrête à la frontière du bloc qui l'écrit — il ne
remonte PAS la chaîne des blocs englobants.

```smalltalk
    [ ^42. 99 ] value                        "42"

    [ | v |
      v := [ ^42. 99 ] value.
      v := v + 20.
      ^v.
      999
    ] value                                   "62"
```

Sans `^`, la valeur retournée par un bloc est lévaluation de sa dernière expression (§1.4).

Deux refus, par construction :
- `^^` : double caret interdit par la grammaire ;
- `^` hors d'un bloc (niveau programme) : `^ hors d'un
  bloc n'a pas de sens : le retour anticipé ne s'écrit
  que dans un bloc`.

Le `^` dans un bloc passé à une primitive (`do:`,
`ifTrue:`, boucles...) rend sa valeur **au bloc** : la
primitive poursuit son office (le bloc a une valeur,
le monde continue).

#### illustration REPL pour ^

    mt> [ ^ 42. 99 ] value
    42
    mt> | b | b := [ ^ 42. 99 ]. b value
    42
    mt> [ [ ^ 42. 99 ] value. 7 ] value
    7
    mt> ^ 42
    ! ^ hors d'un bloc : le retour anticipe ne s'ecrit que dans un bloc

Le `99` du premier essai n'est jamais évalué. La troisième
ligne montre bien la divergence assumée avec smalltalk : le `^` du bloc
intérieur s'arrête à la frontière du bloc intérieur ; le
bloc extérieur évalue la suite et rend `7` — en Smalltalk,
la méthode entière aurait été quittée. Le `^` hors d'un
bloc est refusé proprement, et le REPL survit.

### 1.9 Les pseudo-variables : self et super

`self` et `super` sont des pseudo-variables : des
noms réservés qui ne se déclarent pas, ne
s'affectent pas (`self := 1` et `super := 1` sont
refusés), et ne vivent que dans un corps de méthode.

#### self

Dans un corps de méthode, `self` est l'objet qui a
reçu le message. Un message sans receveur explicite
est envoyé à `self` :

    Personne instMethods: {
        #saluer => [ 'Bonjour, je suis ' , self nom ].
        #ditBonjour => [ saluer , ' (dit)' ].
    }.

    p ditBonjour   "le ditBonjour interne va a self"

`self` est aussi la valeur de retour implicite des
messages qui rendent leur receveur, et la valeur
rendue par `yourself`.

#### super

Soeur de `self`, receveuse de messages ordinaires :
elle fait chercher le message **à partir de la
superclasse de la classe définissante** — la classe
où la méthode est écrite — jamais à partir de la
classe du receveur.

    Object subclass: #Personne.
    Personne instMethods: {
        #saluer => [ 'Bonjour, je suis ' , self nom ].
    }.
    Personne subclass: #Etudiant.
    Etudiant instMethods: {
        #saluer => [ super saluer , ' et je bavarde' ].
    }.

`Etudiant new saluer` rend le salut du parent,
complété. Une méthode héritée garde le même
comportement : le `super` d'une méthode écrite chez
`Etudiant` part toujours de `Personne`, même reçue
par une sous-classe d'`Etudiant` — pas de boucle
possible.

Règles :
- utilisable dans toute méthode de la classe,
  surchargeante ou pas, et dans les blocs
  imbriqués ;
- côté classe (`classMethods:`), même mécanique ;
- grâce au double dépôt, `super` atteint aussi les
  primitives du parent (`super printString` dans
  une surcharge trouve le plancher Java) ;
- refus propres : `super` à la racine (« pas de
  superclasse »), hors méthode (« seulement dans
  une méthode »), message inconnu ;
- `@` et `super` ne se concurrencent pas : `@` est
  la fenêtre exacte sur le plancher Java (loi du
  décorateur), `super` la chaîne parentale.

## 2. Primitives par classe

### Object
    - identity, class, print, printLn (alias : println,  pour les habitués de Java et autres langages)

    - isNil, notNil

    - `=` — égalité par défaut : IDENTITÉ (convention
      Smalltalk-80). Les classes à sémantique de valeur
      (Integer, Float, Character, String, Array, Dictionary)
      surchargent. La comparaison est TOTALE : entre types
      différents, elle rend false, jamais une erreur.

    - `==` — identité stricte, définie ICI et héritée par
      toutes les classes (07/11) : plus aucune classe ne la
      redéfinit.

    - printString

#### printString

Rend la forme **source** de l'objet : la chaîne de
caractères qui, réévaluée, redonne un objet égal.
`'abc' printString` rend `'abc'` (avec les
guillemets), `$a printString` rend `$a`,
`#alpha printString` rend `#alpha`, `42 printString`
rend `42`, `nil printString` rend `nil`. Une
instance de classe utilisateur rend son article
suivi du nom de sa classe : `an Etudiant`,
`a Personne`.

La doctrine : `asString` rend le contenu nu,
`printString` rend la forme qui se réévalue
(décision du 22/11 pour Symbol, généralisée le
03/12). La console (`print`, `printLn`) parle
`asString` ; l'écho du REPL parle `printString`.

### Class

Les messages de cette section sont envoyés À UNE CLASSE
(le récepteur est un objet classe). Résolution : SES
méthodes de classe d'abord, puis le socle commun
(`superclass`, `new`, ...) ; une méthode de classe
homonyme d'un message du socle GAGNE (09/11).

Règle de vocabulaire : le SÉLECTEUR est le nom d'une
méthode (toujours un symbole) ; la MÉTHODE est le code,
la donnée. On ne désigne une méthode qu'en la nommant.

#### Création et instances (08/11)
 | Message | Sémantique |
 |---|---|
 | `subclass: #Nom` | crée la classe fille, l'enregistre et lie la classe au monde courant en créant une variable de même nom. Retourne la classe ; si le nom est déjà pris : `Classe existante : Nom` |
 | `new` | instance vide : les variables déclarées se lisent `nil` tant que rien n'a écrit |
 | `instVars: #(#a #b)` | déclare des variables d'instance (symboles EXPLICITES) |
 | `classVars: #(#C)` | déclare des variables de classe EN CRÉANT LES ENTRÉES À NIL ; re-déclarer est un no-op, la valeur est gardée |
 | `accessors: #(#a)` | génère le getter (`a`) et le setter (`a:`) — le setter rend la valeur affectée |
 | `getters: #(#a)` | génère le getter seul |
 | `setters: #(#a)` | génère le setter seul |

- La création d'une nouvelle classe exige la déclaration
  préliminaire des propriétés éventuelles (de classe et
  d'instance), sinon on encourt l'erreur : 
  `variable inconnue : X >> a` (lorsque ces variables
  seront utilisées dans les méthodes).

- LA DERNIERE DECLARATION D'UNE METHODE L'EMPORTE SUR LES
  PRECEDENTES : toute redéfinition de méthode écrase la
  version précédente.

- les méthodes natives (ou primitives) sont toujours accessibles,
  même si elles ont été écrasées par une méthode miniTalk. On
  peut les appeler avec : `UneClasse@uneMethode`. 
  Exemple : 
  ```smalltalk
     -5 Integer@negated
  ```
  Cette caractéristique permet d'enrichir en miniTalk toute méthode
  du langage.

  Dans le cas des opérations arithmétiques, celles-ci suivent
  les règles AOS à condition que les primitives `UneClasse@unOperateur`
  soit une expression ne comportant aucun blanc.
  Exemple :
  ```smalltalk
    4 Integer@+ 5 * 3
  ```
  retournera bien 19 et non 23

  dans le cas d'une primitive à mots-clés à un ou
  plusieurs arguments, il est impératif de grouper l'expression
  de la primitive au moyen de parenthèses.
  En effet, si on chaîne ensuite avec une nouvelle méthode,
  celle-ci sera interprété comme faisant partie du label
  désignant la primitive et la primitive sera marquée
  inexistante.
  Exemple :
  ```smalltalk
    ( p Dictionary@at: 2 put: myValue ) printLn.
  ```
  sans paramthèses la primitive recherchée aurait été : `#at:put:printLn`
  et non `#at:put:` comme désiré.

- une classe nommée provoque la création automatique d'une
  variable globale de même nom dans le monde courant.

  exemple: `Object subclass: #Person` crée une variable `Person`
  portant la classe dans le monde courant.

#### Réflexivité (07/11)
 | Message | Sémantique |
 |---|---|
 | `superclass` | la classe mère ; `nil` à la racine (Object) |
 | `instSelectors` | sélecteurs d'instance LOCAUX à la classe, triés par nom |
 | `classSelectors` | sélecteurs de classe LOCAUX, triés par nom |
 | `removeInstMethod: #s` | retire la méthode d'instance, rend la classe ; absente : `methode absente : X >> s` |
 | `removeClassMethod: #s` | retire la méthode de classe, rend la classe ; absente : idem |

- Le préfixe `inst`/`class` dit le CÔTÉ, toujours
  explicite (contrepartie de la classe-unique : pas de
  métaclasse par classe, `X class` répond toujours
  `Class`). `selectors` nu est refusé : ambigu.
  
- Remplacer une primitive du bootstrap est LÉGAL : le
  monde en erreur se ferme, `newStandard()` en recrée alors un
  neuf. Sélecteurs PORTEURS (leur disparition casse la
  mécanique interne) : `=`, `value`, `value:`,
  `value:value:`.

- les primitives sont toujours accessibles grâce à `@`. Il est
  donc possible de recréer ces primitives en miniTalk en encapsulant
  la primitive remplacée dans une méthode du même nom.

### Boolean
    ifTrue: ifFalse: ifTrue:ifFalse:
    and: or: not asString

    `and:` et `or:` sont **paresseux** (29/10) :

    false and: [un block]    -> false, le bloc
                                n'est JAMAIS évalué
    true or: [un block]      -> true, idem

L'opérande est un **bloc** (évalué seulement si nécessaire)
ou un booléen nu (`true and: false` reste valide). Le
résultat de l'opérande doit être strictement un booléen :
`true and: [42]` lève `MTException` (pas de vérité à la
C, décision du 24/10 étendue ici).

### Integer
    + - * / % ** negated
    = < > <= >=
    abs, even, odd, min:, max:
    shr: shl:
    to: to:by: to:do: to:by:do: timesRepeat:
    asString asFloat yourself

`abs` :
  retourne la valeur absolue dy receveur.
  exemple : `-7 abs` retournera `7`, `7 abs` retournera `7`.

`even`, `odd` :

  indique si le receveur est pair ou impair. Ces deux méthodes
  retourne un Boolean.

`min:`, `max:` :

  retourne la plus petite ou la plus grande des deux valeurs
  entre le receveur et l'argument.

  Attention : pour les nombres négatifs, plus leur valeur absolue
  est grande, plus ils sont petits (-8 < -5) !

`shl:`, `shr:` :

  ce sont les opérateurs de décalage binaire à gauche (`shl:`,
  shift left) ou à droite (`shr:`, shift right).
  
  * `shl: 1` correspond à « multiplié par 2 », tandis que
  * `shr: 1` correspond à « divisé par 2» (quotient entier,
    bits perdus).

> **Attention** : messages à mot-clé, donc priorité usuelle
> (la plus basse). `2 + 8 shr: 1` = `(2 + 8) shr: 1` = 5,
> pas 6 ; avec l'arithmétique, mettre des parenthèses :
> `2 + (8 shr: 1)`.
  
`to:`,`to:by:` :

  `1 to: 10` → `#(1 2 ... 10)`, génère un array avec les n entiers entre 1 et 10, bornes incluses.

  `1 to: 10 by: 2` → `#(1 3 5 7 9)` :
        le pas est signé, des bornes mal orientées donnent un tableau vide
        (`1 to: 10 by: -2` → `#()`), un pas nul lève `MTException`. Pas de syntaxe
        dédiée : « tout est message ».

`to:do:`, `to:by:do:` :
  `1 to: 20 do: [ :i | aBlock ]`,
    exécution du block aBlock 20 fois (bornes incluses, donc).
    L'indice d'exécution est fourni au bloc, qui doit déclarer
    un paramètre pour le recevoir — l'arité est un contrat,
    un bloc muet lève une exception (le paramètre peut rester
    inutilisé dans le corps).
    Il n'y a pas de génération d'un array intermédiaire.

  `1 to: 20 by: 2 do: [ :i | aBlock ]`, 
    exécution du block aBlock pour tous les entiers impairs,
    bornes incluses. Même loi pour le paramètre.
    Il n'y a pas de génération d'un array intermédiaire.

Des bornes mal orientées n'invoquent JAMAIS le bloc
(5 to: 1 do: [...] ne fait rien, comme 5 to: 1 rend #()).
Le pas nul est une erreur explicite.
Rend le récepteur (convention `do:`).

`timesRepeat`,
  ```smalltalk
  3 timesRepeat: [...]
  ```
  évalue le bloc trois
  fois, sans argument. Retourne le receveur,
  comme do:. Un compte négatif est refusé.

### Float
    + - * / % ** negated
    = < > <= >=
    asString asInteger yourself

Un `Float` est un `double` IEEE 754. Affichage : `2.0`
reste affiché `2.0` (le type reste visible, style Squeak).

**Promotion locale (29/10) :** le type d'une opération ne
dépend que de ses **deux opérandes**. Une opération entre
deux `Integer` est entière ; dès qu'un `Float` apparaît
d'un côté, l'opération est flottante :

    1 + 2.5        -> 3.5      (promotion)
    7 / 3          -> 2        (division entière)
    7 / 3.0        -> 2.333...  (promotion)

> **Attention.** La promotion est locale à CHAQUE
> opération, pas globale à l'expression :
>
>     7 / 3 + 3.6    -> 2 + 3.6  -> 5.6
>
> Pour un quotient réel, la conversion est explicite et à
> la charge du développeur :
>
>     7 asFloat / 3 + 3.6    -> 5.933...
>
> C'est le comportement Java/C/Python ; une « contagion »
> globale serait indéfinissable avec des variables (le
> type de `a` n'est connu qu'à l'exécution).

Autres règles :

- Égalité **numérique** inter-types : `2 = 2.0` est vrai
  (comparaison par valeur, comme Smalltalk) ; `==`
  reste l'identité stricte.
- Puissance sans cast : `2.0 ** 0.5` est la racine carrée
  de 2 ; `2 ** 0.5` promeut en flottant et répond aussi
  la racine.
- Division et modulo par zéro (`0` ou `0.0`) :
  `MTException` — MiniTalk n'embrasse pas l'infini IEEE,
  par cohérence avec Integer.
- `asInteger` **tronque vers zéro** : `2.9 asInteger = 2`,
  `-2.9 asInteger = -2`.

### String

Tout caractère est exprimé en **codepoints** (03/12) : un
caractère supplémentaire (emoji, etc.) correspond à UN
élément — `size`, `at:`, `indexOf:`,
`copyFrom:to:` et `reverse` utilisent une
représentation unifiée des caractères

    , * size at: isEmpty
    = 
    reverse uppercase lowercase

    trim
    copyFrom:to: replaceAll:with: replaceFirst:with:
    matchesRegex: replaceAllRegex:With: replaceFirstRegex:with:

    indexOf: contains:
    asString

`trim` : la chaîne sans les blancs de tête et de queue,
quelle que soit leur nature, y compris l'espace insécable
(U+00A0). Sémantique Python, pas Java.

`copyFrom: unInteger to: unInteger` : la portion de la
chaîne des positions `unInteger` à `unInteger`, bornes
incluses, positions de 1 à la taille, en codepoints.
Sémantique TOLÉRANTE : une borne hors de la chaîne est
ramenée dedans (`to:` au-delà de la fin = fin de chaîne,
`from:` avant 1 = début) ; si la borne de début dépasse
la borne de fin, on obtient la chaîne vide. Pas d'erreur
de bornes — divergence assumée avec `at:`, qui reste
strict.

`replaceAll: unMotif with: unRemplacement` /
`replaceFirst: unMotif with: unRemplacement` : remplacement
LITTÉRAL (pas d'expressions régulières — elles viendront
par un sélecteur dédié), toutes les occurrences ou la
première seulement, sans chevauchement ; motif absent :
chaîne inchangée ; motif vide : `MTException`. Deux
contrats, deux sélecteurs.

`matchesRegex: unMotif`
Vrai si la chaîne ENTIÈRE correspond au motif
(expression régulière Java). Le motif ancre la
chaîne entière : `'abcX' matchesRegex: 'abc'`
est faux.

`replaceAllRegex:with:` / `replaceFirstRegex:with:`
Comme `replaceAll:with:` / `replaceFirst:with:`,
mais le motif est une expression régulière Java.
Le remplacement est LITTÉRAL, comme pour le
couple littéral : pas de groupes `$1`. Un motif
vide est refusé ; un motif invalide est refusé
avec son explication. Un sélecteur, un sens :
le motif est régulier, le remplacement est du
texte.

`at:` rend un **Character** (29/10) — plus un codepoint
brut. `times` : la répétition `*` (voir Character).
La concaténation `,` accepte un `Character` à droite :
`'ab' , $c` -> `'abc'`. Le résultat d'une concaténation
est toujours une `String`.



### Character
    , *
    =
    asString asInteger yourself

Un caractère est un **codepoint Unicode** (type distinct,
29/10 : un caractère supplémentaire tel que 𝄞 ne tient pas
dans un `char` UTF-16, une « String de longueur 1 » ne
pourrait pas le représenter).

- Littéral : `$h`, `$$` (dollar), `$'` (apostrophe) ;
  le caractère qui suit `$` est pris tel quel.
- `=` compare les codepoints : `$a = $a` est vrai.
- `asInteger` rend le codepoint : `$h asInteger = 104`.
- `asString` rend la chaîne d'un caractère : `$h asString`
  -> `'h'`.
- Concaténation `,` : `$a , $b` -> `'ab'` ;
  `$a , 'bc'` -> `'abc'`. **Fermée sur String** : le
  résultat d'une concaténation est toujours une String.
- Répétition `*` : `$a * 5` -> `'aaaaa'`. Dual de la
  multiplication entière (l'addition répétée a pour
  symétrique la concaténation répétée). L'entier doit
  être positif ou nul : `$a * -1` lève `MTException` ;
  `$a * 0` rend la chaîne vide.

> **Pourquoi pas `+` pour la concaténation ?** `+` reste
> strictement arithmétique (Integer, Float) : un seul
> sélecteur par opération, sans surcharge implicite
> (divergence assumée avec Ruby). La concaténation
> s'écrit `,` et rien d'autre.

### Nil
    isNil notNil ifNil: ifNotNil:
    =
    asString

### Dictionary

Littéral : `{ cle => valeur. ... }`, vide `{ }`. La
`=>` est la hash rocket de Ruby/Perl (token réservé :
plus jamais un sélecteur binaire). Divergence assumée
avec `#(...)` : les valeurs sont des expressions
COMPLÈTES. Clés PAR VALEUR (`2` et `2.0` = même clé),
ordre d'insertion. La sonde n'est pas une comparaison :
sonder avec un type incompatible est une absence, jamais
une erreur.
 | Message | Sémantique |
 |---|---|
 | `size` | nombre d'associations |
 | `isEmpty` | vide ou non |
 | `at: uneCle` | la valeur ; clé absente : `MTException` |
 | `at: uneCle put: uneValeur` | écrit, rend la valeur |
 | `includesKey: uneCle` | vrai si la clé existe |
 | `keys` / `values` | tableaux des clés / des valeurs |
 | `removeKey: uneCle` | retire et rend la valeur ; absente : `MTException` |
 | `do: unBloc` | parcourt les VALEURS (convention Smalltalk), rend le récepteur |
 | `at: uneCle ifAbsent: unBloc` | la valeur est retournée si la clé existe (bloc non évalué), ou le bloc est évalué et retourné  si la clé manque |
 | `at: uneCle ifAbsentPut: unBloc` | la valeur est retournée si la clé existe (bloc non évalué), ou le bloc est évalué, INSÉRÉ sous la clé, et retourné si la clé manque. |
 | `keysAndValuesDo: [ :cle :valeur \| ... ]` | exécute le bloc pour chaque clé/valeur du dictionnaire, dans l'ordre d'insertion |
 | `=` / `==` | valeur (profonde) / identité |
 | `asString` | forme littérale ré-évaluable |

Affichage RE-ÉVALUABLE : `asString` rend la forme
littérale — `{ 1 => 2. 'a' => $b }` — chaînes quotées
(`''` échappé), caractères en `$`. L'écho du REPL est
du MiniTalk valide.

### Tableaux et symboles

#### Littéral tableau `#(...)`

`#(1 2 3)` construit un tableau. **Divergence assumée avec Smalltalk** :
les éléments sont évalués comme des **variables**, pas comme des symboles.
Un tableau de symboles s'écrit `#(#a #b #c)` — moins joli, plus explicite.

Un élément de `#(...)` peut être : un littéral (y compris
flottant et caractère), une variable, un symbole,
ou un tableau imbriqué. **Rien d'autre** : `#(1 + 2)` est refusé par la
grammaire, et aucun parenthésage ne peut forcer une expression.

`#(...)` n'est pas une constante : le tableau est **reconstruit à chaque
évaluation** et les variables sont lues à ce moment-là. Deux évaluations
du même littéral donnent deux tableaux distincts (`==` faux), égaux par
valeur (`=` vrai, comparaison profonde).

#### Littéral symbole `#ident`

`#abc` s'évalue en symbole. Les symboles sont identifiés par nom dans un
monde donné : `#a == #a` est vrai. `asString` retourne le nom sans le `#`.

#### Protocole Array
 | Message | Sémantique |
 |---|---|
 | `size`, `isEmpty` | évidents |
 | `at: unEntier` | accès 1-based, `MTException` hors bornes |
 | `=` / `==` | valeur (profonde, via le message `=` de chaque élément) / identité |
 | `do: unBloc` | parcourt, invoque le bloc avec chaque élément, retourne le récepteur |
 | `collect: unBloc` | tableau des valeurs du bloc |
 | `select: unBloc` | éléments pour lesquels le bloc retourne vrai — **strictement booléen**, sinon `MTException` |
 | `detect: scanBloc ifNone: unBloc` | Rend le premier élément pour lequel `scanBloc` dit vrai. Si aucun ne convient, rend la valeur de `unBloc` (ifNone:). Le bloc de détection doit être strictement booléen, comme select: |
 | `unArray reject: unBloc` | Le miroir exact de `select:` : garde les éléments pour lesquels le bloc dit **faux**. Le bloc doit être strictement booléen. `#(1 2 3 4) reject: [:e | e even]` rend `#(1 3)` |
 | `unArray detect: unBloc` | Rend le premier élément pour lequel le bloc dit vrai. C'est une affirmation : si aucun ne convient, erreur explicite — la voie douce est `detect:ifNone:`. Le bloc doit être strictement booléen |
 | `unArray reversed` | Rend un nouveau tableau : les mêmes éléments dans l'ordre inverse. Le receveur reste intact |
 | `unArray sorted` | Rend un nouveau tableau, trié du plus petit au plus grand par le message `<` du langage : tout objet qui parle `<` peut être trié. Tri stable ; le receveur reste intact |
 | `unArray sorted: unBloc` | Rend un nouveau tableau, trié par un bloc comparateur à deux arguments, qui rend un Integer : négatif si le premier va avant, positif s'il va après, nul s'ils se valent. `#(1 2 3) sorted: [:a :b \| b - a]` rend `#(3 2 1)` |
 | `unArray anySatisfy: unBloc` | Vrai si au moins un élément dit vrai. Le bloc doit être strictement booléen |
 | `unArray allSatisfy: unBloc` | Vrai si tous les éléments disent vrai. Le bloc doit être strictement booléen |
 | `inject: uneGraine into: unBloc` | `unBloc` est une opération à deux arguments : l'accumulateur (le résultat du tour précédent) et l'élément courant de l'array receveur. Itérée sur chaque élément, de gauche à droite ; la première opération reçoit `uneGraine` comme accumulateur. Rend l'accumulateur final. `#(1 2 3) inject: 0 into: [:acc :e \| acc + e]` rend `6`  |
 | `includes: unObjet` | vrai si un élément est égal par son message `=` (égalité profonde) |

Affichage : `#(1 2 3)`, tableaux imbriqués compris ; les chaînes
s'y affichent sans guillemets (affichage minimal, à affiner).

#### Protocole Symbol
 | Message | Sémantique |
 |---|---|
 | `=` / `==` | identité (les symboles sont uniques par nom dans un monde) |
 | `asString` | le nom, sans le `#` |
 | `printString` | le nom, précédé du caractère `#` |

#### Intervalles

`1 to: 10` → `#(1 2 ... 10)`, inclusif. Pas de syntaxe dédiée : « tout est
message ». `5 to: 1` → tableau vide. `to:by:` viendra plus tard.

### Block
    value value: value:value:
    whileTrue: whileFalse:
    asString

### File

Un fichier texte ouvert : la seule classe du monde
qui porte une ressource externe, donc la seule qui
se ferme. Les modes viennent un par un, un mode un
sélecteur.

| Message | Sémantique |
|---|---|
| `File openRead: unChemin` | Ouvre le fichier en LECTURE (UTF-8, codepoints). Fichier absent : erreur explicite. Rend un File |
| `File openWrite: unChemin` | Ouvre le fichier en ÉCRITURE : créé s'il n'existe pas, vidé s'il existe. Rend un File |
| `File openAppend: unChemin` | Ouvre le fichier en ÉCRITURE À LA FIN : créé s'il n'existe pas, l'écriture ajoute après le contenu existant. Rend un File |
| `unFile readLine` | Rend la prochaine ligne, SANS sa fin de ligne, en String. Fin de fichier : rend nil — `ifNil:` fait le reste |
| `unFile readAll` | Rend tout le fichier en une String |
| `unFile atEnd` | Vrai quand il ne reste rien à lire |
| `unFile write: uneString` | Écrit la chaîne, sans fin de ligne. Écriture immédiate (flush) |
| `unFile writeLn: uneString` | Écrit la chaîne, puis la fin de ligne native de la machine |
| `unFile close` | Ferme le fichier. Rend le fichier. Toute opération ensuite : erreur explicite |

Lire dans un fichier ouvert en écriture, ou
écrire dans un fichier ouvert en lecture : erreur
explicite.

### File binaire

Le fichier binaire parle en OCTETS exacts :
lectures et écritures typées, big-endian (convention Java et réseau), chaînes à taille
fixe bourrées d'octets nuls. La fin de fichier rend nil ; un enregistrement coupé en deux est
une erreur explicite, pas un silence.

| Message | Sémantique |
|---|---|
| `File openBinaryRead: unChemin` | Ouvre le fichier binaire en lecture. Absent : erreur. Rend un File |
| `File openBinaryWrite: unChemin` | Ouvre le fichier binaire en écriture : créé s'il n'existe pas, VIDÉ s'il existe. Rend un File |
| `File openBinaryReadWrite: unChemin` | Ouvre le fichier binaire en lecture ET écriture : créé s'il n'existe pas, CONSERVÉ sinon, curseur à l'octet 0. Rend un File |
| `unFile readByte` | Rend l'octet courant comme Integer (0 à 255). Fin de fichier : nil |
| `unFile readLong` | Rend les 8 octets suivants comme Integer (big-endian). Hors des bornes de l'Integer du langage : erreur explicite. Fin de fichier : nil ; 8 octets incomplets : erreur « fichier tronqué » |
| `unFile readFloat` | 4 octets, IEEE 754 simple, rend un Float. Fin de fichier : nil |
| `unFile readDouble` | 8 octets, IEEE 754 double, rend un Float. Fin de fichier : nil |
| `unFile readFixedString: n` | Rend les n octets suivants comme String : la chaîne s'arrête au premier octet nul (UTF-8). n doit être positif ; octets incomplets : erreur « fichier tronqué » |
| `unFile writeByte: unInteger` | Écrit un octet (0 à 255, refuse autrement) |
| `unFile writeLong: unInteger` | Écrit l'Integer sur 8 octets, big-endian |
| `unFile writeFloat: unFloat` | 4 octets, IEEE 754 simple |
| `unFile writeDouble: unFloat` | 8 octets, IEEE 754 double |
| `unFile writeFixedString: uneString octets: n` | Écrit la chaîne sur n octets exactement, complétée d'octets nuls. Trop longue : erreur explicite |
| `unFile position` | Rend l'octet courant du curseur, comme Integer |
| `unFile position: n` | Déplace le curseur à l'octet n (positif ou nul, dans le fichier) ; rend le fichier. Déplacer n'écrit pas : la position marche en lecture comme en écriture |
| `unFile atEnd` | Vrai quand il ne reste rien. Binaire : le curseur est à la fin ; texte : mark/reset |

### Console

Les canaux standard : jamais ouverts, jamais
fermés. `print` / `printLn` restent chez Object ;
Console ajoute la sortie d'erreur et l'entrée.

| Message | Sémantique |
|---|---|
| `Console readLine` | Rend la ligne tapée au clavier, sans sa fin, en String. Fin de flux : nil |
| `Console error: uneString` | Écrit sur la sortie d'erreur, sans fin de ligne |
| `Console errorLn: uneString` | Écrit sur la sortie d'erreur, avec la fin de ligne |

## 3. Runtime — architecture Java

Un contexte = un monde : toute classe, tout objet connaît
son `MTContext`, qui possède les fabriques.

    mt.runtime
      MTContext     le monde : classes et fabriques
                    (newInteger, newFloat, newString,
                    newCharacter, newArray, newBlock,
                    newScope, symbolObject,
                    nil, true, false)
      MTObject      interface : send, getMTClass,
                    asString, isNil
      MTClass       classe d'objets, table de méthodes
      MTSymbol      identifiant, intern() — le pool,
                    identité du langage, hors des mondes
                    (dernier static d'état assumé)
      MTSymbolObject représentant d'un symbole DANS un
                    contexte, mis en cache par MTContext
      MTScope       portée lexicale chaînée :
                    define / lookup / assign
      MTBlock       fermeture : paramètres + corps
                    (implémente MTObject et MTMethod)
      MTInteger, MTFloat, MTString, MTCharacter,
      MTBoolean, MTNil, MTArray

    mt.runtime.primitives
      MTPrimitiveInstaller   connecte @Primitive aux
                             classes
      @Primitive("sélecteur")
      MTIntegerPrimitives, MTFloatPrimitives,
      MTStringPrimitives, MTCharacterPrimitives,
      MTArrayPrimitives, MTSymbolPrimitives,
      MTNilPrimitives, MTBooleanPrimitives,
      MTBlockPrimitives

    mt.bootstrap
      MTBootstrap   installe un monde complet :
                    initialize() -> getContext()

    mt.interpreter
      MTInterpreter.evaluate(source) : texte -> valeur
      AstBuilderVisitor   parse -> AST (records mt.ast)

Messages non compris et erreurs : `MTException`.
Une erreur de syntaxe remonte en `ParseCancellationException`
(stratégie Bail du parseur) ; le REPL l'attrape sans mourir.

## 4. Chaîne d'exécution

    source -> lexer/parser ANTLR (mt.generated)
           -> AST (records mt.ast, eval(context, scope))
           -> runtime (send / primitives)
           -> MTObject

## 5. Décisions retenues

- 21/10 : un contexte = un monde ; vocabulaire MTContext.

- 24/10 : `|` réservé ; conditions strictement
  booléennes ; `whileTrue:` retourne le nombre
  d'itérations ; affectation exige une variable déclarée.

- 25/10 : éléments de `#(...)` = variables (divergence
  assumée avec Smalltalk) ; éléments limités à littéral,
  variable, symbole, tableau imbriqué ; le tableau est
  reconstruit à chaque évaluation ; intervalles par
  message `to:`, pas de syntaxe dédiée (« tout est
  message »).

- 26/10 : symboles exposés au langage (`#ident`) ;
  `MTSymbol` reste le pool hors des mondes,
  `MTSymbolObject` en est le représentant par contexte ;
  `select:` strictement booléen ; `do:` retourne le
  récepteur ; pas encore de déclaration de variables au
  niveau programme (seuls les blocs déclarent).

- 29/10 : `and:`/`or:` paresseux (court-circuit, opérande
  bloc ou booléen, résultat strictement booléen) ;
  Float avec **promotion locale** (`7 / 3 + 3.6` = 5.6,
  le réel s'écrit `7 asFloat / 3`) ; égalité numérique
  inter-types (`2 = 2.0` vrai) ; MTCharacter = codepoint
  (type distinct, les codepoints supplémentaires ne
  tiennent pas dans un char) ; `String>>at:` rend un
  Character ; concaténation `,` polymorphe Character/String
  fermée sur String ; `*` = répétition ; `+` refusé comme
  concaténation (sélecteurs orthogonaux, divergence
  assumée avec Ruby) ; division par `0.0` = `MTException`.

- 02/11 : casts durcis, format uniforme <valeur> n'est
  pas un <Type> (<sélecteur>) ;

- 05/11 : String>>includes: strict ; Dictionary 
  (littéral, =>, clés par valeur, ordre d'insertion) ;

- 07/11 : =/== montés sur Object ; réflexivité ; règle
  sélecteur/méthode ; sélecteurs porteurs ;

- 08/11 : classes définies en MiniTalk (subclass:,
  flux de déclarations, accès automatiques par message) ;
  shl:/shr: ; retour sans ^ = dernière expression.

- 19/11 : les méthodes natives en Java, fondement du
  langage sont toujours accessibles, même si elles ont
  été redéfinies en miniTalk !

- 22/11 : `trim` sémantique Python (insécables coupés) ;
  `copyFrom:to:` sémantique TOLÉRANTE (bornes ramenées
  dans la chaîne, divergence assumée avec `at:`) ;
  remplacements littéraux, régex par sélecteur dédié
  plus tard ; `printString` sur Symbol (forme source,
  avec le `#`) ; symbole littéral non glouton (un `:`
  par mot jusqu'au dernier, comme en Smalltalk) ; le `^`
  sort du bloc courant, `^^` refusé.

- 03/12 : String entièrement en codepoints —
  `size` compte les caractères (plus les unités
  UTF-16), `at:` refuse l'indice au-delà du
  dernier caractère (il répondait 'b'),
  `indexOf:` rend la position du langage,
  `reverse` ne défait plus les paires de
  substitution. La chaîne est ce qu'elle
  affiche : un caractère, un compteur.

- 03/12 : printString généralisé à Object. La
  console affiche le contenu ; le REPL affiche la
  forme source, qui se réévalue. Une instance de
  classe utilisateur s'affiche avec son article :
  an Etudiant, a Personne.

- 04/12 : les expressions régulières vivent à
  côté du couple littéral : matchesRegex:,
  replaceAllRegex:with:, replaceFirstRegex:with:.
  Le motif est régulier, le remplacement reste du
  texte — pas de groupes $1, la porte reste
  ouverte à un sélecteur dédié. Le confort arrive
  chez Integer (timesRepeat:) et Array
  (detect:ifNone:, inject:into:).

- 07/12 : la famille Array s'agrandit de sept
  membres (reject:, detect:, reversed, sorted,
  sorted:, anySatisfy:, allSatisfy:). detect:
  seul est une affirmation : l'absence est une
  erreur, le cas prévu se gère par
  detect:ifNone:. Le tri parle le < du langage ;
  le comparateur sur mesure rend un entier.

- 07/12 : File et Console naissent au noyau. Un
  mode, un sélecteur ; la fin de fichier rend nil ;
  chaque fichier se ferme explicitement ; les
  écritures sont immédiates. Le binaire, le mode
  mixte et le déplacement viendront en v2, où le
  déplacement est exact : en octets.

- 08/12 : le binaire entre en octets exacts.
  Big-endian, chaînes fixes nulles, un type un
  sélecteur. La fin rend nil, l'enregistrement
  tronqué est une erreur. Le déplacement vit ici,
  en octets, et n'écrit pas : lecture ou
  écriture, le curseur se déplace. readLong
  refuse hors des bornes de l'Integer du langage
  — un jour d'entiers 64 bits rouvrira cette
  garde.