<p align="center"><img src="docs/immagini/icona.svg" width="128" alt="Icona di Fontivago: una fontanella di ghisa con una goccia"></p>

<h1 align="center">Fontivago</h1>

<p align="center"><a href="README.md">English</a> · <b>Italiano</b> · <a href="https://fontivago.tomita.it/it/">Sito</a></p>

<p align="center">Le fontanelle più vicine, ovunque tu sia: a piedi, in escursione o in bicicletta.</p>

Fontivago è un'app Android che mostra su una mappa topografica le fontanelle di acqua potabile intorno a dove ci si trova,
dice quanto sono lontane e porta a quella che si tocca, con Google Maps o con un ciclocomputer Garmin. I dati sono quelli
di [OpenStreetMap](https://www.openstreetmap.org), la mappa libera fatta dai suoi utenti: dall'app si può anche migliorarla.

Parla inglese e italiano, secondo la lingua del telefono. Non è ancora sul Play Store per tutti: per ora si
[compila e si installa](#compilare-e-installare) da un PC. Altro sul sito:
[fontivago.tomita.it](https://fontivago.tomita.it/it/).

| Le più vicine | Quando si coprono | La pagina di una fontanella | Segnalare un problema | Aggiungerne una |
|---|---|---|---|---|
| <img src="docs/immagini/it/mappa.png" width="160" alt="La mappa con le fontanelle più vicine e la loro distanza"> | <img src="docs/immagini/it/separate.png" width="160" alt="Gocce che si coprivano, aperte a ventaglio con un tocco e legate da una lineetta al loro posto vero"> | <img src="docs/immagini/it/fontanella.png" width="160" alt="La pagina di una fontanella con i pulsanti per navigare"> | <img src="docs/immagini/it/segnala.png" width="160" alt="L'elenco dei problemi che si possono segnalare"> | <img src="docs/immagini/it/aggiungi.png" width="160" alt="La pagina per aggiungere una fontanella che manca"> |

## Perché si chiama così

Fontivago unisce *fonte* e *girovago*: è l'app per chi va in giro e cerca l'acqua. Nasce da un'esigenza concreta di chi
l'ha scritta: in bicicletta, in escursione o a passeggio, trovare subito la fontanella più vicina, senza pubblicità, senza
ricerche complicate e senza simboli minuscoli da decifrare sulla mappa. Si apre l'app e le fontanelle sono lì. E se una è
guasta, o ne manca una, la si segnala.

## Cosa fa

- **Trova l'acqua.** All'apertura la mappa inquadra, il più da vicino possibile, dove si è e le fontanelle più vicine:
  gocce grandi con la distanza in linea d'aria, arancione la prima e blu le altre. Quante sono si sceglie, da 1 a 6; tutte
  le altre sono gocce piccole. Se due o più si coprono, un tocco le apre a ventaglio e se ne sceglie una. La mappa segue gli
  spostamenti; se la si sposta a mano si ferma, e «La mia posizione» la fa ripartire. Riparte da sola anche se intanto ci
  si è spostati di oltre un chilometro, per esempio riaprendo l'app altrove.
- **Anche senza aprirla.** Il widget sulla schermata del telefono mostra le tre fontanelle più vicine, con distanza e
  direzione, e un tocco avvia Google Maps. Non segue gli spostamenti: dopo qualche minuto torna il pulsante «Portami alla
  più vicina», che cerca di nuovo e parte.
- **Dice cosa aspettarsi.** Toccando una goccia si apre la pagina della fontanella: il posto visto da vicino e ciò che
  OpenStreetMap ne sa, per esempio se è aperta tutto l'anno, se la borraccia ci sta e quando è stata controllata.
- **Ci porta.** «Naviga con Google» apre Google Maps già in navigazione, in bicicletta. «Naviga con Garmin» passa la
  posizione a Garmin Connect, che la invia al ciclocomputer; il dispositivo deve essere acceso e collegato al telefono.
- **Segnala quelle che non vanno.** Con la bandierina si dice che una fontanella è guasta, chiusa, spostata o inesistente.
  L'app prepara una nota pubblica per i volontari di OpenStreetMap, che parte solo premendo «Invia». Quelle segnalate come
  inutilizzabili diventano grigie ed escono dalle più vicine.
- **Aggiunge quelle che mancano.** Con il «+» si porta il segnaposto nel punto giusto, si sceglie il tipo e si preme
  «Aggiungi alla mappa»: la fontanella va sulla mappa pubblica di OpenStreetMap.
- **Funziona anche senza rete.** Le fontanelle di una zona ampia, oltre 100 km per lato, si scaricano una volta e restano
  sul telefono; con la rete si rinnovano ogni 7 giorni. Lo sfondo della mappa, invece, senza rete si vede solo dove lo si è
  già guardato.

## Da sapere prima di usarla

- Serve un telefono con **Android 13** o successivo e processore ARM a 64 bit.
- La prima volta, e quando si arriva in una zona nuova, servono la rete e **qualche minuto** con l'app aperta.
- OpenStreetMap dice dove sono le fontanelle, **non garantisce che funzionino**: d'inverno molte sono chiuse, e di molte si
  sa solo la posizione. Fontivago non può dire se l'acqua è potabile davvero.
- Per segnalare e aggiungere serve un proprio account OpenStreetMap: ciò che si invia è pubblico e porta il proprio nome
  utente.

## Posizione e dati personali

Nessuna pubblicità, nessuna statistica, nessun server proprio. La posizione si usa solo ad app aperta, o dopo un tocco sul
widget. Chi fornisce le fontanelle vede solo in quale riquadro, di circa 55 km per 40, ci si trova; chi fornisce lo sfondo
vede quali zone della mappa si guardano. A OpenStreetMap arriva un punto preciso solo quando si invia una segnalazione o una
fontanella nuova. L'accesso a OpenStreetMap avviene nel browser: l'app non vede mai la password. Il testo completo è
nell'[informativa sulla privacy](https://marcopreti.it/app/fontivago/privacy.html).

## Da dove vengono i dati

- Fontanelle: © [contributori di OpenStreetMap](https://www.openstreetmap.org/copyright), licenza ODbL, lette attraverso i
  server pubblici di [Overpass](https://wiki.openstreetmap.org/wiki/Overpass_API).
- Sfondo: © [OpenTopoMap](https://opentopomap.org) (CC-BY-SA), con dati OpenStreetMap e SRTM.
- Disegno della mappa: [MapLibre Native](https://github.com/maplibre/maplibre-native).

## Compilare e installare

Servono il JDK 17 e l'SDK di Android con la piattaforma 37, indicati da `JAVA_HOME` e `ANDROID_HOME`. Nella cartella
`android/` (su Windows `.\gradlew.bat`):

```
./gradlew test assembleRelease
```

Con il debug USB o wireless acceso sul telefono (`adb` sta in `platform-tools`, nella cartella dell'SDK):

```
adb install -r app/build/outputs/apk/release/app-release.apk
```

Per le prove di sviluppo `assembleDebug` produce «Fontivago prova», un'app separata che non tocca quella in uso. Il tipo
di compilazione `play` è quello che l'autore carica su Google Play: senza il suo file della chiave (`segreti/`, fuori dal
repository) semplicemente non si compila. Il
pacchetto è firmato con la chiave di sviluppo del PC su cui si compila: da un altro PC non si può aggiornare l'app, va prima
disinstallata. Per vedere da quale server sono arrivate le fontanelle, e gli eventuali errori:
`adb logcat -d -s Fontivago`.

Chi pubblica una versione propria deve registrare una sua applicazione su OpenStreetMap (nelle impostazioni del proprio
account, «OAuth 2 applications», con indirizzo di ritorno `fontivago://osm`) e metterne l'ID cliente in `OsmAuth.java`.

### L'app di prova per l'orologio

Un'app sperimentale per orologi tondi con Wear OS 4 o successivo: solo la mappa con le tre fontanelle più vicine, che
l'orologio scarica da sé, e un tocco su una goccia avvia Google Maps sull'orologio, in bicicletta. Non parla con il
telefono. Per compilarla da sola: `./gradlew :wear:assembleDebug`. Sull'orologio si accendono il debug ADB e il debug
wireless nelle opzioni sviluppatore, poi lo si associa con `adb pair` e `adb connect` e si installa
`wear/build/outputs/apk/debug/wear-debug.apk`.

## Traduzioni

I testi dell'app stanno in `android/app/src/main/res/values/strings.xml` (inglese britannico, usato per ogni lingua senza
traduzione) e in `values-it/strings.xml` (italiano). Per aggiungere una lingua si copia `values-it/strings.xml` in
`values-<codice>/strings.xml` (per esempio `values-fr`), si traducono i testi lasciando i segnaposto come `%1$s` e si
manda una pull request. `TranslationsTest` controlla che ogni lingua abbia le stesse chiavi e gli stessi segnaposto
dell'inglese. Un testo che suona naturale vale più di uno tradotto alla lettera.

## Contribuire

Segnalazioni e pull request sono benvenute. Prima di mandare una modifica: `./gradlew test lintDebug`, che devono passare
entrambi. Identificatori e commenti del codice sono in inglese; alcuni nomi dei file salvati sul telefono sono in italiano
apposta, e sono segnati come tali.

## Com'è fatta

Java, due moduli e una sola libreria: MapLibre. `android/app` è l'app del telefono; `android/wear` è l'app di prova per
l'orologio, che al momento della compilazione prende da `app`, senza cambiarli, mappa, gocce, archivio delle fontanelle,
calcoli e testi (l'elenco è in `wear/build.gradle.kts`). La tabella dei file è nel [README inglese](README.md#how-it-is-made).

## Licenza

Il codice è distribuito con [licenza MIT](LICENSE). I dati mostrati dall'app hanno le loro licenze: OpenStreetMap (ODbL) e
OpenTopoMap (CC-BY-SA). Fontivago è un progetto personale, non legato a OpenStreetMap, OpenTopoMap, Google né Garmin.
