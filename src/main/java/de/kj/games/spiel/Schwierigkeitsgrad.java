package de.kj.games.spiel;


/**
 * Definiert die Schwierigkeitsstufen und ihre Einstellungen für das Wasserschussgedächtnis von Spieler und
 * Computer. Legt außerdem die Wahrscheinlichkeit für einen absichtlichen Wasserschuss des Computers fest.
 */
public enum Schwierigkeitsgrad
{
    SEHR_LEICHT("Sehr leicht", new Vergesslichkeitsregel(30, 40, 60),
            new Computereinstellungen(new Vergesslichkeitsregel(12, 17, 90), 20)),
    LEICHT("Leicht", new Vergesslichkeitsregel(25, 35, 60),
            new Computereinstellungen(new Vergesslichkeitsregel(15, 20, 73), 16)),
    MITTEL("Mittel", new Vergesslichkeitsregel(21, 31, 60),
            new Computereinstellungen(new Vergesslichkeitsregel(15, 20, 57), 8)),
    SCHWER("Schwer", new Vergesslichkeitsregel(17, 27, 60),
            new Computereinstellungen(new Vergesslichkeitsregel(15, 20, 55), 4));

    public final String bezeichnung;
    final Vergesslichkeitsregel spielerVergesslichkeitsregel;
    final Vergesslichkeitsregel computerVergesslichkeitsregel;
    final int absichtlicherWasserschussProzent;

    double punktefaktor()
    {
        return switch (this)
        {
            case SEHR_LEICHT -> 0.7;
            case LEICHT -> 0.8;
            case MITTEL -> 0.9;
            case SCHWER -> 1.0;
        };
    }

    Schwierigkeitsgrad(String bezeichnung, Vergesslichkeitsregel spielerVergesslichkeitsregel,
                       Computereinstellungen computer)
    {
        this.bezeichnung = bezeichnung;
        this.spielerVergesslichkeitsregel = spielerVergesslichkeitsregel;
        this.computerVergesslichkeitsregel = computer.vergesslichkeitsregel();
        this.absichtlicherWasserschussProzent = computer.absichtlicherWasserschussProzent();
    }

    /**
     * Bündelt die Einstellungen für Gedächtnis und absichtliche Wasserschüsse des Computers.
     *
     * @param vergesslichkeitsregel Regel für das Wassergedächtnis
     * @param absichtlicherWasserschussProzent Wahrscheinlichkeit eines absichtlichen Wasserschusses
     *
     * AI generated
     */
    private record Computereinstellungen(Vergesslichkeitsregel vergesslichkeitsregel,
                                       int absichtlicherWasserschussProzent) {}
}
