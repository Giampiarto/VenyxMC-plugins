# Venyx MC · Plugin suite
Moduli Java 21 per Paper e Velocity. Il codice in shared viene incluso nei singoli JAR.

| Piattaforma | Plugin |
|---|---|
| Velocity | Friends |
| Paper e Velocity | Party, Levels, Achievements |
| Paper | Cosmetics, NPC, ServerSelector, Tutorial |

## Compilazione
Usare JDK 21 e il wrapper Gradle incluso. Inserire in libs le API locali indicate da build.gradle. Servono paper.jar (Paper API 1.21.4), velocity.jar (Velocity API 3.4), bw.jar (BedWars1058), pe.jar (PacketEvents), Citizens, PlaceholderAPI e bungeecord-chat con i pattern del build. I binari di terzi non sono distribuiti qui.

Eseguire ./gradlew build oppure gradlew.bat build. I JAR sono nei singoli moduli sotto build/libs. I file in src/main/resources sono esempi da personalizzare.

## Configurazione
Per FRIENDS, LEVELS, ACHIEVEMENTS, COSMETICS e TUTORIAL fornire VENYX_<MODULO>_URL, VENYX_<MODULO>_USER e VENYX_<MODULO>_PASSWORD tramite ambiente. Usare uno schema MariaDB per modulo. Per Party impostare VENYX_PARTY_KEY uguale su proxy e backend fidati. Tenere le credenziali fuori da Git.

## Nuovi plugin Paper
Leggi [installazione, comandi e prove](PRIORITA.md) per Events, Community, PvPQuests, Skills, Collections e Clans. Per compilare la suite completa aggiungi in libs anche Vault.jar e sqlite-test.jar. La rete usa una copia del JAR per ogni istanza interessata.
