# CamFly

Paper-Plugin für einen Cam-Modus. Kommentare in den Config-Dateien, Commit-Nachrichten und PR-Texte sind deutsch,
die Sprachdatei `lang/en.yml` ist englisch.

## Reihenfolge in den Config-Dateien und der Sprachdatei

Die Reihenfolge ist nach zwanzig Runden Aufräumen fertig. **Nicht nach Geschmack umsortieren**, nur wenn eine der
Regeln unten verletzt ist, etwa durch einen neuen Eintrag an der falschen Stelle. Jede Runde kostete Migrationen,
Testdateien und Tests, und bestehende Server bekommen eine neue Reihenfolge ohnehin nie.

- **`config.yml`**: Die Abschnitte stehen in der Reihenfolge des Inhaltsverzeichnisses oben in der Datei, in Gruppen nach
  Thema. Innerhalb eines Abschnitts: `enabled` zuerst, ein Modus vor seinen Werten (`max-distance-mode` vor
  `max-distance`), sonst in der Reihenfolge des Gebrauchs: Speichern vor Springen (`viewpoints`), Einladen vor Folgen
  (`follow`), was von den Flügen bleibt zuletzt (`cam-trail`, `cam-log`). Was das Menü hat, steht in der Reihenfolge
  seiner Knöpfe. Listen in einem Kommentar (Befehle, Werte) folgen den Schlüsseln bzw. der usage von `/cam`.
- **`menu.yml`**: Knöpfe in der Reihenfolge ihrer Plätze von links, `start`/`end` zuerst, Wege auf eine andere Seite
  (`admin`, `back`) zuletzt. `menu.access`, `menu.admin-access`, die usage von `/cam` und die Rechte in der `plugin.yml`
  nennen alles in derselben Reihenfolge, `reload` zuletzt.
- **`sounds.yml`**: wie der Cam-Modus abläuft: Start, im Flug (in der Reihenfolge der `config.yml`), die Töne des
  Endes zuletzt, `end-warning` direkt vor `end-forced`.
- **`lang/en.yml`**: Die Texte unter `messages` sind alphabetisch, mit diesen Ausnahmen:
  - der Block der Updater-Meldungen (`config-folder` bis `config-update-write`) in der Reihenfolge, in der sie beim
    Start kommen,
  - `cost-item`/`-level`/`-point` vor `cost-missing` und `cost-paid`.

  Die langen Namenslisten (`damage-names` ... `structure-names`) sind alphabetisch. Kurze Listen folgen dem
  Abschnitt der `config.yml`, zu dem sie gehören: `dimension-names` wie `cam-area.dimensions`, `portal-names` wie
  `portals`, `map-names` wie `viewpoints.icons`.
- **`message-settings.yml`**: `enabled` zuerst, sonst genau die Reihenfolge der Sprachdatei.
- **`plugin.yml`**: `softdepend` in der Reihenfolge der `config.yml` (Vault, Geyser/Floodgate, Karten).

## Kommentare

- **Sprachdateien (`lang/*.yml`)**: Kommentare stehen nur noch ganz oben als Block über einer thematischen
  Hauptgruppe - über einer Liste wie `mob-names` oder über dem ersten Text eines Funktionsblocks unter `messages`
  (z. B. `ban-...`, `menu-admin-ban-...`, `spot-...`, `tour-...`, die Updater-Meldungen ab `config-folder`).
  - Innerhalb einer Gruppe und mitten zwischen einzelnen Texten sind Kommentare verboten, auch über einem einzelnen
    Text, der zu keiner Gruppe gehört.
  - Was ein Platzhalter heißt oder wann ein Text kommt, sagt knapp der Kopf der Gruppe; was für alle Texte gilt
    (Farbcodes, `{player}`, `{time}`, `{area}` ...), der Kopf über `messages`.
  - Der Updater schreibt einen fehlenden Text mit dem Kommentar darüber: Der Kopf kommt mit dem ersten Text seiner
    Gruppe zurück, jeder andere Text ohne Kommentar.
  - Welche Texte einen Kopf haben, steht in `HEADS_OF_THE_GROUPS` im `BundledFilesTest`; eine neue Gruppe mit Kopf
    kommt dort dazu.
