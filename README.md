# ByMation

Automationen und Kurzbefehle für Android – inspiriert von der Kurzbefehle-App, mit einem
„Liquid Glass“-Design (echte Hintergrund-Unschärfe, Lichtbrechung und Glanzkanten).

Herzstück ist die **automatische Antwort auf Nachrichten**: ByMation erkennt den Inhalt einer
eingehenden SMS oder Messenger-Nachricht und schickt sofort, ohne Rückfrage, die Antwort, die du
vorher festgelegt hast.

<p>
  <img src="docs/screenshots/kurzbefehle-dunkel.jpg" width="200" alt="Kurzbefehle (dunkel)">
  <img src="docs/screenshots/automationen-dunkel.jpg" width="200" alt="Automationen mit Auto-Antworten">
  <img src="docs/screenshots/editor-auto-antwort-dunkel.jpg" width="200" alt="Editor für eine Auto-Antwort">
  <img src="docs/screenshots/galerie-hell.jpg" width="200" alt="Galerie mit Vorlagen (hell)">
</p>
<p>
  <img src="docs/screenshots/kurzbefehle-hell.jpg" width="200" alt="Kurzbefehle (hell)">
  <img src="docs/screenshots/editor-auto-antwort-hell.jpg" width="200" alt="Editor (hell)">
  <img src="docs/screenshots/verlauf-dunkel.jpg" width="200" alt="Verlauf">
  <img src="docs/screenshots/einstellungen-hell.jpg" width="200" alt="Einstellungen">
</p>

## Funktionen

**Vier Bereiche** über eine schwebende Glas-Tableiste:

| Tab | Inhalt |
| --- | --- |
| Kurzbefehle | Kacheln, die du per Tippen ausführst. Lange drücken: bearbeiten, duplizieren, auf den Startbildschirm legen, löschen. |
| Automation | Regeln, die von selbst laufen, jeweils mit eigenem Ein/Aus-Schalter. |
| Galerie | 14 fertige Vorlagen, z. B. „Bin am Fahren“, „Im Meeting“, „Notfall-Codewort“, „Guten Morgen“, „Akku schwach“. |
| Verlauf | Protokoll jeder Ausführung mit allen Schritten, inklusive gesendeter Antworten. |

**Auslöser („Wenn …“)**

- **Nachricht erhalten** – SMS und/oder Messenger-Apps (WhatsApp, WhatsApp Business, Telegram,
  Signal, Google Messages, Samsung Nachrichten, Messenger, Instagram, Threema, Discord, Slack, Teams,
  Viber, Snapchat oder jede andere App).
  - Absender: alle, nur bestimmte oder alle außer bestimmten (Kontaktauswahl oder Name/Nummer)
  - Inhalt: egal, *enthält*, *ist genau*, *beginnt mit* oder regulärer Ausdruck; mehrere Stichwörter
    werden mit „oder“ verknüpft
  - Zeitfenster (auch über Mitternacht), Gruppen-Chats ein/aus, Cooldown pro Chat
  - Im Editor lässt sich mit „Ausprobieren“ live testen, ob ein Beispieltext greifen würde
- **Uhrzeit** – an ausgewählten Wochentagen (exakte Wecker)
- **Ladegerät** – angeschlossen oder getrennt
- **Akkustand** – fällt unter bzw. steigt über einen Wert

**Aktionen („… dann“)** – beliebig viele, in Reihenfolge, verschiebbar:

Auf Nachricht antworten · Als gelesen markieren · SMS senden · Mitteilung anzeigen · Text vorlesen ·
Warten · Vibrieren · Taschenlampe · Lautstärke · Klingelmodus · App öffnen · Link öffnen ·
Webhook (GET/POST) · In Zwischenablage kopieren

In Texten stehen Variablen zur Verfügung: `{name}` (Absender), `{nachricht}`, `{app}`,
`{uhrzeit}`, `{datum}`, `{akku}`.

## So funktionieren die automatischen Antworten

1. **SMS** werden über `SMS_RECEIVED` empfangen. Die Antwort geht per `SmsManager` (auch mehrteilig,
   über dieselbe SIM) direkt an den Absender – ohne dass ByMation Standard-SMS-App sein muss.
