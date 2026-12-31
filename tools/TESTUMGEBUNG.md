# CamFly-Testumgebung

Ein Aufruf baut alles auf, was zum Testen des Plugins gebraucht wird, und fährt
die Tests auf einem echten Paper-Server:

```bash
python3 tools/camfly_testenv.py
```

Beim ersten Mal dauert es ein paar Minuten, weil JDK, paper-api, der Server und
mineflayer geholt werden. Alles davon landet unter `~/camfly-testenv` und wird
danach wiederverwendet.

Gefahren werden nicht alle Abschnitte der Tests, sondern die, die die
Änderungen gegenüber `master` betreffen, siehe
[Welche Abschnitte laufen](#welche-abschnitte-laufen). Alle wie früher mit
`--alle`: Hintereinander auf einem Server brauchen sie rund zwei Stunden, auf
sieben Servern nebeneinander - so viele trägt ein Rechner mit 15 GiB - knapp
zwanzig Minuten, siehe
[Mehrere Server nebeneinander](#mehrere-server-nebeneinander).

Was sich ohne Server prüfen lässt, prüfen dagegen die
[schnellen Tests](#schnelle-tests-ohne-server) in wenigen Sekunden, bei jedem
Bauen und auf GitHub bei jedem Pull Request.

## Schnelle Tests ohne Server

Unter `src/test/java` liegen JUnit-Tests für die Teile des Plugins, die nur
rechnen und keinen Server brauchen. `mvn package` fährt sie bei jedem Bauen mit,
also auch der Schritt `build`; allein:

```bash
mvn -B test                                # alle, gut eine Viertelminute
mvn -B test -Dtest=ConfigUpdaterTest       # nur eine Klasse
```

Schlägt einer fehl, steht er rot in der Ausgabe (`[ERROR]`, `There are test
failures`), und das Jar wird trotzdem gebaut: Am Ende steht `BUILD SUCCESS`,
auch wenn nicht alles bestanden ist. Dafür sorgt `maven.test.failure.ignore` in
der `pom.xml`. Wer abbrechen will, sobald einer fehlschlägt, baut mit
`mvn package -Dmaven.test.failure.ignore=false`. Auf GitHub wird der Lauf nach
dem Hochladen des Jars rot, der Schritt `build` meldet *Schnelle Tests (JUnit)*
als durchgefallen und macht mit dem Jar weiter. Übersetzen müssen sich die
Tests aber lassen, sonst gibt es kein Jar.

Eine **neue Voreinstellung** in der `config.yml` braucht in den schnellen Tests
meist nichts: Eine Datei von früher behält ihre Werte, und `BuiltIn.oldDefaults`
nimmt sie aus `config-before-twenty-first-tidy-up.yml` und den beiden daneben.
Ausnahmen sind `afk.seconds`, `cooldown.seconds` und `start-delay.seconds`: Wo sie
fehlen, schreibt der Updater eine 0, wie sie vor dem Schlüssel galt, und die Tests
rechnen damit.

| Test                 | Was er prüft |
|----------------------|--------------|
| `ConfigUpdaterTest`  | Was der Config-Updater in eine Datei schreibt und wohin, was er stehen lässt, Umbenennungen, Versionen, Zeilenenden - und was er herausnimmt, in einen anderen Abschnitt verschiebt oder mit neuem Wert schreibt, samt Leerzeilen und Kommentar. Dazu Zeilen eines Kommentars, die ihre Plätze tauschen: nur einmal, und nur, wo sie noch wortgleich untereinander stehen. Schlüssel unter einem umbenannten Abschnitt ziehen mit um, und eine Liste, aus der der Besitzer alles herausgenommen oder auskommentiert hat, gilt als leer statt als die voreingestellte, ohne dass sich die Datei ändert. |
| `BundledFilesTest`   | Die mitgelieferten `config.yml`, `menu.yml`, `sounds.yml`, `message-settings.yml` und `lang/en.yml`: Der Updater versteht sie, und **jeder** Schlüssel der `config.yml` mit `menu.yml` und `sounds.yml` (aus `message-settings.yml` und `en.yml` eine Auswahl) kommt mit seinem Kommentar zurück, wenn er fehlt, ohne dass sich ein Wert ändert. Jede Voreinstellung ist ein Wert, den die Tabelle in ihrem Kommentar nennt, ein Schalter ohne Tabelle `true` oder `false` - ein Tippfehler wie `ture` fällt mit dem Namen der Einstellung auf. Jede verbotene Struktur und jedes verbotene Biom hat einen Namen in der `en.yml`, und jede Struktur steht nur in einer der beiden Listen. Die alten Dateien unten liegen wie früher in einem Stück vor und werden gegen die drei Dateien zusammen ergänzt, wie das Plugin es tut. Dazu eine Datei aus der Zeit von `/cam tour` - auch die echte von damals mit eigenen Werten (`config-before-follow.yml`) - und die `config.yml` von vor dem Aufräumen (`src/test/resources/config-before-tidy-up.yml`): mit ihren Standardwerten hat sie danach genau die Schlüssel der neuen und noch die Werte von damals (`BuiltIn.oldDefaults`), und eigene Werte bleiben - unter neuem Namen, im Abschnitt `cooldown`, als Wort statt Zahl. Ebenso die `config.yml` von vor dem zweiten Aufräumen (`config-before-fewer-switches.yml`): `max-distance-enabled: false` wird `max-distance-mode: false`, ein abgeschalteter Ton `volume: 0`, eine eigene Farbe eines Namens bleibt, die voreingestellte geht, die vier `follow.mirror-...` der Items werden `mirror-item-details` (an nur, wenn alle vier an waren), und was fest eingebaut ist, geht. Und die `config.yml` von vor dem dritten Aufräumen (`config-before-third-tidy-up.yml`): `allow-invisibility-potion` heißt `invisible` (auch aus der Form mit Unterstrichen), `cam-list.stop` und `viewpoints.options.delete` gehen, und `border-mode: false` oder `border-radius: 0` werden `push-back` mit `max-distance-mode: false` und `cam-area.level: start` - ein Signal oder ein `level`, das im Flug ohnehin nicht hält, bleibt, und fehlt der Abschnitt `cam-area`, kommt er ganz, mit `level: start`. Und die `config.yml` von vor dem fünften Aufräumen (`config-before-fifth-tidy-up.yml`): `fireguard.enabled` heißt `hide-burning` (aus nimmt auch `hide-fire` mit), `player-settings.flight-speed` wird `flight-speed.remember`, `mirror-main-hand` und `mirror-off-hand` werden `mirror-hands` (an nur, wenn beide an waren), `action-bar.on-duration` kommt in Sekunden als `on-seconds` (50 Ticks sind 2.5), `afk-end.warning-percent` als `warning-seconds` vor dem Ende (80 % von 300 sind 60), `resume-command.time`, `weather` und `night-vision` werden `resume-command.look` und `follow.guide-time`, `-weather` und `-night-vision` werden `follow.guide-look` (an nur, wenn alle drei an waren), und `viewpoints.options.rename`, `icon`, `share` und `body.move-threshold` gehen. Und die `config.yml` von vor dem sechsten Aufräumen (`config-before-sixth-tidy-up.yml`, `config-version: 1`): `action-bar.enabled: false` wird `display: false`, ein `display: false` von vorher `start-only` (in einer Datei mit `config-version: 2` bleibt es `false`), `cooldown.enabled` und `start-delay.enabled` aus werden `seconds: 0` (an bleiben die Sekunden, `start-delay` ohne Zahl 3), fehlt einer älteren Datei der Schalter, war er aus, `start-cost.enabled: false` wird `xp: 0`, `money: 0.0` und `items: {}`, `follow.mirror-swing: false` wird `mirror-hands: false`, `mirror-frost: false` `mirror-effects: false`, ein eigenes `storage` eines Abschnitts geht (sagte eins `file`, steht ganz oben `file`; sagten alle ohne eins ganz oben `memory`, steht dort `memory`), und `stop-command.enabled` und die `bossbar-notches` gehen - `name.shadow`, `name.scale` und `border-block-water`, `-lava` und `-powder-snow` bleiben, wie sie stehen. Dazu verliert die `en.yml` den Text `stop-off`. Und die `config.yml` von vor dem siebten Aufräumen (`config-before-seventh-tidy-up.yml`, `config-version: 2`): `afk-end.enabled` und `statistics.skip-afk-time` aus werden `seconds: 0` und `afk-seconds: 0` (an bleiben die Sekunden, ohne Zahl 300 und 60, 0 wird 10), fehlt einer älteren Datei der Schalter, war er aus, `follow.mirror-head: false` wird `mirror-effects: false`, `viewpoints.options.move` wird `viewpoints.move`, `custom-damage-hearts: 0` und `custom-armor-damage: 0` unter `custom` werden `damage-mode: false` und `damage-armor-mode: false` (in einer Datei mit `config-version: 3` meldet der Reader die 0 und hebt sie an), und `camera-mode.warning-cooldown`, `follow.invite-all` und `cam-ban.enabled` gehen - `viewpoints.views-cooldown-minutes` bleibt, wie es steht. Dazu verliert die `en.yml` die Texte `ban-off` und `tour-invite-all-off`. Und die `config.yml` von vor dem achten Aufräumen (`config-before-eighth-tidy-up.yml`): `cam-list.teleport` geht (an oder aus - die Knöpfe hängen nur noch am Recht), `menu.access: false` wird `command`, und `back-command`, `resume-command`, `viewpoints`, `follow`, `photo-mode`, `cam-time` und `cam-weather` bekommen `enabled: false`, `night-vision` `player-choice: false`, und `admin-access` wird `command`, wenn es `menu` oder `false` war (`both` bleibt); sonst wird `menu.admin-access: false` `menu`, `cam-list.access: false` und `statistics.view-others: false` werden `admin` - Werte von heute bleiben, wie sie stehen. Dazu sagen `nightvision-set-memory`, `time-set-memory` und `weather-set-memory` „until the server restarts“, wo sie noch standen, wie das Plugin sie mitbrachte - ein eigener Text bleibt. Und die `config.yml` von vor dem neunten Aufräumen (`config-before-ninth-tidy-up.yml`): `afk-end.seconds` und `statistics.afk-seconds` werden eins, `afk.seconds` - mit `afk-end.seconds` über 0 dessen Sekunden und `afk.end: true`, sonst die der Statistik und `end: false` -, `afk-end.warning-seconds` wird `afk.warning-seconds` (bei einer Datei von vor dem fünften Aufräumen aus dem Prozent), die alten Schalter gehen, und eine Datei, die den Abschnitt `afk` schon hat, verliert nur die alten Schlüssel. Und die `config.yml` von vor dem zehnten Aufräumen (`config-before-tenth-tidy-up.yml`): `photo-mode.hide-players`, `hide-bodies`, `hide-mobs` und `hide-items` gehen (was der Foto-Modus ausblendet, wählt jeder Spieler selbst), ebenso `hide-ores.where` und `hide-ores.biomes` - auch mit `where: biomes`, die Höhlen halten die der Höhlen-Biome -, `follow.max-guests`, `guide-view`, `guide-name` und `guide-look` heißen `max-followers`, `leader-view`, `leader-name` und `leader-look` und nehmen ihre Werte mit (einer Datei von vor dem sechsten Aufräumen fehlt `guide-look`, dort kommt gleich `leader-look`), und `camera-head.texture` kommt dazu. Dazu sagen `photo-started` und `menu-photo-lore` nicht mehr, dass alles ausgeblendet wird, wo sie noch standen, wie das Plugin sie mitbrachte - ein eigener Text bleibt. Und die `config.yml` von vor der Farbe des Umrisses (`config-before-outline-color.yml`): `outline-color` kommt dazu (seit dem elften Aufräumen mit dem ganzen Abschnitt `appearance`), die Farben der Bossbars (`time-limit`, `battery`, `cooldown`) stehen danach klein, und `bedrock.glow-particle: end_rod` wird `outline`, samt Kommentar - Zeile für Zeile die alte Datei mit dem Neuen an seinem Platz. Eine eigene Farbe bleibt (`Red` wird `red`), ein Wert, der keine Farbe ist, bleibt stehen, wie er ist, für den Hinweis beim Lesen; ein anderes `glow-particle` und `false` bleiben, und in einer Datei mit `config-version: 4` auch `end_rod`, das dort nur vom Besitzer sein kann. Ältere Dateien bekommen dasselbe. Und die `config.yml` von vor dem elften Aufräumen (`config-before-eleventh-tidy-up.yml`): Was andere vom Spieler im Cam-Modus sehen (`player-visibility`, `invisible`, `glowing-outline`, `outline-color`, `name-visible`, `name-mode` und die Schalter unter `name`), zieht aus `camera-mode` in den Abschnitt `appearance`, gleich hinter `action-bar`, und `start-with-effects` nach `cam-safety`, jeweils mit eigenem Wert, ein eigenes `color` des Namens mit (das voreingestellte geht wie im zweiten Aufräumen); die Zeilen des Inhaltsverzeichnisses und die Kommentare, die die alten Stellen nannten, sagen es neu, wo sie noch wortgleich stehen - eine eigene Zeile bleibt -, die Abschnitte bleiben, wo die Datei sie hat, und ein alter Schlüssel neben einem schon umgezogenen geht nur. Ältere Dateien ziehen genauso um, mit den Namen von vor dem ersten und dritten Aufräumen gleich an die neue Stelle. Dazu nennt der Kommentar zu `player.name-format` in der `en.yml` die neuen Stellen (und der zu `config-update-failed` zählt vier Gründe statt drei, wo er noch wortgleich steht), und eine Datei, die der Updater nicht ändern konnte, hat an den alten keine unbekannten Schlüssel. Und die `config.yml` von vor dem zwölften, dreizehnten und vierzehnten Aufräumen (`config-before-twelfth-tidy-up.yml`, `-thirteenth-`, `-fourteenth-`): Kein Schlüssel ändert Namen oder Wert, und die Datei wird nicht umsortiert - nur die Zeilen des Inhaltsverzeichnisses nennen die neuen Stellen, wo sie noch wortgleich stehen (eine eigene Zeile bleibt), und die Gruppen der Spieler und der Admins tauschen die Plätze, wo beide noch wortgleich untereinander stehen. In der mitgelieferten Datei steht, was zusammengehört, nebeneinander (z. B. `teleports` hinter `portals`, `back-command` und `resume-command` hinter `viewpoints`). Und die `config.yml` von vor dem fünfzehnten Aufräumen (`config-before-fifteenth-tidy-up.yml`): Nur `camera-mode.mobs-look-at-player` zieht mit seinem Wert ans Ende von `appearance` - auch in jeder älteren Datei -, steht es dort schon, geht das alte nur, und eine Datei, die der Updater nicht ändern konnte, wird an der alten Stelle gelesen und hat dort keinen unbekannten Schlüssel; die Zeilen des Inhaltsverzeichnisses und der Kommentar von `appearance` sagen es neu, wo sie noch wortgleich stehen, und die Datei wird sonst nicht umsortiert. In der mitgelieferten Datei steht `fireguard` hinter `photo-mode`, `afk` zwischen `cam-list` und `statistics`, in `flight-speed` `min` und `max` vor `start` und in `follow` das Einladen vor dem Folgen. Und die `config.yml` von vor dem sechzehnten Aufräumen (`config-before-sixteenth-tidy-up.yml`, dazu die Zeile von `menu.admin-access` von damals): Kein Schlüssel ändert Namen, Platz oder Wert, und die Datei wird nicht umsortiert - nur die Zeilen des Inhaltsverzeichnisses und die von `menu.admin-access` nennen die neue Reihenfolge, wo sie noch wortgleich stehen (eine eigene Zeile bleibt), und die Befehle der Admins über `cam-list` tauschen die Plätze, wo alle vier noch wortgleich untereinander stehen (hat der Besitzer eine geändert, bleiben alle vier). In der mitgelieferten Datei steht, was das Menü hat, in der Reihenfolge seiner Knöpfe: `photo-mode`, `cam-time`, `cam-weather`, `night-vision`, und `back-command` und `resume-command` vor `viewpoints`; unter den Befehlen der Admins steht `/cam list` zuerst, wie auf ihrer Seite im Menü. Und seit dem siebzehnten Aufräumen stehen auf der ersten Seite des Menüs `back`, `resume`, `spots` und `follow` von links in der Reihenfolge ihrer Zeilen in der `menu.yml` (Plätze 9 bis 12, vorher 11, 12, 10 und 9), jeder Platz der `menu.yml` wie im Code, und in der `sounds.yml` steht `end-warning` direkt vor `end-forced`, dem Ende, vor dem es warnt. Eine Datei behält ihre Plätze - die älteren Dateien oben sagen danach dasselbe wie die neue, nur mit den Plätzen von damals; fehlt ihr der Platz eines der vier, während ein anderer noch auf seinem alten steht, kommt er auf seinen alten zurück (auch als ganzer Knopf und neben `tour` von früher), neben den neuen Plätzen auf seinen neuen. Und seit dem achtzehnten Aufräumen steht in der `lang/en.yml` jeder Kommentar direkt über dem Text, von dem er spricht - die von `menu-gone`, `menu-spots-restricted`, `trail-ago` und `unbanned-everybody-now` standen über einem dazwischen einsortierten Text -, so dass ein fehlender Text wie `tour-view-free` ohne fremden Kommentar zurückkommt (vorher brachte er den von `/cam trail` ein zweites Mal mit); eine Datei wird dafür nicht umsortiert. Dazu nennt der Kommentar über `signal-quality-excellent` die Stufen selbst statt des alten `signal.levels`, und `stats-usage` nennt wie die usage von `/cam`, `menu.admin-access` und der Kommentar von `statistics` `stats player` vor `stats reset` - beides nur, wo es noch wortgleich steht, ein eigener Text oder Kommentar bleibt. Und seit dem neunzehnten Aufräumen stehen in der mitgelieferten `config.yml` in `cam-trail` die Zeiten von `dynamic` vor der von `fixed` und `flights` mit `keep-days` zuletzt, wie in `cam-log`, in `viewpoints` das Speichern (`max-per-player`, `set-in-cam-only`, `move`) vor dem Springen (`start-distance`) und in `battery` das Laden in einem Stück; in der `sounds.yml` kommen die vier Töne des Endes zuletzt, nach denen im Flug; und in der `lang/en.yml` steht jedes Stück des langen Kommentars über `menu-admin` - wie die Teile der Kommentare von `/cam spot` über das Gästebuch und von `/cam time` über das Wetter - direkt über dem Text, von dem es spricht. Die Dateien von davor (`config-before-nineteenth-tidy-up.yml`, `sounds-before-nineteenth-tidy-up.yml`, `lang-before-nineteenth-tidy-up.yml`) bleiben beim Update, wie sie sind, und sagen dasselbe wie die neuen; fehlen der `en.yml` die Texte mit eigenem Kommentar, kommen sie genau so zurück, wie das Jar sie hat. Und seit dem zwanzigsten Aufräumen stehen in der `lang/en.yml` die Texte des Updaters in der Reihenfolge, in der sie beim Start kommen - `config-folder` zuerst, dann was in eine eigene Datei zieht, dann je Datei `config-renamed`, `config-removed`, `config-value-renamed` und `config-updated`, zuletzt `config-update-failed` mit seinen vier Gründen -, und `dimension-names` und `portal-names` wie `cam-area.dimensions` und `portals` (so wie `map-names` wie `viewpoints.icons`); fehlen der `en.yml` die Texte des Updaters, kommen sie genau so zurück, wie das Jar sie hat, und eine Datei mit der alten Reihenfolge bleibt, wie sie ist (`lang-before-nineteenth-tidy-up.yml`). In der `config.yml` steht `/cam spot list` zuletzt unter den Befehlen von `viewpoints`, wie in der usage von `/cam` und in `spot-usage`, und der Kopf von `bedrock` nennt, was Bedrock nicht kann, in der Reihenfolge der Schlüssel dafür. Dazu stehen die langen Namenslisten der `en.yml`, `damage-names` bis `structure-names`, alphabetisch, so wie sich die Schlüssel vergleichen (`ender_dragon` vor `enderman`): Was eine neue Version bringt - seit 26.3 die verlassenen Lager, seit 26.4 der Frostbite und sein Frieren -, steht an seinem Platz, nicht am Ende. Und seit dem einundzwanzigsten Aufräumen stehen in der `lang/en.yml` Kommentare nur noch als kurzer Kopf über dem ersten Text einer Gruppe (z. B. `ban-changed`, `menu-admin-ban`, `config-folder`) und über den Namenslisten, keiner zwischen den Texten und keiner in einer Liste; fehlt der `en.yml` der erste Text einer Gruppe, kommt er mit seinem Kopf zurück, fehlt ein Text mitten in der Gruppe, kommt er ohne Kommentar zurück, und der Kopf bleibt über dem ersten. In jeder Config-Datei - `config.yml`, `menu.yml`, `sounds.yml`, `message-settings.yml` und jeder `.yml`, die neben der `config.yml` dazukommt, nur die `plugin.yml` nicht - sagt jeder Kommentar in höchstens drei Zeilen, was die Einstellung tut und was daran besonders ist; daneben stehen nur Tabellen: die Werte, je Wert eine eigene Zeile, die nicht in der nächsten weitergeht (jede Wertezeile von vorher steht wieder da), die Befehle, das Inhaltsverzeichnis und die Beispiele von `web-map.link`. Die Dateien von davor (`config-before-twenty-first-tidy-up.yml`, `menu-`, `sounds-`, `message-settings-` und `lang-before-twenty-first-tidy-up.yml`) bleiben beim Update, wie sie sind, mit allen ihren Kommentaren - ein ausführlicherer Kommentar ist nicht falsch -, und die Migrationen alter Kommentare (`player.name-format`, `config-update-failed`, die Stufen des Signals, die Zeilen der `config.yml`, `config-notes` und `config-updated` in der `message-settings.yml`) führen weiter zu den Worten, die eine Datei von damals hat. Und seit dem zweiundzwanzigsten Aufräumen stehen in der `lang/en.yml` Kommentare nur noch ganz oben: der Kopf der Datei, über `messages` ein Block mit dem Inhaltsverzeichnis nach dem Anfang der Schlüssel, den Platzhaltern, die nicht für sich sprechen, und den Texten eigener Art (`-bedrock`, `-date`, `web-map-` ...), und über jeder Namensliste eine Zeile - keiner unter `messages`, keiner in einer Liste, je Block höchstens drei Zeilen neben den Tabellen; jeder Platzhalter und jeder Text, den ein Kommentar nennt, kommt in der Datei vor. Fehlt der `en.yml` ein Text, kommt er ohne Kommentar zurück, fehlt ihr eine Namensliste, kommt sie mit ihrer Zeile darüber. Die Datei von davor (`lang-before-twenty-second-tidy-up.yml`) bleibt beim Update, wie sie ist, mit ihren Gruppenköpfen; fehlt ihr ein Text mitten in einer Gruppe, kommt er unter den Kopf zurück, fehlt ihr der erste Text einer Gruppe samt Kopf, kommt nur der Text zurück. Und seit der Übersetzung sind die Kommentare der Config-Dateien englisch: Eine Datei mit den deutschen (`config-before-translation.yml`, `menu-before-translation.yml`) bleibt beim Update, wie sie ist, die Migrationen alter Kommentare führen weiter zu den deutschen Worten, und die Werte der Tabellen stehen über jedem Schlüssel noch je in einer eigenen Zeile. |
| `ConfigPartsTest`    | Die Konfiguration in mehreren Dateien (`ConfigParts`): Die `config.yml` von vor der Aufteilung (`config-before-parts.yml`) wird Zeichen für Zeichen in `config.yml`, `menu.yml` und `sounds.yml` zerlegt - jeder Abschnitt mit allen Kommentaren unter dem Kopf, den die Datei im Plugin hat, oben das Inhaltsverzeichnis, `config-version: 4`, und die Kommentare, die noch sagten, wo etwas stand, sagen es neu, wo sie noch wortgleich standen (was das elfte Aufräumen verschiebt, steht an seiner neuen Stelle); ein zweites Mal ändert nichts, und ein herausgenommenes Inhaltsverzeichnis kommt nicht wieder. Eine fehlende Datei kommt wie im Plugin zurück, ein fehlender Schlüssel in seine Datei, mit eigenen Kommentaren daneben. Ein Abschnitt, der nach einer halb abgebrochenen Aufteilung gleich in zwei Dateien steht, verschwindet aus der falschen - auch zwei solche Abschnitte direkt hintereinander, am Ende der Datei wie mittendrin, ohne etwas vom Abschnitt dahinter mitzunehmen; mit verschiedenen Werten bleibt alles, wie es ist, und gelesen wird die eigene Datei. Ein Abschnitt in der Datei eines anderen zieht in seine. Eine Datei, der der Updater nicht folgen kann, wird nicht zerlegt und weiter gelesen, wie sie ist; Zeilenenden und Byte-Order-Mark jeder Datei bleiben. Dazu die Schalter der Meldungen: Aus der `en.yml` von vorher (`lang-before-parts.yml`) wird die `message-settings.yml` des Plugins, jeder Schalter an der Stelle, an der er dort stand (ein Update sortiert nicht um), und die zwei Kommentare, die englisch mitkamen (`config-notes`, `config-updated`), auf Deutsch - wie in jeder bestehenden Datei, wo sie noch wortgleich stehen, ein eigener bleibt. Der von `config-updated` sagt seit dem zwanzigsten Aufräumen „die Texte daneben“ statt „dahinter“ - die Texte des Updaters stehen in der Sprachdatei jetzt um ihn herum -, auch in einer bestehenden Datei, wo er noch wortgleich steht. Eigene Schalter bleiben und fehlende kommen dazu, die `en.yml` verliert sie samt Kommentar und sonst nichts, eine Übersetzung ebenso. Und das Inhaltsverzeichnis nennt jeden Abschnitt der `config.yml` und jede Datei daneben. |
| `ConfigFileTest`     | `ConfigFile` auf einem eigenen Datenordner, mit dem Konstruktor, den Bukkit für Tests hat: Ein Server mit der `config.yml` und `en.yml` von vorher, direkt im Ordner des Plugins, hat sie beim ersten Start im Ordner `config` - bevor dort etwas aus dem Plugin landet - und bekommt `menu.yml`, `sounds.yml` und `message-settings.yml`, die alten Dateien als `.bak` im Ordner `backups`, liest alles wie vorher und sagt jeden Umzug einmal; der nächste Start ändert und sagt nichts. Ein neuer Server bekommt jede Datei aus dem Plugin im Ordner `config`, ohne Meldung; eine Datei, die neben dem Ordner liegen blieb, während er sie schon hat, bleibt, wird gemeldet und nicht gelesen. Die Schalter kommen aus der Sprache, die gilt, und gehen aus jeder Sprachdatei; wo sie nicht herausgehen, gelten sie, wo sie stehen. Eine kaputte `menu.yml` lässt beim Reload alles, wie es war - auch eine mit einem Wert wie `!command`, den YAML für einen unbekannten Typ hält -, und eine gelöschte kommt mit dem nächsten wieder, auch die `config.yml` und die `en.yml`, mit Meldung. Die `.bak` älterer Versionen neben ihren Dateien ziehen einmal nach `backups`; liegt dort schon eine, bleiben beide. |
| `ConfigReaderTest`   | Wie Werte gelesen, begrenzt und ersetzt werden, welche Hinweise dabei entstehen, und dass jeder Hinweis seinen Text in der `en.yml` hat. Ein Wert oder eine Liste, wo ein Abschnitt hingehört (`afk: 300`), ist auch ein Hinweis, mit den ersten Einstellungen des Abschnitts als Beispiel. Ein Hinweis auf einen unbekannten Wert nennt die erlaubten klein, wie die Datei sie schreibt; eine Farbe (`getChatColor`) ist eine der 16 Farben des Chats, Groß- und Kleinschreibung und Leerzeichen egal, `bold` und Ähnliches keine. Alte Werte einer Auswahl (Zahlen, `false`) zählen ohne Hinweis als ihr neuer Name, ein eigenes `storage` eines Abschnitts einer älteren Datei hält auf der Platte, was es dort hielt, eine Datei ohne `config-version` zählt als Version 0, und ein Schalter `enabled`, der im sechsten Aufräumen ging, war in einer Datei von davor ohne ihn aus - ebenso `afk-end.enabled` in einer Datei von vor dem siebten. `getIntOrOff` lässt 0 stehen und hebt alles andere auf das Mindeste, und eine 0, die bis zum siebten Aufräumen „nichts“ hieß, zählt nur in einer Datei von davor als solche. Ein `false` von vor dem achten Aufräumen zählt ohne Hinweis: bei `cam-list.access` als `admin`, bei `menu.access` schaltet es jeden Teil aus, den das Menü anbot. |
| `YamlOutlineTest`    | Welche Zeilen zu welchem Schlüssel gehören und bei welchen Dateien der Updater lieber nichts anfasst. |
| `MessagesTest`       | Die Farbcodes der Texte (`Messages.colored`): `&a` und `&l` wie im Spiel, `&#ff8800` als freie Farbe, auch groß geschrieben und mehrmals in einem Text, und weiter die lange Form `&x&f&f&8&8&0&0`. Was keine Farbe ist, bleibt stehen, wie es ist - auch ein Zeichen, das HTML mit seiner Nummer schreibt (`&#128512;`), für die Texte der Web-Karte. |
| `MessageKeysTest`    | Jeder Text, den der Code mit festem Schlüssel aus `Messages` holt, steht in der `en.yml`, jeder Schalter in der `message-settings.yml` - ein Tippfehler im Schlüssel fiele sonst nie auf, die Meldung bliebe nur leer. |
| `SignalPathTest`     | Die Stärke des Funksignals und welche Blöcke zwischen Körper und Kamera es durchquert, in einer Testwelt. |
| `CamAreaRulesTest`   | Die Boxen der verbotenen Strukturen: Der letzte Block eines Bauteils gehört dazu, und zwischen zwei Bauteilen nebeneinander bleibt keine Lücke. Die Listen, die gelten, wo der Datei ein Eintrag fehlt, sind die der `config.yml` im Jar. |
| `CallsTest`          | Wie die Anbindung an BlueMap, Dynmap und squaremap Methoden per Name findet und aufruft. |
| `BlueMapLinkTest`    | Wie ein Spieler im Cam-Modus auf BlueMap aussieht: der Kopf 32 Pixel wie bei BlueMaps eigenen Spielern, der Name darüber in einer Zeile, ohne Kopf der von Steve; der Rahmen in der Farbe des Umrisses liegt direkt am Gesicht, auf dem durchsichtigen Rand, den BlueMap um das Gesicht lässt; Text und Adresse sind für HTML geschrieben. |
| `PlayerFacesTest`    | Das Gesicht eines Spielers für Dynmap und squaremap (`PlayerFaces`): 32 Pixel aus dem Gesicht des Skins, die zweite Schicht darüber mit scharfen Pixeln, ein alter Skin mit voller zweiter Schicht zeigt das Gesicht, ein Skin in hoher Auflösung dasselbe; ein Bild, das kein Skin ist oder zu groß, wird abgewiesen, bevor es Speicher braucht. Geladen wird nur von textures.minecraft.net, über https. |
| `HiddenPlayersTest`  | Die Spieler, die CamFly für den Cam-Modus von BlueMap genommen hat (`playerdata/web-map-hidden.txt`): Sie kommen nach einem Neustart aus der Datei zurück, die Datei geht mit dem letzten, eine Zeile ohne UUID versteckt niemanden, und ein Fehler beim Schreiben wird einmal gemeldet. |
| `BatteryChargeTest`  | Die Rechnung des Akkus (`BatteryCharge`): Entladen im Flug, Laden bis zur Kapazität, eine Uhr, die zurückspringt, die Wartezeit bis `min-start`, der Füllstand der Bossbar, kein Start mit leerem Akku. |
| `CamTimeLimitTest`   | Wie die Texte eine Dauer schreiben (`formatDuration`, `formatSeconds`), wie lange ein Cooldown noch läuft - auch nach einem neuen `cooldown.seconds` -, und seine Bossbar. |
| `BrokenBanFilesTest` | Ein Grund wie `!Griefing`, von Hand in `bans.yml`, `spot-bans.yml` oder `tour-bans.yml` geschrieben, ist für YAML ein unbekannter Typ: Das Plugin startet trotzdem und legt die Datei als `.broken` beiseite. |
| `BanTimeTest`        | Die Zeiten von `/cam ban` (`BanTime`): was als Zeit gilt und was schon zum Grund gehört, die Einheiten, die Obergrenze von hundert Jahren, und welcher Text sagt, wie sich ein Bann geändert hat. Dazu wann ein `BanList.Ban` noch gilt. |
| `SpotTest`           | Erlaubte Namen eines Spots (auch Emoji), wonach er gefunden wird, Punkt, Prozent und Gleichheitszeichen im Pfad der YAML-Datei, und dass ein Spot samt Zeit, Wetter, Nachtsicht und Icon aus der Datei so zurückkommt, wie er hineinging - auch mit Namen wie `1e3`, `true` oder `null`. Ein Name, den der Client in einem Befehl abwiese, verliert diese Zeichen, und passt ein Befehl nicht in den Chat, bekommt er keinen Knopf. Beginnt er mit einem Wort des Befehls, führt `Besitzer:Name` hin. |
| `ShareTest`          | Für wen ein geteilter Spot gilt: öffentlich, angeboten, angenommen, nie für den Besitzer; Likes bleiben, solange er privat ist. |
| `SharedSpotsTest`    | Ein geteilter Spot, den sein Besitzer zurücknimmt, während im Menü eines anderen noch sein Knopf steht: Er gilt nicht mehr, und ein Klick darauf scheitert nicht und lässt die anderen Spots des Besitzers stehen. Heißt der Besitzer inzwischen anders, gilt sein neuer Name für alle seine geteilten Spots, auch wenn er nur wieder hereinkommt. |
| `SpotViewsTest`      | `viewpoints.views-cooldown-minutes`: Wer an einem Spot gerade gezählt hat, wartet dort weiter, auch wenn der Besitzer einen anderen löscht oder umbenennt, dessen Name der Anfang des seinen ist (`house` und `house/2`). |
| `MapAddressTest`     | `web-map.link`: der Name der Welt so geschrieben, wie er in einer Adresse stehen darf, und keine Adresse, wo keine herauskommt. |
| `LastSeenTest`       | Zwei Spieler, die denselben Namen hatten: Gemeint ist der, der zuletzt da war, Groß- und Kleinschreibung egal. Wer hereinkommt, ist danach nur unter seinem neuen Namen bekannt. |
| `BeforeDifficultyTest` | Ein fester Schaden kommt an, wie er dasteht: Der Server rechnet den Treffer eines Mobs auf `easy` und `hard` um, und das Plugin gibt ihm den Wert, der danach stimmt. Die Rüstung leidet für den Schaden, den der Server daraus macht, und nur der Treffer eines Mobs wird umgerechnet, nicht der eines Spielers. |
| `BurningTimeTest`    | Wie lange ein Treffer auf den Körper den Spieler anzündet: mit Feuerschutz kürzer oder gar nicht, wie im Spiel. |
| `AttackerAftermathTest` | Wie hoch ein Streitkolben mit Windstoß den wirft, der einen Körper damit trifft, je Stufe wie im Spiel. |
| `XpPointsTest`       | Die Erfahrung nach einem Start, der Punkte kostet: Stufe, Balken und Summe passen zu den Punkten, genau an einer Stufe steht sie da, und nichts wird als neu verdient ausgeteilt. |
| `VaultEconomyTest`   | Was einem für `start-cost.money` fehlt: der Rest bis zum Preis, wie bei Leveln und Gegenständen - der ganze Preis nur, wo die Economy keinen Kontostand sagt. |
| `CamPotionGuardTest` | Was ein getränkter Pfeil und ein Splash-Trank auf den Körper beim Spieler bewirken: die Zeit eines Effekts mit dem Anteil des Treffers, mindestens ein Tick, wie viel ein Heiltrank nah und weiter weg heilt, und welcher Effekt ohne Ende ist. |
| `CamBorderWallTest`  | Die Glasblöcke am Rand der Reichweite: Jeder wird jedes zehnte Mal, wenn er an der Reihe ist, noch einmal geschickt, gleich wie viele Runden dazwischenliegen. |
| `FlightTrailTest`    | Die Flugspur eines Followers: Schritte, die das Netz ungleich liefert, ergeben eine Linie, auch bis zum Ende kurz vor dem letzten Schritt, und nur ein Sprung fängt ein neues Stück an. Eine Linie aus einer Datei liegt auch in der Welt, die unter ihrem Namen neu erzeugt wurde. |
| `CamTrailTest`       | Wie dicht die Linien der Flugspuren gezeichnet werden: ein kurzer Flug mit einem Punkt je halben Block, viele lange zusammen mit höchstens 2000. |
| `PlayerFileTest`     | Die Datei eines Spielers unter `playerdata/stats` (`PlayerFile`): alles kommt so zurück, wie es hineinging, Dateien älterer Versionen, Zahlen unter 0, unsinnige Einstellungen und Text, der kein YAML ist. Was der Foto-Modus ausblendet, auch „nichts“, und ein Wort, das keine Art nennt, fällt weg. |
| `CameraHeadTest`     | `camera-head.texture` (`CameraHead`): die Adresse von textures.minecraft.net (http oder https, Groß- und Kleinschreibung egal), nur die Zahl am Ende oder der Base64-„Value“ werden zur selben Adresse; andere Seiten, Pfade und Texte werden abgewiesen. Jede Textur hat ein eigenes Profil, die voreingestellte das von immer. |
| `FollowSettingsTest` | Die Schalter von `follow`, die für mehrere stehen (`leader-look`, `mirror-hands`, `mirror-effects`), und die, deren Platz sie nahmen - in einer Datei, die der Updater nicht ändern konnte. Ebenso `max-guests`, `guide-view`, `guide-name` und `guide-look`, solange ihre neuen Namen fehlen; stehen beide da, gilt der neue. |
| `TrailFileTest`      | Die Datei eines gemerkten Flugs unter `playerdata/trails` (`TrailFile`): alles kommt so zurück, wie es hineinging, die Punkte auf ein Hundertstel, die Linie steht zuletzt, und der Kopf lässt sich ohne sie lesen - auch wenn sie kaputt ist. Dazu Dateien, die jemand von Hand geändert hat. |
| `TrailSettingsTest`  | `cam-trail.flights`, `storage` und `keep-days`: in Dateien ohne Grenze und 0 = alle, im Arbeitsspeicher höchstens 20, was nicht geht, wird mit einem Hinweis ersetzt. Dazu `show-seconds` für `fixed` und die vier Zeiten von `dynamic`: voreingestellt bis 50 Blöcke 10 Sekunden, ab 1500 fünf Minuten, und das Längste nie kürzer als das Kürzeste. |
| `NameDisplayTest`    | Die Farbe der Namen über Körper und Kamera: der Farbcode vorn im Text, ohne einen gelb (Körper) oder die Standardfarbe der Kamera (die des Umrisses, ohne Umriss weiß), die Zeilen der Follower in der Farbe von `player.name-format`, und ein `color`, das eine ältere Datei noch hat, geht vor. |
| `ChunksAroundTest`   | In welchen Chunks ein Erz neben einem Block liegen kann: mitten im Chunk nur der eigene, am Rand der daneben, in der Ecke auch der schräg gegenüber. |
| `CopyTurnsTest`      | Wessen Chunk als Nächster nach Erzen durchsucht wird: Die Kameraspieler sind reihum dran, jeder mit seinem nächsten Chunk. Worauf niemand mehr wartet, kostet keinen Zug. |
| `CamRidersTest`      | Wer beim Start von einem Spieler absteigt, auf dem er sitzt: jeder Spieler, auch über einem Sitz eines Plugins oder in einem Turm; die Schrift eines Plugins bleibt. |
| `GhastBackTest`      | Wer auf dem Rücken eines Happy Ghasts steht (`ghast/CamGhastGuard`): mitten darauf und am Rand mit der Mitte schon über der Luft; nicht, wer daneben, darunter, in ihm oder einen Block darüber ist. |
| `TurnedBackStepTest` | Welchen Schritt der Kamera ein anderes Plugin nur zurückgeschickt hat - in die Mitte des Blocks, aus dem sie kam, wie WorldGuard - und welcher eine Reise ist: weit weg, in eine andere Welt oder unverändert. |
| `StepSpotsTest`      | An welchen Stellen eines Schritts die Kamera nach Lava, Wasser und Pulverschnee gefragt wird: höchstens einen Block auseinander, damit ein schneller Schritt keinen Vorhang überspringt. |
| `FlightAsideTest`    | Der Flug eines Spielers, beiseitegelegt, während andere Plugins nach einem Wechsel des Spielmodus nachsehen: dazwischen sieht ihn keiner, danach ist er wieder da; der des Kreativmodus bleibt, und wer ihn nicht hat, bekommt keinen. |
| `FlownFromBodyTest`  | Wie weit die Kamera für die Statistik vom Körper weggeflogen ist: Ein Sprung zählt nichts dazu, und der Rückflug von dort zieht nichts ab. |
| `OwnStateTest`       | Mit welchem Spielmodus und Flug ein Spieler aus dem Cam-Modus kommt, wenn ihn ein Teleport fortträgt: Was ihm eine Region gab, bleibt dort, auch wenn nur seine Kamera sie verließ oder betrat, was sie der Kamera gab oder nahm, betrifft ihn nicht, am Ziel in einer Region gilt deren Modus und danach wieder seiner, und ein abgesagter Teleport lässt die Kamera, wie sie war - auch für das Plugin, dem die Region gehört. |
| `CamInventoryLockTest` | Ein Werfer zieht der Kamera, ihrem Körper und dessen Trefferfläche keine Rüstung an, jedem anderen schon. |
| `OreSettingsTest`    | `hide-ores.max-y`: eine Höhe, oder `false` für jede Höhe - auch ein `off` ohne Anführungszeichen, das YAML als `false` liest. |
| `StatsSettingsTest`  | Ein `statistics.view-others: false` von vor dem achten Aufräumen zählt als `admin`. |
| `AfkSettingsTest`    | `afk.seconds`: 0 zählt jede Sekunde und beendet nichts, sonst mindestens 10; mit `end: true` endet der Cam-Modus nach derselben Zeit, und `warning-seconds` wird nur dann auf `seconds - 1` begrenzt. Eine Datei, die der Updater nicht ändern konnte, mit `afk-end` und `statistics.afk-seconds` so, wie das Update sie zusammenlegt - samt den Schaltern von vor dem siebten Aufräumen (ohne sie in einer Datei von davor aus) und dem Prozent der Warnung von vor dem fünften. |
| `CamSafetySettingsTest` | `cam-safety.start-with-effects`: `true`, `false` und `positive` (auch ohne den Schlüssel), Unbekanntes wird gemeldet. In einer Datei, die der Updater nicht ändern konnte, unter `camera-mode`, wo es bis zum elften Aufräumen stand; stehen beide da, gilt das neue. |
| `BedrockSettingsTest` | `bedrock.glow-particle`: `outline` (auch ohne den Schlüssel) ist Staub in der Farbe des Umrisses, `false` kein Umriss, ein Partikel ohne Zusatzangaben dieser Partikel; `dust` beim Namen und Unbekanntes werden gemeldet und zeichnen den Umriss. |
| `ChatColorRgbTest`   | Die 16 Farben des Chats als RGB, wie das Spiel sie zeichnet (Umriss, Staub, Locator Bar); Formate wie fett sind keine Farbe. Für die Fenster von Bedrock wird aus einer freien Farbe die nächste der 16, der Rest des Textes bleibt. |
| `NoEffectNotesTest`  | Die Hinweise beim Laden auf Einstellungen, die nichts tun, weil eine andere abschaltet, wozu sie gehören (`config-no-effect`): keiner für die Datei, wie sie kommt, und keiner für eine Einstellung, die mit dem Ganzen ebenfalls auf aus steht; mehrere einer Regel in einem Hinweis, jede Einstellung nur einmal, `appearance.outline-color` ohne Umriss, eine mit einer Warnung bleibt dieser überlassen, eine Datei, die der Updater nicht ändern konnte, ganz. Dazu, dass jeder Name in den Regeln in der `config.yml` steht. |
| `DateTextTest`       | Ein Zeitpunkt nach dem Muster der Sprachdatei (`ban-date`, `stats-since-date`, `menu-admin-flight-date`): Ein Muster, das keins ist, und eins, das genau diesen Zeitpunkt nicht schreiben kann (`hh:mm pm`), fallen auf das eingebaute zurück. |
| `MirrorDamageSettingsTest` | `custom-damage-hearts` und `custom-armor-damage` unter `custom`: eine 0 wird gemeldet und auf 0.1 und 1 gehoben - nur in einer Datei von vor dem siebten Aufräumen, die der Updater nicht ändern konnte, heißt sie weiter „kein Schaden“. `custom-armor-damage` endet bei 10000: Unbreaking würfelt für jeden Punkt. |
| `MenuSettingsTest`   | `menu.access` und `menu.admin-access`: Ohne `/cam menu` (`access: command`) gilt `admin-access: menu` als `command`, mit einem Hinweis - `both` bleibt ohne einen. Dazu die Plätze der ersten Seite: von links `back`, `resume`, `spots`, `follow`; ein ausgelassener Platz neben den alten Plätzen der vier (auch neben `tour` von früher) ist sein alter, neben den neuen sein neuer, beides ohne Hinweis; ein Knopf auf einem besetzten Platz kommt mit Hinweis auf seinen eigenen. |
| `TourFollowingTest`  | Wie schnell die Kamera eines Gastes dem Leiter nachgeschickt wird: sein Schritt und ein Teil des Abstands, im Blick des Leiters nur der Schritt, und nie schneller als die Grenze. Mit dem schnellsten Leiter hält sie mit, und zwei seiner Schritte auf einmal sind kein Sprung. |
| `SaddlesTest`        | Wo ein Leiter ist, der ein Tier lenkt: im Sattel, in dem er zuletzt zu sehen war, mit dem Tier gedreht, und nicht an dessen Füßen, wohin ihn der Server mit jedem Schritt setzt; nie darin gesehen, sitzt er dicht unter dem Rücken. Eine Kamera kommt nie unter die Füße dessen, was ihn trägt: Ein Boot auf Eis setzt ihn ins Eis. Steckt der Sitz eines Plugins selbst im Boden, geht sie bis zum nächsten freien halben Block hoch. |
| `TourTrailTest`      | Der Weg, dem die Kameras der Gäste beim Folgen zwei Ticks hinter dem Leiter nachfliegen (`TourTrail`): verlorene, doppelte und gesprungene Schritte, Anhalten, ein Weltwechsel. |
| `EssentialsBackTest` | Der Ort, an den `/back` von EssentialsX führt (`teleport/EssentialsBack`), per Name gelesen und gesetzt: mit einem Plugin, das die drei Methoden hat, ohne eins und mit einem anderen, das sie nicht hat - dann still. Dazu der Flug, den es sich vor einem Teleport in eine andere Welt merkt: der des Spielers, nicht der seiner Kamera. |
| `CamTeleportGuardTest` | Welche von zwei Kameras am selben Spot ein Teleport meint: die, die blickt wie sein Ziel, den kürzeren Weg herum gerechnet. |
| `MobTargetingTest`   | Wann für einen Ertrunkenen Tag ist (`mob/MobTargeting`): bei klarem Himmel, im Regen und bei Gewitter, an den Grenzen der Zeit, in der niemand schlafen könnte. Dazu, zu wem eine Erfahrungskugel neben einer Kamera fliegt: zum nächsten Spieler dahinter, nicht zu einer anderen Kamera, einem Zuschauer, einem Toten, einem, den ein Vanish-Plugin versteckt, oder zu weit weg. |
| `PortalRulesTest`    | Ein Portal mit verbotener Gegenseite geht wieder auf, wenn drüben ein neues entsteht, bei dem die Reise nun herauskommen könnte: bis 256 Blöcke vom alten, weiter weg nicht. |
| `WardenWarningTest`  | Die Warnstufe des Wärters, die im Cam-Modus ruht: Sie lässt wie sonst alle zehn Minuten um eins nach und kommt aus der Absturzdatei zurück. |

Ohne Server kennt ein `Material` seine Eigenschaften nicht: `isBlock()` oder
`isOccluding()` brauchen die Register des Servers und werfen sonst. Was davon
abhängt, prüfen weiter nur die Tests im Spiel.

Eine Änderung nur unter `src/test` wählt keinen Abschnitt der Tests im Spiel,
siehe [Welche Abschnitte laufen](#welche-abschnitte-laufen).

### Auf GitHub

`.github/workflows/build.yml` läuft bei jedem Pull Request und jedem Push auf
`master`, in ein paar Minuten:

1. `mvn -B package` - bauen und die schnellen Tests
2. die Schritte `jdk,paperapi,crosscheck,apicheck,names` dieses Skripts, mit
   dem JDK der Action

Das gebaute Jar hängt danach an jedem Lauf (`CamFly-jar`), bei roten Tests
auch ihre Berichte (`testberichte`). Die Tests im laufenden Spiel laufen dort
nicht - sie brauchen zu lange.

## Nützliche Aufrufe

```bash
python3 tools/camfly_testenv.py --steps build,crosscheck,apicheck  # nur bauen und prüfen
python3 tools/camfly_testenv.py --steps names                      # nach einem Update: fehlen Namen?
python3 tools/camfly_testenv.py --skip jdk,paperapi                # Schritte auslassen
python3 tools/camfly_testenv.py --keep-running                     # Server bleiben oben
python3 tools/camfly_testenv.py --stop                             # laufende Server beenden
python3 tools/camfly_testenv.py --workdir /pfad/woanders           # anderer Arbeitsordner
python3 tools/camfly_testenv.py --nur-auswahl                      # nur zeigen, welche Abschnitte liefen
python3 tools/camfly_testenv.py --alle                             # alle Abschnitte, ohne Auswahl
python3 tools/camfly_testenv.py --abschnitte flugspur,menue        # genau diese Abschnitte
python3 tools/camfly_testenv.py --seit HEAD~3                      # mit einem anderen Stand vergleichen
python3 tools/camfly_testenv.py --alle --parallel 6                # auf sechs Servern nebeneinander
python3 tools/camfly_testenv.py --parallel 1                       # alles hintereinander auf einem Server
python3 tools/camfly_testenv.py --port 25700                       # falls 25565 belegt ist
```

Läuft der Server weiter, gehen Konsolenbefehle über die FIFO:

```bash
echo "say hallo" > ~/camfly-testenv/server/console.fifo
```

Liefen die Tests auf mehreren Servern, hat jeder seine eigene: `server/`,
`server-2/`, `server-3/` …

## Die neun Schritte

| Schritt      | Was passiert |
|--------------|--------------|
| `jdk`        | JDK 25 von Adoptium holen. Das System hat meist nur 21, `paper-api` hat aber Klassendateien der Version 69. |
| `build`      | `mvn -B clean package` gegen `spigot-api`. Maven holt die API selbst. Die [schnellen Tests](#schnelle-tests-ohne-server) laufen dabei mit; schlägt einer fehl, steht er als durchgefallen da, und es geht mit dem Jar weiter. |
| `paperapi`   | `paper-api` und die zwölf Abhängigkeiten, die zum Übersetzen nötig sind; Jars einer anderen Version räumt er vorher weg. |
| `crosscheck` | Denselben Quelltext noch einmal mit `javac` gegen `paper-api` übersetzen. |
| `apicheck`   | Jeden Aufruf auf `org/bukkit`, `net/md_5`, `io/papermc` aus `target/classes` gegen `paper-api` auflösen. |
| `names`      | Die Namenslisten der Sprachdatei gegen die Daten des Spiels prüfen, von 26.2 und 26.4, siehe unten. |
| `server`     | Paper-Server holen, einrichten, starten, Konsole an eine FIFO hängen. Dazu die Attrappen von BlueMap, Dynmap, squaremap und Floodgate, siehe unten. |
| `bot`        | `mineflayer` holen, auf Protokoll 26.2 flicken und seine Kollision wie im echten Client rechnen lassen. |
| `tests`      | Der Bot spielt die Testfälle im laufenden Server durch: die Grundprobe und die Abschnitte, die die Testauswahl wählt. Sind es viele, laufen sie auf mehreren Servern nebeneinander, siehe [Mehrere Server nebeneinander](#mehrere-server-nebeneinander). |

## Welche Abschnitte laufen

Die Tests bestehen aus der **Grundprobe** und gut hundert **Abschnitten**. Die
Grundprobe läuft immer, sie ist kurz: `/cam` an und aus, der Körper, Fliegen,
zurück zum Körper, `/cam reload`, ein verbotenes Biom. Die
Abschnitte stehen in `ABSCHNITTE` im Skript, jeder mit seinem Namen, seiner
Funktion und den Bereichen des Plugins, die er prüft:

```python
Abschnitt("flugspur", flugspur_checks, "trail"),
Abschnitt("taste", taste_checks, "session/ExitKey display/CamActionBar"),
Abschnitt("traenke", potion_checks, "potion", koerpertypen=True),
```

Ein Bereich ist ein Paket unter `de.elia.cameraplugin` (`trail`) oder eine
Klasse darin (`display/CamActionBar`). `koerpertypen=True` fährt den Abschnitt
einmal mit jedem Körpertyp.

Vor dem Schritt `tests` vergleicht `tools/testauswahl.py` den Arbeitsordner -
eingecheckt oder nicht - mit dem Stand von `master`, von dem der Zweig abging,
und wählt die Abschnitte, die etwas davon betrifft:

* **Java**: die Methoden und Felder, die sich geändert haben, und die Klassen,
  die eins davon direkt aufrufen - auch über einen Getter wie
  `plugin.getTrail()`. Ein Abschnitt läuft, wenn einer seiner Bereiche
  darunter ist. Ändert sich `CamTrail.showFlight`, läuft `flugspur` und, weil
  das Menü `showFlight` aufruft, `menue`.
* **Die Sammeldateien** unter `camfly2` und `config` - `CameraPlugin`,
  `CamCommand`, `CamTabCompleter`, `CamSettings`, `Messages` …: Was in den
  geänderten Zeilen steht. Eine Zeile in `CamSettings.load`, die
  `start-delay.seconds` liest, führt über das Feld und seinen Getter zu
  `StartDelay`; `case "trail"` in `CamCommand` zum Paket `trail`. Die
  größeren Abschnitte der `config.yml` lesen eigene Klassen in ihrem Paket -
  `trail/TrailSettings`, `tour/FollowSettings` …: Eine Änderung darin zählt
  wie jede andere Java-Änderung, `TrailSettings.flights` führt zu `trail` und
  zu den Seiten des Menüs, die es aufrufen.
* **`config.yml`, `lang/en.yml`, `plugin.yml`**: die Schlüssel der geänderten
  Zeilen, über die Stellen im Code, die sie lesen. Ein Abschnitt, der einen
  geänderten Schlüssel mit `set_option` setzt, läuft auch.
* **Das Testskript**: ein neuer oder geänderter Eintrag in `ABSCHNITTE`, eine
  geänderte Funktion eines Abschnitts oder ein Helfer, den er benutzt, eine
  Methode von `BotClient` oder eine Aktion des Bots in `BOT_JS`, die er
  aufruft.
* Dazu jeder Abschnitt, der **beim letzten Lauf** im selben Arbeitsordner
  durchgefallen ist (aus `ergebnis.json`).

Reine Kommentare und Javadoc zählen nicht, `*.md`, `.idea/`, `.vscode/`,
`src/test/` (die [schnellen Tests](#schnelle-tests-ohne-server)) und
`.github/` auch nicht. **Alle** Abschnitte laufen, wenn sich etwas nicht zuordnen lässt:
`pom.xml`, eine andere Datei unter `src/main/resources`, ein Schlüssel, den
kein Code liest, was Server oder Bot einrichtet (`prepare_server_files`,
`SERVER_PROPERTIES` …), eine Änderung an `step_tests`, oder wenn es keinen
`master` zum Vergleichen gibt. Lieber zu viel als zu wenig.

Was gewählt ist und warum, steht vor dem ersten Schritt im Terminal; ohne
Server und Bauen zeigt es

```bash
python3 tools/camfly_testenv.py --nur-auswahl
```

```
=== Testauswahl ===
  Verglichen mit: Abzweig von origin/master (1e5a2a949)
  Geaendert:      CamTrail.java, en.yml
  Es laufen 2 von 66 Abschnitten, dazu immer die Grundprobe:
    flugspur            CamTrail.java: trail/CamTrail
                        en.yml: trail/CamTrail
    menue               CamTrail.java: menu/CamMenu
```

Hier hat sich `CamTrail.showFlight` geändert und ein Text der Flugspur; das
Menü ruft `showFlight` für die Flüge auf seiner Admin-Seite auf.

Steht dort *Geändert, aber von keinem Abschnitt geprüft*, hat sich eine Klasse
geändert, für die es keinen Abschnitt gibt - ein Hinweis, dass ein Test fehlt.

**Ein neuer Abschnitt** braucht einen Eintrag in `ABSCHNITTE`, sonst läuft er
nie. Als Bereiche gehört dorthin, was er prüft: das Paket der neuen Sache und
die Klassen, an deren Verhalten seine Proben hängen. Ein Bereich zu viel lässt
ihn nur öfter laufen, einer zu wenig lässt ihn aus, wenn sich dort etwas
ändert. Eine neue Methode in `BotClient` oder eine neue Aktion in `BOT_JS`
braucht nichts weiter, eine Änderung an einer bestehenden erreicht die
Abschnitte, die sie benutzen. Das Abschalten (`abschalten`) und der
Absturztest stehen fast zuletzt, sie starten den Server neu. Ganz zuletzt steht
`plugin_aus`: Es schaltet das Plugin aus, der Server schließt dabei dessen Jar,
und auch wieder eingeschaltet fände es keine Klasse mehr, die es bis dahin
nicht gebraucht hat.

## Mehrere Server nebeneinander

Die Tests warten vor allem - darauf, dass im Spiel Zeit vergeht. Ein
Testserver braucht dabei nur einen Bruchteil eines Kerns, gemessen gut ein
Zehntel, und höchstens 1,6 GiB Arbeitsspeicher. Der Schritt `tests`
verteilt die Abschnitte deshalb auf mehrere Server, die nebeneinander laufen.
Jeder hat seinen eigenen Ordner, seine eigene Welt, seinen eigenen Port und
seine eigenen Bots, und jeder fährt seine Abschnitte genau so, wie sie auf
einem einzelnen Server liefen:

| Server | Ordner      | Port  | Mitschrift   |
|--------|-------------|-------|--------------|
| 1      | `server/`   | 25565 | `teil-1.log` |
| 2      | `server-2/` | 25566 | `teil-2.log` |
| 3      | `server-3/` | 25567 | `teil-3.log` |

Auf einem gemeinsamen Server ginge das nicht: Die Abschnitte stellen die
Konfiguration um, laden sie neu und drehen an Zeit und Wetter der Welt.

* **Wie viele Server**: so viele, wie der freie Arbeitsspeicher sicher
  trägt - bei allen Abschnitten genauso wie bei einer Auswahl oder
  `--abschnitte`. Gerechnet werden 1,9 GiB je Server, ein GiB bleibt für das
  System frei. Der größte Posten ist fest: Der Heap des Servers ist auf
  `SERVER_HEAP` (1 GiB) festgelegt, Anfang und Grenze zugleich, er wächst
  also nicht darüber. Gemessen braucht ein Server damit höchstens 1,6 GiB, mit Bots und
  seinem Lauf des Skripts 1,8; im Heap liegen davon nur rund 300 MiB
  echte Daten. Auf einem Rechner mit 15 GiB laufen so sieben Server.
  Die Kerne begrenzen kaum: Ein Server braucht gut ein Zehntel eines Kerns,
  vier je Kern sind nur ein Netz für Rechner mit viel Speicher und wenigen
  Kernen. Wie viel frei ist und wie viele Server das trägt, steht vor den
  Tests im Terminal.
* **Nur so viele, wie den Lauf kürzer machen**: Ein weiterer Server startet
  nur, wenn der Lauf damit um mehr als fünf Sekunden kürzer wird. Bei
  `flugspur,menue` sind das zwei, bei `rueckstoss` und drei kurzen Abschnitten
  auch zwei - `rueckstoss` allein dauert länger als die drei zusammen, ein
  dritter Server brächte nichts. Ein einzelner Abschnitt läuft auf einem.
  `--parallel N` legt die Zahl fest, `--parallel 1` fährt alles
  hintereinander auf einem Server, wie früher.
* **Kürzer als der längste Abschnitt geht es nicht**: Ein Abschnitt läuft
  immer ganz auf einem Server. `rueckstoss` braucht allein gut neun Minuten,
  mit Start und Grundprobe sind es gut zehn - so lange dauert der Lauf
  mindestens, egal wie viele Server es sind.
* **Wer was fährt**: Jeder Server bekommt ein Stück der Liste `ABSCHNITTE` am
  Stück, in ihrer Reihenfolge, und die Schnitte liegen so, dass alle etwa
  gleich lange brauchen. Am Stück, damit jeder Abschnitt dieselben Vorgänger
  hat wie auf einem Server allein; nur der erste eines Stücks folgt gleich auf
  die Grundprobe, wie bei `--abschnitte`. Das Abschalten und der Absturztest
  bleiben die letzten. Geschätzt wird mit den Zeiten, die der letzte Lauf
  gemessen hat (`dauer.json` im Arbeitsordner), beim ersten Lauf mit
  `DAUER_VORGABE` im Skript.
* **Die Grundprobe** fährt jeder Server für sich: Seine Abschnitte finden
  damit vor, was sie auf einem einzelnen Server auch vorfänden. Sie zählt aber
  nur beim ersten. Bei den anderen steht sie nur dann in der Zusammenfassung,
  wenn sie durchfällt, mit der Nummer des Servers dahinter.
* **Im Terminal** steht während der Tests, was durchfällt, jeder Hinweis und
  jeder fertige Abschnitt mit seiner Zeit, vorn die Nummer des Servers. Alles
  andere steht in `teil-N.log` im Arbeitsordner, vorn mit den Sekunden seit
  dem Start. Die Zusammenfassung und `ergebnis.json` sind die eines einzigen
  Laufs: alle Proben in der Reihenfolge von `ABSCHNITTE`, dazu wie lange jeder
  Abschnitt gebraucht hat (`dauer`).
* **Bricht ein Server ab**, laufen die anderen weiter. Welche Abschnitte nicht
  mehr gelaufen sind, steht in der Zusammenfassung und in `ergebnis.json`
  (`nicht_gelaufen`); der nächste Lauf holt sie nach wie die durchgefallenen.
* Jeder Server ist ein eigener Aufruf des Skripts mit den Schritten `server`
  und `tests` (`--teil N`, nur dafür gedacht). Gebaut und geprüft wird einmal
  davor, und mineflayer liegt für alle im selben Ordner. Was Paperclip beim
  ersten Start holt und zusammensetzt, nehmen sich die weiteren Server vom
  ersten.
* `--keep-running` lässt alle Server oben, `--stop` beendet alle.

## Einen Lauf im Hintergrund beobachten

Wer einen Lauf nicht im Vordergrund abwartet, sondern ihn beobachten lässt -
etwa mit dem Monitor von Claude Code -, beobachtet den Lauf selbst, nicht nur
seine Mitschrift. Der Monitor endet, sobald der Befehl endet, den er
beobachtet. `tail -f` auf eine Logdatei endet nie: Der Monitor liefe nach dem
letzten Abschnitt weiter, bis seine Zeit abgelaufen ist, und das Ergebnis käme
erst mit der Meldung darüber. Mit `tail -f` auf jedes `teil-N.log` bei
mehreren Servern ist es dasselbe.

* **Den Lauf selbst durch den Filter schicken.** Endet das Skript, endet der
  Monitor mit ihm:

  ```bash
  set -o pipefail; python3 -u tools/camfly_testenv.py 2>&1 | grep --line-buffered -E "FEHLT|HINWEIS|fertig nach|===|bestanden|durchgefallen|Ergebnis:|Traceback"
  ```

  Der Filter lässt durch, was auch bei mehreren Servern im Terminal steht -
  was durchfällt, jeden Hinweis, jeden fertigen Abschnitt -, dazu die
  Überschriften der Schritte, die Zusammenfassung und einen Absturz des
  Skripts. Die vielen `OK`-Zeilen bleiben draußen. `-u` schreibt jede Zeile
  sofort in die Pipe und nicht erst blockweise; so starten auch die Läufe der
  weiteren Server. Mit `pipefail` meldet der Monitor am Ende den Exit-Code des
  Skripts: 0, wenn alles bestanden ist, 1, wenn etwas durchgefallen oder nicht
  gelaufen ist.
* **Auch mit `--keep-running`** endet die Pipe mit dem Skript: Die Server
  schreiben nicht in sie, ihre Ausgabe geht nach `server.log`.
* **Läuft das Skript schon** und schreibt in eine Datei, hängt man `tail` an
  seinen Prozess: `tail -f --pid=<PID> <Datei>` hört auf, sobald das Skript zu
  Ende ist. Bei mehreren Servern ist das die PID des ersten Aufrufs, nicht die
  eines Laufs mit `--teil`.
* **Nicht auf `ergebnis.json` warten**: Die Datei liegt vom letzten Lauf noch
  da, wer nur prüft, ob es sie gibt, ist sofort fertig. Das Zeichen für das
  Ende ist das Ende des Prozesses.
* Steht die Zusammenfassung da und der Monitor läuft trotzdem noch, beendet man
  ihn gleich, statt den Ablauf abzuwarten.

## Worauf die Tests warten

Im Skript stehen zwei Arten von Wartezeit, und nur eine davon lässt sich
kürzen, ohne dass die Tests etwas anderes prüfen:

* **Im Spiel soll Zeit vergehen**: Ein Akku läuft leer, eine Sperre läuft ab,
  ein Pfeil fliegt, die Action-Bar wiederholt ihre Zeile - oder es soll gerade
  *nichts* passieren, und eine Probe sieht nach, dass auch nichts kam. Diese
  Zeiten stehen fest da (`time.sleep`, `befehl(..., warten=...)`,
  `console(..., pause=...)`, die anderthalb Sekunden in `cam_schalten`) und
  bleiben, wie sie sind. Das Plugin rechnet an vielen Stellen mit der echten
  Uhr (`System.currentTimeMillis`), an anderen in Ticks: Mit einer höheren
  Tickrate des Servers liefen die beiden auseinander, der Bot bewegte sich
  weiter im Takt des echten Clients, und die Tests prüften einen Zustand, den
  es auf einem echten Server nie gibt. Die Tickrate bleibt deshalb bei 20.
* **Etwas soll fertig sein**, und ob es fertig ist, lässt sich feststellen.
  Dort wartet das Skript auf das Zeichen statt auf die Uhr:
  * `set_option` und `set_options` laden über `neu_laden` neu. `cam reload`
    macht alles in einem Zug und schreibt danach den Erfolg ins Log. Gewartet
    wird auf diese Zeile und eine Viertelsekunde Nachlauf - für das, was das
    Ende eines Cam-Modus auf den nächsten Tick legt - statt fest zwei
    Sekunden. Kommt die Zeile nicht, weil die Datei kaputt ist, die Sprache
    eine andere oder die Meldung aus, bleibt es bei den zwei Sekunden.
  * `server_says` und was darauf aufbaut (`spielmodus_ist`, `nbt_frage`,
    `entity_da`, `block_is` …), `server_data` und `server_pos`: Der Server
    antwortet gleich oder gar nicht. Der Bot fragt deshalb hinter seinem
    Kommando mit einer Tab-Vervollständigung für `/` nach (`verarbeitet` in
    `BOT_JS`). Die löst im Spiel nichts aus, der Server beantwortet sie von
    seinem Haupt-Thread aus, nach allem, was vorher von diesem Client kam, und
    die Antwort kommt hinter allem an, was er davor geschickt hat. Ist die
    Marke oder der Wert dann nicht da, kommt er auch nicht mehr: Ein Nein
    steht nach einem Tick fest statt nach den vier Sekunden (bei `server_data`
    acht), die früher auf eine Antwort gewartet wurde, die nie kam.
  * `stop_server`: Fertig ist der Server, sobald sein Java zu Ende ist, nach
    ein, zwei Sekunden. Die Prozessgruppe lebt danach weiter, weil das
    `tail -f` an der FIFO erst beim nächsten Kommando merkt, dass ihm niemand
    mehr zuhört - darauf wurde früher jedes Mal volle dreißig Sekunden
    gewartet. Jetzt geht der Rest der Gruppe gleich hinterher.

Die langen Nein-Antworten hatten eine Nebenwirkung, auf die sich zwei Stellen
verlassen haben, ohne dass es dastand. Beide warten jetzt ausdrücklich:

* **Zwischen zwei Abschnitten** (`sperre_abwarten`): Fünf Sekunden nach einem
  Schaden lehnt `cam-safety` jedes `/cam` ab, und fast jeder Abschnitt fängt
  mit `/cam` an - abgelehnt, bricht er gleich ab, ohne etwas geprüft zu haben.
  Wer den Bot zuletzt trifft, wartet die Sperre deshalb am Ende selbst ab
  (`CAM_SAFETY_SEKUNDEN`). `treffer_unterwegs` tat das nicht; es fiel nicht
  auf, weil nach dem Treffer noch eine Frage kam, deren Nein vier Sekunden
  brauchte. Jetzt sieht der Rahmen vor jedem Abschnitt nach: Der Bot weiß,
  wann er zuletzt Schaden genommen hat (`hurtAgo` in `state`), und was an den
  fünf Sekunden noch fehlt, wird abgewartet.
* **Zwischen zwei Proben von `mobtreffer`** (`mob_weg`): Das Hilfsplugin nimmt
  den Mob einer Probe erst nach zehn Sekunden wieder weg, und so lange steht
  er neben dem Körper - dort, wo der Witherschädel der nächsten Probe
  entlangfliegt. Früher lagen zwischen zwei Proben immer mehr als zehn
  Sekunden; jetzt wartet die Probe, bis der Mob weg ist.

Der Takt, in dem das Skript auf die Antworten des Bots sieht (alle 50 ms, im
Bot alle 100 ms), bleibt dagegen, obwohl er sich leicht wegnehmen ließe. Er
gibt dem Server nach jedem Befehl einen Moment, bevor der nächste kommt - auch
der eines anderen Bots, der sonst vor diesem ankommen könnte -, und manche
Probe verlässt sich darauf, siehe die Fallen unten.

## Warum gegen beide APIs geprüft wird

Das `pom` baut gegen `spigot-api`, der Server läuft auf Paper. Die beiden APIs
sind nicht deckungsgleich, und das hat schon dreimal einen `NoSuchMethodError`
im Spiel verursacht: `Biome.getKeyOrNull`, `ItemMeta.getDamageResistances`,
`Player.getPlayerProfile`.

Paper hängt `Biome` und `Structure` nur an `Keyed`, nicht an `RegistryAware`:
`getKey()` gibt es auf beiden, `getKeyOrNull()` und `getKeyOrThrow()` nur auf
Spigot.

Der `apicheck`-Schritt zerlegt dazu jede Klasse mit `javap -p -c`, zieht die
Aufrufe heraus und löst sie per Reflection gegen `paper-api` auf - samt
Oberklassen, allen Interfaces und, bei Interfaces, `java.lang.Object`.

Sollmarke im Skript sind die **348 Aufrufe** aus der Anleitung. Dieser Prüfer
zählt zurzeit **1116** - alle 1116 gibt es auch in paper-api, in der von 26.2
wie in der von 26.4. Der Hinweis auf die Abweichung steht also bei jedem Lauf
da; ein Fehler ist er nicht, nur ein Zeichen, dass sich am Plugin etwas
geändert hat.
Was zählt, ist die Zeile darunter: **fehlen: 0**.

## Die Namen nach einem Update

Was die Meldungen an Dingen des Spiels nennen, nennen sie mit den Namen aus
`lang/en.yml`: Schadensarten, Mobs, Effekte, Biome, Strukturen, Dimensionen
und Portale, in den Listen `damage-names`, `mob-names`, `effect-names`,
`biome-names`, `structure-names`, `dimension-names` und `portal-names`.
Bringt eine neue Version etwas dazu, sagt das Plugin selbst nichts - es nennt
etwas ohne Namen bei seinem Schlüssel und einen Mob so, wie das Spiel ihn
nennt. Der Schritt `names` gleicht die Listen deshalb mit den Daten des
Spiels ab, aus dem Jar des Servers: Schadensarten, Biome und Strukturen aus
`data/minecraft`, Effekte und die Mobs mit Spawn-Ei aus seiner `en_us.json`.
Dimensionen und Portale prüft er nicht, deren Schlüssel gibt das Plugin vor.

Geprüft wird gegen zwei Versionen, `NAMEN_VERSIONEN` im Skript: die des
Testservers (26.2) und die neueste, deren Namen die Sprachdatei schon hat
(26.4, Build 71 - noch alpha). Das Plugin läuft auf beiden und allem
dazwischen. Also braucht alles einen Namen, was es in einer davon gibt, und
ein Name ist nur dann zu viel, wenn es ihn in keiner gibt: `ice_caves` kennt
26.2 nicht, die Prüfung lässt ihn trotzdem stehen. Was nicht beide haben,
nennt eine Meldung mit der Version dabei, etwa `ice_caves (26.4)`. Kommt eine
neue Version heraus, tritt sie dort an die Stelle von 26.4; zieht der
Testserver selbst auf die neueste, genügt seine.

Er braucht keinen laufenden Server und ist in ein paar Sekunden durch - beim
ersten Mal lädt er die beiden Downloads von Paper und setzt sie zusammen:

```bash
python3 tools/camfly_testenv.py --steps names
```

Fällt er durch, steht dabei, worum es geht:

* **„es fehlen“**: eine Schadensart, ein Effekt, ein Biom oder eine Struktur
  ohne Namen. Sie gehören mit einem Namen in die Liste, die dabeisteht.
* **„neu“**: ein Mob mit Spawn-Ei, der in keiner Liste steht. Greift er an,
  gehört er mit einem Namen unter `mob-names`, sonst in `MOBS_OHNE_ANGRIFF`
  im Skript.
* **„gibt es nicht“**: ein Eintrag in einer der Listen oder in
  `MOBS_OHNE_ANGRIFF`, den es im Spiel nicht mehr gibt - umbenannt, entfernt
  oder vertippt.

Ein neuer Name kommt an die Stelle, die das Alphabet ihm gibt, nicht ans Ende
der Liste; das prüft `BundledFilesTest`.

Mobs ohne Spawn-Ei, etwa den Illusioner, sieht die Prüfung nicht. Eine eigene
Übersetzung wie `lang/de.yml` prüft sie auch nicht, sie liegt nicht im
Repository: Was ihr fehlt, kommt aus der englischen Datei.

## Die Web-Karten

`web-map` legt die öffentlichen Spots auf BlueMap, Dynmap und squaremap, und
mit `cam-players` die Spieler im Cam-Modus: eine Nadel am Körper oder an der
Kamera, statt des eigenen Punkts der Karte, den CamFly dafür versteckt. Die
echten Karten rendern Kacheln und brauchen ihre Version von Minecraft; auf dem
Testserver stehen deshalb drei **Attrappen** unter denselben Namen
(`KARTEN_ATTRAPPEN` im Skript, gebaut von `karten_attrappen_bauen` im Schritt
`server`). Jede bringt die **echte Schnittstelle** ihrer Karte mit - die Jars
aus `KARTEN_API`, hineingepackt wie ins echte Plugin -, nur was dahinter steckt
ist nachgebaut: Sie behalten, was ein Plugin dort ablegt, und schreiben es auf

```bash
echo "fakebluemap dump" > ~/camfly-testenv/server/console.fifo
```

(ebenso `fakedynmap dump`, `fakesquaremap dump`) mit `KARTE` vorne ins Log.
`fakebluemap reload` und `fakesquaremap reload` vergessen alle Ebenen, wie
`/bluemap reload` und `/squaremap reload` es tun, und `fakebluemap welt aus <Welt>`
und `fakesquaremap welt aus <Welt>` nehmen einer Welt ihre Karte, `welt an` gibt
sie ihr. `testplugin aus <Plugin>` und
`testplugin an <Plugin>` im Hilfsplugin schalten eine Karte im laufenden
Betrieb aus und wieder an, wie ein Plugin-Manager: So startet sie nach
CamFly, wie eine Karte, die nachträglich dazukommt. Jede Attrappe fängt dann
frisch an wie ihre Karte - die von Dynmap behält nur die Icons, die Plugins
mitgebracht haben, die echte Dynmap hält sie in ihren Dateien. Paper schließt
den Classloader eines abgeschalteten Plugins; wieder eingeschaltet, fände
eine Attrappe keine Klasse mehr, die sie noch nicht geladen hatte (`zip file
error`). Die Attrappen laden deshalb beim ersten Start alle ihre Klassen vor -
ein Plugin-Manager gäbe der Karte einen neuen Classloader.

Welche Spieler eine Karte nicht zeigt, schreiben die Attrappen mit auf:
`KARTE bluemap versteckt <uuid>` (`WebApp.setPlayerVisibility`, das BlueMap
sich über einen Neustart merkt - die Attrappe auch über `fakebluemap reload`),
`KARTE dynmap unsichtbar name=<name> plugins=<ids>`
(`assertPlayerInvisibility`, je Plugin; ob eine Ebene von Dynmap die Namen
immer zeigt, steht in ihrer Zeile `set` als `labels=`, ein Icon, das ein Plugin
mitbringt, als `KARTE dynmap icon id=<id> size=<x>x<y> corner=<#rrggbb>` -
mit der Farbe der Ecke, an der ein Rahmen zu sehen wäre; die Icons von squaremap
haben `corner=` ebenso) und `KARTE squaremap versteckt
id=<uuid> persistent=<bool>` (`PlayerManager.hide`). Die Attrappe von squaremap
zählt außerdem, wie oft nach dem `PlayerManager` gefragt wurde (`KARTE squaremap
gefragt spieler=<n>`): CamFly tut es in jeder Runde der Spieler, so sieht der
Abschnitt `webkarte_spieler`, dass die Runde ohne Cam-Modus ruht. Den Kopf eines Spielers,
den BlueMap als `playerheads/<uuid>.png` ablegt, hat die Attrappe für jeden,
der online ist; eine Markierung mit Icon endet mit `| icon=<adresse> <x>x<y>`,
eine `HtmlMarker` - so zeichnet CamFly die Spieler dort - mit `| anchor=<x>x<y>
| html=<html>`.
Einen Skin hat der Bot nicht, der Server prüft niemanden bei Mojang:
`testskin <Spieler> <Adresse>` im Hilfsplugin setzt ihn ins Profil, `testskin
<Spieler> weg` nimmt ihn wieder heraus. Der Abschnitt `webkarte_spieler` gibt
ihm so die Textur von `camera-head` und prüft das Gesicht auf Dynmap und
squaremap - dafür muss der Testserver textures.minecraft.net erreichen.
`fakebluemap hide <uuid>` versteckt einen Spieler, als hätte ein Absturz von
CamFly ihn dort liegen lassen - der Abschnitt `webkarte_spieler` prüft damit,
dass `playerdata/web-map-hidden.txt` ihn beim nächsten Start zurückgibt.

Weil CamFly die Karten per Name aufruft (`webmap/Calls`), fallen die
Abschnitte `webkarte` und `webkarte_spieler` durch, sobald es etwas aufruft,
das die echte Schnittstelle nicht hat; die Attrappe von Dynmap
antwortet über Proxys der echten Schnittstellen und wirft bei allem, was sie
nicht kennt. Geprüft gegen bluemap-api 2.8.2, DynmapCoreAPI 3.8 und
squaremap-api 1.4.3 - für eine neue Version reicht es, sie in `KARTEN_API`
einzutragen.

## Die Attrappe von Floodgate

Die Fenster von Bedrock schickt CamFly über Geyser oder Floodgate, und
mineflayer spielt auf Java. Deshalb steht auf dem Testserver eine Attrappe
unter dem Namen `floodgate` (`floodgate_attrappe_bauen`). Sie behält das letzte
Fenster eines Spielers, statt es zu schicken; bauen und auswerten tut es das
**echte Cumulus**, die Bibliothek von Geyser (`CUMULUS_API`). Von der
Schnittstelle hat sie nur die drei Methoden, die CamFly ruft, mit den Namen und
Typen der echten (api 2.2.4).

```bash
echo "fakefloodgate an CamFlyTester" > ~/camfly-testenv/server/console.fifo
```

macht ihn zum Bedrock-Spieler, `fakefloodgate aus` keinen mehr. Danach braucht
CamFly ein `cam reload`: Solange keiner auf Bedrock spielt, gibt es für das
Plugin kein Floodgate, und die anderen Abschnitte laufen wie auf einem Server
ohne. `fakefloodgate zeige <Spieler>` schreibt sein Fenster mit `FENSTER` vorne
ins Log, `fakefloodgate druecke <Spieler> <Text>` drückt den ersten Knopf, der
so anfängt - in einem Fenster zum Schreiben ist es der Text selbst -, und
`fakefloodgate zu <Spieler>` macht es zu, ohne zu antworten. Die Antwort geht
als das JSON hinein, das der Client schickt, und nicht auf dem Thread des
Servers, wie von Geyser.

## Fallen, die das Skript schon kennt

* **Maven Central antwortet manchmal mit 429.** flow-math und squaremap-api
  kommen deshalb über das Repository von Paper, das Central spiegelt. Bricht
  der Schritt `paperapi` damit ab, liegen die meisten Jars meist schon unter
  `~/.m2/repository`: nach `~/camfly-testenv/cache/` kopieren, dann geht es.
* **Der Bot kennt den Tiefenschiefer von 26.2 nicht beim Namen.** mineflayer
  liest die Blöcke mit den Daten von 26.1; `block_at` gibt für Tiefenschiefer
  einen leeren Namen. Der Test der Erze vergleicht ihn deshalb mit dem Zustand
  eines echten Tiefenschiefers daneben.
* **Anti-Xray gibt es je Welt.** `erze_antixray` schaltet es in einer eigenen
  `paper-world.yml` der Welt `camflytest` ein, bevor `testwelt an` sie lädt, und
  nimmt die Datei danach wieder weg: In der Hauptwelt sähen die anderen Proben
  eingeschlossene Erze sonst nie.
* **`/fill` und `/setblock` melden keine Änderung.** Der Test der Erze baut
  seine Höhlen damit vor dem Start des Cam-Modus - das Plugin sieht sich die
  Chunks bei jedem Start neu an, in einem laufenden Flug fiele ein solcher
  Umbau erst nach fünf Minuten auf.

* **Die Daten des Spiels stecken im Download von Paper nur als Patch.**
  Lesbar sind sie erst im Jar, das Paperclip beim ersten Start daraus
  zusammensetzt, `server/versions/26.2/paper-26.2.jar`. Fehlt es, setzt der
  Schritt `names` es mit `-Dpaperclip.patchonly=true` zusammen, ohne einen
  Server zu starten; der Server findet es danach fertig vor. Das von 26.4,
  das nur `names` braucht, setzt er in einem eigenen Ordner zusammen,
  `spiel-26.4/versions/26.4/paper-26.4.jar` - im Ordner des Servers läge es
  ihm nur im Weg.
* **`difficulty peaceful`** wird gesetzt, sonst erschlägt ein Zombie den Bot und
  das Plugin verweigert danach `/cam` wegen der `cam-safety`-Sperre. Die
  Schwierigkeit gilt je Welt: `strukturen` setzt sie im Nether selbst, sonst
  erschlägt dort manchmal ein Witherskelett den Bot.
* **`camera-particles.particles-per-tick: 0`** wird in die Testkonfiguration
  geschrieben. Die Partikel eines Cam-Spielers mischten sich sonst unter die,
  die der Test von `/cam trail` beim Bot zählt.
* **Auf eine leere Tab-Vervollständigung antwortet der Server gar nicht.**
  Die Bot-Aktion `tab` wartet deshalb höchstens 2,5 Sekunden und nimmt keine
  Antwort als leere Liste.
* **Das Partikelpaket liest der Bot nur bis vor den Partikel.** Ort, Menge und
  das Flag für die Sichtweite stehen davor, dahinter die Nummer des Partikels
  und seine Daten - und die Nummern vergibt 26.1 anders als 26.2. Früher starb
  jeder Bot daran. Die Bot-Aktion `particles` gibt zurück, was angekommen ist.
* **`teleports.command: false`** steht ebenso in der Testkonfiguration. Die
  Abschnitte stellen die Kamera mit `/tp` an ihren Platz, und mit der
  Voreinstellung `true` wäre sie danach keine Kamera mehr. Nur der
  Teleporttest schaltet den Schalter für sich ein und am Ende wieder aus.
* **Der Bot-Name steht fest im Skript.** Über `BOT_NAME=... nohup ...` geht die
  Variable verloren, der zweite Bot joint als „TestBot" und kickt den ersten mit
  `duplicate_login`.
* **`/fillbiome`** verträgt höchstens 32768 Blöcke, und y muss in die Welt
  passen. Der Boden der Flachwelt liegt bei -64, `~-8` bei y=-60 geht schief;
  das Skript rechnet die Grenzen deshalb aus und deckelt sie.
* **`bot.entity.position` ist die Sicht des Clients** und läuft optimistisch
  voraus. Die Wahrheit holt das Skript mit `/data get entity @s Pos`.
* **Fliegen im Cam-Modus** geht über `bot.creative.startFlying()` und eine
  eigene Schleife in `fly`, im selben Schritt wie `bot.creative.flyTo()`: ein
  halber Block alle 50 ms. `flyTo` selbst lässt sich nicht abbrechen - hält
  das Plugin die Kamera an einer Grenze fest, kommt es nie an und zieht den
  Bot auch nach dem Timeout weiter zu seinem alten Ziel, gegen jeden späteren
  Flug und jedes `/tp`. Die eigene Schleife hört am Timeout auf.
* **Kein `pkill -f`.** Steht das Muster in der eigenen Kommandozeile, schießt es
  die eigene Shell ab. Das Skript merkt sich stattdessen die Prozessgruppe und
  beendet den Server erst über `stop` auf der Konsole, dann über die Gruppe.
* **`target/` ist nicht eingecheckt**, er steht in `.gitignore`. Was
  `mvn package` dort ablegt, landet also nie im Commit, und das Skript muss
  hinterher nichts zurücksetzen. Das gebaute Jar kopiert es nach
  `artifacts/`, damit auch ein Lauf ohne den Schritt `build` eines findet.
* **Ausgabeordner werden geleert**, bevor neu übersetzt wird - sonst verdeckt
  eine alte Klassenkopie die frisch gebaute.
* **Hunger braucht eine Schwierigkeit über `peaceful`.** Dort nimmt der
  Server vom Balken gar nichts weg, der Hungertest liefe ins Leere. Er stellt
  deshalb für sich auf `easy` und danach wieder zurück; Monster kommen dabei
  keine, das Spawnen ist ohnehin aus.
* **Die Sättigung liegt auf dem Testserver bei knapp 20**, nicht bei den 5
  eines frisch gespawnten Spielers - `peaceful` füllt sie die ganze Zeit mit
  auf. Ein Hungereffekt muss sie erst aufbrauchen, ehe der Balken selbst
  fällt: zwei Sekunden auf Stufe 255 reichten dafür nicht, fünf reichen.
* **Der Hunger wird serverseitig gelesen**, über `/data get entity @s
  foodLevel` und die beiden Nachbarwerte. Der Client kennt nur den Balken,
  Sättigung und Erschöpfung stehen allein auf dem Server.
* **Der Heiltest läuft zweimal**, weil von selbst auf zwei Wegen Leben
  nachwächst und das Plugin beide abfangen muss: in `peaceful` jede Sekunde
  ein halbes Herz (Grund `REGEN`), in `easy` schnell aus der Sättigung
  (`SATIATED`) und danach langsam über den vollen Balken. Geprüft wird auf
  Gleichstand, ein einziges halbes Herz reicht also zum Durchfall - der
  Durchgang in `easy` braucht deshalb keinen großen Abstand, nur Sättigung
  und einen vollen Balken. Die holt er sich vorher mit dem
  Sättigungseffekt, der nur greift, solange der Balken nicht voll ist.
* **Erst verletzen, dann warten.** `/damage` setzt die `cam-safety`-Sperre in
  Gang, fünf Sekunden lang geht danach kein `/cam`. Der Heiltest legt seine
  Gegenprobe genau in diese Wartezeit. Wie viel Schaden, das rechnet er aus
  dem aus, was der Bot noch hat: ein fester Wert erschlägt ihn, sobald ein
  Durchgang auf den anderen folgt.
* **Zwei „partial packet"-Warnungen beim Login** sind harmlos.
* **Das Mausrad ist für den Server nur ein neuer Platz in der Hotbar.** Der
  Bot dreht es mit `setQuickBarSlot`: von 0 auf 8 heißt schneller, auf 1
  langsamer. Das Plugin lässt den Platz auf dem Server bei 0; vor jedem Dreh
  setzt sich der Bot deshalb selbst wieder auf 0, falls er die Antwort des
  Servers nicht übernommen hat. Die Geschwindigkeit steht unter
  `abilities.flySpeed` als die Hälfte dessen, was Bukkit `setFlySpeed`
  nennt: 0.05 ist normal.
* **Die Töne liest der Test aus den Paketen**, die beim Bot ankommen
  (`sound_effect`, `entity_sound_effect`), als Text des ganzen Pakets: Wo der
  Name des Tons darin steht, hängt an den geflickten Paketdaten.
* **Der Absturztest beendet den Server mit `SIGKILL`** und startet ihn neu,
  dreimal; vorher schreibt `save-all` den Bot jedes Mal so auf die Platte,
  wie er im Cam-Modus ist. Der Neustart beginnt ein neues `server.log`, das
  alte prüft der Test deshalb vorher auf Fehler des Plugins. Er steht ganz
  am Ende, weil der Neustart auch die Konfiguration des Testservers
  zurücksetzt.
* **Das Leuchten des Cam-Modus fragt der Test in den Daten des Bots**:
  `Glowing:1b` ist das Leuchten, das ein Plugin setzt (der Effekt Leuchten
  steht nicht dort), und die Notiz dazu steht unter
  `BukkitValues."camfly:glowing-before-cam"`. Beides wird erst im Cam-Modus
  gefunden, bevor nach den Abstürzen gefragt wird, ob es weg ist.
* **Welches Item der Bot hält, fragt der Test den Server**, mit
  `/execute if data entity @s {Inventory:[...]}`. Die Itemliste von
  mineflayer stammt aus 26.1 und nennt manche Items anders, einen Kopf etwa
  „mutton“.
* **Die Taste zum Tauschen der Hände** schickt die Bot-Aktion `swap_hands`
  als Paket, wie der echte Client es auch mit leeren Händen tut. Die Taste
  im Hinweis der Action-Bar kommt als Keybind; mineflayer schreibt ihn als
  Namen, `key.swapOffhand`, und genau der wird geprüft: Die Konstante
  `Keybinds.SWAP_HANDS` der Chat-Bibliothek heißt `key.swapHands`, und den
  Namen kennt der Client nicht.
* **Kein Test setzt den Spielmodus des Bots, um ihn zurückzustellen.**
  `/gamemode` nimmt ihm dabei das Fliegen, und ohne Flug fällt er etwa im
  Interaktionstest vom Happy Ghast. Wer den Spielmodus braucht, liest den,
  den er gerade hat.
* **Die Bossbars liest der Bot aus den `boss_bar`-Paketen**, den Titel als
  Text des ganzen Titels wie bei den Tönen; die Bot-Aktion `bossbars` gibt
  die zurück, die gerade zu sehen sind. Ihre Einteilung steht dort unter
  `dividers`, als Nummer und nicht als Zahl der Abschnitte: 0 keine, 1
  sechs, 2 zehn, 3 zwölf, 4 zwanzig - so steht es im Paket.
* **Den Titel eines Fensters gibt `window_slots` als Text**, ohne Farben,
  die Namen und Zeilen der Items dagegen als Textbausteine (`item_text`).
  Seit mineflayer 4.39.1 ist der Titel eine `ChatMessage`, davor war er der
  Textbaustein aus dem Paket; als JSON stand von der `ChatMessage` nur ihr
  Innenleben da, in dem `item_text` nichts fand. `npm install` holt
  mineflayer in der neuesten Fassung, ohne feste Version.
* **Vier Tests melden den Bot ab und wieder an**: der Akku, der dazwischen
  die Datei des Bots unter `playerdata/stats/` löscht - solange er online
  ist, hält das Plugin sie im Speicher -, der Akku noch einmal für die
  Bossbar nach dem Betreten, die Wartezeit von `cooldown`, deren Bossbar
  nach dem Betreten wiederkommen muss, und die alte Absturzdatei, die nur
  beim Betreten gelesen wird.
* **Der Akku rechnet mit dem Laden, das gerade gilt.** Was er hält, steht
  nur als Ladestand mit der Zeit dazu fest; was seither dazukam, rechnet
  das Plugin bei jeder Frage mit `recharge-per-second` aus, wie es jetzt in
  der Datei steht. Stellt der Test das Laden von 100 auf 0.01 um, gilt der
  langsame Wert rückwirkend ab dem letzten Flug oder Abmelden: Was danach übrig ist, sind
  ein paar Sekunden, kein voller Akku. Der Test der Akku-Ablage braucht
  deshalb für einen Start nur eine Sekunde.
* **Einen Spieler nennt mineflayer nicht `player`.** Die Arten kommen aus
  den Daten von 26.1, und dort steht unter der Nummer, die 26.2 einem
  Spieler gibt, `fishing_bobber`. Wer einen Spieler schlagen will, zielt
  deshalb nach dem Platz (`at` mit kleinem `radius`), nicht nach der Art.
* **Die Herzen sind auf dem Testserver in zwei, drei Sekunden wieder voll.**
  `peaceful` hält die Sättigung bei knapp 20, und aus ihr heilt der Server
  ein halbes Herz alle paar Ticks. Der Test von `body.health-visible` stellt deshalb
  `natural_health_regeneration` für sich ab, sonst stünde der Bot schon vor
  dem Start des Cam-Modus wieder mit vollen Herzen da.
* **Der Sperrtest löscht `plugins/CamFly/playerdata/bans.yml`** (und eine alte
  `plugins/CamFly/bans.yml` von vor dem Umzug), vorher und nachher.
  Die Sperren bleiben sonst über einen Neustart hinweg stehen, und ein
  abgebrochener Lauf ließe den zweiten Spieler gesperrt zurück.
* **Der zweite Spieler meldet sich an, wo ihn der letzte Lauf zurückließ**,
  auch in der Luft. Fällt er von dort, nimmt er Fallschaden, und
  `cam-safety` sperrt `/cam` fünf Sekunden lang. `zuschauer_cam_an` stellt
  ihn deshalb auf seinen Platz und versucht es nach dieser Zeit noch einmal.
* **Der feindliche Mob im Angriffstest ist ein Wüstenzombie ohne KI.** In
  `peaceful` verschwindet jeder feindliche Mob sofort, der Test stellt den
  Server dafür auf `easy`. Ohne KI greift er niemanden an, und anders als
  ein Zombie brennt ein Wüstenzombie in der Mittagssonne nicht ab, ehe der
  Bot ihn schlägt.
* **Die Herzen über dem Körper sind Bilder, keine Zeichen.** Auf Paper
  schreibt das Plugin sie als Komponenten mit `atlas` und `sprite`, und
  `/data get entity ... text` zeigt sie genau so,
  `{atlas: "minecraft:gui", sprite: "minecraft:hud/heart/full"}`. Der Test
  zählt deshalb `hud/heart/full`, `half` und `container` im Text. Die
  Zeichen aus der Sprachdatei kommen nur auf Spigot vor, und das prüft
  der Testserver nicht. Mit `health-show-missing` stehen zwei TextDisplays
  an derselben Stelle; der Test fragt sie über `default_background`
  einzeln ab: Das hintere hat den Hintergrund und den Namen, das vordere
  keins von beiden. Ob das
  vordere im Bild wirklich vor dem hinteren liegt, sieht der Bot nicht -
  er zeichnet nichts.
* **Für `afk.end` steht der Bot im Cam-Modus einfach still.** mineflayer
  schickt dann keine neue Position und keinen neuen Blick, und Paper meldet
  ohne Änderung kein `PlayerMoveEvent`. Bewegt sich der Bot, fliegt er alle
  paar Sekunden einen halben Block auf und ab.
* **Vom Happy Ghast herunter, bevor er weggeräumt wird.** Steht der Bot noch
  auf ihm, fällt er sechs Blöcke tief, und `cam-safety` sperrt `/cam` fünf
  Sekunden lang - im Interaktionstest fiel das nur nicht auf, solange der Bot
  zufällig fliegen durfte. Der Test stellt ihn deshalb erst auf den Boden.
* **Die Nachtsicht hängt am Licht am Auge**, das die Tageszeit mitrechnet:
  mittags 15, um Mitternacht unter freiem Himmel 4. Der Test stellt die Zeit
  dafür mit `/time set` und am Ende wieder auf Mittag.
* **Tränke setzt der Test mit `/summon` ab**, einen Block über dem Ziel: der
  Trank fällt, zerschellt und wirkt vier Blöcke weit. Die Entitätstypen heißen
  `minecraft:splash_potion` und `minecraft:lingering_potion`;
  `minecraft:potion` gibt es nicht mehr. Genommen wird Langsamkeit - sie tut
  niemandem weh und legt damit die `cam-safety`-Sperre nicht an, die jeder
  Schaden auslösen würde.
* **Die Wolke eines verweilenden Tranks braucht einen Moment** und fragt dann
  etwa jede Sekunde neu nach, wer in ihr steht. Der Test wartet deshalb nach
  jedem Wurf drei Sekunden - das deckt beim Splash die sofortige Wirkung und
  bei der Wolke gleich mehrere Runden ab.
* **Beim verweilenden Trank auf den Körper wird nur geprüft, dass der
  Cam-Modus endet.** Ob die Wirkung danach am Spieler hängt, sagt nichts
  mehr: Er steht nach dem Ende wieder bei seinem Körper und damit mitten in
  der Wolke, die ihn dann ganz regulär erwischt.
* **Der Rüstungsständer nimmt von Tränken nichts an**, das Mannequin in ihm
  sehr wohl. Über das läuft der Treffer auf den Körper, bei beiden
  Körpertypen.
* **Zum Trankstest stellt der Test den Bot zwölf Blöcke weg**, per `/tp` und
  nicht im Flug. Steht er bei seinem Körper, benetzt ein Trank beide auf
  einmal, und die Probe sagt nicht mehr, wen von beiden er getroffen hat. Ein
  Flug blieb dabei schon am Boden hängen: Der Bot stand auf einem
  Trampelpfad, 1/16 tiefer als das Gras daneben, stieß beim waagerechten Flug
  mit den Füßen an den ersten Grasblock, und der Server setzte ihn bei jedem
  Schritt zurück („moved wrongly"). Er blieb neben seinem Körper stehen, und
  sechs Proben fielen durch, ohne dass das Plugin etwas falsch gemacht hätte.
  Ob er weit genug weg steht, prüft der Test deshalb, bevor er wirft.
  Gestellt wird er auf die Höhe eines ganzen Blocks, nicht höher: Die Wolke
  eines verweilenden Tranks liegt nur einen halben Block hoch über dem Boden,
  und einen Block darüber geht sie auch ohne das Plugin an ihm vorbei.
* **Den Treffer auf den Körper prüft der Test am Spielmodus**, nicht an der
  Meldung: `adventure` heißt im Cam-Modus, alles andere heißt beendet. Die
  Meldung `body-got-effect` wird zusätzlich geprüft, samt dem Effekt, den sie
  benennen soll.
* **Was den Körper getroffen hat, prüft der Test an der Meldung.** Sie kommt
  erst, wenn der Cam-Modus schon vorbei ist, und sagt damit beides. Der Amboss
  fällt dabei wirklich auf den Körper, Kaktus und Golem kommen über `/damage`:
  Ob ein echter Kaktus den Körper piekst, hängt daran, wo er auf den Bruchteil
  eines Blocks genau steht. Das Plugin liest ohnehin nur die Schadensart und
  wer hinter dem Treffer steht, und beides setzt `/damage` genauso.
* **Der Amboss fällt mit `CancelDrop:1b`.** Sonst bliebe er als Block dort
  liegen, wo der Körper stand - genau dort, wohin der Bot zurückkommt, sobald
  der Cam-Modus endet.
* **`start-with-effects` stellt der Test selbst um**, in der
  Konfigurationsdatei des Servers und mit `cam reload` von der Konsole; am
  Ende steht wieder `positive` da. Die Voreinstellung wird nicht gesetzt,
  sondern nachgesehen - so fällt auf, wenn in der ausgelieferten Datei etwas
  anderes steht.
* **Als schädlicher Effekt dient Langsamkeit, nicht Gift.** Gift macht
  Schaden, und dann stünde die `cam-safety`-Sperre vor der Ablehnung, um die
  es geht.
* **Die Wolke eines verweilenden Tranks räumt der Test weg**, bevor er `/cam`
  startet. Sie legt die Langsamkeit sonst sofort wieder auf, und mit
  `start-with-effects: positive` käme der Bot damit nicht mehr in den
  Cam-Modus.
* **Rechte des Bots:** `/cam` darf er ohne op, das ist Standardrecht. Für
  `/fillbiome` und `/data` wird er im Testlauf zum Operator gemacht - erst
  danach, damit das Standardrecht vorher wirklich geprüft wird.
* **Die Testkonfiguration kommt aus `src/main/resources/config.yml`**, nicht
  aus `target/classes`. Dort läge die Fassung vom letzten Bauen, womöglich
  eine alte, und ein Lauf ohne den Schritt `build` prüfte das Plugin dann
  gegen eine Konfiguration, in der die neuen Schlüssel fehlen. Das sieht nach
  kaputtem Plugin aus und ist keines. Maven kopiert die Datei ohnehin nur,
  ersetzt wird darin nichts. Die Sprachdatei `lang/en.yml` kommt genauso aus
  `src/main/resources` und wird bei jedem Lauf neu hingelegt: Das Plugin legt
  sie selbst nur an, wenn sie fehlt, und was ein abgebrochener Lauf an ihren
  Schaltern gedreht hat, bliebe sonst stehen.
* **Die Abschnitte gehen von einer Grundstellung aus**, nicht von jeder
  Voreinstellung: `GRUNDSTELLUNG` im Skript setzt vor dem Start zurück, was die
  `config.yml` inzwischen anders mitbringt - `max-distance-mode: fixed` mit 100
  Blöcken, `body.type: armorstand`, `after-attack` aus, die Höhlen-Biome verboten
  und so weiter. Darauf stellt auch jeder Abschnitt am Ende zurück. Bringt eine
  neue Voreinstellung Abschnitte zum Stolpern, gehört der alte Wert dorthin.
  Was voreingestellt ist, sehen die Abschnitte dann in der mitgelieferten Datei
  nach (`quelle_config`), nicht in der des Testservers (`ausgeliefert`). Die
  `config.yml` ohne jede Änderung fährt der Abschnitt `auslieferung`.
* **Der Cam-Modus läuft voreingestellt im Abenteuermodus**, nicht in Kreativ -
  Kreativ steht nur zwei Ticks lang da, eine Runde der Welt. Der Portalvorgang dauert dort
  deshalb die vollen 80 Ticks; die Abkürzung auf einen Tick gilt nur für Unverwundbare,
  also Kreativ und Zuschauer. Der Portaltest wartet auf jede Reise sechs
  Sekunden. Umstellen lässt sich der Modus mit `camera-mode.gamemode`.
  Die übrigen Abschnitte lassen die Voreinstellung stehen und erkennen den
  laufenden Cam-Modus an mehreren Stellen an `gameMode == "adventure"`. Nur
  `gamemode_checks` stellt den Schlüssel um und setzt ihn in seinem `finally`
  wieder auf `adventure` zurück - liefe ein anderer Abschnitt dazwischen,
  prüfte er gegen den falschen Modus.
* **Nach jedem Anlauf am Portal liegt eine Portalsperre von 100 Ticks auf dem
  Spieler**, die das Plugin selbst setzt. Wer sie nicht abwartet, steht beim
  nächsten Anlauf in einem Portal, das gar nichts mehr tut - und solange er
  darin stehen bleibt, läuft sie nicht einmal ab, sie wird jeden Tick neu
  aufgezogen. Der Test verlässt deshalb nach jedem Anlauf den Cam-Modus, das
  setzt ihn an seinen Körper und damit aus dem Portal heraus, und wartet.
* **`cam reload` wirft jeden Kamera-Spieler aus dem Cam-Modus** -
  `reloadPlugin` ruft für jeden `exitCameraMode` auf. Nach jeder Umstellung
  der Konfiguration muss der Bot also erst wieder hinein, sonst geht er ganz
  regulär durch das Portal und die Probe sagt nichts über das Plugin aus.
  Jeder Anlauf des Portaltests stellt den Cam-Modus deshalb selbst sicher.
* **`cam reload` leert das Gemerkte über gesperrte Portale.** Zwischen dem
  Anlauf, der ein Portal sperrt, und dem, der die Sperre prüft, darf deshalb
  nichts an der Konfiguration gedreht werden: Jede Umstellung braucht danach
  erst wieder einen Anlauf, der die Sperre neu anlegt.
* **Wo ein Portal drüben herauskommt, steht erst nach der Reise fest.** Der
  Test geht deshalb einmal hinüber, ehe er drüben etwas umbaut - vorher weiß
  er gar nicht, wo er das Biom setzen müsste.
* **Die Testwelt bleibt zwischen zwei Läufen stehen.** Was ein Lauf drüben
  gesetzt hat, findet der nächste wieder vor - ein abgebrochener Lauf kann
  sogar den Bot im Nether zurücklassen. Der Portaltest setzt das Biom drüben
  deshalb vor der ersten Reise selbst, holt den Bot nötigenfalls heim und
  räumt am Ende wieder auf. Wer ganz von vorn anfangen will, löscht
  `~/camfly-testenv/server/world`; der Server legt sie neu an.
* **Die Testwelt hat einen festen Startwert (`level-seed`).** Mit einem
  zufälligen stand manchmal ein Dorf neben den Testplätzen, und wer darin
  wohnt, schob Bot und Körper weg: Der Grenztest fiel dann durch, ohne dass am
  Plugin etwas war. Mit diesem ist das nächste Dorf über 300 Blöcke weit.
* **Die Grasschicht um den Startplatz legt der Test zu Beginn neu.** Ein Lauf
  fängt dort an, wo der letzte aufgehört hat, und findet vor, was dort im
  Boden steckt. Die Flachwelt erzeugt Dörfer, und deren Wege sind
  Trampelpfade (`minecraft:dirt_path`), genau in der Grasschicht bei y=-61
  und 1/16 niedriger als das Gras. Kein Abschnitt setzt welche - nachgesehen
  nach einem ganzen Lauf -, aber führt ein Dorfweg am Startplatz vorbei,
  steht der Bot auf ihm bei y=-60,0625, und ein waagerechter Flug von dort
  stößt an jeden Grasblock. Dazu kommt das Loch, das das Abräumen des
  Portalrahmens aus dem Portaltest in der Grasschicht hinterlässt.
  `boden_ebnen` füllt deshalb die Lage bei y=-61 von 16 Blöcken westlich und
  nördlich bis 32 östlich und südlich des Startplatzes mit Gras und stellt
  den Bot mitten auf einen Block. Weiter geht es nicht: Bei
  `view-distance=2` hält der Server nur zwei Chunks um den Bot sicher
  geladen, ohne Spieler gar keinen, und `/fill` braucht sie geladen.
* **Der Portaltest rundet die Startstelle ab, wie alle anderen Abschnitte.**
  Mit `int()` schnitt er unter null zur falschen Seite ab: Sein `heim` lag
  einen Block östlich oder südlich neben dem Bot, und dorthin stellt er ihn
  am Ende. Der nächste Lauf fing dann dort an, jeder einen Block weiter - so
  kann ein Lauf auf einem Dorfweg beginnen, neben dem der vorige noch auf
  Gras stand.
* **`allow-flight=true` steht in den Server-Einstellungen.** Sonst wirft der
  Anticheat den Bot mit „kicked for floating too long" hinaus, sobald er
  zwischen zwei Anläufen ein paar Sekunden ohne Cam-Modus in der Luft steht.
* **Wo eine Reise durch ein Portal herauskommt, sucht sich der Server aus:**
  das nächstgelegene Portal, und wo keines steht, baut er eines. Der Test
  verlässt sich deshalb nicht darauf, zweimal an derselben Ecke zu landen -
  landet der Bot in einem erlaubten Biom, nimmt er die Stelle in das verbotene
  hinein und versucht es noch einmal.
* **Die Chunks drüben hält der Test mit `/forceload` fest.** Ohne einen
  Spieler im Nether fallen sie weg, und `/fill` und `/fillbiome` brauchen sie
  geladen.
* **Der Test des unbewachten Körpers kommt ohne `/forceload` aus.** Er
  prüft gerade, dass das Plugin den Chunk des Körpers selbst geladen hält,
  und ein `/forceload` hielte ihn auch ohne das Plugin. Der Körper steht
  deshalb auf dem Dach des Nethers bei y=128: Die oberste Lage ist dort immer
  Grundgestein, der Bot steht darauf ohne `/fill`. Ob der Chunk entladen
  wäre, fragt der Test nach 30 Sekunden in der Overworld mit `/execute if
  loaded` - Paper lässt einen Chunk ohne Spieler erst nach einer Weile los.
  Aufgeräumt wird erst, nachdem der Bot wieder hingegangen ist: Was stehen
  geblieben ist, liegt in einem Chunk, den sonst niemand lädt, und `/kill`
  käme nicht an.
* **Verbotene Strukturen prüft der Abschnitt `strukturen` an einer echten
  Netherfestung**, mit den Listen, die das Plugin mitbringt. `/place structure`
  hilft dafür nicht: Es stellt die Blöcke hin, aber die Welt weiß danach
  nichts von einer Struktur. Die Festung sucht `/locate`, und ob ein Block zu
  einem ihrer Bauteile gehört, sagt das Spiel selbst mit `location_check`.
  Wichtig ist die letzte Reihe eines Bauteils: Der Server gibt seine Boxen
  vom ersten bis zum letzten Block an, eine `BoundingBox` endet aber vor ihm.
  Ohne die Reihe dazu (`CamAreaRules.wholeBlocks`) stand zwischen zwei Gängen
  ein Spalt offen, und von einem Waldanwesen gut ein Drittel der Räume.
* **Für `teleports.plugin` bringt der Server ein Hilfsplugin mit,
  `CamFlyTpaHelfer`.** Vanilla `/tp` meldet sich als Befehl, ein tpa-Plugin
  teleportiert über `player.teleport()` und meldet sich als Plugin - ohne ein
  zweites Plugin ließe sich das gar nicht prüfen. Der Schritt `server` baut
  es aus dem Quelltext im Skript gegen paper-api; ohne den Schritt
  `paperapi` fehlt es, und die Proben dazu fallen mit diesem Hinweis durch.
  Von der Konsole: `plugintp <spieler> <zu-spieler>` oder
  `plugintp <spieler> <x> <y> <z>`. Es merkt sich vorher, wo der Spieler ist,
  und `plugintp <spieler> zurueck` bringt ihn dorthin, wie `/back` von
  EssentialsX, dessen Methoden dafür es hat und als das es dem Server gilt
  (`provides`). `plugintpa`, `plugintpahere` und `plugintpja` tun, was dort
  `/tpa`, `/tpahere` und `/tpaccept` tun: Sie suchen erst den Boden unter dem
  Ziel und rufen vorher dieselben Ereignisse wie das echte Plugin.
  `plugintpa <spieler> offline` ist ein `/tpa`, dessen Ziel beim Warten ging. Dazu kann es, was sonst nur andere
  Plugins tun: `testfrost <spieler> <ticks>` setzt den Frost,
  `testbelagerung <x> <y> <z>` lässt einen Zombie kommen wie das Spiel bei der
  Belagerung eines Dorfs, `testwach <spieler> <ticks>` sagt, wie lange er nicht
  geschlafen hat, `testfliegen <spieler> an|aus`, ob er fliegen darf wie mit
  `/fly` von EssentialsX, `testwither <spieler> an|ziele|frage` stellt einen
  ruhenden Wither auf, dessen Seitenköpfe ihn im Ziel haben, `testsinken <spieler> <weit>` gibt `/cam` für ihn in dem Tick
  ein, in dem er so weit sank, `testtod <spieler>` bringt mit `setHealth(0)` um - Schaden erreicht einen
  Kamera-Spieler nicht -, `testtodabbruch an|aus` wendet jeden Tod ab,
  `testtoddrop an|aus` legt jedem Toten eine
  Nautilusschale in die Drops, `testspawnsperre an|aus` verbietet Plugins
  Mannequins und Rüstungsständer wie WorldGuard mit `mob-spawning: deny`, und
  `testtreffercam <spieler>` trifft das Mannequin am Körper und lässt ihn im
  nächsten Tick `/cam` tippen, solange der Treffer noch zu ihm unterwegs ist.
  Außerdem: `testtpsperre an|aus` lehnt jeden Teleport durch ein Plugin ab
  wie ein Kampf-Plugin, `testreiter <spieler>` setzt ihm einen
  Rüstungsständer als Passagier auf, mit `schild` dahinter eine Schrift, `testkoerperweg <spieler>` räumt
  Mannequin und Rüstungsständer an ihm mit `remove()` weg wie ein Plugin gegen
  Lag, `testgottmodus an|aus` lehnt jeden Schaden an Spielern ab,
  `testfeuerhieb <spieler>` trifft das Mannequin an ihm mit einem Schwert mit
  Verbrennung, und `testmodusinventar an|aus` gibt jedem Spielmodus ein
  eigenes Inventar, eigenen Hunger und eigene Effekte wie PerWorldInventory in
  seiner Voreinstellung.
  Dazu `testbehalten an|aus`, das jeden Toten auf `HIGHEST` sein Inventar
  behalten lässt wie ein Plugin für keepInventory je Welt oder Recht,
  `testkoerperschutz an|aus`, das Mannequins und Rüstungsständer vor Schaden
  und Wurftränken schützt wie ein Schutzgebiet, `testgiftpfeil <x> <y> <z>`,
  das einen Giftpfeil auf das Mannequin dort schießt, und
  `testmelder an|aus`, das im Chat sagt, wenn ein Fahrzeug Schaden nimmt oder
  ein Rahmen oder Bild abgerissen wird und niemand es abhält, und auf `LOW`,
  wenn ein Klick auf einen Block bis dahin nicht abgehalten ist.
  Wie EssentialsX tun `testhut <spieler>`, das ihm vom Kopf nimmt, was dort
  sitzt, in die Taschen (`/hat remove`), `testschild <spieler>`, das vor einem
  seiner Schilder fragt, ob er es benutzen darf, `testtempo an|aus`, das
  Flug- und Lauftempo nach jedem Weltwechsel zurückstellt - mit
  `testtempo <spieler> <tempo>` läuft er so schnell -, und
  `testessentials an|aus`: vier Sekunden nach einem Teleport durch ein Plugin
  oder einen Befehl kein PvP, und wer fliegt, fliegt auch in der anderen Welt.
  `testessentials <spieler>` sagt, ob ihn das gerade schützt, und mit
  `testmodusflug an|aus` fliegt, wer fliegt, auch nach einem Wechsel des
  Spielmodus weiter (`gamemode-change-preserve-flying: true`).
  `testweltmodus an|aus` stellt wie Multiverse-Core jeden, der in eine Welt
  kommt, einen Tick später auf Überleben, `testflugzone <spieler>
  region|plot|kreativ|abenteuer|flugverbot|aus [abstand]` lässt ihn vier Blöcke um sich fliegen und
  merkt sich wie WorldGuard ExtraFlags oder PlotSquared, ob er es ohne die Zone
  darf - `kreativ` und `abenteuer` geben ihm stattdessen diesen Spielmodus, wie
  WorldGuard mit `game-mode: creative`, in `flugverbot` fliegt keiner, und mit einem Abstand liegt die Zone so weit östlich -, und
  `testsperrzone <x>|aus` schickt jeden Schritt über dieses x in die Mitte des
  Blocks davor und weist jeden Teleport dorthin ab, wie WorldGuard mit
  `entry: deny` - mit `teleport` hinter dem x teleportiert es den Spieler
  mitten im Schritt zurück, wie PlotSquared, mit `nur <spieler>` gilt es nur ihm.
  Und `testmobhieb <x> <y> <z> <art>`: Ein Mob dieser Art trifft das Mannequin
  dort mit `attack()`, so wie sein eigener Angriff es täte - `cave_spider`,
  `bee`, `wither_skeleton`, `husk` -, oder ein `wither_skull` und ein
  `shulker_bullet` fliegen darauf zu; `wither_skull_daneben` schlägt neben
  ihm in den Boden, sodass ihn nur die Explosion trifft.
  `testwelt an|aus|speichern` lädt eine zweite, leere Welt und entlädt sie
  wieder - mit `speichern` steht danach auf der Platte, was in ihr war -, und
  `testpapagei <spieler>` setzt ihm einen zahmen Papagei auf die Schulter.
  Ändert sich das Hilfsplugin, laufen alle Abschnitte.
* **Gift, Wither und Hunger eines Mob-Treffers gibt es erst ab `normal`.**
  Höhlenspinne, Biene und Witherschädel vergiften auf `easy` gar nicht, der
  Abschnitt `mobtreffer` stellt deshalb für sich auf `normal` und danach
  wieder zurück, mit `mob_griefing` aus, damit der Witherschädel kein Loch
  in die Welt sprengt. Die Kamera wartet dabei abseits: Ein Geschoss träfe
  sonst sie statt des Körpers.
* **Der Fallschaden des Schlägers zählt im Abschnitt `schlaeger` zehnfach.**
  Ein Streitkolben, der von oben trifft, fängt den Fall ab; einer, dessen
  Schlag nicht durchgeht, nicht. Aus 3,4 Blöcken wären das sonst ein, zwei
  halbe Herzen Unterschied, mit `fall_damage_multiplier` 10 sind es gut vier.
* **Wer zur Kamera teleportiert wird, bekommt vorher Sanften Fall.** Die
  Kamera steht sechs Blöcke hoch. Käme er bei ihr in der Luft an statt beim
  Körper, fiele er ohne den Effekt in einer Sekunde herunter und stünde bei
  der Frage ohnehin am Körper - die Probe bestand so auch ohne das Plugin.
  Gefragt wird deshalb eine halbe Sekunde nach dem Teleport.
* **`nether` steht zweimal in der Konfiguration**, unter `portals` und unter
  `cam-area.dimensions`. `set_option` nimmt dafür einen Abschnitt entgegen,
  sonst träfe das Muster beide Zeilen auf einmal. Genauso bei `actionbar-on`
  und `actionbar-off`, die als Text unter `messages` in der Sprachdatei und
  als Schalter unter `message-settings` stehen: Die Schalter setzt der Test
  mit dem Abschnitt `message-settings`.
* **Die Konfiguration steht in mehreren Dateien im Ordner `plugins/CamFly/config`**
  (seit `config-version: 4`): das Menü in `menu.yml`, die Töne in
  `sounds.yml`, die Schalter der Meldungen in `message-settings.yml`, die
  Texte in `lang/en.yml`, alles andere in der `config.yml`. `playerdata`,
  `logs` und `backups` stehen daneben, nicht darin; `konfig_ordner(env)` ist
  der Ordner. `set_options` schreibt jeden Abschnitt in seine
  Datei (`datei_von`), alle in einer Runde mit nur einem `cam reload`, und
  `server_option` liest ihn dort. Ein Schlüssel ohne Abschnitt wird erst in
  der `config.yml` gesucht, dann in `menu.yml` und `sounds.yml`. Ein Text wie
  `player.name-format` braucht immer den Abschnitt `messages`. Der Testserver
  bekommt jede dieser Dateien bei jedem Start frisch aus `src/main/resources`;
  was ein früherer Lauf noch direkt in `plugins/CamFly` liegen hat, geht.
* **Der Test des Menüs stellt `menu.yml` und `config.yml` wieder her.** Ein
  `menu.access: false` aus einer alten Datei macht der Updater zu `command`
  und schaltet dabei in der `config.yml` jeden Teil aus, den das Menü
  anbot - die Dateien werden zusammen ergänzt. Stellte der Test nur die
  `menu.yml` zurück, liefen die Abschnitte danach ohne Foto-Modus, Zeit und
  Wetter.
* **`cam_on` und `cam_off` richten sich nach der letzten Zeile im Chat.** Die
  Action-Bar wiederholt „Cam mode activated" alle zwei Sekunden. Kommt eine
  Wiederholung kurz vor dem Ausschalten an, steht sie neben „Cam mode ended"
  im selben Fenster. Zählte jede Zeile, hielte der Test das Ausschalten für
  missglückt, und ein zweites `/cam` schaltete den Cam-Modus wieder ein - die
  Probe danach fand ihn dann noch laufend vor. Auf die letzte Zeile ist
  Verlass: Nach der Antwort kommt keine Wiederholung der anderen mehr, das
  Plugin bricht die eine Zeile ab, sobald es die andere schickt. Den Server
  zu fragen geht hier nicht: Am Spielmodus ist der Cam-Modus nur bei
  `camera-mode.gamemode: adventure` zu erkennen, und der zweite Bot, den der
  Test des Spielernamens damit schaltet, hat kein op für `/execute`.
* **Die Schalter der Action-Bar prüft der Test am Spielmodus.** `camera-on`
  und `camera-off` sind in der ausgelieferten Datei aus; ohne Action-Bar sagt
  das Plugin zu `/cam` also gar nichts. Ob der Cam-Modus trotzdem läuft,
  fragt der Test mit `/execute if entity @s[gamemode=adventure]`.
* **Das Testportal entsteht aus `/fill` und einem `/setblock ... fire`** im
  ausgehöhlten Rahmen. Ob daraus wirklich ein Portal geworden ist, sieht der
  Test mit `/execute if block ... run say` nach - so beantwortet der Server
  auch die Frage, in welcher Welt der Bot gerade steht.
* **Jede Interaktionsprobe steht zweimal da**, einmal ohne Cam-Modus und
  einmal darin. Ohne die Gegenprobe sagte der Abschnitt nur, dass sich nichts
  gerührt hat - und das sagt er auch dann, wenn der Klick des Bots gar nicht
  erst ankommt. Fällt eine Gegenprobe durch, ist die Probe daneben nichts
  wert, und genau das steht dann auch in der Zusammenfassung.
* **Der Bot wird per `/tp` neben sein Ziel gestellt**, nicht hingeflogen. Wo
  er steht, entscheidet darüber, ob sein Klick überhaupt in Reichweite ist,
  und ein Teleport landet zuverlässig an derselben Stelle.
* **Abgebaut wird eine Blume, kein Stein.** Der Bot ist außerhalb des
  Cam-Modus im Überlebensmodus und schlägt Stein von Hand minutenlang; die
  Blume geht mit einem Schlag.
* **`activateEntity` und `activateEntityAt` schreibt das Skript selbst.**
  Beide drehen in mineflayer den Kopf weich (`lookAt` ohne `force`) und warten
  dabei auf den Physik-Tick - und dieses Warten hat den Bot schon hängen
  lassen, mit `TimeoutError: Keine Antwort auf activate_entity`. Der Abschnitt
  sieht deshalb einmal hart hin und schreibt das `use_entity`-Paket danach
  direkt; sein Inhalt ist derselbe. Jeder Klick des Bots steht außerdem in
  einem `Promise.race` mit hartem Timeout, damit eine Frage immer eine Antwort
  bekommt.
* **Ein Rechtsklick geht zweimal hinaus.** Der echte Client schickt erst die
  „interact at"-Fassung mit dem Trefferpunkt und dann die schlichte, und
  welche von beiden wirkt, hängt an der Entität: Der Rüstungsständer hängt an
  der ersten, das Boot an der zweiten. `activate_entity` schickt deshalb
  immer beide. Mit nur einer davon blieben im ersten Lauf genau diese zwei
  Gegenproben hängen, während Item-Rahmen und Kistenlore längst gingen.
* **Den fremden Rüstungsständer prüft der Abschnitt nicht.** Nicht, weil das
  Plugin ihn nicht abwiese, sondern weil der Bot ihn gar nicht erst ausziehen
  kann - auch ohne Cam-Modus nicht. Vanilla wickelt das Abnehmen allein über
  `interactAt` ab, und der Trefferpunkt dieses Pakets übersteht die geflickten
  Paketdaten nicht. Nachgemessen am Server-Log: Der Ständer trug Stiefel und
  Stock vor dem Klick und danach immer noch, in beiden Durchgängen und mit
  beiden Klickfassungen. Eine Probe, deren Gegenprobe nie durchkommt, sagt
  über das Plugin nichts und stünde nur bei jedem Lauf rot da. Was sie gesagt
  hätte, sagen zwei andere mit: Der Item-Rahmen zeigt, dass ein Rechtsklick
  auf eine fremde Entität abgewiesen wird, und der Klick auf den eigenen
  Körper zeigt, dass ein Klick auf einen Rüstungsständer beim Plugin ankommt -
  der Körper ist selbst einer.
* **Ins Boot steigt der Bot über `/ride`, nicht über den Klick.** Der Klick
  kommt an, das Boot nimmt ihn nur nicht an - an dieser einen Stelle reichen
  die geflickten Paketdaten nicht. `/ride` geht im Server denselben Weg
  (`startRiding`, und damit `EntityMountEvent` und `VehicleEnterEvent`), nur
  ohne Client dazwischen, und genau die beiden fängt das Plugin ab. Gefragt
  wird danach mit `/execute on vehicle`.
* **Die Hand des Bots muss leer sein.** Mit etwas darin legt der Rechtsklick
  auf einen Rüstungsständer das Mitgebrachte an, statt etwas abzunehmen - und
  ist das Mitgebrachte keine Rüstung, passiert gar nichts. Der Abschnitt räumt
  dem Bot deshalb vorher die Taschen aus; aus den Tests davor bleibt sonst
  etwas darin liegen.
* **Die nächste Entität gewinnt.** Der Kamera-Körper des Bots ist selbst ein
  Rüstungsständer und kann dieselbe Art haben wie das Testobjekt. Der Bot
  stellt sich deshalb direkt neben sein Ziel, und der Suchradius bleibt
  klein genug, dass der eigene Körper nicht hineinfällt.
* **Was herumliegt, wird mit weggeräumt, und zwar nach dem `/fill`.** Der
  Abbau im Durchgang ohne Cam-Modus lässt eine Blume fallen, und die zählte
  beim Klick auf den eigenen Körper als nächste Entität mit. Das `/fill ...
  air` beim Aufräumen nimmt dem Hebel den Stein unter ihm weg, und der Hebel
  fällt dabei selbst als Item ab. Wurden die Items vorher weggeräumt, blieb
  er liegen, genau dort, wo der Sulfur-Cube-Test danach zuschlägt - und ein
  Schlag auf ein Item wirft den Bot vom Server („Attempting to attack an
  invalid entity"). Jeder Abschnitt danach fiel durch.
* **Alles Gesetzte trägt die Marke `camflytest`** und wird am Ende wieder
  weggenommen, Blöcke mit `/fill ... air`. Die Testwelt bleibt zwischen zwei
  Läufen stehen; ohne die Marke fände der nächste Lauf die Entitäten eines
  abgebrochenen wieder vor und klickte auf die alten.
* **NBT-Fragen an den Server müssen ihre Klammern verdoppeln.** `server_says`
  schickt das Kommando durch `format()`, und `{ItemRotation:0b}` wäre dort
  ein Platzhalter. Dafür gibt es `nbt_frage`.
* **Der Klick auf den eigenen Körper wird am Spielmodus gemessen**, nicht an
  einer Meldung: `adventure` heißt im Cam-Modus, alles andere heißt beendet.
  Die Absage am fremden Körper gibt es nicht mehr, da wäre nichts zu hören.
* **Das leere Inventar prüft der Test mit einem `/give` davor.** Ein frisch
  gespawnter Bot hat ohnehin nichts in der Hand, und die Probe sagte ohne den
  Gegenstand gar nichts. Sie gehört zum Blockschutz: Ohne Gegenstand gibt es
  auch keinen mit `CanPlaceOn` oder `CanDestroy`, mit dem sich im
  Abenteuermodus doch bauen ließe.
* **Die Rüstung prüft ein eigener Abschnitt**, am Brustpanzer und mit
  `/execute if items entity @s armor.chest`. Das Plugin gibt sie über
  denselben Weg zurück wie das übrige Inventar - `getContents()` hält auch
  die Rüstungsslots -, und diese Probe hält fest, dass das so bleibt.
* **Den Rückstoß misst der Test am Landeplatz.** Jede Probe läuft
  zweimal: einmal trifft es den Bot selbst, einmal seinen Körper, während er
  zehn Blöcke darüber im Cam-Modus wartet. Verglichen wird, wo er liegen
  bleibt - darin stecken Richtung, Weite und Höhe des Stoßes. Die erste
  Geschwindigkeit steht zum Nachlesen dabei. Fällt eine Probe durch, steht
  auch da, wo der Flug anfing, wie hoch er ging, wie viele Pakete mit
  einer Geschwindigkeit kamen und in welchem Takt die Stöße ankamen - ob er
  also woanders losging, oben anstieß oder noch einen Stoß hinterher bekam.
* **Wie viele Ticks der Bot zwischen zwei Stößen rechnet, hängt an seinem
  Takt.** mineflayer rechnet alle 50 ms nach der eigenen Uhr und setzt eine
  Geschwindigkeit, sobald ihr Paket ankommt. Zwei Pakete aus zwei Ticks des
  Servers liegen deshalb meist einen Tick des Bots auseinander, aber nicht
  immer: Kommt das erste knapp nach einem seiner Ticks an und das zweite
  knapp vor dem nächsten, liegt keiner dazwischen; holt er einen
  verspäteten Tick nach, liegen zwei dazwischen. Eine Windkugel stößt mit
  zwei solchen Paketen, und der Bot landete dann ganz woanders - nach der
  eines Spielers ohne Cam-Modus bei -2,81 statt -4,83, nach der eines Breeze
  im Cam-Modus bei -6,15 statt -5,80. In 160 Läufen mit einer Windkugel kam
  das fünfmal vor, zweimal ohne Cam-Modus und dreimal mit; was der Server
  schickte, war jedes Mal dasselbe.
  `knock_start` schreibt deshalb an jedes Paket, wie viele Ticks der Bot bis
  dahin gerechnet hat, und `stoss_takt` liest daraus, in welchem Tick jeder
  Stoß ankam. Liegt der Bot an zwei Stellen, und kamen die Stöße beide Male
  in gleich vielen Paketen, aber in einem anderen Takt an, läuft die Probe
  noch einmal - abwechselnd mit und ohne Cam-Modus, höchstens viermal -, und
  entschieden wird an den Läufen im selben Takt, mit derselben Toleranz. Kam
  im Cam-Modus ein Paket mehr oder weniger an, läuft nichts nach: Das ist ein
  Stoß zu viel oder zu wenig, und die Probe fällt durch.
* **Der Bot nimmt im Rückstoßtest keinen Fallschaden**,
  `fall_damage_multiplier` steht für den Abschnitt auf 0. Nach der Windkugel
  eines Breeze fliegt er über drei Blöcke hoch - nur die Windkugel eines
  Spielers erspart ihm den Fallschaden -, und mit dem Fallschaden kommt beim
  Aufkommen ein Paket mit der Geschwindigkeit, die der Server gerade von ihm
  kennt. Welche das ist, hängt daran, welche Bewegung des Bots er bis dahin
  verarbeitet hat: gemessen -0,0658, -0,0723 oder -0,0599 zur Seite. Der Bot
  rutschte danach bis zu 0,05 Blöcke weiter oder weniger weit, ohne
  Cam-Modus wie mit, und eine Probe fiel mit 0,0503 durch.
* **Im Cam-Modus stößt eine Windkugel mit einem Paket mehr.** Ohne Cam-Modus
  kommt der Stoß ihrer Explosion im Explosionspaket an und einen Tick später
  ein Paket mit der Geschwindigkeit, in der er und der des Treffers
  zusammen stecken. Im Cam-Modus hält das Plugin die Explosion vom Spieler
  fern und schickt beides selbst, erst die Explosion, einen Tick später
  beide zusammen - beides als Geschwindigkeit, im Explosionspaket steht dann
  nichts. „Pakete mit Geschwindigkeit ohne 1, mit 2“ ist also richtig so;
  nachgezählt in 80 Läufen im Cam-Modus, mit jedem Paket, das der Server dem
  Spieler schickte, kam nie eines mehr.
* **Tränke, Meldungen und Rückstoß laufen mit beiden Körpertypen.** Bei
  `armorstand` trifft es den Rüstungsständer oder das unsichtbare Mannequin
  darin, bei `mannequin` das Mannequin allein - und dort flogen Pfeil,
  Dreizack, Windkugel und Speerstich durch den Körper hindurch, während jede
  Probe mit `armorstand` bestand. `fuer_beide_koerpertypen` fährt diese
  Abschnitte deshalb einmal mit `type: armorstand` und einmal mit
  `type: mannequin`, und jede Probe darin trägt den Typ in Klammern hinter
  ihrem Namen. Am Ende steht wieder `type: armorstand` da.
* **Geschosse und Speer fragen den Server, ob sie ein Ziel treffen dürfen,
  und der fragt dasselbe Feld wie das Schieben.** `setCollidable(false)`
  setzt in Paper und Spigot `collides`, und `isPickable()` gibt genau das
  zurück; `canBeHitByProjectile()` und der Stich des Speers
  (`PiercingWeapon.canHitEntity`) fragen danach. Damit Spieler und Mobs den
  Körper trotzdem nicht schieben, steht sein Mannequin auf `fixed` und `normal` im
  Team `cam_body` mit der Kollisionsregel `never`.
* **Den Schiebetest macht ein Schwein mit Tempo 0**, 0,3 Blöcke neben der
  Mitte des Körpers: Es schiebt, was in ihm steht, und läuft selbst nicht
  davon. Ohne KI schiebt ein Mob gar nichts, und genau in der Mitte fehlte
  dem Stoß die Richtung - beides nachgemessen an einem freien Mannequin, das
  sich dann nicht rührte. Auf `normal` muss der Cam-Modus weiterlaufen, auf
  `pushable` muss er mit `mannequin` enden - das ist die Gegenprobe. Mit
  `armorstand` fällt `pushable` auf `normal` zurück, der Körper bleibt stehen. Das
  Schwein kommt erst ein paar Sekunden nach dem Start: Eine Sekunde lang
  merkt sich die Bewegungsprüfung des Plugins noch keine Stelle, und was den
  Körper bis dahin verschiebt, fiele ihr nicht auf.
* **Teams gelten in Paper auf Wunsch nur für Spieler**, je Welt mit
  `scoreboards.allow-non-player-entities-on-scoreboards: false`. Das
  Scoreboard nimmt den Körper weiter auf, `Entity.getTeam()` findet das Team
  aber nicht mehr, und `never` hält niemanden ab. `schieben_ohne_team`
  schaltet das in der eigenen Welt `camflytest` ein und stellt nacheinander
  ein Schwein, ein Boot und eine Lore an den Körper: Der Cam-Modus muss
  jedes Mal weiterlaufen.
* **mineflayer rechnet die Geschwindigkeit von 26.x falsch um.** Das Paket
  trägt sie als lpVec3, schon in Blöcken je Tick; mineflayer teilt sie noch
  einmal durch 8000 wie im alten Format, und der Bot rührte sich nach einem
  Treffer kaum. `knock_start` setzt sie deshalb selbst - nur solange es
  mitschreibt, die übrigen Abschnitte laufen weiter wie bisher.
* **Das Explosionspaket von 26.2 liest der Bot nur bis zum Rückstoß.**
  Dahinter stehen Partikel, deren Nummern 26.1 anders vergibt; mineflayer
  warf sonst das ganze Paket weg, samt dem Stoß darin, und TNT schob den Bot
  ohne Cam-Modus keinen Millimeter.
* **Ein Pfeil stößt weniger weit als ein Schlag.** Ein Geschoss trifft,
  während der Server die Entitäten bewegt, und danach bewegt er den Spieler
  erst einen Tick lang selbst, ehe er ihm den Stoß schickt: Statt
  (-0,4 | 0,3608) kommt (-0,2184 | 0,2752) an. Der Schlag eines Spielers
  kommt zwischen zwei Ticks herein und geht ungebremst hinaus. Das Plugin
  macht beides genauso nach, deshalb steht jede Art Treffer für sich da.
* **Gleich nach einem Teleport hält der Client den Spieler noch in der
  Luft.** Der echte Client setzt beim Teleport nur Position und
  Geschwindigkeit, meldet dem Server „nicht am Boden" und setzt ihn erst mit
  seinem nächsten Tick ab. Ein Stoß, der davor ankommt, rutscht im ersten
  Tick ohne Bodenhaftung weiter - bei TNT einmal 4,25 statt 2,78 Blöcke. Der
  weitergegebene Treffer wartet deshalb zwei Ticks des Spielers ab.
* **Für TNT liegt eine Platte aus Obsidian unter dem Ziel**, 21 × 21 Blöcke.
  Sonst risse die Explosion die Grasschicht auf, und der Bot stünde bei der
  nächsten Probe in der Grube. Am Ende legt `boden_ebnen` wieder Gras.
* **Der Bot trägt im Rückstoßtest Resistenz 255.** Jeder Treffer landet und
  stößt, verletzt ihn aber nicht. `cam-safety` ist solange aus, sonst ginge
  nach jedem Treffer fünf Sekunden lang kein `/cam`.
* **In `peaceful` verletzt TNT keinen Spieler, stößt ihn aber.** Ohne
  Cam-Modus kommt der Stoß dann allein mit dem Explosionspaket. Im Cam-Modus
  lehnt der Server den weitergegebenen Schaden sofort ab, und das Plugin gibt
  den Stoß trotzdem weiter - wie die Explosion selbst.
* **Die Schläge führt ein zweiter Spieler**, `CamFlyZuschauer`, östlich des
  Ziels. Er schlägt, was dem Ziel am nächsten steht: ohne Cam-Modus den Bot,
  im Cam-Modus den Körper. Liegengebliebene Pfeile und Dreizacke räumt der
  Test vorher weg, sie tragen die Marke `camflytest`.
* **Die Waffe kommt mit `item replace` ins erste Fach, nicht mit `/give`.**
  Das Schwein für den Schwungschlag lässt beim `kill` Fleisch fallen, und
  hob der Schläger es zwischen `clear` und `/give` auf, lag es im ersten
  Fach: Er schlug mit dem Fleisch, ohne Schwung, und stach ohne Speer ins
  Leere. Das Schwein hat dazu eine leere Beutetabelle.
* **Den Sprint meldet der Test selbst.** mineflayer schickt für 26.x die
  Nummer der Aktion aus alten Versionen, und die heißt dort etwas anderes:
  Der Server hielt den Schläger nie für sprintend. `sprint` schreibt das
  Paket `entity_action` deshalb mit dem Namen der Aktion.
* **Ein voller Sprintschlag beendet den Sprint auf dem Server.** Für den halb
  ausgeholten Sprintschlag geht deshalb erst ein voller Schlag auf einen
  Rüstungsständer daneben, dann wird neu gesprintet und gleich hinterher
  geschlagen - mit dem Schwert ist der Schlag dann erst halb ausgeholt, und
  nur so prüft die Probe, dass der Sprint dann nichts dazugibt.
* **Ein Speer sticht nicht über das Paket für den Schlag.** Das nimmt der
  Server mit einem Speer in der Hand gar nicht an. Der Client meldet einen
  Stich als Aktion Nummer 7 (STAB) im Paket `block_dig`, und der Server sucht
  selbst entlang des Blicks, was er trifft. `stab` sieht deshalb erst hart
  zum Ziel und sticht einen Moment später. Der Speer sticht zudem nur voll
  ausgeholt, der Test wartet nach dem Wechsel der Waffe zwei Sekunden.
* **Ein Speer mit Rückstoß II stößt einen Spieler nicht weiter als ohne.**
  Der Server schickt den ersten Stoß des Stichs sofort und setzt die
  Geschwindigkeit danach zurück; den zweiten, den der Verzauberung, schickt
  ihm niemand. Die Probe hält fest, dass der Körper das genauso weitergibt.
* **Eine Windkugel fliegt langsam.** Mit der Geschwindigkeit, die ein Breeze
  ihr mitgibt, fliegt sie zwischen zwei Ticks durch einen Spieler hindurch,
  ohne ihn zu treffen. Die Probe schickt sie deshalb mit 0,3 Blöcken je Tick
  und ohne Beschleunigung los.
* **Die Windkugel trifft im Cam-Modus das Mannequin, bei beiden Typen.** Es
  ist so breit wie ein Spieler, die Kugel explodiert also genau dort, wo sie
  ihn ohne Cam-Modus träfe. Gemessen landet er auf ein Zehntausendstel am
  selben Fleck. Solange das Mannequin Geschosse durchließ, traf sie bei
  `armorstand` den Rüstungsständer, 0,5 Blöcke breit statt 0,6: Ihr Stoß
  ging ein wenig steiler, der Spieler landete bis zu 0,09 Blöcke anders, und
  die Probe brauchte eine eigene Toleranz.
* **Der Streitkolben schlägt aus 3,4 Blöcken Höhe, 0,3 Sekunden nach dem
  Teleport.** Erst nach gut 1,5 Blöcken Fall ist es ein Schlag mit Wucht, der
  alles drumherum wegstößt. Früher fehlt der Fall, später ist der Schläger
  schon gelandet oder nicht mehr in Reichweite.
* **Die Spielregeln heißen seit 26.x anders.** `doMobSpawning` ist
  `spawn_mobs`, `doDaylightCycle` ist `advance_time`. Mit den alten Namen
  lehnte der Server beide ab - es spawnten Tiere, und auf `easy` griff ein
  Zombie den Körper an, ehe die Probe anfing.
* **Das Wetter der Testwelt steht still** (`advance_weather false`), ohne Regen.
  Er kam sonst nach einer zufälligen Zeit von selbst und löschte das Feuer,
  das `feuerhieb` prüft: Der Abschnitt fiel dann durch, ohne dass am Plugin
  etwas war.
* **Mobs reizt der Test mit `/damage`.** Den Kamera-Spieler sehen sie nicht,
  und den Körper nehmen sie nur mit `body.mob-target` - und auch dann nicht
  jeder: Ein Eisengolem denkt gar nicht an ihn. Ohne Cam-Modus geht der Reiz
  vom Bot aus, im Cam-Modus vom Körper. Den Wüstenzombie reizt Schaden ohne
  Stoß (`minecraft:generic`), damit er sofort zuschlägt, noch mit dem Körper
  nach Süden - einen Schritt später hätte er sich umgedreht.
* **Bei Mobs zählt die erste Geschwindigkeit.** Sie schlagen nach dem ersten
  Treffer weiter zu, der Landeplatz sagt dann nichts mehr. Beim Golem zählt
  nur die Höhe - dort steckt sein eigener Stoß. Zur Seite hängt sie davon ab,
  wo er beim Schlag steht und ob er den Bot vorher schon angerempelt hat; den
  Körper rempelt auf Bewegungsstufe 1 niemand an. Gemessen kam der Bot zur
  Seite mit 0,270 statt 0,218 davon, in der Höhe stimmten beide auf
  0,6672.
* **Die Ziege steht nicht in der Testumgebung.** Gemessen rammt sie den Körper
  genau wie den Bot (Landeplatz −6,967 ohne, −6,958 mit Cam-Modus), aber sie
  sucht sich ihr Ziel selbst und nahm den Körper nicht in jedem Lauf.
* **Der Wärter steht in einem Käfig aus Barrieren.** Acht Blöcke vom Ziel
  kommt er nicht heran, ihm bleibt nur der Schallstoß, und der geht durch
  Wände. Gereizt hält er ihn zehn Sekunden zurück und lädt dann 1,7 Sekunden
  auf, die Probe wartet 13,5. Zwei Fallen dabei: Einem Wärter, den `/summon`
  mit Daten setzt, fehlt `dig_cooldown` im Gedächtnis - er gräbt sich sofort
  ein, ist dabei unverwundbar, und das `/damage` zum Reizen prallt ab
  („Target is invulnerable to the given damage type“). Und seine Dunkelheit
  ist eine schädliche Wirkung: Mit `start-with-effects: positive` ließe sie
  `/cam` nicht starten, deshalb kommt er erst nach dem Start dazu.
* **Ob der Wärter angreift, entscheidet seine Wut, nicht sein Ziel.** Er geht
  auf den los, über den er am wütendsten ist, und kein Ereignis für ein Ziel
  kommt dabei vorbei - `setTarget` ändert bei ihm nichts. Der Test reizt ihn
  deshalb mit `/damage` und sieht nach, ob der Cam-Modus endet. Vom
  Kamera-Spieler aus gereizt brüllt er erst gut vier Sekunden, ehe er den
  Körper angreift; die Probe wartet zehn.
* **Hoglin und Piglin steuert ihr Gehirn.** `setTarget` erreicht sie nicht,
  ihr Ziel wechselt nur, wenn sie es selbst loslassen - beim Start im
  Kreativ-Tick, am Ende, wenn der Körper verschwindet. Ohne
  `IsImmuneToZombification:1b` würden beide in der Oberwelt nach 15 Sekunden
  zu Zombies. Ob die Übergabe saß, fragt die Probe eine Sekunde nach dem
  Start: Ein Hoglin, den sie verfehlt, gibt den Kamera-Spieler nach gut zehn
  Sekunden von selbst auf und ginge dann doch noch rechtzeitig auf den Körper
  los - mit dem alten Stand bestand er so jede spätere Frage.
* **Breeze und Knarz stehen nicht in der Probe.** Der Breeze greift nach den
  Regeln des Spiels nur Spieler und Eisengolems an und behält auf Paper den
  Körper keinen Tick lang. Spigot lässt ihn jedes Ziel angreifen, das sein
  Gehirn hat (SPIGOT-7957), auch einen Spieler im Kreativmodus - dort lässt
  er den Bot beim Start gar nicht los. Seine Windkugeln, schon vor dem Start
  auf den Bot abgefeuert, treffen ohnehin oft den Körper, der an dessen
  Stelle steht. Den Knarz weckt der Blick eines Spielers, und das Spiel setzt
  ihm dabei sein Ziel selbst, ohne ein Ereignis, das ein Plugin umlenken
  könnte.
* **Ob ein Mob ein Ziel hat, sagt `/execute as <Mob> on target run say`.**
  Hat er eines, sagt es die Marke. Ein Golem, der beim Start schon neben dem
  Bot steht, schlägt den Körper oft im selben Augenblick: Der Cam-Modus ist
  dann schon vorbei, ehe ein `cam_on` nachsehen kann, ob er läuft. Die Probe
  wartet deshalb nur auf die Bestätigung des Starts.
* **Ob ein Mob den Bot ansieht, sagt sein Kopf.** Der Blicktest stellt drei
  Kühe und einen fahrenden Händler um eine Stelle herum, die Kühe im Westen,
  Süden und Südwesten, den Händler im Nordosten, und lässt den Bot im
  Cam-Modus 1,2 Blöcke darüber schweben: Wer ihn ansieht, sieht steil nach
  oben. Gefragt wird mit
  `/execute as @e[...,x_rotation=-90..-30] run say`, und vor der Marke steht
  im Chat der Name des Mobs. Wer sich nur umsieht, sieht auf Augenhöhe, also
  mit 0. Steiler als -40 sieht keiner: Der Kopf hebt sich in jedem Tick neu
  von 0 aus, um höchstens 40 Grad.
* **Unsichtbar bemerkt ein Mob den Bot nur aus zwei Blöcken.** So weit lässt
  das Spiel jeden Mob einen unsichtbaren Spieler sehen, egal wie kurz seine
  Reichweite sonst wäre. Die Füße des Bots stehen deshalb höchstens 1,85
  Blöcke von denen der Mobs - weiter weg sähe ihn auch ohne das Plugin
  keiner an, und die Gegenprobe mit `mobs-look-at-player: true` fiele.
* **Die Kühe laufen nicht davon.** Ihr Bewegungstempo steht auf 0, gesetzt
  mit `/attribute`; ihre Ziele laufen sonst ganz normal, auch das Umsehen.
  Eine Kuh sucht sich jede zweite Runde ihrer Ziele mit 2 %
  Wahrscheinlichkeit jemanden zum Ansehen, im Schnitt also alle fünf
  Sekunden; deshalb drei Kühe und acht Sekunden je Probe.
* **Der Händler steht in einer Zelle aus Barrieren**, zwei Blöcke hoch, und
  behält sein Tempo. Er sieht über `INTERACT` jeden an, der drei Blöcke an
  ihn herankommt, und zwar sofort - an ihm hängt die Gegenprobe nicht am
  Zufall. `INTERACT` hält aber neben dem Blick auch die Bewegung, und mit
  Tempo 0 käme sein Spaziergang nie an und hielte sie ihm für immer weg: So
  stand er im ersten Lauf da und sah niemanden an, auch mit
  `mobs-look-at-player: true` nicht. Die Zelle steht über Eck, im Nordosten,
  damit ihre Wände seinen Blick nicht verdecken - er geht über die Kante
  zweier Wände hinweg, gut zwei Zehntel Blöcke über ihnen, zum Zuschauer
  gut ein Zehntel.
* **Der Zuschauer im Blicktest steht auf einer Barriere** mitten zwischen
  den Mobs, damit auch er höher steht als ihre Augen. Der Bot schwebt dabei
  im Cam-Modus fünf Blöcke daneben: nah genug, dass die Mobs das Ziel des
  Plugins tragen, zu weit, als dass sie ihn unsichtbar bemerkten. So prüft
  die Probe, dass das Ziel einen Spieler ohne Cam-Modus nicht verdeckt.
* **Der Name über dem Körper ist ein TextDisplay und wird am Server
  geprüft.** Was der Client daraus zeichnet, sieht der Bot nicht. Gefragt
  wird mit `/execute as <Körper> at @s positioned ~ ~2.25 ~ if entity
  @e[type=text_display,distance=..0.05]`, ob er genau über dem Körper steht,
  und mit `/execute if data`, was er trägt. Die Höhe ist die des Körpers plus
  0,275 - dort beginnt das Namensschild, das das Spiel selbst über ihn setzen
  würde: 2,25 über dem Rüstungsständer, 2,075 über dem Mannequin.
* **Gezählt wird über `say`**: Jede passende Entität sagt dieselbe Marke
  einmal, und der Test zählt, wie oft sie im Chat steht. So steht fest, dass
  der unsichtbare Körper ein einziges Mannequin ist und kein Rüstungsständer
  mehr daneben steht. Die Antwort von `/execute if entity` ohne `run` („Test
  passed, count: N“) kommt beim Bot ohne die Zahl an.
* **Ein Kommando darf höchstens 256 Zeichen lang sein.** Ein längeres nimmt
  der Server nicht an und wirft den Bot hinaus („Failed to decode packet
  'serverbound/minecraft:chat_command'“) - danach fällt jede weitere Probe.
  Der Namenstest fragt die Eigenschaften des TextDisplays deshalb einzeln ab.
* **Vor dem Namenstest räumt der Abschnitt Rüstungsständer, Mannequins und
  TextDisplays im Umkreis von acht Blöcken weg.** Er zählt sie um den Körper
  herum, und die Testwelt bleibt zwischen zwei Läufen stehen.
* **Dass der Name dem Körper folgt, prüft der Test am Rüstungsständer**: Er
  wird per `/tp` einen Block versetzt. Der Cam-Modus läuft dabei weiter, auf
  Bewegung prüft das Plugin das Mannequin, das in ihm steht.
* **Einen Zeilenumbruch im Namen schreibt der Test doppelt geschützt** in die
  Datei: `replace_option` reicht den Wert durch `re.subn`, das aus `\\`
  einen einzelnen Rückstrich macht. In der Datei steht danach `\n` in
  Anführungszeichen, und YAML macht daraus die neue Zeile.
* **Die Schalter des Namens gibt es zweimal**, unter `body.name` und unter
  `appearance.name`. Der Namenstest und der Test des Spielernamens setzen sie
  deshalb mit Abschnitt, wie `nether`. Der Namenstest schaltet den Namen über
  dem Kamera-Spieler für sich ab: Zu Beginn des Cam-Modus steht der Bot genau
  über seinem Körper, und `NAME` nimmt das nächste TextDisplay.
* **Den Namen über dem Kamera-Spieler sucht der Test an der Stelle**, nicht an
  der Art: mit `name-mode: move` 2,075 über den Füßen des Bots, die Höhe eines
  Spielers plus 0,275, mit `ride` 1,8 - dort sitzt ein Passagier, die Schrift ist um
  0,275 hinaufgeschoben. Am Server mit `/execute at`, in den Clients über die
  Position der Entitäten - der Bot liest die Entitätsarten mit den Daten von
  26.1, und das TextDisplay liegt hinter dem Sulfur Cube, also um eins
  verrutscht.
* **Mit `name-mode: ride` fragt der Test den Client nach dem Fahrzeug**, nicht nach der
  Stelle. Einem Passagier schickt der Server keine eigenen Positionen, der
  Client setzt ihn auf sein Fahrzeug - mineflayer nur nicht, bei ihm bleibt
  er stehen, wo er ihn zuerst sah. `entities` gibt deshalb zu jeder Entität
  `vehicle` mit, die Nummer der Entität, auf der sie sitzt.
* **Ob jemand den Spielernamen sieht, fragt der Test die Clients.** Der Bot
  selbst darf ihn nicht kennen, `CamFlyZuschauer` schon - ohne Cam-Modus und
  im Cam-Modus, denn das Namensschild der Kamera-Spieler ist abgeschaltet.
  Der Zuschauer bleibt den ganzen Abschnitt über dabei, `cam reload` wirft
  nur Kamera-Spieler hinaus.
* **Das abgeschaltete Namensschild liest der Test aus `scoreboard.dat`**,
  nach einem `save-all flush`: `NameTagVisibility` des Teams `cam_no_push`
  muss `never` sein, mit `appearance.name-visible: false` dagegen `always`.
  Den Client zu fragen geht nicht. mineflayer liest das Team-Paket von 26.2
  mit den Daten von 26.1 falsch - Optionen und Mitglieder kommen verdreht an,
  selbst die Kollisionsregel, die das Plugin seit jeher auf `never` setzt,
  steht bei ihm auf `always`. `nbt_lesen` liest die Datei ohne fremde
  Bibliothek.
* **Die Reise mit dem Spielernamen geht durch ein eigenes Portal**, sechs
  Blöcke neben dem Testplatz und einen über dem Boden, einmal in jedem Modus.
  Auf dem Boden stünde die unterste Reihe des Rahmens in der Grasschicht, und
  das Aufräumen mit `/fill ... air` ließe dort ein Loch - in der Testwelt, die
  stehen bleibt, fiel beim nächsten Lauf der Sulfur Cube hinein und ließ sich
  nicht mehr schieben. Dafür müssen beide
  `nether` auf `true`, unter `portals` und unter `cam-area.dimensions` - mit
  nur einem meldet das Plugin „cam mode is not allowed in the Nether“, und der Bot
  bleibt im Portal stehen. Hinterher räumt der Abschnitt beide Seiten wieder
  ab: Drüben bliebe sonst das Portal stehen, das der Server gebaut oder
  genommen hat, und der Portaltest hielte es für seines.
* **`/tp` in den Nether schickt der Test über das Netherdach**, auf y=130.
  Darunter stäke der Bot im Netherrack und nähme Schaden; die
  `cam-safety`-Sperre läge dann auf allen weiteren Proben. Zurück geht es mit
  `/cam`. Ohne Portal hat er drüben zwar keinen Anker, und CamFly holt ihn beim
  ersten Schritt zurück - aber nach einem Weltwechsel stimmt bei mineflayer die
  eigene Position nicht mehr, und der Schritt landete einmal mitten im Nether.
* **Ein Piglin, der Gold am Boden sieht, greift niemanden an.** Er bestaunt den
  Barren zehn Sekunden lang, auch wenn er ihn nicht erreicht, und wehrt sich
  nicht einmal. Der Abschnitt `kugeln` räumt deshalb vorher weg, was ein anderer
  liegen ließ.
* **Ein Passagier verträgt sich nicht mit einem Teleport.** So wurde es
  ausprobiert, bevor es `name-mode: ride` gab: Saß der Name als Passagier auf dem
  Spieler, lehnte Spigot 26.2 jeden `player.teleport()` ab - nach `/cam` blieb
  der Spieler in der Luft hängen statt an seinem Körper, und aus dem Nether
  kam er gar nicht mehr zurück. Paper nahm den Passagier in derselben Welt
  mit, warf ihn aber am Portal und bei `/tp` in eine andere Welt ab; der Name
  blieb am Portal in der Overworld stehen. `ride` nimmt ihn deshalb vor jedem
  Teleport von CamFly selbst und vor jedem Wechsel der Welt ab, und genau das
  prüft der Test: Beenden, `/tp` in derselben und in eine andere Welt, die
  Reise durch das Portal und dass am Portal nichts zurückbleibt.
* **Der Happy Ghast steht mit `NoAI` und `NoGravity` still.** Sonst zöge er
  davon, und die Stelle, an der der Bot aufgesetzt wird, wäre jedes Mal eine
  andere. Er ist vier Blöcke hoch, sein Rücken liegt also vier über seinen
  Füßen.
* **Lava, Wasser und Pulverschnee baut der Test selbst auf**, neben dem
  Testplatz: zwei Becken aus Glas, drei Blöcke tief und oben offen, eines
  voll Wasser und eines voll Lava, dazu einen Würfel aus Pulverschnee und
  eine Decke daraus, eine Lage dick und fünf Blöcke über dem Boden. Die
  Voreinstellung `true` wird nachgesehen und nicht gesetzt, danach stellt
  der Test alle drei Schalter auf `false` und am Ende wieder zurück.
* **Die Decke prüft den Kopf.** Von unten kommt er als Erstes an, und eine
  einzige Lage ist so dünn, dass die Augen darüber herausschauen, noch ehe
  die Füße sie erreichen. Eine Sperre, die nur auf die Füße sieht, ließe die
  Kamera also hindurchschauen - die Gegenprobe mit `true` zeigt, dass die
  Augen dort wirklich darüber ankommen.
* **In der Lava steht der Bot nur mit Feuerschutz.** Ohne ihn verletzte sie
  ihn, und die `cam-safety`-Sperre läge auf allen weiteren Proben. Danach
  löscht ihn das Wasserbecken; erst dann geht der Feuerschutz wieder weg,
  denn er brennt noch eine Weile nach.
* **Die Gegenprobe zum Start in Lava misst am Chat**, nicht am Spielmodus:
  Der Körper steht mit in der Lava, nimmt dort sofort Schaden und beendet
  den Cam-Modus gleich wieder. Die Zeile der Action-Bar kommt vorher.
* **Pulverschnee friert.** Nach sieben Sekunden darin nimmt der Spieler
  Schaden, und der legte die `cam-safety`-Sperre auf die nächsten Proben. Die
  Startproben stellen den Bot deshalb nur kurz hinein und gleich danach
  wieder heraus.
* **Im Wasser sinkt der Bot**, auch fliegend: `startFlying` nimmt nur die
  normale Schwerkraft weg, nicht die im Wasser. Kleine Schritte meldet der
  Server dem Plugin aber erst ab 1/16 Block. Nach der Probe „nicht tiefer“
  steht er deshalb bis zu 1/16 Block unter der Stelle, an die er gesetzt
  wurde, und die Probe lässt dafür Luft.
* **Die Proben in der Luft enden im Wasser.** Für den Start im Fall lässt der
  Test den Bot 24 Blöcke über einem Becken los und setzt ihn nach jeder Probe
  per `/tp` hinein. Das Wasser nimmt ihm die Fallstrecke, und kein Aufprall
  legt die `cam-safety`-Sperre auf die nächsten Proben.
* **Die Gegenprobe knapp über dem Boden läuft mit Sanftem Fall** und wartet
  nach dem `/tp` nur 0,3 Sekunden. Gleich nach dem `/tp` steht der Bot für den
  Server noch auf dem Boden, bis sein Client die erste Bewegung meldet - dann
  sagte die Probe nichts. Ohne den Effekt wäre er aber nach einer halben
  Sekunde schon gelandet.
* **Luft und Frost liest der Test am Mannequin**, mit `/data get entity`,
  bei Körpertyp `armorstand` also am unsichtbaren im Rüstungsständer.
  `TicksFrozen` speichert das Spiel nur, solange der Wert über null liegt.
* **Der Frost lässt wenig Zeit.** Nach 140 Ticks ist er voll, und von da an
  tut er weh, am Bot wie am Körper. Der Test liest deshalb gleich nach dem
  `/cam`, ohne die Pause von `cam_on` und `cam_off`, und holt den Bot sofort
  wieder aus dem Pulverschnee.
* **Die Gegenprobe am Happy Ghast wird nach beiden Seiten eingegrenzt.** Nur
  „nicht abgehoben" hieße sie auch dann gut, wenn der Bot glatt durch den
  Ghast hindurchgefallen wäre - und dann sagte die Probe darunter nichts mehr
  darüber, wer ihn angehoben hat.

* **Den Spielmodus fragt `gamemode_checks` beim Server**, mit
  `/execute if entity @s[gamemode=...]`, und nicht bei mineflayer.
  `bot.game.gameMode` ist die Sicht des Clients und läuft hier auf
  geflickten Paketdaten - eine falsche Auskunft liesse genau die Probe
  durchgehen, um die es geht.
* **Die Zuschauer-Probe prüft zweierlei:** dass die Ablehnung im Chat steht
  und dass der Bot danach wirklich noch Zuschauer ist. Die Meldung allein
  sagte nur, dass etwas im Chat stand.
* **Der Mittelklick lässt sich vom Bot nicht schicken.** Das Paket dafür
  kennt er nicht, er fährt auf den Paketdaten von 26.1. Geprüft wird
  deshalb der Griff, der ihn unschädlich macht - der Sweep von
  `CamInventoryGuard` -, und zwar mit `/give`: Der legt dem Spieler etwas in
  dieselben Taschen, die der Mittelklick füllen würde. Geht der Sweep
  kaputt, fällt diese Probe, egal auf welchem Weg etwas hineingekommen
  wäre.
* **Das Blockplatzieren hat keine eigene Probe.** Der Sweep hält die Hände
  leer, also ist nichts da, was sich setzen liesse. Fällt der Sweep, fällt
  die Probe darüber.
* **Die Abbau-Gegenprobe läuft im selben Spielmodus wie die Probe daneben.**
  In Kreativ fängt den Abbau der abgebrochene Linksklick ab, in Überleben
  erst der `BlockBreakEvent`-Handler - in Überleben ist diese Probe also die
  einzige, die ihn überhaupt prüft.
* **Der Bot kennt den Sulfur Cube nicht.** `minecraft-data` 26.1 hat ihn noch
  nicht, und weil er in 26.2 mitten in die Liste der Entitätstypen gerutscht
  ist, heißt er beim Bot „tadpole". Gesucht wird er deshalb wie der eigene
  Körper nur über die Nähe, nie über den Namen.
* **Der Würfel trägt Erde**, gesetzt mit `equipment:{body:...}` im
  `/summon`. Nur mit einem Block darin rollt er, wenn man hineinläuft, und
  fliegt beim Schlag weg; ohne nimmt er den Schlag als Schaden, und den hält
  der Interaktionsschutz ohnehin ab. Ob der Block drin ist, fragt der Test
  mit `/execute if data entity ... equipment.body` nach.
* **Der Schlag hat sein eigenes Paket**, `attack` mit nur der Nummer der
  Entität. `attack_entity` schreibt es selbst, wie `activate_entity` die
  Klicks, und wartet nach dem Blick kurz: Der Blick geht erst mit dem nächsten
  Physik-Tick hinaus, und ohne ihn käme der Schlag mit der alten Richtung an -
  die bestimmt beim Sulfur Cube, wohin er fliegt.
* **Geschlagen wird aus zweieinhalb Blöcken.** Nah genug für den Schlag, zu
  weit, um den Würfel zu berühren. Aus der Nähe hielte ihn schon der Schutz
  gegen das Schieben fest, und die Probe sagte nichts mehr über den Schlag.
  Der Suchradius bleibt bei drei Blöcken, der Körper steht dreieinhalb
  dahinter.
* **Den Widerstand des Plugins liest der Test am Würfel ab**, als Modifier
  `camfly:cam_no_push` auf `minecraft:knockback_resistance`. Er wird mit dem
  Würfel gespeichert; die Probe zum Entladen setzt ihn deshalb mit
  `/attribute` von Hand, wie ihn ein Absturz zurückließe, entlädt den Chunk
  weit weg über `/forceload remove` und lädt ihn wieder.
* **Paper warnt vor Bukkits `EntityKnockbackByEntityEvent`.** Es ist dort zum
  Entfernen vorgemerkt, und jedes Plugin, das darauf hört, steht beim Start
  mit einer Warnung im Log. Das Plugin nimmt auf Paper deshalb Papers eigenes
  Event; landet die Warnung doch im Log, fällt sie in der Zusammenfassung
  auf.
* **Die Wand von `border-mode: barrier` steht nur im Client.** `fly` versetzt
  den Bot ohne Physik und liefe glatt durch sie hindurch, wie ein Client, der
  von der Wand nichts weiß. Der Grenztest läuft deshalb mit `walk`: Vorwärts
  mit der Physik von mineflayer, die an jedem Block anstößt, den der Server
  dem Bot geschickt hat. Zu Fuß schafft er gut vier Blöcke in der Sekunde.
* **Die Physik von mineflayer lief an manchen Stellen durch Blöcke.**
  prismarine-physics setzt nach dem Anstoßen die Position aus der Kante der
  Box zusammen; an manchen Koordinaten ragt die Box danach um einen
  Rundungsfehler in den Block, und ihr Vergleich ohne Toleranz lässt den Bot
  im nächsten Tick hindurch - etwa an einer Wand bei x=-2. Der Grenztest fiel
  deshalb je nach Startplatz durch: vom Platz bei x=-8 aus lief der Bot durch
  die Wand und wurde zurückgesetzt, einen Block weiter westlich nicht. Der
  echte Client rechnet mit 1e-7 Toleranz (`VoxelShape.collideX/Y/Z`) und
  bleibt stehen; der Schritt `bot` flickt `prismarine-physics/lib/aabb.js`
  genauso.
* **barrier und push-back unterscheiden sich am Zurücksetzen.** Stehen bleibt
  die Kamera in beiden Fällen an der Grenze; push-back setzt sie dabei aber
  immer wieder auf die letzte Position zurück. `walk` zählt diese
  Zurücksetzungen über das Ereignis `forcedMove` von mineflayer - bei
  barrier müssen es null sein.
* **`max-distance` steht im Grenztest auf 6**, sonst müsste der Bot hundert
  Blöcke weit laufen. Die Wand steht an den Blöcken, von denen auch nur eine
  Ecke hinter der Grenze liegt; bei 6 ist das am Boden der sechste Block
  östlich des Körpers. Der Test sucht sie trotzdem selbst, mit `block_at` in
  der Sicht des Clients, und fragt am Server nach, dass dort weiter Luft ist.
* **Ob andere die Wand sehen, fragt ein zweiter Bot**, `CamFlyZuschauer`. Er
  kommt nur für diese eine Frage herein und wird von der Konsole aus
  hingestellt, op hat er nicht. Sein Name muss ein anderer sein als der des
  ersten Bots, sonst kickt der eine den anderen.
* **Das verbotene Biom im Grenztest fängt an einer 4er-Grenze an.** Das Spiel
  führt Biome in Würfeln von vier Blöcken; `/fillbiome` füllt ganze Würfel,
  und genau an deren Kante steht dann auch die Wand.
* **Die Proben für die Blöcke der Wand stehen an der Wand des Bioms**, nicht an
  `max-distance`. Die ist bei 6 Blöcken eine enge Kugel und schon zwei Blöcke
  seitlich des Bots weiter innen; die Wand des Bioms ist eben, jede Probe in
  der Ebene `x = biom_x` liegt vorn an ihr. Wasser und Lava liegen im Boden,
  rundum Gras, und weit genug auseinander, dass sie nicht zusammenlaufen; der
  Tropfstein steht auf dem Gras, sonst fiele er ab.
* **Auf die gesperrte Lava fällt der Bot mit `fall`**, der Schwerkraft von
  mineflayer - wie ein echter Client, der über der Lava aufhört zu fliegen.
  Mit `barrier` landet er auf Magma, das nur er hat, ohne zurückgesetzt zu
  werden; mit `push-back` fällt er in die Lava und wird immer wieder
  zurückgesetzt. Die übrigen Proben an Lava, Wasser und Pulverschnee fliegen
  mit `fly` und stoßen an nichts: Für sie hält wie bisher die Prüfung hinter
  der Wand, und deshalb bestehen sie in beiden Modi gleich.
* **Pulverschnee und Tropfstein kennt der Bot unter falschem Namen.** Er liest
  die Blöcke mit den Daten von 26.1, und dort tragen manche Blöcke von 26.2
  eine andere Nummer: Pulverschnee hält er für eine Kupfertruhe. Ob der
  Spieler nach dem Cam-Modus wieder die echten Blöcke sieht, prüft der Test
  deshalb am Vergleich mit dem, was derselbe Client vorher dort sah; was in
  der Welt steht, fragt er beim Server. Die Blöcke der Wand selbst - Barriere,
  Glas, Magma, Schnee, Stein - liest der Bot richtig.
* **Die Knöpfe von `/cam list` liest der Test aus dem Paket**, `system_chat`
  als Text des ganzen Pakets wie bei den Tönen. mineflayer gibt von einer
  Zeile nur den Text weiter, Klick und Hover fehlen darin.
* **Die Zeile des Funksignals kommt als Paket `action_bar`.** Mit dem
  Ping-Symbol darin schickt Paper sie über Adventure, nicht als
  `system_chat` - und das Paket meldet mineflayer gar nicht. Der Bot hängt
  sich selbst daran und legt es zu den Zeilen und den Paketen; das Symbol
  (`icon/ping_1` bis `_5`) findet der Test im Text des ganzen Pakets.
* **Der Akku für die Warnung lädt 100 Sekunden in der Sekunde.** Was er
  hält, rechnet das Plugin beim Start aus dem letzten Stand und der Zeit seit
  damals aus. Nach dem Akkutest steht er fast leer da, und mit dem schnellen
  Laden ist er beim Start trotzdem voll; im Flug lädt er nicht.
* **Für den Alarm räumt der Test die Luft zwischen Zombie und Körper.** Die
  Flachwelt erzeugt Dörfer, und durch eine Hauswand sähe der Zombie den Körper
  nicht und ginge gar nicht erst los.
* **Zur Kamera fliegt der Bot vorher einen Block hoch.** Der Flug nimmt ihm
  auf seiner Seite die Schwerkraft. Mit ihr fiele er nach dem Teleport sofort
  wieder herunter, und die Frage, ob er bei der Kamera steht, käme zu spät.
* **Die Tageszeit des Clients steht in den Uhren des Zeitpakets.** Seit 26.x
  trägt `update_time` die Zeit als `clockUpdates`, und nur, wenn sich eine
  Uhr ändert; die Pakete dazwischen kommen mit einer leeren Liste. mineflayer
  merkt sich die Uhren und rechnet daraus `bot.time.timeOfDay`, und genau das
  gibt die Bot-Aktion `sky` zurück. Eine eigene Zeit von `/cam time` kommt mit
  dem nächsten Zeitpaket an, der Test wartet deshalb zwei Sekunden.
  `/time query daytime` gibt es in 26.x nicht mehr; die Zeit der Welt liest
  der Test am zweiten Spieler ab, der keine eigene hat.
* **Ob es beim Client regnet, sagt nicht `bot.isRaining`.** mineflayer nimmt
  die Ereignisse 1 und 2 beim Namen (`start_raining`, `stop_raining`), der
  Client aber setzt mit 1 den Regen auf 0 und mit 2 auf 1, und von dort
  lassen ihn die Ereignisse 7 steigen oder fallen. Bukkit schickt für das
  eigene Wetter eines Spielers die beiden genau verkehrt herum: Nach
  `/cam weather reset` stünde bei mineflayer Regen, obwohl der Client ihn auf
  0 hat. Die Bot-Aktion `sky` rechnet die Stärke deshalb wie der Client, voll
  ist sie nach den fünf Sekunden, in denen der Regen einsetzt.
* **Den zweiten Spieler sucht der Foto-Test dort, wo der Server ihn hat.**
  mineflayer liest die Entitäten mit den Daten von 26.1 und hält einen Spieler
  für etwas anderes, ohne Namen. Gezählt wird deshalb, was der Client an der
  Stelle sieht, die `/data get entity <Name> Pos` meldet, und für einen
  Körper, was um seine Stelle steht: Rüstungsständer, Mannequin und Name.
* **Die Kampfsperre gilt in beide Richtungen.** Mit `nearby-radius: 16`
  kommt auch der zweite Spieler neben dem Bot nicht in den Cam-Modus. Für die
  Probe, dass ein Spieler im Cam-Modus nicht zählt, ist der Bot deshalb erst
  selbst Kamera, während der andere startet, und der andere steht dabei
  zwanzig Blöcke weg, bis der Bot es ist.
* **Die Aussichtspunkte des Bots bleiben zwischen zwei Läufen stehen**, in
  seiner Datei unter `playerdata/stats/`. Solange er online ist, hält das
  Plugin sie im Speicher; in der Datei zu löschen hieße, nichts zu löschen.
  Der Test löscht sie deshalb vorher und nachher mit `/cam spot delete`.
* **Auch die eigenen Einstellungen des Bots bleiben stehen**, unter
  `settings` in seiner Datei. Ein Tempo, das ein Abschnitt am Mausrad
  eingestellt hat, verschöbe die festen Flugzeiten aller späteren - bis in den
  nächsten Lauf. Der Testserver startet deshalb mit
  `flight-speed.remember: false`, und nur der Test der eigenen
  Einstellungen schaltet es für sich ein. Die eigene Nachtsicht setzt der
  Test vorher und nachher mit `/cam nightvision reset` zurück.
* **`cam-trail` ist voreingestellt an**, der
  Testserver startet es aber aus: Sein Abschnitt schaltet es für sich ein
  und prüft dabei auch, was es ausgeschaltet sagt, und `cam-trail` soll
  nicht die Flüge aller anderen Abschnitte aufzeichnen. Den Standard liest er
  aus der `config.yml`, die das Plugin mitbringt. `/cam stop` und `/cam ban`
  haben keinen Schalter, nur die Rechte `camplugin.stop` und `camplugin.ban`.
  Sperren gelten deshalb immer: Der Sperrtest löscht `playerdata/bans.yml`
  vorher und nachher und lädt neu, damit keine Sperre eines abgebrochenen
  Laufs die anderen Abschnitte aussperrt.
* **`storage` gibt es nur einmal, ganz oben, voreingestellt `file`.** Ein
  Abschnitt, der `memory` prüft, stellt es dort für sich um und danach
  zurück. Was im Arbeitsspeicher liegt, übersteht `/cam reload` und das Ab-
  und Anmelden, erst ein Neustart vergisst es - das Zurückstellen auf `file`
  wirft es aber weg, so findet kein anderer Abschnitt etwas davon. `flugspur` löscht `playerdata/trails` vorher und nachher: Sonst
  kämen die Flüge eines früheren Laufs - `playerdata` bleibt stehen - wieder.
* **Voreingestellt gehen `spot`, `photo`, `time` und die anderen nur über das
  Menü** (`menu.access: menu`), ebenso `list`, `stop`, `ban`, `trail` und die
  anderen für Admins (`menu.admin-access: menu`). Die Abschnitte tippen sie als
  Befehle, der Testserver startet deshalb mit `both` für beide; nur der Test
  des Menüs stellt sie für sich um.
* **Bedrock prüft der Abschnitt `bedrock` an einem Java-Bot.** mineflayer
  spielt auf Java. Mit
  `bedrock.apply-to: all`, das nicht in der mitgelieferten Datei steht und
  das der Test unter `bedrock` einfügt, gelten die Anpassungen auch für ihn - das Menü ist
  dann die Truhe mit der Auswahl, wie auf Bedrock ohne Fenster. Die Fenster
  von Bedrock selbst (Auswahl und Eingabe unter `bedrock.menu: mixed`, das
  ganze Menü unter `forms`, `invitation-forms`) bekommt nur, wen Geyser oder
  Floodgate kennt; sie prüft der Abschnitt `bedrock_fenster` mit der Attrappe
  von Floodgate (oben). Wie sie auf einem echten Client aussehen, prüft der Lauf
  nicht. Den Punkt vorn im Namen
  (`.CamFlyBedrock`) lässt Paper zu, gerade für Floodgate.
* **Im Menü klickt der Bot nach Plätzen, nicht nach Items.** mineflayer kennt
  die Arten nur aus den Daten von 26.1. Name und Zeilen eines Items liest er
  dagegen richtig, als NBT-Textbausteine; `item_text` sammelt den Text daraus. Der Server weist jeden Klick ins Menü
  ab und schickt das Fenster neu; eine Antwort, auf die mineflayer warten
  könnte, gibt es nicht, deshalb geht `click_window` nach drei Sekunden weiter.
* **Beim Ausspähen schaut der zweite Spieler durch die Kamera.** Der Bot hat
  op und damit `camplugin.antiscout.bypass`; er sähe jeden.
* **Die Ender-Perle des Teleporttests liegt vor dem Cam-Modus bereit**, wie in
  einer Stasis-Kammer: beschworen mit dem Bot als `Owner` (seine UUID als vier
  Ganzzahlen, `uuid_als_nbt`) und `NoGravity`, drei Blöcke über dem Boden.
  Erst im Cam-Modus lässt `data merge` sie fallen. Paper meldet auch eine
  beschworene Perle als abgeschossen, und eine, die im Cam-Modus erscheint,
  nimmt das Plugin dem Spieler weg wie jedes Projektil - sie täte gar
  nichts. Die Perle trifft ihn mit fünf Punkten, danach wartet der Test die
  fünf Sekunden von `cam-safety` ab.
* **Statistik und Fortschritte liest der Test aus den Dateien des Servers**,
  `<uuid>.json` unter `stats` und `advancements`, nach einem `save-all`.
  Gesucht wird unter der ganzen Welt, die Versionen legen die Ordner
  verschieden ab. Der Selektor `advancements=` nimmt kein Kriterium mit
  Doppelpunkt im Namen, und die Biome von „Abenteuerzeit“ heißen alle so.
* **`minecraft:fly_one_cm` zählt nur, was waagerecht geflogen ist.** Wer im
  Flug nur steigt, steigt um null Zentimeter; die Tests der Statistik fliegen
  deshalb auch zur Seite.
* **Die Monster des Spawntests kommen nur mit Vorbereitung**: `spawn_mobs`
  und `spawn_monsters` an, danach `difficulty easy`, dann `time set midnight`.
  Die Reihenfolge zählt: Ob Monster spawnen, rechnet der Server nur beim
  Wechsel der Schwierigkeit neu aus - mit der Spielregel danach kam keins. In
  einem Schleim-Chunk der Flachwelt kommen Schleime auch am Tag; ein großer
  Schleim teilt sich bei `/kill` in kleinere, `monster_weg` setzt ihn deshalb
  vorher auf die kleinste Größe. Bei der
  Sichtweite 2 sind nur wenige Chunks zum Spawnen da und die Obergrenze für
  Monster entsprechend klein; das Zombiepferd, das in 26.x nachts in der Ebene
  spawnt, gilt als Monster und bleibt bei `peaceful` stehen. Liegen ein paar
  von einem früheren Lauf herum, kommt gar nichts mehr - der Test räumt sie
  deshalb vor jeder Probe mit weg. Zurück auf `peaceful` geht es noch im
  Cam-Modus: Das nimmt die Monster mit, bevor der Bot wieder ein gewöhnlicher
  Spieler ist.
* **Ob der Bot im Bett liegt, steht in `sleeping_pos`.** `SleepingX`, `-Y` und
  `-Z` gibt es seit 26.x nicht mehr. Ins Bett kommt er nur nachts, der Test
  stellt dafür `time set midnight` und danach wieder `day`. Allein im Bett
  weckt ihn der Server nach fünf Sekunden; die Probe muss davor fertig sein.
* **Der Testserver wirft niemanden fürs Fliegen hinaus**, er hat
  `allow-flight=true`. Auf einem Server mit der Voreinstellung `false` fliegt
  ein Spieler, der nicht fliegen darf und vier Sekunden lang nicht fällt, mit
  „Flying is not enabled on this server“ vom Server - etwa eine Kamera, der
  `/gamemode` oder ein Welten-Plugin das Fliegen genommen hat und die über
  dem Void an der Grenze hängt. `flug_genommen` prüft deshalb nicht den
  Rauswurf, sondern ob der Kamera-Spieler gleich wieder fliegen darf
  (`abilities.mayfly`).
* **Was ein Spieler mit `/say` sagt, kommt nicht sofort.** Der Server schickt
  es durch die Kette der Chatnachrichten und erst hinaus, wenn das Kommando
  längst fertig ist - auch nach der Antwort auf eine Tab-Vervollständigung,
  die der Bot gleich danach schickt. Die Kommandos für `server_says` schreiben
  ihre Marke weiter mit `run say {marke}`; `server_says` lässt sie dem Bot
  aber mit `tellraw` sagen, das kommt noch im selben Zug. Nur so steht mit der
  Antwort auf die Tab-Vervollständigung fest, dass keine Marke mehr kommt.
  Die Marke sieht damit nur noch der Bot, der gefragt hat, und im Server-Log
  steht sie nicht mehr.
* **Der Spielmodus wechselt erst zwei Ticks nach der Zeile zum Start**
  (`CameraMode` legt den Wechsel mit `runTaskLater` dorthin). Wer gleich nach
  `expect("Cam mode activated")` den Spielmodus beim Bot abliest (`state`),
  liest noch den alten - es sei denn, bis dahin ist ein Zehntel vergangen.
  Genau das tut der Takt, in dem das Skript auf die Antworten des Bots sieht,
  und `effekte_beim_start` verlässt sich darauf. Ein Versuch, die Antworten
  ohne Takt abzuholen, ließ dort den Bot im Cam-Modus stehen und die nächste
  Probe durchfallen. Der Takt bleibt deshalb, siehe
  [Worauf die Tests warten](#worauf-die-tests-warten).
* **Der Heiltest braucht einen Hungerbalken, der nicht voll ist.** Mit vollem
  Balken und Sättigung heilt `peaceful` auf zwei Wegen zugleich, der Bot ist
  nach den sechs Sekunden bis zum Cam-Modus wieder ganz gesund, und die Probe
  darin hätte nichts mehr zu prüfen. Der Hungertest davor hinterlässt den
  Balken unten - lief `heilung` ohne ihn, allein oder als erster Abschnitt
  eines Servers, fiel „geht verletzt in den Cam-Modus“ durch. Der Abschnitt
  holt den Balken deshalb selbst herunter, wenn er voll ist.
* **Wie eine Erfahrungskugel fliegt, sieht der Bot nicht.** Der echte Client
  rechnet den Flug einer Kugel selbst und lässt sie zum nächsten Spieler
  fliegen, auch zu einer Kamera, die der Server abgewiesen hat. mineflayer
  rechnet keinen Flug, bei ihm liegt jede Kugel, wo der Server sie zuletzt
  hinschickte. Der Abschnitt `kugeln` zählt deshalb, wie oft eine Kugel
  geschickt wird (Bot-Aktion `spawns`): CamOrbGuard schickt sie neben einer
  Kamera laufend neu, je näher, desto öfter, und eine eben geschickte Kugel
  bewegt der Client im ersten Tick nicht. Verglichen wird mit einer Kugel,
  die jeden Tick kommt, nicht mit festen Zahlen - so hängt es nicht daran,
  wie schnell der Server gerade tickt.
* **Zwei Abschnitte dürfen nicht dieselbe Funktion haben.** Lange hießen zwei
  Tests `herzen_checks` - die Herzen am Namen über dem Körper und die Herzen,
  die an ruhenden Effekten hängen. Die zweite Funktion überschrieb die erste,
  beide Einträge in `ABSCHNITTE` fuhren den zweiten Test, und der erste lief
  nie. Er heißt jetzt `herzen_am_namen`.
* **Zwei Läufe im selben Arbeitsordner zur selben Zeit vertragen sich
  nicht**: Sie teilen sich die Server-Ordner und die Ports. Nebeneinander
  geht es mit `--workdir` und `--port` für den zweiten.

## Was die Tests abdecken

Plugin geladen · Bot verbindet sich · `/cam` ohne op · Körper wird gesetzt
(Rüstungsständer und Mannequin) · `/cam` beendet sich wieder · Körper wird
eingesammelt · serverseitige Position lesbar · Fliegen im Cam-Modus bewegt den
Spieler · nach dem Cam-Modus steht der Spieler wieder am Körper · `/cam reload`
von der Konsole · `/cam reload` vom Spieler · verbotenes Biom sperrt `/cam` ·
im erlaubten Biom geht `/cam` wieder · der Hungerbalken bleibt im Cam-Modus
stehen, samt Sättigung und Erschöpfung · nach dem Cam-Modus steht der Hunger
wieder wie vorher · Gegenprobe: ohne Cam-Modus zehrt derselbe Effekt sehr wohl ·
ein verletzter Spieler heilt im Cam-Modus nicht nach, weder in `peaceful` noch
aus der Sättigung heraus · Gegenprobe: ohne Cam-Modus heilt er in beiden Fällen
sehr wohl · ein geworfener Trank geht im Cam-Modus am Spieler vorbei, der
Splash-Trank wie der verweilende · Gegenprobe: ohne Cam-Modus wirken beide auf
ihn · der Körper wird von beiden weiterhin getroffen und beendet damit den
Cam-Modus · die Meldung dazu nennt den Effekt, an dem es lag · die Meldung zu
einem Treffer auf den Körper nennt, was ihn getroffen hat: ein fallender Amboss
ist kein Angriff, sondern „a falling anvil“, ein Kaktus heißt „a cactus“ statt
CONTACT, ein Mob heißt wie in `mob-names` und einer mit eigenem Namen so, wie
er heißt · eine eigene Sprachdatei liefert auch die Namen, und was ihr fehlt,
kommt aus der englischen · ebenso den Namen eines Effekts, den die Ablehnung
beim Start nennt · `/cam` startet
mit einem positiven und einem neutralen Effekt, mit einem schädlichen nicht ·
auf `false` sperrt jeder Effekt, auf `true` keiner · die Ablehnung nennt jeden
schädlichen Effekt und nur die · `actionbar-on` und `actionbar-off` schalten
jeweils nur ihre eigene Zeile ab · ohne `actionbar-off` wird die Zeile zum
Start beim Ende geleert, voreingestellt nicht ·
`message-settings.enabled: false` nimmt die Action-Bar mit · die Startzeilen
stehen voreingestellt im Log · die `config.yml`, wie das Plugin sie mitbringt,
lädt ohne einen Hinweis, das Plugin ändert nichts an ihr, und mit ihr startet
der Cam-Modus, zeigt den Körper aus `body.type`, läuft weiter und endet mit
`/cam` · voreingestellt gilt `language: en` mit der
mitgelieferten `lang/en.yml` · eine eigene Sprachdatei liefert ihre Texte,
und was ihr fehlt, kommt aus der englischen · eine freie Farbe (`&#ff8800`)
kommt im Chat und in der Action-Bar an, dort auch an der Taste `{key}` und am
Text dahinter · ist die Datei kaputt, meldet der
Reload das mit Datei und Zeile, meldet keinen Erfolg und lässt die bisherigen
Texte stehen - und auch die `config.yml` aus derselben Runde · eine Sprache
ohne Datei wird gemeldet und fällt auf Englisch zurück · ein vertippter
Schlüssel in der `config.yml` wird gemeldet, ebenso Texte, die noch dort
stehen, als ein unbekannter Abschnitt mit nur einer Meldung ·
`mirror-damage.debug` gilt nicht als unbekannt · fehlen der `config.yml` eine
Zeile, deren Kommentar stehen blieb, ein Schlüssel mit Kommentar und ein ganzer
Abschnitt, trägt der Reload sie wieder ein, Zeichen für Zeichen wie in der
mitgelieferten und an ihrer Stelle, während eigene Kommentare und Werte bleiben
· die Datei davor liegt als `backups/config.yml.bak` im Ordner der Sicherungen, Konsole und Chat nennen
die Schlüssel, ein zweiter Reload ändert nichts · ebenso in `lang/en.yml` ein
Text, der ohne Kommentar zurückkommt, und eine Namensliste mit ihrer Zeile
darüber · eine Datei, die nicht als UTF-8 gespeichert ist, bleibt Byte
für Byte, mit Meldung · eine eigene Sprachdatei mit einem Text bleibt, wie sie
ist · eine ältere Datei ohne `config-version` und `show-mode` bekommt
`show-mode: fixed` · `tour:` heißt danach `follow:` · ein offenes
Portal trägt den Kamera-Spieler in den Nether · ein verbotenes Biom dahinter
holt ihn zurück · danach lässt
dasselbe Portal ihn gar nicht mehr durch · ein drüben neu gebautes Portal gibt
das gemerkte wieder frei · ein drüben abgebautes ebenso · auf
`cam-area.level: start` holt ihn auch das verbotene Biom nicht zurück · auf `portals.nether: false`
trägt das Portal ihn gar nicht erst hinüber · im Cam-Modus lässt sich kein
Hebel umlegen, kein Block abbauen und keine Druckplatte auslösen · kein Bild
im Rahmen drehen, kein Fenster einer Kistenlore öffnen und kein Boot
besteigen · Gegenprobe: ohne Cam-Modus geht
jedes davon sehr wohl · das Inventar ist im Cam-Modus leer und danach wieder
da · die Rüstung ist im Cam-Modus abgelegt und danach wieder angezogen · eine
Erfahrungskugel neben der Kamera wird dem Kamera-Spieler und dem, der ihn
sieht, laufend neu geschickt, damit sie auch bei ihnen liegen bleibt, und
liegt auf dem Server noch, wo sie hinfiel · je weiter weg, desto seltener -
vier Blöcke halb so oft wie zwei, sechseinhalb ein Viertel, zehn ein Zehntel
- und siebzehn Blöcke weg gar nicht · fliegt die Kamera schnell, kommt eine
Kugel zwanzig Blöcke voraus neu, eine fünfzehn Blöcke neben der Flugbahn
nicht · nach dem Cam-Modus keine mehr, und mit
`player-visibility: cam` dem nicht, der die Kamera nicht sieht · eine
Kugel, die dem Spieler beim Start schon folgte, folgt der Kamera nicht · ein
Pfeil, ein Pfeil mit Schlag II, ein geworfener Dreizack, TNT und die
Schläge eines Spielers auf den Körper stoßen den Spieler genau dorthin, wo
derselbe Treffer ihn ohne Cam-Modus hinstößt - vom Schützen weg und nicht
zu ihm hin -: ein Schlag, ein Sprintschlag voll und halb ausgeholt, ein
Schwert mit Rückstoß II, ein Schwungschlag, der den Körper neben seinem Ziel
trifft, ein Speerstich und ein Speerstich mit Rückstoß II, ein Streitkolben,
der neben dem Körper aufschlägt, zwei Windkugeln, die mit ihrem Treffer
explodieren, und eine Feuerwerksrakete und ein Wurftrank des Schadens, die
daneben platzen · ein Wüstenzombie, der mit dem Körper anders steht als mit dem
Kopf, stößt entlang des Körpers, ein Eisengolem wirft hoch, und der
Schallstoß eines Wärters schleudert weit weg, alles wie ohne Cam-Modus ·
Pfeil, TNT, Windkugel, Sprintschlag und Speerstich auch mit
`damage-mode: false` · die Tränke, die Meldungen zu einem Treffer und jede
Probe zum Rückstoß mit Körpertyp `armorstand` und mit `mannequin` · auf
`movement-sensitivity: normal` schiebt ein Mob den Körper nicht, auf `pushable` bei
`mannequin` schon und beendet damit den Cam-Modus, bei `armorstand` nicht · am
äußersten Rand eines Blocks bleibt der Körper oben, auch der schmalere
Rüstungsständer · verschwindet der Block unter dem Körper, fällt er auch,
während die Kamera dreißig Blöcke weg ist und Paper Entitäten dort ruhen
lässt · ein Wärter greift
den Körper mit `mob-target: vanilla` an und mit `false` nicht, auch wenn ihn der
Kamera-Spieler reizt · ein Eisengolem, der beim Start hinter dem Spieler her
ist, geht mit `mob-target: vanilla` auf den Körper los, und er wie ein
Zombie verliert mit `false` sein Ziel · ebenso ein Hoglin und ein Piglin,
die ihr Gehirn steuert, und wen der Körper angezogen hat, der ist nach dem
Ende wieder hinter dem Spieler her · mit `mobs-look-at-player: false` sieht
weder eine Kuh noch ein fahrender Händler den Kamera-Spieler an, auch nicht
aus nächster Nähe, einen Spieler ohne Cam-Modus daneben aber sehr wohl ·
Gegenprobe: mit `true` sehen beide den Kamera-Spieler an · der
Name steht als TextDisplay genau dort über dem Körper, wo sonst sein
Namensschild hinge, trägt den Text aus `armorstand.name-format`, folgt dem
Körper und wird mit ihm eingesammelt · der Körper selbst trägt keinen Namen
mehr · voreingestellt steht `body.type: mannequin` da · der alte Wert `2`
und ein unbekannter Wert werden gemeldet und sind ein Rüstungsständer,
kein Mannequin · unsichtbar ist
der Körper bei beiden Typen ein einziges unsichtbares
Mannequin, ohne Rüstungsständer, mit dem Namen darüber · voreingestellt ist
der Name gelb, nicht durch Wände zu sehen, hat den Hintergrund eines
Namensschilds, Größe 1 und 64 Blöcke Sichtweite, mit `shadow: false` keinen
Schatten · jeder
Schalter unter `body.name` ändert genau das, und fest hell ist der Name
dabei immer · seine Farbe ist der Farbcode vorn in `armorstand.name-format`,
auch eine freie Farbe (`&#ff8800`), ohne einen ist er gelb, ein Farbcode weiter
hinten gilt weiter · `\n` beginnt
eine neue Zeile · `name-visible: false`
setzt keinen Namen · über dem unsichtbaren Kamera-Spieler steht sein Name als
TextDisplay, wo sonst sein Namensschild hinge, trägt den Text aus
`player.name-format` und folgt ihm im Flug · mit `name-mode: move` sitzt er nicht auf
ihm, mit `ride` sitzt er als Passagier auf seinem Kopf, die Schrift auf der
Höhe des Namensschilds · sein Namensschild ist abgeschaltet, mit
`name-visible: false` wieder da · ein Spieler ohne Cam-Modus sieht den Namen,
ein anderer Kamera-Spieler auch, der Kamera-Spieler selbst nicht ·
voreingestellt ist er weiß, sonst wie der Name über dem Körper · jeder
Schalter unter `appearance.name` ändert genau das, ohne den Namen über dem
Körper anzufassen, und der Text ist frei, etwa „Cam von {player}“, mit seiner
Farbe vorn (ohne eine weiß) · ein unbekannter `name-mode` wird gemeldet und
fällt auf `move` zurück · mit `invisible: false` trägt er
den Namen ebenso · mit `player-visibility: cam` sieht ihn nur, wer selbst
im Cam-Modus ist · mit `player-visibility: false` und `name-visible:
false` gibt es keinen · in beiden Modi steht er nach der Reise durch das
Netherportal drüben wieder über ihm, am Portal bleibt nichts zurück, und das
Beenden bringt ihn aus dem Nether zurück zu seinem Körper · mit `ride` nimmt
`/tp` in derselben Welt den Namen mit, nach `/tp` in den Nether sitzt er dort
wieder auf ihm, und `/cam` bringt ihn aus derselben wie aus der anderen Welt
zu seinem Körper, ohne dass ein Name zurückbleibt · der
eigene Körper bleibt anklickbar und beendet damit den Cam-Modus · einen
Sulfur Cube mit einem Block darin kann die Kamera weder wegschieben noch
wegschlagen · Gegenprobe: ohne Cam-Modus geht beides · er steht nur fest,
solange die Kamera ihn berühren könnte, vier Blöcke daneben und nach dem
Cam-Modus ist er wieder frei · ein Würfel, der mit dem Widerstand entladen
wurde, kommt ohne ihn wieder ·
die Kamera wird von einem Happy Ghast abgehoben, ohne Cam-Modus bleibt der
Bot darauf stehen, von einem Ghastling nur so weit, wie er stillstünde, und
unter einer niedrigen Decke gar nicht · der Cam-Modus läuft voreingestellt im Abenteuermodus,
auf `survival` und `creative` im eingestellten und auf `keep` in dem, in dem
der Spieler gerade steht · beim Aussteigen kommt er in jedem Fall in seinen
Startmodus zurück · ein unbekannter Wert wird gemeldet und fällt auf
`adventure` zurück · aus dem Zuschauermodus heraus wird `/cam` bei jedem der
vier Werte abgelehnt, und der Spieler bleibt dabei Zuschauer · auch in
Überleben und Kreativ lässt sich im Cam-Modus kein Block abbauen, Gegenprobe:
ohne Cam-Modus geht es in beiden sehr wohl · was im Cam-Modus in die Taschen
kommt, ist im nächsten Tick wieder weg - was ihm jemand gab oder ein Kit ihm
gleich anzog, hat er danach unter seinen Sachen, und was nicht mehr hineinpasst, liegt am Körper · auf `allow-lava-flight: false` bleibt
die Kamera über der Lava stehen, auf `allow-water-flight: false` über dem
Wasser, auf `allow-powder-snow-flight: false` auf dem Pulverschnee und mit dem
Kopf unter einer Decke daraus, der Cam-Modus läuft dabei weiter und die
Meldung kommt · wer schon im Wasser ist, kommt heraus, aber nicht tiefer hinein
· in Lava, Wasser und Pulverschnee startet `/cam` dann nicht, und die Ablehnung
sagt warum · voreingestellt ist nur der Flug durch Lava aus · Gegenprobe: mit
`true` geht all das, und die Lava bleibt auch
dicht vor der Kamera Lava · gesperrt und mit `border-mode: barrier` landet die
Kamera auf der Lava wie auf einem Block, ohne zurückgesetzt zu werden, und die
Wand zeigt Lava als Magma, Wasser als blaues Glas und Pulverschnee als Schnee
· am Grund des Beckens, wo das Wasser nur an Glas, Gras und Wasser grenzt,
bleibt es Wasser · liegt darunter eine Stufe, wird es gleich zur Wand, und ist
sie weg, wieder Wasser · läuft Wasser in einem Steinrahmen ab, zeigt es erst
Glas, dann nur noch Wasser und Luft: Die Wand blitzt dazwischen nicht wieder
auf, weder als Glas noch als Barriere (der Bot schreibt dafür jeden Block mit,
den der Client dort bekommt) · mit `push-back` bleibt die Lava Lava, und wer hineinfällt, wird
zurückgesetzt · mitten im Fall startet `/cam` nicht, auch nicht mit Sanftem
Fall hoch in der Luft, und die Ablehnung sagt warum · Gegenprobe: so hoch wie
ein Sprung über dem Boden geht es · auf dem Rücken eines Happy Ghasts startet
`/cam` nicht, liegt dort auch ein Block, schon · im Bett startet `/cam` nicht, und die
Ablehnung sagt warum; aufgestanden geht es · nimmt `/gamemode` dem
Kamera-Spieler das Fliegen, darf er gleich wieder fliegen und fliegt, und nach
dem Ende darf er es so wie vor dem Start · das Mannequin atmet und friert mit der
Luft und dem Frost weiter, die der Spieler beim Start hatte, und nach dem
Aussteigen hat der Spieler die des Mannequins; mit Wasseratmung ertrinkt es
nicht, und mit Feuerresistenz tut ihm Feuer nichts, ebenso wenig, was eine
Spielregel wie `fall_damage` von Spielern fernhält oder wovor ihn Leder und
Eisläufer schützen; wer fliegen darf, dessen Körper darf auch fallen · voreingestellt steht
`border-mode: barrier` mit `border-block: barrier`, `border-block-water:
blue_stained_glass`, `border-block-lava: magma_block`,
`border-block-powder-snow: snow_block` und `border-radius: 5` da · die Kamera
bleibt dann an `max-distance` und an einem verbotenen Biom stehen, ohne je
zurückgesetzt zu werden, und die Meldung kommt · die Wand steht nur im Client
des Kamera-Spielers: der Server hat dort Luft, ein zweiter Spieler ebenso, und
nach dem Cam-Modus ist sie auch bei ihm wieder weg · Wasser, Lava und
Pulverschnee zeigt sie als blaues Glas, Magma und Schnee, eine Stufe und einen
Tropfstein ersetzt sie, einen ganzen Steinblock lässt sie stehen - in der Welt
bleibt alles, wie es war, und nach dem Cam-Modus sieht der Spieler es auch
wieder · `border-block-water` nimmt einen anderen Block, und mit `water` steht
dort `border-block` · auf
`push-back` kommt die Kamera auch nicht weiter, wird dabei aber zurückgesetzt ·
mit `max-distance-mode: false` gibt es keine Grenze · `border-block: air`
schreibt `/cam reload` als keine Grenze um (`push-back`, `max-distance-mode:
false`, `cam-area.level: start`, `border-block: barrier`), und die Kamera läuft
weiter frei · `border-mode: false` gibt es nicht mehr: `/cam reload` schreibt dafür
`push-back`, `max-distance-mode: false` und `cam-area.level: start` in die
Datei, und die Kamera läuft weiter frei · `border-radius: 0` ebenso, dazu
`border-radius: 5` ·
ein unbekannter Block und ein zu großer Radius werden gemeldet, und
die Wand steht mit dem Ersatz · `border-radius: 32`, so weit, wie der
Testserver die Welt schickt, wird nicht gemeldet · damit steht die Wand vom
Körper aus rundum auf `max-distance`, wo sie mit 5 noch nicht steht · wird
ein Block in ihr zur Stufe, steht dort gleich wieder die Wand, ein ganzer
Steinblock bleibt stehen, und ist er weg, steht dort wieder die Wand · die
Kamera bleibt auch damit an `max-distance` stehen, ohne zurückgesetzt zu
werden, und nach dem Cam-Modus ist die ganze Wand weg · setzt sich der
Kamera-Spieler per `/tp` in eine andere Welt, bleibt der Chunk seines Körpers
geladen, Körper und Name stehen weiter, und `/cam` räumt danach beide
Körpertypen weg; danach lässt das Plugin den Chunk wieder los · ein Körper
mit der Marke des Plugins, den ein Absturz in einem entladenen Chunk
zurückgelassen hat, verschwindet, sobald der Chunk geladen wird, ein
Rüstungsständer ohne die Marke bleibt stehen · wer im Cam-Modus von einem
Plugin wie `/tpa` oder mit `/tp` teleportiert wird, ist danach heraus, steht
am Ziel, hat seine Sachen wieder, sein Körper ist weg, und die Meldung
kommt · wer zu einer Kamera in der Luft teleportiert wird, landet bei ihrem
Körper, ihr Cam-Modus endet, und die Meldung nennt, wer kam · ebenso mit
EssentialsX, das ihn am Boden unter der Kamera absetzen will, und nach
`/tpahere`, auch wenn der Cam-Modus vor dem Ja endet · mit
`teleports.plugin: false` und `teleports.command: false` bleibt der
Kamera-Spieler im Cam-Modus, und wer zu ihm kommt, kommt bei der Kamera an ·
`/back` führt danach an den Körper und nie zur Kamera, auch wenn es vorher schon
woandershin führte, und auf der Platte steht er am Ziel statt in der Luft an der
Kamera ·
eine Ender-Perle von vor dem Cam-Modus bringt den Spieler selbst hin: er ist
heraus, steht bei ihr, hat seine Sachen wieder, sein Körper ist weg, und die
Meldung kommt; mit `teleports.ender-pearl: false` nimmt sie nur die Kamera mit ·
`mob-spawning: body` lässt einen Spawner nicht laufen, solange nur die Kamera
bei ihm ist, wohl aber, wenn der Körper davor steht; `camera` lässt ihn mit
der Kamera laufen, `false` auch mit dem Körper davor nicht · nachts kommen mit
`camera` um eine Kamera 200 Blöcke vom Körper Monster, mit `body` dort keine;
hängt die Kamera über dem Körper, kommen mit `body` Monster, mit `false`
keine · mit `body` löst eine Kamera weit vom Körper keine Belagerung eines Dorfs
aus, und neben ihr bleibt die Falle eines Skelettpferds gespannt; am Körper
kommt beides · die Kamera in einem Stück Wüste bringt kein Kriterium von
„Abenteuerzeit“, `/advancement` im Cam-Modus keinen Fortschritt, ein Rezept
aber schon; ohne Cam-Modus bringt dieselbe Wüste das Kriterium, und mit
`progress-guard.advancements: false` auch die Kamera · die geflogene Strecke
zählt im Flug mit und steht nach dem Ende wieder wie vorher, mit
`progress-guard.statistics: false` bleibt sie stehen ·
voreingestellt ist `exit-key` an · zu Beginn steht der Hinweis auf die
Taste und auf `/cam` in der Action-Bar, die Taste als Keybind
`key.swapOffhand` · die Taste zum
Tauschen der Hände beendet den Cam-Modus, und was der Spieler vorher hielt,
ist danach in derselben Hand · Gegenprobe: ohne Cam-Modus tauscht sie die
Hände · mit `exit-key: false` nennt der Hinweis nur noch `/cam`, und die
Taste lässt den Cam-Modus laufen · `action-bar.on-seconds: 5` hält die Startzeile fünf
Sekunden, mit `0` kommt gleich der Abstand ·
voreingestellt schreibt `cam-log` nichts · eingeschaltet steht der Start mit
Name, UUID und dem Platz des Körpers in `logs/<Datum>.log`, das Ende mit
Grund, Dauer, geflogener Strecke, weitestem Abstand und letztem Platz der
Kamera · ein Ende durch `/cam reload` heißt `reload` · mit `console: true`
stehen die Zeilen auch im Server-Log · `keep-days` löscht eine alte Datei,
eine fremde bleibt · mit `flight-limit: battery` zeigt die Bossbar im Flug
den Akku · ein Akku mit 5 Sekunden ist nach etwa 5 Sekunden leer und beendet
den Cam-Modus, danach zeigt die Bossbar, wie er lädt, auch nach dem
Neuanmelden · mit leerem Akku wird `/cam` abgelehnt, und die Meldung nennt
die Zeit bis zum nächsten Start · `/cam stats` zeigt den Ladestand, und er
steht in der Datei unter `playerdata/stats/` · mit schnellerem Laden geht
`/cam` nach ein paar Sekunden wieder, und ist er voll, verschwindet die
Bossbar; voll bleibt er auch, wenn erst nach dem Abmelden
`recharge-offline: false` kommt · mit `show-bossbar-charging: false` gibt es nach dem Ende keine ·
mit `flight-limit: time-limit` gibt es keinen Akku · voreingestellt kostet
der Start nichts (`xp: 0`, `money: 0.0`, `items: {}`, ohne einen Schalter) ·
ohne die Level und Items von `start-cost` startet der Cam-Modus nicht, und die Meldung nennt
Kosten und was fehlt · mit allem startet er, die Meldung sagt, was es
gekostet hat, und genau das ist weg · reicht es nur für einen Teil, wird
nichts genommen · mit `xp-type: points` kostet er Punkte statt Level, und es
bleibt genau der Rest · `money` ohne Vault kostet nichts und steht einmal in
der Konsole · `/cam stats` zählt einen Flug, seine Strecke und den weitesten
Abstand zum Körper, die Zahlen stehen in der Datei unter
`playerdata/stats/` · ein unbekannter Name wird gemeldet, ein unbekanntes
Wort nach `stats` sagt, wie es geht, die Konsole darf jeden ansehen ·
`view-others: admin` lässt ohne op nur den eigenen Namen zu, `all` auch
andere, und ein `false` aus einer alten Datei wird `admin` · `/cam stats reset` setzt die eigene
auf null · `/cam stats reset <Name>` setzt die eines anderen auf null, von
der Konsole auch, während er abgemeldet ist, und online erfährt er, wer es
war · ein unbekannter Name wird gemeldet, ohne op
(`camplugin.stats.reset`) darf er nur sich selbst zurücksetzen · mit `statistics.enabled: false` sagt `/cam stats`, dass sie aus
ist · die Datei des Absturzschutzes liegt unter `playerdata/crash/`, und
eine, die vor dem Update noch direkt unter `playerdata/` lag, gibt dem
Spieler beim Betreten trotzdem alles zurück: er steht an der Stelle aus der
Datei, sie ist weg, und Spielmodus und Flug sind die aus der Datei · nach dem
Absturz steht die geflogene Strecke der Statistik wieder wie vor dem
Cam-Modus, obwohl der `save-all` davor sie mit der Strecke der Kamera auf die
Platte geschrieben hatte, und er leuchtet nicht mehr · stürzt der Server kurz
nach dem Ende ab, nachdem ein `save-all` ihn im Cam-Modus auf die Platte
geschrieben hatte, ist er nach dem Neustart, wie das Ende ihn hinterließ: mit
seinen Sachen, im Überlebensmodus, am Körper, ohne Leuchten · fehlt nach
einem Absturz im Cam-Modus die Datei, nimmt ihm die Notiz in seinen Daten
trotzdem das Leuchten ab ·
`action-bar.display: start-only` zeigt die Startzeile mit dem Hinweis nur zu
Beginn, danach kommt nichts mehr, `false` gar nichts davon · `/cam back` setzt die Kamera an den
Körper, der Cam-Modus läuft weiter, mit dem Ton und der Zeile in der
Action-Bar, und sie fliegt danach weiter · mit `back-command.enabled: false`
sagt `/cam back`, dass es aus ist, und die Kamera bleibt, wo sie ist, ohne
Cam-Modus, dass er keinen hat · `end-warning` warnt beim Zeitlimit bei 10 und
5 Sekunden Rest mit Ton und Zeile, danach endet der Cam-Modus, mit
`seconds: []` ohne Warnung, und seine Bossbar hat ihren Text, sobald sie da ist · der
Akku warnt bei 10 Sekunden · `body-alarm`
warnt mit `mob-target: vanilla` vor dem Zombie, der auf den Körper losgeht,
bevor er trifft, mit Ton · mit `mob-target: false` kein Alarm · ein Spieler
nahe am Körper löst voreingestellt keinen aus (`player-radius: 0`), mit
`player-radius: 10` schon ·
hinter der Zeile von `/cam list` stehen die Klicks auf `/cam tp <Name>
camera` und `body`, ohne `camplugin.teleport` nicht - einen Schalter
`cam-list.teleport` gibt es nicht mehr · `/cam tp ... body` stellt neben den Körper, nicht hinein · zur Kamera geht
es im Überlebensmodus nicht, im Kreativmodus steht der Spieler danach bei
ihr in der Luft · der Cam-Modus des anderen läuft dabei weiter ·
voreingestellt ist `start-delay` aus, mit `seconds: 0` und ohne einen Schalter ·
mit 3 Sekunden zählt
die Action-Bar nach `/cam` 3, 2, 1 herunter, jede Sekunde mit dem Ton, und
erst dann beginnt der Cam-Modus · ein Schritt, ein Treffer und ein zweites
`/cam` brechen den Start ab · wer `start-cost` nicht zahlen kann, hört es
gleich, bezahlt wird erst beim Start · mehr als 60 Sekunden werden gemeldet ·
voreingestellt ist `cam-trail` an (der Testserver startet es aus), und ausgeschaltet sagt `/cam trail` das · mitten im Flug
heißt es „still in cam mode“ · danach nennt `/cam trail` von der Konsole die
Strecke ohne den Sprung von `/cam back`, den Platz des Körpers und den
letzten der Kamera · der Spieler bekommt die Linie als Partikel, alle mit dem
Flag für die Sichtweite und alle auf dem geflogenen Weg, keinen quer zurück,
wo `/cam back` die Kamera versetzt hat · `/cam trail` ohne Namen blendet sie
aus, mit `show-mode: fixed` hört sie nach `show-seconds` von selbst auf · mit
`dynamic` steht ein Flug bis `show-min-blocks` `show-min-seconds` da, ab
`show-max-blocks` `show-max-seconds`, dazwischen entsprechend, ein Flug, der
noch läuft, `show-max-seconds` lang · mit `forever` steht sie, bis
`/cam trail` sie ausblendet · eine ältere Datei ohne `show-mode`, mit
`show-seconds`, geht mit `fixed` weiter, ohne Warnung · ein Name ohne Flug wird
gemeldet, ohne `camplugin.trail` fehlt das Recht, und `enabled: false`
vergisst die Flüge (mit `storage: memory`) · voreingestellt liegen sie in
Dateien (`storage: file`) und bleiben 30 Tage (`keep-days`) · ein Flug von
vorher bekommt mit dem Umschalten seine Datei unter
`playerdata/trails/<UUID>/`, ein neuer, wenn er endet, mit Name, Start und
der Linie zuletzt · nach `enabled: false` und wieder `true` sind beide aus den
Dateien da, die Linie des neuesten aus seiner Datei · einer, der vor 40 Tagen
endete, ist danach mit seiner Datei weg · mit `flights: 0` und `keep-days: 0`
bleibt einer von vor 400 Tagen, `flights: 1` löscht die Datei des älteren ·
nach einem zweiten Flug zeigt `/cam trail <Name>` nur
den neuen, mit Knöpfen für `[1]`, `[2]` und `[all]`, `/cam trail <Name> 2`
nur den alten und `all` beide, mit `dynamic` so lange, wie beide Strecken
zusammen ergeben, Flug 3 gibt es nicht, und die
Tab-Vervollständigung bietet `1`, `2` und `all` an · `flights: 1` lässt nach
dem Reload nur den letzten stehen · mit `statistics.enabled: false` schlägt
`/cam` kein `stats` mehr vor und `/cam stats` weder `reset` noch `player`, mit
`flight-limit: battery` steht es für den Akku wieder da, ohne `reset` ·
nach `/cam stats reset` stehen die Spieler online da, ohne op keiner ·
ohne op (`camplugin.list`) fehlt `list` bei `cam-list.access: admin` in den
Vorschlägen, und `/cam list` ist für ihn aus, die Konsole darf es immer ·
voreingestellt ist `viewpoints` an, mit 10 Punkten und `storage: file` ·
`/cam spot set` merkt sich die Stelle mit der Blickrichtung, als Kamera und zu
Fuß, und `/cam spot <Name>` setzt die Kamera dorthin, groß und klein egal, mit
`sounds.spot` und der Zeile in der Action-Bar, der Cam-Modus läuft weiter ·
ohne Cam-Modus springt sie nicht · `/cam spot list` zeigt die Punkte mit den
Klicks zum Hinspringen und zum Löschen, und in der Datei stehen sie unter
`spots` · zu weit mit `max-distance: 6`, in einem verbotenen Biom, mit einem
Stein an der Stelle und unter `max-distance-mode: signal` hinter Grundgestein
springt sie nicht, die Meldung sagt warum · ein falscher Name, ein Wort des
Befehls, ein unbekannter Punkt und ein voller Platz werden abgewiesen, ein
Name, den es gibt, wandert trotzdem, und gelöscht ist gelöscht · die
Tab-Vervollständigung bietet `set`, `delete`, `list` und die Namen an · auch
`==` ist ein Name: gesetzt und geteilt steht er nach dem Reload wieder da, und
keine Datei ist unlesbar · mit
`storage: memory` steht nichts in der Datei, nach dem Reload ist der Punkt
noch da, und zurück auf `file` ist er weg und die Punkte aus der Datei wieder
da · voreingestellt ist `photo-mode` an und hat nur noch `enabled` - was er
ausblendet, wählt jeder selbst, ohne Wahl alles ·
`/cam photo` nimmt dem Bot den zweiten Spieler und den eigenen Körper mit Namen
aus dem Bild, der zweite Spieler sieht den Körper weiter, und sein Anstupsen
kommt trotzdem an · die Seite zum Teilen eines Punkts, die
Tab-Vervollständigung dazu und die Admin-Seite zum Stoppen und Bannen nennen
ihn weiter, die Admin-Seite auch mit `player-visibility: cam` · dort schlägt
`/cam follow invite` ihn vor, aber nicht, solange ein Vanish-Plugin ihn versteckt · ein neuer
Kamera-Spieler und sein Körper bleiben unsichtbar · ein zweites `/cam photo` und das Ende des Cam-Modus zeigen alles
wieder, und wer im Foto-Modus geht und wiederkommt, ist wieder zu sehen ·
`/cam photo mobs` im laufenden Foto-Modus zeigt die Schweine sofort wieder,
noch einmal blendet sie sofort aus · hat der Bot `players` abgewählt (auch ohne
Cam-Modus), bleibt der Spieler im Bild, ohne `mobs` das Schwein, ohne `items`
Stein und Kugel, ist alles abgewählt, sagt `/cam photo`, dass er nichts
ausblendet · ohne Cam-Modus und mit `enabled: false` geht `/cam photo` nicht,
vorgeschlagen wird es samt `players`, `bodies`, `mobs` und `items` immer · voreingestellt sind `cam-time` und `cam-weather` an · `/cam time
sunset` zeigt dem Bot 12000, eine Zahl gilt in Ticks, 24000 wird abgewiesen,
`reset` gibt die Zeit der Welt zurück, und der zweite Spieler sieht die ganze
Zeit die der Welt · `/cam weather rain` lässt es beim Bot voll regnen und beim
zweiten Spieler nicht, ein Gewitter gibt es nicht · das Ende des Cam-Modus gibt
Zeit und Wetter zurück · ohne Cam-Modus und mit `enabled: false` geht keins von
beiden, vorgeschlagen werden sie nur im Cam-Modus · voreingestellt ist
`night-vision.player-choice` an · `/cam nightvision on` gibt auch am Tag
Nachtsicht, `off` nimmt sie auch um Mitternacht, allein schaltet es wieder an,
`reset` gibt `dark` zurück · vor dem Cam-Modus gewählt, gilt es für den
nächsten Flug und den danach · mit
`player-choice: false` ist der Befehl aus, und eine Wahl von vorher gilt nicht ·
voreingestellt ist die Sperre durch Nähe aus, mit `cam-safety.nearby-radius: 0.0` und
ohne `nearby-players` · mit `nearby-radius: 16` startet `/cam` mit einem Spieler drei Blöcke daneben nicht, die
Meldung sagt, von wem man wie weit weg muss (13 mehr), zwanzig
Blöcke weg geht es, mit `nearby-radius: 25` nicht (5 mehr) · für den anderen gilt dasselbe, ein Spieler im
Cam-Modus zählt nicht, mit `cam-safety.delay: 0` bleibt die Sperre durch Nähe, erst
`nearby-radius: 0` nimmt sie weg · die eigene Nachtsicht gilt voreingestellt
(`storage: file`) auch nach dem Ab- und Anmelden und steht in
der Datei des Bots unter `settings`, mit `storage: memory` ganz oben sagt die Meldung,
dass sie bis zum Neustart gilt, und nach dem Ab- und Anmelden und `/cam reload`
gilt sie weiter, zurück auf `file` gilt wieder die Datei · ebenso Zeit und
Wetter ·
voreingestellt steht ganz oben `storage: file` und `flight-speed.remember:
true` da, ein Abschnitt `player-settings` nicht mehr (der Testserver schaltet
`remember` für alle anderen Abschnitte ab) · mit `remember: true`
beginnt der nächste Flug so schnell, wie der letzte aufhörte, auch nach dem
Ab- und Anmelden, mit `false` wieder mit `flight-speed.start` · mit `time:
true` und `weather: true` beginnt der nächste Flug mit dem Sonnenuntergang
und dem Regen von vorher, `reset` nimmt beides zurück, voreingestellt endet
beides mit dem Cam-Modus · voreingestellt sind `viewpoints.sharing` und
`visitor-camera` an · `/cam spot set` gibt dem Punkt das erste Symbol von
`viewpoints.icons` · `/cam spot share` teilt einen Punkt mit dem zweiten
Spieler, der es mit einem Knopf auf `/cam visit` erfährt, ihn in `/cam spot
list` und in der Tab-Vervollständigung findet, und er steht in
`playerdata/shared-spots.yml` · zweihundert Blöcke weg springt `/cam spot
Besitzer:Name` nicht, `/cam visit` aber schon, im Cam-Modus und ohne, die
Action-Bar zeigt den Abstand zum Punkt, `max-distance` hält die Kamera am
Punkt fest, und `/cam back` bringt sie zum Körper · nimmt der Besitzer das
Teilen zurück, ist die Kamera des Besuchers wieder beim Körper, und der Punkt
ist für ihn weg · `all` teilt mit allen, ein unbekannter und der eigene Name
werden abgewiesen, die Tab-Vervollständigung bietet `all` und die Spieler an
· ein verbotenes Biom am Punkt sperrt den Besuch, ohne dass der Cam-Modus
startet · mit `visitor-camera.enabled: false` ist `/cam visit` aus, mit
`viewpoints.sharing: false` das Teilen, und ein gelöschter Punkt ist für
niemanden mehr geteilt · voreingestellt ist `resume-command` an, mit
`storage: file` · `/cam resume` startet den Cam-Modus, und die Kamera steht,
wo der letzte Flug aufhörte, und schaut dorthin, mit `sounds.spot` und der
Zeile in der Action-Bar, im Cam-Modus springt sie gleich zurück, und das Ende
steht in der Datei unter `last-flight` · mit `max-distance: 2` und mit einem
Stein an der Stelle startet der Cam-Modus dafür nicht, die Meldung sagt warum
· mit `enabled: false` ist der Befehl aus, mit `storage: memory` fängt es leer
an, und ein Flug von dann ist nach dem Reload noch da · voreingestellt ist `anti-scouting` aus, mit `radius:
32.0` und `measured-from: body` · eingeschaltet mit `radius: 6` sieht der
zweite Spieler im Cam-Modus den Bot zehn Blöcke weit nicht, drei Blöcke
daneben schon, mit der Kamera neben dem Bot unter `body` nicht und unter
`camera` schon, und genauso schlägt `/cam follow invite` ihn vor oder nicht ·
den Körper des Bots im Cam-Modus zehn Blöcke weit sieht er
nicht, nach dem Cam-Modus wieder · der Bot mit op und damit
`camplugin.antiscout.bypass` sieht ihn trotzdem · voreingestellt steht
`menu.access: menu` da (der Testserver stellt für alle anderen Abschnitte `both`
ein) · `/cam menu` öffnet das Menü mit den Knöpfen auf ihren
Plätzen, auch im Cam-Modus, und der Kamera-Kopf startet den Cam-Modus · Zeit und
Sonnenuntergang geben dem Bot 12000, nichts kommt ins Inventar · Zeit, Foto-Modus
und Nachtsicht sagen unter ihrem Namen, wie sie stehen, und auf der Seite der
Zeiten steht „Now“ unter der, die gerade gilt · der Foto-Modus nennt, was er
ausblendet, ein Rechtsklick öffnet seine Seite mit Spielern, Körpern, Mobs und
Items, und ein Klick auf die Mobs zeigt sie, ein zweiter blendet sie wieder aus · mit `menu.buttons` steht der
Start auf dem eingestellten Platz und startet von dort, ein Knopf auf einem
besetzten Platz und ein unbekanntes Item werden gemeldet · unter dem Knopf der
Statistik stehen die Zahlen, der Bot mit op hat die Admin-Seite mit „Who is in
cam mode“, den Spielern (Beenden geht mit dem Recht immer) und der Statistik
anderer (Flugspuren nur, wenn trail an ist), und die Liste zeigt ihn im Cam-Modus zum Hinteleportieren
· mit `admin-access: menu` verweist `/cam list` auf das Menü, die Konsole darf
es weiter · auf der Seite der Spieler steht vorn „Everybody“ mit der Zahl im
Cam-Modus, ein Klick bietet Beenden und Sperren an, Beenden beendet alle,
Sperren zeigt die Dauern (für immer vorgewählt), eine gewählte glänzt, der
Grund kommt aus dem Chat, danach steht „Banned“ unter dem Kopf, und „Lift the
ban“ hebt es auf · mit `menu.admin-buttons` steht die Liste auf dem
eingestellten Platz · ein Klick auf den Kopf auf der Seite der Flugspuren
zeigt die Flüge des Bots, den neuesten zuerst, mit Datum, Dauer, Strecke, Start
und Ende; Linksklick zeigt einen, Rechtsklick bringt den Bot an seinen Start,
der letzte Knopf zeigt alle · der Eimer der Flugspuren ist dann ein
Wassereimer mit dem Flug und der Zeit, die bleibt, blendet die Linie aus und
ist danach leer; ein Klick darauf sagt, dass keine zu sehen ist; mit
`show-mode: forever` steht darunter, dass sie bleibt, bis man sie ausblendet ·
ein Umschalt-Klick auf einen Flug löscht ihn, die Seite bleibt offen · der
Knopf unten rechts löscht alle Flüge des Bots erst nach einer Rückfrage,
„Keep them“ behält sie, danach steht die Seite der Flugspuren ohne ihn da ·
„Save a spot
here“ fragt im Chat nach dem Namen, ein Linksklick springt zum Punkt, ein
Klick mit Umschalt löscht ihn · `access: menu` lässt nur das Menü, `command`
nur die Befehle, und `admin-access: menu` gilt dann als `command` - `/cam
list` geht als Befehl, und der Reload sagt warum · ein `access: false` aus
einer alten Datei schreibt der Updater als `command` mit jedem Schalter
einzeln aus (`photo-mode.enabled: false` ...) und `admin-access: command`,
dann geht keins von beiden, `/cam` selbst aber schon ·
voreingestellt steht `bedrock` ohne `apply-to` und ohne `chat-commands` da, und der Java-Bot
merkt davon nichts - die Action-Bar nennt die Taste, hinter den Knöpfen im Chat
steht kein Befehl, unter einem Punkt im Menü stehen die Klicks · mit
`apply-to: all` sagt die Action-Bar nur „type /cam to leave“, hinter den
Knöpfen von `/cam spot list`, `/cam list` und der Einladung zum Folgen steht der
Befehl in Klammern, jede Seite des Menüs hat sechs Reihen und den Titel des
Menüs, eine Seite mit drei oder vier Reihen ist darauf verteilt (Hauptseite:
Punkte und Zeit in der dritten Reihe, Statistik, Start und Admin ganz unten;
Admin-Seite und die Seite, die Führungen abschaltet: zurück ganz unten), der
Knopf der Zeit öffnet eine Seite mit allen Zeiten (die der Welt markiert, der
Knopf oben, zurück ganz unten), noon gewählt gibt dem Bot 6000 und das Menü
wieder, ein Punkt bietet Springen, Teilen und Löschen an, und Löschen löscht
ihn · eine
leuchtende Kamera hat unter `all` Partikel an ihren vier Kanten - mit
`glow-particle: outline` Staub in aqua, der Farbe des Umrisses -, unter
`bedrock` nicht · ein Name mit Punkt vorn gilt als Bedrock-Spieler, mit
`name-prefix: ""` nicht mehr · mit `menu: forms` kommt das Menü auf Bedrock als
Fenster, ohne Truhe; geht jemand vom Server, während das Fenster zum Folgen
offen ist, lädt der Druck auf ihn ihn nicht mehr ein, und wer einen angebotenen
Spot ablehnt, während sein Besitzer das Fenster zum Teilen offen hat, bekommt
ihn mit „take back“ nicht noch einmal angeboten; umbenennen fragt in einem
Fenster nach dem Namen; mit `mixed` ist das Menü die Truhe und nur die Auswahl
ein Fenster; ohne `camplugin.use` lassen sich eine Einladung und ein
angebotener Spot auch im Fenster nicht annehmen ·
im Portal aus dem Ende bleibt die Kamera mit `portals.end: false` stehen, mit
Meldung, kommt mit verbotener Overworld zurück an den Körper und sonst in der
Overworld heraus, und der Cam-Modus läuft weiter · wer einem Leader folgt, gilt
nicht als untätig (`afk.end`) · geht der Leader in ein verbotenes Biom, zählt
die Action-Bar des Followers wie außer Reichweite, und endet die Führung
dabei, ist die Zeile gleich weg · kann der Leader nach `start-delay` niemanden
mehr führen, hört es der Gast · die Flugspur eines Followers ist so lang wie
der Weg des Leaders · mit `mob-target: vanilla` lassen ein ruhiger
zombifizierter Piglin, ein Enderman und eine Spinne am hellen Tag den Körper in
Ruhe, ebenso ein Ghast weit über ihm und ein Ertrunkener mit Dreizack am Tag,
ein Zombie nicht, und ein Schleim, ein Magmawürfel oder ein Schwefelwürfel mit
einem Magmablock, der ihn berührt, verletzt
ihn · gereizte zombifizierte Piglins und Bienen, die hinter dem Spieler her
sind, gehen beim Start auf den Körper los und am Ende wieder auf ihn · der
Geist des Großen Wächters erscheint der Kamera nicht · ein Enderman, den die
Kamera ansieht, geht auf den Körper los, springt
ihr aber nicht nach · der Körper eines Spielers im Vanish lockt keinen Mob an,
und am Ende bekommt keiner den Spieler als Ziel · teleportiert sich jemand im
Vanish zu einer Kamera, kommt er am Körper an, der Flug geht weiter, und nichts
nennt ihn · stehen zwei Kameras am selben Spot, beendet ein Teleport zu einer
nur deren Flug · ein Phantom hoch über dem Körper geht nur auf ihn los, wenn der Spieler
drei Tage nicht geschlafen hat · ein Piglin neben der Kamera lässt den Körper
in Ruhe, wenn der Spieler Gold trägt · eine Kamera dicht neben einem Mob oder
einer Erfahrungskugel schirmt niemanden ab: Der Mob geht auf den Spieler
dahinter los, ein Piglin bleibt auch bei ihm, und die Kugel fliegt zu ihm ·
schlägt ein anderer den Piglin, der hinter dem Körper oder diesem Spieler her
ist, geht er auf den los · wer aus dem Kreativmodus startete, dessen Körper
lässt auch ein Zombie in Ruhe, und ein Pfeil auf ihn beendet nichts · auch die
Seitenköpfe eines Withers lassen von der Kamera ab und nehmen sie nicht
wieder · was dem Spieler beim Start aufsitzt, bleibt beim Körper, auf eine
Kamera kommt keiner, und aus dem Nether kommt er zurück, auch wenn ein Plugin
ihm dort eine Schrift anhängt · hält ein Plugin Inventar, Hunger und Effekte je
Spielmodus, macht der Flug nicht satt, und in keinem Modus bleiben Nachtsicht
und Unsichtbarkeit der Kamera zurück; stellt ihn jemand im Flug mit
`/gamemode` um, hat er danach alles genau einmal · `/hat remove` und ein Kit
mit einem Kopf: Der Kamerakopf bleibt auf und wird nicht seiner, ein anderer
Kopf schon · ein Schild von EssentialsX geht aus dem Cam-Modus nicht, und einen
Klick der Kamera auf einen Block sieht jedes andere Plugin schon abgehalten ·
stellt ein Plugin das Tempo nach einem Weltwechsel zurück, fliegt die Kamera
drüben trotzdem so schnell wie davor, und zurück am Körper läuft der Spieler,
wie er lief · schützt ein Plugin nach jedem Teleport vor PvP, kostet der Schlag
auf den Körper trotzdem, und ein `/spawn` aus dem Cam-Modus in eine andere Welt
lässt dort niemanden fliegen · mit `anti-scouting` schaut ein Follower
weiter durch die Augen seines Leaders, auch weiter weg als `radius` · fliegt
der Leader aus der Reichweite, verliert der Follower mit `lost-seconds: 0` nicht
sein eigenes Signal, und holt der Signalverlust die Kamera an den Körper, gilt
dort wieder die eigene Zeit und nicht die des Spots, von dem sie kam, ebenso
die Nachtsicht nach dem Portal aus dem Ende · eine Region mit `entry: deny`
oder ein gesperrter Plot hält die Kamera nur auf, statt den Cam-Modus dort in der Luft zu beenden · wer
nur in einer Region oder auf einem Plot fliegen darf, darf es nach `/cam`
weiter nur dort, und rettet ein Plugin den Flug über einen neuen Spielmodus,
steht er danach trotzdem am Boden · trägt ihn ein Teleport aus dem Cam-Modus
fort, bleiben Flug und Kreativmodus einer Region dort, ob die Kamera noch darin
war oder schon hinaus, und in eine Kreativzone getragen hat er danach wieder
seinen eigenen Spielmodus; fliegt nur die Kamera durch eine Region mit
Abenteuermodus oder Flugverbot, behält er seinen Kreativmodus und seinen eigenen
Flug, und gibt ein Plugin jedem Spielmodus ein eigenes Inventar, passt es danach zu
seinem · sagt ein Plugin den Teleport einer Kamera ab, fliegt sie weiter, wo sie
war, und die Region, in die er führte, hält sie weiter nur auf · geht der Leader in eine Region, in die ein Follower
nicht darf, zählt dessen Action-Bar, und nach `out-of-reach-seconds` ist das
Folgen vorbei · gibt ein Plugin jedem den Spielmodus der
Welt, in die er kommt, behält er nach einem Flug in eine andere seinen · holt
`max-distance` die Kamera aus dem Nether zurück, schützt ihn danach kein Plugin
vor PvP wie nach einer Reise · sinkt der Happy Ghast, auf dem der Leader reitet,
hält ihn die Kamera eines Followers nicht an, in beiden Ansichten, und sie
fliegt mit, ohne bei jedem Stück zu springen; darf der Follower nicht mit in die
Region, in die der Ghast sinkt, ist sein Leader außer Reichweite, statt dass er
dort stehen bleibt · lenkt der Leader einen Happy Ghast selbst, steht sein Name
über seinem Kopf und die Kamera des Followers über dem Rücken, nicht im Bauch des
Tiers, ein Spot, den sich der Follower dabei merkt, ist im Sattel, und auch mit den
Füßen des Tiers in Lava kann er einladen · sitzt der Leader in einem Boot auf Eis,
für den Server also im Eis, kommt die Kamera des Followers darüber an, und ein
Spot, den er sich dabei merkt, lässt sich anfliegen, das Boot steht oder fährt,
ebenso, wenn er mit einem Plugin auf dem Boden sitzt · mit
`night-vision: dark` zählt im Blick des Leaders das Licht bei ihm · ein getränkter Pfeil auf den Körper bringt ein Achtel
der Zeit des Tranks, der Feuerball einer Lohe zündet den Spieler an, ein
Treffer kommt auch an, während die Kamera im Ende ist, `damage-counts-armor:
false` kostet auch in Diamantrüstung den vollen Schaden, und vier Herzen unter
`damage-mode: custom` sind auf `easy` und `hard` vier Herzen; ein Dreizack mit
Entladung ruft bei Gewitter einen Blitz auf den Spieler, und ein Streitkolben
mit Windstoß wirft den Schläger hoch, ohne Fallschaden danach · `/effect clear`
auf den Spieler macht seine Kamera nicht sichtbar, und die endlose
Unsichtbarkeit eines Vanish-Plugins kommt danach nicht zurück · was er bei
`xp-type: points` behält, zählt nicht als neu verdient · fliegt die Kamera
in ein Portal ins Ende, das für sie zu ist, bleibt auf der Plattform dort, was darauf
steht · ein Schlag der
Kamera weckt keinen schlafenden Dorfbewohner und lässt am Herz eines Knarzes kein
Harz wachsen · mit Feuerschutz brennt der Spieler nach einem Schlag mit Verbrennung
auf den Körper kürzer oder gar nicht, auch wenn der im Feuer steht · ein Amboss auf
den Körper kostet den Brustpanzer ohne Helm mehr als mit einem, und mit
`damage-mode: false` geht auf `hard` auch der Hieb eines zweiten Mobs gleich danach
nicht durch · eine Frage des Menüs im Chat sagt nach einer Minute, dass sie nicht mehr
gilt · ein Doppelklick
im Menü drückt den Knopf kein drittes Mal, schaltet jemand die Spots aus, geht
die offene Seite der Spots zur Hauptseite zurück, die der Optionen löscht
keinen mehr, wer gerade nach dem Namen eines neuen gefragt ist, erfährt es, und geht das Plugin im laufenden
Betrieb aus, ist das Menü zu · wendet ein Plugin den Tod im Cam-Modus ab, steht
der Spieler lebend dort, wo sein Körper stand · ein Klick auf ein verborgenes
Erz deckt es nicht auf · `/cam weather rain` gilt nach einem Weltwechsel
weiter · ein Item am Mauszeiger übersteht `start-delay` und den Cam-Modus ·
`/cam ban <Spieler> 0m` zeigt, wie es geht, und eine Sperre ohne Namen in der
`bans.yml` steht mit Namen in der Liste · mit `cam-trail` im Arbeitsspeicher
löschen neue Flüge keine Datei von vorher · wird die Welt des Körpers entladen,
während die Kamera in einer anderen ist, endet der Cam-Modus am Spawn der
Hauptwelt, mit Meldung · ein zahmer Wolf springt der Kamera nicht nach, ein
Schaf an der Leine bleibt am Körper stehen und ist danach wieder an der des
Spielers, und ein
Papagei auf der Schulter steigt am Körper ab, auch wenn `/cam resume` gleich
weit weg anfängt · 50 Symbole in `viewpoints.icons` stehen auf zwei Seiten, und
zwei Spieler, die nacheinander denselben Namen hatten, beide in der Liste der
Flugspuren · nimmt jemand den Zähler `cam_mode` weg, endet der Cam-Modus
trotzdem ganz · ein schwächerer Effekt, der unter einem stärkeren wartet, wartet
dort nach dem Cam-Modus noch · ein verborgenes Redstone-Erz bleibt Stein, wenn
es aufleuchtet und wieder ausgeht · sprintet ein Leader mit dem höchsten Tempo, fliegt
ein Follower, der sich frei umsieht, mit, statt zu springen · die Flugspur eines Followers ist eine Linie
und nicht in Stücke zerrissen · `battery.recharge-offline: false` gilt auch in
`/cam stats player` · ein Treffer gleich nach der Rückkehr der Kamera aus dem
Ende kommt an, die Wolke eines Tranks der Heilung am Körper heilt den Spieler,
und die Rüstung leidet auf `easy` und `hard` so viel wie ohne Cam-Modus - und
gar nicht, wenn ein God-Mode den Treffer abhält · die Leine, die ein Körper
hielt, liegt am Boden, wenn seine Welt entladen und wieder geladen wird · endet
die Führung, während der Gast das Menü offen hat, ist der Kürbis des Leaders auf
seinem Kopf trotzdem weg · die Erze einer Höhle sind auch verborgen, während sich
im selben Chunk durch Kolben an schnellen Takten in jedem Tick etwas ändert, und mit dem Anti-Xray von
Paper auch, wenn jemand daneben zu graben anfängt · wer zum ersten Mal da war,
nachdem das Plugin sich die Namen aller gemerkt hat, ist `/cam stats player`
bekannt · ein leerer Text `spot-guestbook-entry` schickt keine leere Zeile · ein
Pfeil fliegt durch die Kamera hindurch und trifft den Körper hinter ihr, ein
Werfer zieht weder der Kamera noch dem Körper Rüstung an, und der Körper bleibt
in einem Netherportal stehen, wie auch der Spieler selbst nach dem Flug in dem,
durch das er kam, und über einer Schwefelquelle wird der Kamera nicht übel · ein Pfeil des Schadens kostet mit `damage-mode:
custom` nur, was dort steht, und mit `false` nichts, zwei Hiebe eines Mobs
gleich nacheinander kosten auch dann nur den ersten, der Strahl eines Wächters
drei Herzen, und ein Schneeball stößt niemanden · wer den Cam-Modus mit einem
gehaltenen Rechtsklick auf seinen Körper beendet, dreht damit auch den Stein im
Rahmen dahinter nicht · in einem Gang, einen oder
anderthalb Blöcke hoch, liegt oder duckt sich der Körper wie der Spieler, statt
zu ersticken, zurück an ihm erstickt auch der nicht, und das Signal geht von
seinen Augen dort aus · ein Schlag auf einen
Körper zählt für `after-attack` auch mit `damage-mode: false`, nicht aber, wo
PvP aus ist, und wen er traf, der wartet dann ebenso, auch nach einem
Schneeball · wo PvP aus ist oder ein Team
kein `friendlyFire` hat, läuft der Cam-Modus nach einem Schlag auf den Körper
weiter, ebenso nach dem eigenen TNT, und der Wolf eines Schützen lässt den
Körper in Ruhe, ein Streitkolben
neben der Kamera stößt sie nicht weg, und wo sie schwebt, lässt sich ein Block
setzen, auch ein Zaun, und eine Lore fährt durch sie hindurch; das eigene TNT
stößt ein Schwein auch während des Flugs weg, und der gehaltene Klick, mit dem
jemand seinen Cam-Modus beendet, stupst den Körper eines anderen dahinter nicht
an · wie oft ihn
Sculk-Kreischer vor dem Wärter gewarnt haben, ruht im Cam-Modus und ist danach
wieder das Eigene · was ein Gast im Blick des
Leaders speichert, ein Punkt wie die Stelle für `/cam resume`, liegt und schaut
dort, wo der Leader es tat, wer von der Führung weg zu einem Punkt springt,
schaut danach auch dorthin, steht der Leader still, zieht der Server den Gast
nicht weiter, und enden beide auf einmal durch `/cam stop all`, stimmen die
Stelle für `/cam resume` und Strecke und Ende im cam-log · wer zu einem Leader
ohne Cam-Modus teleportiert wird, kommt bei ihm an und nicht am Körper seines
Gastes · ein Like auf der zweiten Seite der öffentlichen
Punkte lässt den Spieler auf ihr · sinkt die Kamera, während der Cam-Modus
endet, ist das kein Fall des Spielers, und was seine Rüstung ihm an Herzen gibt,
hat er danach noch - ein Treffer auf den Körper trifft ihn mit allen · stirbt er
fern vom Körper, zeigt der Bergungskompass zum Körper · ein Punkt, der gelöscht
wird, während die Seite zum Teilen offen ist, wird dort nicht wieder
öffentlich · laden zwei Spieler einander ein und nehmen beide an, erfährt der, der
dabei Leader wurde, warum er nicht folgt · läuft eine angenommene Einladung ab, während der Gast auf den Start
wartet, folgt er trotzdem · bekommt eine Welt erst später eine Karte, kommen die
Nadeln darauf · wartet `/tpa` von EssentialsX, und das Ziel geht, steht kein
Fehler im Log ·
Server-Log ohne Fehler des Plugins.

Am Ende steht eine Zusammenfassung im Terminal, dazu `ergebnis.json` im
Arbeitsordner.
