package de.kj.games.json;

import java.util.Collection;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Stellt eine Hilfsfunktion für die im Projekt von Hand erzeugten JSON-Antworten bereit. Sie setzt Text in
 * Anführungszeichen und maskiert darin Anführungszeichen sowie Backslashes.
 */
public final class Json
{
    private Json()
    {
    }

    /**
     * Setzt Text in Anführungszeichen und maskiert enthaltene Sonderzeichen.
     *
     * @param text zu maskierender Text
     */
    public static String inAnfuehrungszeichen(String text)
    {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /**
     * Wandelt Listenelemente in JSON um und verbindet sie durch Kommas.
     *
     * @param <T> Typ der Elemente
     * @param elemente zu serialisierende Elemente
     * @param toJson Funktion zur Serialisierung eines Elements
     */
    public static <T> String elementeToJson(Collection<T> elemente, Function<T, String> toJson)
    {
        return elemente.stream()
                .map(toJson)
                .collect(Collectors.joining(","));
    }
}