2. **Messenger** werden über einen *Benachrichtigungszugriff* gelesen. ByMation wertet die
   `MessagingStyle`-Mitteilung aus (Absender, Text, Gruppe) und antwortet über die
   „Antworten“-Funktion der Mitteilung, genau wie die Direktantwort in der Benachrichtigungsleiste.
   Das funktioniert mit jeder App, deren Mitteilungen eine Antworten-Schaltfläche haben.
3. Passt eine Nachricht auf eine aktive Automation, werden ihre Aktionen sofort ausgeführt – keine
   Rückfrage, kein Öffnen der App.

**Schutzmechanismen**, damit nichts aus dem Ruder läuft:

- Cooldown pro Chat (Standard 5 Minuten): derselbe Kontakt bekommt nicht bei jeder Nachricht erneut
  eine Antwort
- Erkennung eigener Antworten (3 Minuten): keine Endlosschleifen zwischen zwei Auto-Antwortern
- Doppelte Mitteilungen innerhalb von 30 Sekunden werden ignoriert
- Notbremse: höchstens 30 automatische Antworten in 10 Minuten
- Gruppen-Chats sind standardmäßig ausgeschlossen
- Ein globaler Pausen-Schalter hält alle Automationen an; optional erscheint nach jeder Auto-Antwort
  eine Mitteilung

## Dauerhaft im Hintergrund – fast ohne Akku

Einmal eingerichtet, muss man ByMation nie wieder öffnen. Die App startet nach einem Neustart oder
Update von selbst und repariert sich bei Bedarf selbst.

**Warum das kaum Akku braucht:** ByMation fragt nichts ständig ab. Es gibt keinen Timer, keinen
Standort und keine Dauerverbindung. Android weckt die App nur, wenn wirklich etwas passiert:

| Ereignis | Wie ByMation davon erfährt | Kosten im Leerlauf |
| --- | --- | --- |
| SMS | Systemnachricht `SMS_RECEIVED`, startet die App bei Bedarf | keine |
| WhatsApp & Co. | Benachrichtigungszugriff, von Android selbst verbunden | keine; laufende Mitteilungen (Musik, Downloads, Navigation) werden gar nicht erst zugestellt |
| Uhrzeit | Ein einziger Wecker für den nächsten Termin | keine |
| Ladegerät / Akku | Empfänger nur, solange eine solche Automation eingeschaltet ist | praktisch keine |
| Selbstprüfung | Alle ~6 Stunden, von Android mit anderen Aufgaben gebündelt | Millisekunden |

Ist keine Automation eingeschaltet oder ist alles pausiert, läuft im Hintergrund gar nichts.

**Selbstheilung:** Die Selbstprüfung plant Wecker neu und verbindet einen hängenden
Benachrichtigungszugriff neu, zuerst über den offiziellen Weg und nötigenfalls mit Nachdruck. Nach
Neustart, Update oder Zeitumstellung plant ByMation alles automatisch neu.

**Einmal einrichten** (Einstellungen → „Immer aktiv“, die App zeigt offene Schritte an):

1. **Akku nicht einschränken:** nimmt ByMation von der Akku-Optimierung aus, direkt per
   Systemdialog. Ohne diese Ausnahme legt Android die App im Ruhemodus schlafen.
2. **Nicht pausieren, wenn ungenutzt** (Android 11+): Sonst entzieht Android einer App, die
   monatelang nicht geöffnet wurde, die Berechtigungen. Für eine App, die man nie öffnen muss,
   ist das wichtig.
3. **Hersteller-Einstellung:** Auf Xiaomi, Huawei, Honor, Oppo, Realme, OnePlus, Vivo, Samsung
   und Asus öffnet ByMation direkt die passende Seite (Autostart, nie schlafende Apps …).
4. **Extra-Schutz** (optional): Eine stumme, eingeklappte Mitteilung signalisiert Android, dass
   ByMation gebraucht wird. Das ist nur nötig, wenn ein Hersteller die App trotzdem beendet; auf
   solchen Geräten empfiehlt ByMation den Schutz.

<p>
  <img src="docs/screenshots/immer-aktiv-dunkel.jpg" width="220" alt="Einstellungen: Immer aktiv mit offenen Schritten">
  <img src="docs/screenshots/einstellungen-hell.jpg" width="220" alt="Einstellungen: läuft dauerhaft im Hintergrund">
  <img src="docs/screenshots/hinweis-nach-speichern-dunkel.jpg" width="220" alt="Hinweis nach dem ersten Speichern">
