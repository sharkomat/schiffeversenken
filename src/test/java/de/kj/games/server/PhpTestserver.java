package de.kj.games.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Startet einen PHP-Webserver mit isolierter SQLite-Datei und steuert seine Uhr für HTTP-Vertragstests.
 * AI generated
 */
final class PhpTestserver implements AutoCloseable
{
    private final Path ordner;
    private final Path konfiguration = Path.of("src/test/php/konfiguration.php").toAbsolutePath();
    private final long beginn = System.currentTimeMillis();
    private final String php;
    private Process prozess;
    private int port;

    PhpTestserver(String php, Path ordner)
    {
        this.php = php;
        this.ordner = ordner;
    }

    /** Baut das Paket, migriert die Testdatenbank und wartet auf die HTTP-Bereitschaft. */
    void starte(HttpClient client) throws IOException, InterruptedException
    {
        setzeUhr(0);
        fuehreAus("php/paket.php");
        fuehreAus("php/datenbank.php", "migrieren");
        try (var socket = new ServerSocket(0))
        {
            port = socket.getLocalPort();
        }
        prozess = befehl("-S", "127.0.0.1:" + port, "-t", "target/php-site", "php/router.php")
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start();
        warteAufServer(client);
    }

    void setzeUhr(long nanos) throws IOException
    {
        Files.writeString(ordner.resolve("uhr"), Long.toString(beginn + nanos / 1_000_000));
    }

    URI uri(String pfad)
    {
        return URI.create("http://127.0.0.1:" + port + "/Apps/schiffeversenken" + pfad);
    }

    private ProcessBuilder befehl(String... argumente)
    {
        var prozessBuilder = new ProcessBuilder(php);
        prozessBuilder.command()
            .addAll(List.of(argumente));
        prozessBuilder.environment().put("SCHIFFE_KONFIG", konfiguration.toString());
        prozessBuilder.environment().put("SCHIFFE_TEST_ORDNER", ordner.toString());
        return prozessBuilder.redirectErrorStream(true);
    }

    private void fuehreAus(String... argumente) throws IOException, InterruptedException
    {
        var kommando = befehl(argumente).start();
        if (!kommando.waitFor(20, TimeUnit.SECONDS))
        {
            kommando.destroyForcibly();
            throw new IOException("PHP-Kommando hat das Zeitlimit überschritten.");
        }
        try (var ausgabe = kommando.getInputStream())
        {
            assertEquals(0, kommando.exitValue(), new String(ausgabe.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** Verbindet sich erst mit dem Server, sobald er HTTP-Anfragen bearbeiten kann. */
    private void warteAufServer(HttpClient client) throws IOException, InterruptedException
    {
        for (int versuch = 0; versuch < 50 && prozess.isAlive(); versuch++)
        {
            try
            {
                var anfrage = HttpRequest.newBuilder(uri("/api/leaderboard"))
                    .timeout(Duration.ofSeconds(2))
                    .build();
                var antwort = client.send(anfrage, HttpResponse.BodyHandlers.ofString());
                assertEquals(200, antwort.statusCode(), antwort.body());
                return;
            }
            catch (java.net.ConnectException nochNichtBereit)
            {
                Thread.sleep(100);
            }
        }
        throw new IOException("PHP-Server konnte nicht gestartet werden.");
    }

    @Override
    public void close() throws InterruptedException
    {
        if (prozess != null)
        {
            prozess.destroyForcibly();
            prozess.waitFor(5, TimeUnit.SECONDS);
        }
    }
}
