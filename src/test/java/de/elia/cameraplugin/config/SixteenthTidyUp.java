package de.elia.cameraplugin.config;

/**
 * What the sixteenth tidying up does to a file as the jar had it before, see
 * {@code ConfigMigrations#asInTheMenu}, for the tests that look at such a
 * file. It moves no key and no section - the order of the jar is no update's
 * to bring to a file -: only the lines of comments that named things in
 * another order say it anew, where they still read as the jar had them, and
 * the commands of the admins over {@code cam-list} trade places where all
 * four still stand so, one below the other.
 */
final class SixteenthTidyUp {

    private SixteenthTidyUp() {
    }

    /** The text with those lines in the words of now, as the update gives them. */
    static String reworded(String text) {
        String before = "\n" + String.join("\n", ConfigMigrations.ADMIN_COMMANDS_BEFORE) + "\n";
        String now = "\n" + String.join("\n", ConfigMigrations.ADMIN_COMMANDS) + "\n";
        return EleventhTidyUp.reworded(text.replace(before, now), ConfigMigrations.AS_IN_THE_MENU_COMMENTS);
    }
}