</p>

## Berechtigungen

ByMation fragt Berechtigungen erst an, wenn eine Automation sie braucht. In den Einstellungen gibt es
eine Übersicht mit direkten Sprüngen in die Systemeinstellungen.

| Berechtigung | Wofür |
| --- | --- |
| SMS empfangen / senden | SMS-Auslöser und SMS-Antworten |
| Benachrichtigungszugriff | Messenger-Nachrichten lesen und beantworten |
| Kontakte (optional) | Namen statt Nummern, Kontaktauswahl |
| Mitteilungen | Hinweise nach Auto-Antworten und für die Aktion „Mitteilung“ |
| Wecker & Erinnerungen | Pünktliche Uhrzeit-Automationen |
| „Nicht stören“-Zugriff | Aktion „Klingelmodus“ |
| Akku-Optimierung ignorieren (empfohlen) | Dauerbetrieb im Hintergrund, siehe oben |

> **Android 13 und neuer:** Wird die App nicht aus dem Play Store, sondern als APK installiert,
> sperrt Android den Benachrichtigungszugriff (je nach Version auch die SMS-Rechte) zunächst als
> „eingeschränkte Einstellung“.
> Dann: *Einstellungen → Apps → ByMation → ⋮ (oben rechts) → „Eingeschränkte Einstellungen zulassen“*
> und anschließend die Berechtigung erneut erteilen. Die App zeigt diesen Hinweis auch selbst an.

## Bauen

Voraussetzungen: JDK 17 oder neuer, Android SDK mit Plattform `android-37.2` und
Build-Tools `37.0.0` (Android Studio lädt diese automatisch nach).

```bash
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease        # verkleinert (R8), zum Testen mit dem Debug-Schlüssel signiert
./gradlew :app:testDebugUnitTest      # Unit- und Robolectric-Tests
./gradlew :app:recordRoborazziDebug   # Screenshots nach app/build/outputs/roborazzi
```

Installieren auf einem angeschlossenen Gerät: `./gradlew :app:installDebug`.

Für eine Veröffentlichung im Play Store muss die Release-Variante mit einem eigenen Schlüssel
signiert werden (`signingConfig` in `app/build.gradle.kts`).

## Technik

- Kotlin, Jetpack Compose, Material 3; minSdk 26 (Android 8), targetSdk 36
- Liquid Glass mit [Kyant Backdrop](https://github.com/Kyant0/AndroidLiquidGlass):
  Unschärfe ab Android 12, Lichtbrechung (Lens) und chromatische Aberration ab Android 13;
  auf älteren Geräten fällt das Design auf halbtransparente Glasflächen zurück
- Daten als JSON (kotlinx.serialization) im App-Speicher; keine Cloud, kein Konto. Netzwerkzugriff
  nur für die Webhook-Aktion

```
app/src/main/java/com/bymation/
├── data/       Modell, Speicher, Vorlagen
├── engine/     Auslöser-Erkennung, Ausführung, SMS/Benachrichtigungs-Empfang, Wecker, Dienste
└── ui/         Glas-Komponenten, Tableiste, Bildschirme, Editor
```

## Grenzen

- Messenger-Antworten setzen voraus, dass die Mitteilung der App sichtbar ist und eine
  Antworten-Schaltfläche hat. Stummgeschaltete oder bereits geöffnete Chats erzeugen oft keine
  Mitteilung.
- RCS-Chats laufen nicht über `SMS_RECEIVED`; dafür im Auslöser zusätzlich „Google Messages“
  bzw. „Samsung Nachrichten“ auswählen.
- Hersteller mit aggressivem Energiesparen (z. B. Xiaomi, Huawei) können Apps trotz allem
  beenden. Dagegen helfen die Schritte unter „Immer aktiv“. Wer ByMation in der App-Übersicht
  zwangsweise beendet („Beenden erzwingen“), stoppt die App, bis sie wieder geöffnet wird. So
  ist Android gebaut.
- Nach einem Neustart reagiert ByMation erst, wenn das Gerät einmal entsperrt wurde.
- Google Play erlaubt SMS-Berechtigungen nur für bestimmte App-Kategorien. Für eine Veröffentlichung
  dort wäre eine Freigabe nötig. Als direkt installierte APK gibt es diese Einschränkung nicht.
