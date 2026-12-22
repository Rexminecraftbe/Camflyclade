# CamFly

Paper-Plugin für einen Cam-Modus. Commit-Nachrichten und PR-Texte sind deutsch, die Kommentare in den Config-Dateien
und die Sprachdatei `lang/en.yml` sind englisch. Javadoc und Kommentare im Java-Code sind englisch, die Python-Tools unter
`tools/` deutsch ohne Umlaute (`pruefen`), `tools/TESTUMGEBUNG.md` deutsch mit Umlauten.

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

Die Kommentare sind nach dem zweiundzwanzigsten Aufräumen fertig. **Nicht nach Geschmack kürzen oder umformulieren**,
nur wenn eine Regel unten verletzt ist oder ein Kommentar durch eine Änderung falsch wird.

- **Sprachdateien (`lang/*.yml`)**: Kommentare stehen nur auf oberster Ebene: der Kopf der Datei, der Kopf über
  `messages` und je einer über jeder Namensliste (`damage-names`, `mob-names`, `effect-names`, `biome-names`,
  `structure-names`, `dimension-names`, `portal-names`, `map-names`), dazu am Ende das Beispiel für `item-names`.
  - Unter `messages` und in den Listen ist jeder Kommentar verboten, auch über einer Gruppe oder einem einzelnen Text.
  - So kurz wie in den Config-Dateien (Regel darunter): je Block höchstens drei Zeilen neben den Tabellen, eine Zeile
    je Eintrag einer Tabelle, kein Satz auf zwei Zeilen umbrochen.
  - Der Kopf über `messages` ist ein Block mit drei Tabellen: das Inhaltsverzeichnis nach dem Anfang der Schlüssel
    (`menu-`, `spot-`, `tour-` ...), die Platzhalter, die nicht für sich sprechen oder andere Texte aufnehmen, und die
    Texte eigener Art nach Ende oder Anfang ihres Schlüssels (`-bedrock`, `-date`, `web-map-` ...). Ein neues Präfix,
    ein neuer Platzhalter oder eine neue Endung, die nicht für sich sprechen, bekommt dort eine Zeile.
  - Über einer Namensliste eine Zeile: was sie nennt und für welchen Platzhalter, nach Bedarf eine Zeile Sonderfall.
  - Der Updater schreibt einen fehlenden Text ohne Kommentar, eine fehlende Namensliste mit ihrer Zeile darüber.
  - Dateien von vor dem zweiundzwanzigsten Aufräumen behalten ihre Gruppenköpfe unter `messages` (welche, steht in
    `HEADS_OF_THE_GROUPS` im `BundledFilesTest`).
  - Der `BundledFilesTest` prüft das im Jar, dazu, dass jeder Platzhalter und jeder Text, den ein Kommentar nennt, in
    der Datei vorkommt: Wer einen Text umbenennt, sieht so, welcher Kommentar mit muss.
- **Config-Dateien** - alle, die das Plugin in `plugins/CamFly/config` schreibt: `config.yml`, `menu.yml`,
  `sounds.yml`, `message-settings.yml` und jede, die künftig dazukommt (die Sprachdateien haben ihre Regel oben, die
  `plugin.yml` ist keine Config-Datei): Kommentare sind keine halben internen Code-Anleitungen, sondern kompakt und
  leserlich. Idealaufbau eines Kommentarblocks:
  1. eine Zeile: kurz und klar, was das Feature macht,
  2. nach Bedarf die möglichen Werte - **je Wert, den man in die Datei schreiben kann, eine eigene Zeile**, als
     Tabelle darunter, nie mehrere Werte zusammen in einer Zeile:
     ```
     # Who may see the player in cam mode:
     #   cam   = only players who are themselves in cam mode
     #   true  = everyone
     #   false = nobody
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
- Dateien von vor der Übersetzung behalten ihre deutschen Kommentare, nur was neu dazukommt, ist englisch. Die
  Migrationen führen deshalb weiter zu den deutschen Worten; die Tests vergleichen sie mit der letzten deutschen
  Fassung (`config-before-translation.yml`, `menu-before-translation.yml`).

## Neues an allen Stellen

- Einstellung oder Ton: in die `config.yml` bzw. `sounds.yml` an ihren Platz, ein neuer Abschnitt der `config.yml`
  auch in seine Gruppe im Inhaltsverzeichnis.
- Befehl: die usage von `/cam` und sein Recht in der `plugin.yml`, hat er einen Knopf, auch `menu.yml` und
  `menu.access`/`menu.admin-access`.
- Text: in die `lang/en.yml`, hat er einen Schalter, an derselben Stelle in die `message-settings.yml`.
- Test im Spiel: ein Eintrag in `ABSCHNITTE` in `tools/camfly_testenv.py`, sonst läuft er nie.

## Bauen und testen

- JDK 25: `python3 tools/camfly_testenv.py --steps jdk` legt es nach `~/camfly-testenv/jdk25`.
- Unit-Tests: `JAVA_HOME=~/camfly-testenv/jdk25 mvn -B package`. Fehlgeschlagene Tests stehen rot in der Ausgabe
  (`[ERROR]`), das Jar wird trotzdem gebaut: `BUILD SUCCESS` heißt nicht, dass alle bestanden sind - auf `Tests run:
  ... Failures: 0, Errors: 0` sehen.
- Neue Voreinstellung in der `config.yml`: Die Unit-Tests vergleichen alte Dateien mit den Werten von damals
  (`BuiltIn.oldDefaults`) und brauchen meist nichts (Ausnahmen in `tools/TESTUMGEBUNG.md`). Gehen Tests im Spiel vom alten Wert aus, kommt er in `GRUNDSTELLUNG` in
  `tools/camfly_testenv.py`.
- Prüfungen ohne Server wie in der CI: `python3 tools/camfly_testenv.py --steps jdk,paperapi,crosscheck,apicheck,names`.
- Tests im Spiel: `python3 tools/camfly_testenv.py` fährt die Abschnitte, die die Testauswahl für den Stand vorschlägt
  (`--nur-auswahl` zeigt sie). Neue Tests werden in `tools/TESTUMGEBUNG.md` beschrieben.
