package boolgasoft.driss.ui;

import java.awt.ComponentOrientation;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import javax.swing.UIManager;

/**
 * The texts of the server's windows, in the system's language: English, French,
 * Arabic (resources/i18n/texts*.properties, UTF-8). The log stays in English: it is for the
 * developer. Arabic is a machine-made translation, to be reviewed by a native speaker.
 *
 * Numbers are formatted with Locale.ROOT: Western digits in every language, so that the
 * versions in a window can be compared with the log.
 */
public final class Texts {

    private static final ResourceBundle BUNDLE = load();

    private Texts() {
    }

    private static ResourceBundle load() {
        try {
            return ResourceBundle.getBundle("i18n.texts");
        } catch (MissingResourceException e) {
            System.out.println("ERROR: texts of the windows not found (i18n/texts.properties): " + e);
            return null;
        }
    }

    /** The text of a key; the key itself when missing, never an exception. */
    public static String get(String pKey) {
        try {
            return (BUNDLE == null) ? pKey : BUNDLE.getString(pKey);
        } catch (MissingResourceException e) {
            return pKey;
        }
    }

    /** A text with %1$s... filled in, numbers in Western digits. */
    public static String format(String pKey, Object... pArgs) {
        return String.format(Locale.ROOT, get(pKey), pArgs);
    }

    /** "1.10.6.6 (protocol 6, compatible 6 to 6)", in the language of the windows. */
    public static String versionDetail() {
        boolgasoft.driss.protocol.ProgramVersion lVersion = boolgasoft.driss.App.VERSION;
        return format("server.versionDetail", lVersion, lVersion.getProtocolMax(), lVersion.getProtocolMin(),
                lVersion.getProtocolMax());
    }

    /** Right to left in Arabic: applied to each window, its dialogs follow their parent. */
    public static ComponentOrientation orientation() {
        return ComponentOrientation.getOrientation(Locale.getDefault());
    }

    /**
     * The buttons and default titles of JOptionPane: Java translates them in some languages
     * only (French yes, Arabic no), so they come from the texts too.
     */
    public static void installDefaults() {
        UIManager.put("OptionPane.yesButtonText", get("option.yes"));
        UIManager.put("OptionPane.noButtonText", get("option.no"));
        UIManager.put("OptionPane.okButtonText", get("option.ok"));
        UIManager.put("OptionPane.cancelButtonText", get("option.cancel"));
        // the titles JOptionPane gives when none is passed
        UIManager.put("OptionPane.inputDialogTitle", get("option.inputTitle"));
        UIManager.put("OptionPane.messageDialogTitle", get("option.messageTitle"));
        UIManager.put("OptionPane.titleText", get("option.selectTitle"));
    }
}
