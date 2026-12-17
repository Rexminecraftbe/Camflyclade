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

  Jeder Kommentar steht direkt über dem Text, von dem er spricht: Der Updater schreibt einen fehlenden Text mit dem
  Kommentar darüber. Die langen Namenslisten (`damage-names` ... `structure-names`) sind alphabetisch. Kurze Listen
  folgen dem Abschnitt der `config.yml`, zu dem sie gehören: `dimension-names` wie `cam-area.dimensions`,
  `portal-names` wie `portals`, `map-names` wie `viewpoints.icons`.
- **`message-settings.yml`**: `enabled` zuerst, sonst genau die Reihenfolge der Sprachdatei.
- **`plugin.yml`**: `softdepend` in der Reihenfolge der `config.yml` (Vault, Geyser/Floodgate, Karten).

## Bestehende Server

- Ein Update sortiert keine Datei um. Nur fehlende Einträge kommen dazu, an ihren Platz neben ihren Nachbarn im Jar
  und mit ihrem Kommentar. Eine neue Reihenfolge bekommen nur neue Installationen.
- Würde ein Kommentar in bestehenden Dateien falsch, bekommt er in `ConfigMigrations` neue Worte, aber nur, wo er
  noch wortgleich steht. Ein eigener Kommentar des Besitzers bleibt. Besser sind Kommentare, die in alter und neuer
  Reihenfolge stimmen: „daneben“ statt „dahinter“, „wie bei X“ statt „oben“ oder „unten“.

## Bauen und testen

- JDK 25: `python3 tools/camfly_testenv.py --steps jdk` legt es nach `~/camfly-testenv/jdk25`.
- Unit-Tests: `JAVA_HOME=~/camfly-testenv/jdk25 mvn -B package`.
- Prüfungen ohne Server wie in der CI: `python3 tools/camfly_testenv.py --steps jdk,paperapi,crosscheck,apicheck,names`.
- Tests im Spiel: `python3 tools/camfly_testenv.py` fährt die Abschnitte, die die Testauswahl für den Stand vorschlägt
  (`--nur-auswahl` zeigt sie). Neue Tests werden in `tools/TESTUMGEBUNG.md` beschrieben.