- **Config-Dateien** - alle, die das Plugin in `plugins/CamFly/config` schreibt: `config.yml`, `menu.yml`,
  `sounds.yml`, `message-settings.yml` und jede, die künftig dazukommt (die Sprachdateien haben ihre Regel oben, die
  `plugin.yml` ist keine Config-Datei): Kommentare sind keine halben internen Code-Anleitungen, sondern kompakt und
  leserlich. Idealaufbau eines Kommentarblocks:
  1. eine Zeile: kurz und klar, was das Feature macht,
  2. nach Bedarf die möglichen Werte - **je Wert, den man in die Datei schreiben kann, eine eigene Zeile**, als
     Tabelle darunter, nie mehrere Werte zusammen in einer Zeile:
     ```
     # Wer den Spieler im Cam-Modus sehen darf:
     #   cam   = nur Spieler, die selbst im Cam-Modus sind
     #   true  = alle
     #   false = niemand
     ```
  3. nach Bedarf eine Zeile: wichtige Sonderfälle („Warum geht das nicht?“).

  Keine künstliche Quetschung auf 100 Zeichen, aber auch kein unnötiges Ausschweifen: ein Satz wird nicht auf zwei
  Zeilen umbrochen, auch die Zeile eines Werts nicht. Ebenso als Tabelle, eine Zeile je Eintrag: die Befehle eines
  Abschnitts (`/cam spot ...`, `/cam follow ...`, in der Reihenfolge der usage von `/cam`) und Beispiele zum
  Abschreiben (`web-map.link`). Das Inhaltsverzeichnis oben in der `config.yml` bleibt, wie es ist. Der
  `BundledFilesTest` prüft jede `.yml` neben der `config.yml` im Jar: höchstens drei Zeilen je Block neben den
  Tabellen, keine Zeile eines Werts, die in der nächsten weitergeht, und die Wertetabellen von vor dem
  einundzwanzigsten Aufräumen stehen alle noch da - eine neue Datei wird also von selbst geprüft.

## Bestehende Server

- Ein Update sortiert keine Datei um. Nur fehlende Einträge kommen dazu, an ihren Platz neben ihren Nachbarn im Jar
  und mit ihrem Kommentar. Eine neue Reihenfolge bekommen nur neue Installationen.
- Würde ein Kommentar in bestehenden Dateien falsch, bekommt er in `ConfigMigrations` neue Worte, aber nur, wo er
  noch wortgleich steht. Ein eigener Kommentar des Besitzers bleibt. Besser sind Kommentare, die in alter und neuer
  Reihenfolge stimmen: „daneben“ statt „dahinter“, „wie bei X“ statt „oben“ oder „unten“.
- Kürzere Kommentare im Jar ändern bestehende Dateien nicht: Ein Kommentar, der nur ausführlicher ist, ist nicht
  falsch und bleibt. Die Migrationen von Kommentaren in `ConfigMigrations` gelten weiter für bestehende Dateien,
  auch wenn das Jar ihren Text nicht mehr hat.

## Bauen und testen

- JDK 25: `python3 tools/camfly_testenv.py --steps jdk` legt es nach `~/camfly-testenv/jdk25`.
- Unit-Tests: `JAVA_HOME=~/camfly-testenv/jdk25 mvn -B package`.
- Prüfungen ohne Server wie in der CI: `python3 tools/camfly_testenv.py --steps jdk,paperapi,crosscheck,apicheck,names`.
- Tests im Spiel: `python3 tools/camfly_testenv.py` fährt die Abschnitte, die die Testauswahl für den Stand vorschlägt
  (`--nur-auswahl` zeigt sie). Neue Tests werden in `tools/TESTUMGEBUNG.md` beschrieben.
