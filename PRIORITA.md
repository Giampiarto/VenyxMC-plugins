# Sei moduli Paper 1.0.0

| JAR | Server | Comandi |
|---|---|---|
| VenyxEvents | Survival, SMP | /eventi, /eventi top, /eventi premi |
| VenyxCommunity | Survival, SMP | /comunita, /comunita top day oppure week o month |
| VenyxSkills | Survival, SMP | /abilita, /abilita top mining |
| VenyxCollections | Survival, SMP | /collezioni, /collezioni top |
| VenyxPvPQuests | BedWars, KitPvP | /missionipvp, /missionipvp premi |
| VenyxClans | Survival, SMP, KitPvP | /clan, /clan top |

Scegliere i moduli in base al server. Installare il JAR in plugins a server fermo o prima del prossimo avvio. Il primo avvio genera config.yml. Riavviare dopo aver modificato il file. Evitare il reload globale. Per il rollback fermare il server, spostare i soli JAR nuovi fuori da plugins e conservare database e configurazioni.

## Compilazione
Gradle Wrapper, JDK 21, API locali indicate nel README, Vault.jar per la compilazione e sqlite-test.jar (Xerial sqlite-jdbc 3.49.1.0) per i test. Paper fornisce il driver SQLite a runtime. Il task engine genera sorgenti separati per modulo dai file in shared/engine con package dedicato. Per esempio ./gradlew :plugins:paper:skills:build. Non serve installare un plugin comune.

## Archivi e premi
Con network true i processi dello stesso utente Ubuntu condividono file SQLite distinti per modulo in ~/.venyx-progress. Usare disco locale, mai una condivisione SMB/NFS. Con network false i file restano nella cartella del plugin. Gli eventi sono locali. Per una rete su più host serve un backend diverso. Per i backup usare la funzione backup di SQLite o fermare tutte le istanze interessate. Non spostare solo il file principale a WAL attivo. Migrazione iniziale tramite PRAGMA user_version=1. Fuso predefinito Europe/Rome.

Ogni comando principale accetta premi. Il forziere ritira un premio alla volta. Impostazione iniziale 15 XP vanilla. Le alternative configurabili sono vault (provider economico come EssentialsX), points (PlayerPoints) e crate (comando CrazyCrates, verificare sintassi e nome cassa sulla propria versione). Provare prima su un server di test. Non cambiare provider con premi pendenti. Chiave univoca per giocatore e obiettivo. Stato 0 in attesa, 1 riservato, 2 consegna invocata. Se il server cade fra prenotazione e consegna verificare manualmente i log prima di intervenire sullo stato 1. I comandi esterni non garantiscono conferma dell'accredito.

## Gioco
- Events. Con venyx.events.admin usare /eventi start mining, fishing, farming, combat, gather, treasure o parkour. /eventi stop annulla senza premi. Per le ultime due modalità impostare prima le tappe guardando i blocchi e usando /eventi punto parkour 1 e poi 2 ecc. Per treasure cliccare i blocchi in ordine, per parkour passarci sopra. Ogni tappa vale un punto. Cronometro in tempo reale anche durante un arresto. Rotazione, ritardo, preparazione e durata in secondi. Podio con moltiplicatori 3, 2 e 1.
- Community. Soglie al 50% e 100% per chi contribuisce. Il bonus evento si applica al tipo di attività corrispondente. Contatori unificati tra istanze. Le ricompense si aggiornano anche al rientro.
- Skills. Sette abilità. Dal livello 3 scegliere un ramo permanente per abilità, Maestria oppure Intuizione. Premio ogni 5 livelli. API Main.awardExperience(Player,String,int) sul thread Paper e Main.level(UUID,String) dalla cache.
- Collections. 40 voci, quattro segrete. Contano azioni del giocatore, senza contare spostamenti di oggetti. Al traguardo viene assegnato un bonus Skills se disponibile. I blocchi piazzati direttamente sono tracciati per 30 giorni. L'anti-farming non copre tutte le macchine con pistoni o modifiche esterne al mondo.
- PvPQuests. BedWars1058 usa kill, final kill, letti, vittorie e partite. Nelle modalità continue si usano le uccisioni Paper. Cooldown di 120 secondi per coppia ordinata. Un futuro plugin con round può notificare Main.match(UUID,boolean) una volta per partecipante a fine partita se non usa BedWars1058. Nessuna dipendenza da KitPvP. La lettura del livello è asincrona. L'effetto vittoria rispetta permessi e selezione Cosmetics.
- Clans. /clan crea TAG, invita Nome, accetta TAG, chat testo, promuovi Nome, retrocedi Nome, capo Nome, espelli Nome, esci, sciogli TAG. Il giocatore deve essere entrato almeno una volta. Chat distribuita con messaggi temporanei. Alleanza e guerra richiedono il comando reciproco /clan alleanza TAG o /clan guerra TAG. /clan pace TAG annulla. Guerre facoltative disabilitate di default, aumentano i punti per eliminazione senza alterare WorldGuard o il PvP. Livello ogni 500 XP e missione settimanale comune. Ruoli indipendenti da LuckPerms.

## Collegamenti
Permessi venyx.<modulo>.use attivi per default, venyx.<modulo>.admin per operatori. Il modulo è il nome minuscolo senza Venyx. I comandi propongono suggerimenti con TAB. Esempi PlaceholderAPI per TAB e scoreboard dopo il caricamento delle cache

- %venyxclans_tag%, %venyxclans_level%
- %venyxskills_mining%, %venyxcollections_total%
- %venyxcommunity_day%, %venyxcommunity_week%, %venyxcommunity_month%
- %venyxevents_score%, %venyxpvpquests_day_kill%

Achievements riceve gli eventi dei premi tramite record, ma occorre configurare gli obiettivi corrispondenti. Nessuna modifica automatica alle configurazioni di TAB o Achievements. Nessuna nuova connessione a Discord o al sito. Le API per Bosses e Dungeons restano da integrare quando saranno disponibili. I messaggi di gioco sono prevalentemente italiani con traduzioni inglesi parziali.

## Verifiche
Test di persistenza, rollback, accesso simultaneo e periodi ripetuti per ciascun modulo. Avvio e arresto di prova su Paper 1.21.4 con BedWars1058, 1.21.11 con PlaceholderAPI e 26.3. Verificare con due client i menu, gli inviti e la chat fra server, l'assegnazione dei premi, le partite complete e i reset. Non sono inclusi dati reali.

## BW Lobby • 1.1.0

Installare tutti e sei i moduli anche in BW Lobby, con bw-lobby impostato a true nei sei config.yml. Sulle modalità di gioco mantenere false. Usare /progressi o /bwmenu, registrati da VenyxPvPQuests. Il collegamento in chat appare dopo l’ingresso. La GUI usa 54 slot, sei categorie e la freccia per tornare alla schermata principale. Il pulsante di chiusura è in fondo.

In BW Lobby la scheda PvP legge le missioni BedWars. I traguardi non avanzano con le azioni locali. Le specializzazioni e il ritiro premi restano nelle modalità di gioco. Le funzioni sociali dei clan restano attive. Events consulta il database di Survival in sola lettura, con cartelle bw-lobby e survival affiancate e stesso account Linux. Le altre viste usano gli archivi di rete già esistenti. Il client di prova Java 1.21.4 ha aperto tutte le categorie e verificato le due pagine di Collections.
