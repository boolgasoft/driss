package boolgasoft.driss.ui;

import boolgasoft.driss.App;
import boolgasoft.driss.device.KeyboardAction;
import boolgasoft.driss.device.KeyboardActionSequence;
import boolgasoft.driss.device.KeyboardMap;
import boolgasoft.driss.device.uinput.UInputEventCode;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFormattedTextField;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.text.NumberFormatter;

/**
 * The keyboard check, a technical tool (opened from the log window): every character of the
 * keyboard map in use is typed in a test area and read back, then the special keys,
 * modifiers and mouse are checked through the protocol, as a phone would send them
 * (SelfTest). Nothing is changed: it says what works.
 */
public class KeyboardCheckDlg extends JDialog implements ActionListener {

    private enum JobState {
        RUNNING, CANCELLING, CANCELLED, DONE
    }
    private JobState mJobState;

    private final JFormattedTextField mKeybDelayField, mWaitResultField;
    private final JTextArea mTextArea;
    private final JProgressBar mProgressBar;

    /** The progress text, over the bar. */
    private final JLabel mProgressText;
    private final JLabel mStatusLbl;
    private final JButton mStartButton;
    private final JButton mStopButton;

    /** The wait between Start and the first key typed. */
    private static final int START_PAUSE_MS = 1000;

    /** Beyond this many failures at the map check, they are not passing ones: no retry. */
    private static final int MAX_RETRIES = 10;

    /** The two phases: the characters of the map, then the special keys and mouse. */
    private static final int PHASE_COUNT = 2;

    public KeyboardCheckDlg(Window pOwner) {
        super(pOwner, Texts.get("check.title"), ModalityType.APPLICATION_MODAL);
        int lMrgW = 8, lMrgH = 8;

        this.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        this.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (mJobState != JobState.RUNNING) {
                    dispose();
                }
            }
        });
        this.getContentPane().setLayout(new GridBagLayout());

        // Locale.ROOT: ASCII digits whatever the language of the system.
        NumberFormat lIntFormat = NumberFormat.getIntegerInstance(Locale.ROOT);
        lIntFormat.setGroupingUsed(false);
        NumberFormatter lIntFormatter = new NumberFormatter(lIntFormat);
        lIntFormatter.setValueClass(Integer.class);
        lIntFormatter.setMinimum(0);
        lIntFormatter.setMaximum(3600);
        lIntFormatter.setAllowsInvalid(false);
        // the value committed at each keystroke, not when the field loses the focus
        lIntFormatter.setCommitsOnValidEdit(true);

        JPanel lKeybDelayPane = new JPanel(new FlowLayout(FlowLayout.LEFT));
        lKeybDelayPane.add(new JLabel(Texts.get("check.keyDelay")));
        mKeybDelayField = new JFormattedTextField(lIntFormatter);
        mKeybDelayField.setColumns(3);
        mKeybDelayField.setHorizontalAlignment(JFormattedTextField.RIGHT);
        mKeybDelayField.setText("16");
        lKeybDelayPane.add(mKeybDelayField);
        this.getContentPane().add(lKeybDelayPane, cell(0, 0, 1, GridBagConstraints.BOTH,
                new Insets(lMrgH, lMrgW, 0, lMrgW)));

        JPanel lWaitResultPane = new JPanel(new FlowLayout());
        lWaitResultPane.add(new JLabel(Texts.get("check.resultDelay")));
        mWaitResultField = new JFormattedTextField(lIntFormatter);
        mWaitResultField.setColumns(3);
        mWaitResultField.setHorizontalAlignment(JFormattedTextField.RIGHT);
        mWaitResultField.setText("100");
        lWaitResultPane.add(mWaitResultField);
        this.getContentPane().add(lWaitResultPane, cell(1, 0, 1, GridBagConstraints.BOTH,
                new Insets(lMrgH, lMrgW, 0, lMrgW)));

        mTextArea = new JTextArea(5, 30);
        JScrollPane lTextAreaScroll = new JScrollPane(mTextArea,
                JScrollPane.VERTICAL_SCROLLBAR_ALWAYS,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        // the size of 5 x 30, whatever is typed in: otherwise the window widens with
        // the longest line typed
        lTextAreaScroll.setPreferredSize(lTextAreaScroll.getPreferredSize());
        this.getContentPane().add(lTextAreaScroll, cell(0, 1, 2, GridBagConstraints.BOTH,
                new Insets(lMrgH, lMrgW, 0, lMrgW)));

        // The text OVER the bar, in a label, not painted in it: macOS's look (Aqua) cannot
        // paint a text in a progress bar -- it kept the bar thin and short, beside the text.
        // A plain bar and a label look the same everywhere.
        mProgressBar = new JProgressBar(JProgressBar.HORIZONTAL, 0, 100);
        mProgressBar.setStringPainted(false);
        mProgressBar.setValue(0);
        mProgressText = new JLabel();
        // sized once for its longest text, never from the current one: the window does
        // not move during the test, and no text is cut
        mProgressText.setText(phaseText(PHASE_COUNT, PHASE_CHECK, 99999, 99999));
        mProgressText.setPreferredSize(mProgressText.getPreferredSize());
        mProgressText.setText("0 %");
        JPanel lProgressPanel = new JPanel(new BorderLayout(0, lMrgH / 2));
        lProgressPanel.add(mProgressText, BorderLayout.NORTH);
        lProgressPanel.add(mProgressBar, BorderLayout.CENTER);
        // the bar at its natural height: stretched, it would become a block on Windows
        this.getContentPane().add(lProgressPanel, cell(0, 2, 2, GridBagConstraints.HORIZONTAL,
                new Insets(lMrgH, lMrgW, 0, lMrgW)));

        mStatusLbl = new JLabel(" ");
        this.getContentPane().add(mStatusLbl, cell(0, 3, 2, GridBagConstraints.BOTH,
                new Insets(lMrgH, lMrgW, 0, lMrgW)));

        mStartButton = new JButton(Texts.get("check.start"));
        mStartButton.setActionCommand("START");
        // the keys typed by the test (Space...) must never reach a control
        mStartButton.setFocusable(false);
        mStartButton.addActionListener(this);
        GridBagConstraints lConstr = cell(0, 4, 1, GridBagConstraints.NONE,
                new Insets(lMrgH, lMrgW, lMrgH, lMrgW));
        lConstr.anchor = GridBagConstraints.EAST;
        this.getContentPane().add(mStartButton, lConstr);

        mStopButton = new JButton(Texts.get("check.stop"));
        mStopButton.setActionCommand("STOP");
        mStopButton.setFocusable(false);
        mStopButton.addActionListener(this);
        lConstr = cell(1, 4, 1, GridBagConstraints.NONE, new Insets(lMrgH, lMrgW, lMrgH, lMrgW));
        lConstr.anchor = GridBagConstraints.WEST;
        this.getContentPane().add(mStopButton, lConstr);

        // sized once for the longest status message: the window never moves afterwards
        // (its room is kept when it is empty: the layout does not move either)
        mStatusLbl.setText(statusHtml(DO_NOT_TOUCH_MESSAGE));
        mStatusLbl.setPreferredSize(mStatusLbl.getPreferredSize());
        mStatusLbl.setVerticalAlignment(SwingConstants.TOP);
        this.applyComponentOrientation(Texts.orientation());
        // the test area receives the typed characters, then the results (English lines of the
        // log): left to right in every language
        lTextAreaScroll.applyComponentOrientation(java.awt.ComponentOrientation.LEFT_TO_RIGHT);
        // the charter of the server's dialogs: slate, light grey title bar, dark buttons
        ServerParams.dress(this, this.getContentPane());
        this.pack();
        mStatusLbl.setText(" ");
        this.setLocationRelativeTo(pOwner);
        this.setJobState(JobState.CANCELLED);
        this.setVisible(true);
    }

    private static GridBagConstraints cell(int pX, int pY, int pWidth, int pFill, Insets pInsets) {
        GridBagConstraints lConstr = new GridBagConstraints();
        lConstr.gridx = pX;
        lConstr.gridy = pY;
        lConstr.gridwidth = pWidth;
        lConstr.gridheight = 1;
        lConstr.weightx = 1;
        lConstr.weighty = 1;
        lConstr.fill = pFill;
        lConstr.insets = pInsets;
        return lConstr;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        String lCmd = e.getActionCommand();
        if (lCmd.equals("START")) {
            startCheck();
        } else if (lCmd.equals("STOP")) {
            if (mJobState == JobState.RUNNING) {
                setJobState(JobState.CANCELLING);
            }
        }
    }

    private void setJobState(JobState pJobState) {
        if (mJobState == pJobState) {
            return;
        }
        mJobState = pJobState;
        switch (mJobState) {
            case DONE:
            case CANCELLED:
                mStartButton.setEnabled(true);
                mStopButton.setEnabled(false);
                showStatus(null);
                break;
            case RUNNING:
                mStartButton.setEnabled(false);
                mStopButton.setEnabled(true);
                showStatus(DO_NOT_TOUCH_MESSAGE);
                break;
            case CANCELLING:
                mStartButton.setEnabled(false);
                mStopButton.setEnabled(false);
                break;
            default:
                break;
        }
    }

    private void startCheck() {
        if (mJobState == JobState.RUNNING || mJobState == JobState.CANCELLING) {
            return;
        }
        // never in an input method mode nor an unknown layout: the keys typed would
        // be composed -- seen under macOS, keys taken by Korean in hangul mode
        if (App.getInputSimulator().activeLayoutId() == null) {
            // say what was detected: "unknown" alone reads as "Korean not found"
            ServerParams.message(this, Texts.format("check.plainLayout",
                    App.getInputSimulator().activeLayoutDescription()),
                    Texts.get("check.title"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        setJobState(JobState.RUNNING);

        // read on the event thread, before the worker starts
        final int lResultWaitMs = Integer.parseInt(mWaitResultField.getText());
        final int lKeybDelayMs = Integer.parseInt(mKeybDelayField.getText());

        new Thread(() -> {
            SelfTest.Result lCheckResult = null;
            String lCheckError = null;
            KeyboardMap lKeybMap;
            int lKeyCodeErrCount = 0;

            try {
                // The click on Start has just activated the window: the test area gets the
                // focus, and nothing is typed before the window settles (on macOS, the
                // very first character checked lost its Option without this pause).
                SwingUtilities.invokeAndWait(mTextArea::requestFocus);
                Thread.sleep(START_PAUSE_MS);

                lKeybMap = App.getInputSimulator().getKeyboardMap();
                if (lKeybMap == null) {
                    lKeybMap = new KeyboardMap();
                }

                //------------------------------------------------------------------
                // Phase 1: every character of the map, typed and read back
                //------------------------------------------------------------------

                int lTestIdx = 0;
                int lTestCount = lKeybMap.size();
                int lPrevPercent = -1;
                mProgressText.setText(phaseText(1, PHASE_CHARACTERS, 0, lTestCount));
                System.err.println("==== starting check of " + lTestCount + " key code(s) ====");
                List<Integer> lRetryList = new ArrayList<>();
                for (Integer lCharFe : lKeybMap.keySet()) {
                    if (mJobState == JobState.CANCELLING) {
                        break;
                    }
                    lTestIdx++;
                    int lPercent = (int) (100L * lTestIdx / lTestCount);
                    if (lPercent != lPrevPercent) {
                        lPrevPercent = lPercent;
                        mProgressBar.setValue(lPercent);
                    }
                    if ((lTestIdx % 5) == 0) {
                        mProgressText.setText(phaseText(1, PHASE_CHARACTERS, lTestIdx, lTestCount));
                    }
                    String lError = checkChar(lCharFe, lKeybMap.get(lCharFe), lKeybDelayMs, lResultWaitMs);
                    if (lError != null) {
                        // A second chance at the end: on macOS, the very first character
                        // checked (an Option one) came out without Option, then all passed;
                        // typed from the phone, the same character is right. A real fault
                        // of the map fails twice.
                        System.err.println("first try failed: " + lError);
                        lRetryList.add(lCharFe);
                    }
                }
                // Many failures are systematic (a map that is not this keyboard's): no
                // retry then, it would only double the time.
                if (lRetryList.size() > MAX_RETRIES) {
                    System.err.println(lRetryList.size() + " failures: too many to be passing, no retry");
                    lKeyCodeErrCount += lRetryList.size();
                    lRetryList.clear();
                } else if (!lRetryList.isEmpty()) {
                    System.err.println("retrying " + lRetryList.size() + " character(s)");
                }
                for (Integer lCharFe : lRetryList) {
                    if (mJobState == JobState.CANCELLING) {
                        break;
                    }
                    String lError = checkChar(lCharFe, lKeybMap.get(lCharFe), lKeybDelayMs, lResultWaitMs);
                    if (lError == null) {
                        System.err.println("passed on retry: " + describeChar(lCharFe));
                    } else {
                        lKeyCodeErrCount++;
                        System.err.println("error " + lError);
                    }
                }
                if (lTestCount > 0) {
                    System.err.println("==== end map check : " + lKeyCodeErrCount + " error(s) found  ====");
                }

                //------------------------------------------------------------------
                // Phase 2: special keys, modifiers and mouse, through the protocol
                //------------------------------------------------------------------

                if (mJobState == JobState.RUNNING) {
                    final int lProbeCount = SelfTest.probeCount();
                    mProgressBar.setValue(0);
                    mProgressText.setText(phaseText(2, PHASE_CHECK, 0, lProbeCount));
                    try {
                        lCheckResult = new SelfTest(mTextArea).run(pDone -> {
                            mProgressBar.setValue(pDone * 100 / lProbeCount);
                            mProgressText.setText(phaseText(2, PHASE_CHECK, pDone, lProbeCount));
                        }, () -> mJobState == JobState.CANCELLING);
                    } catch (Exception e) {
                        // the characters' result is still worth showing
                        lCheckError = String.valueOf(e);
                        e.printStackTrace();
                    }
                }
            } catch (Throwable e) {
                // the dialog alone may go unseen: the console keeps the trace
                System.out.println("*** keyboard check stopped by an error ***");
                e.printStackTrace();
                ServerParams.message(KeyboardCheckDlg.this, String.valueOf(e), Texts.get("error"),
                        JOptionPane.ERROR_MESSAGE);
                setJobState(JobState.CANCELLED);
                return;
            }
            if (mJobState != JobState.RUNNING) {
                System.out.println("keyboard check cancelled");
                setJobState(JobState.CANCELLED);
                return;
            }

            showResults(Texts.format("check.mapResult", lKeybMap.size())
                    + ((lKeyCodeErrCount > 0)
                            ? Texts.format("check.notTypedBack", lKeyCodeErrCount)
                            : Texts.get("check.allTypedBack"))
                    + ".\n" + describeCheck(lCheckResult, lCheckError), lCheckResult);
            setJobState(JobState.DONE);
        }, "keyboard check").start();
    }

    /** One line on the check of special keys, modifiers and mouse, for the user. */
    private static String describeCheck(SelfTest.Result pResult, String pError) {
        if (pError != null) {
            return Texts.format("check.checkFailed", pError);
        }
        if (pResult == null) {
            return Texts.get("check.checkNotRun");
        }
        // the summary of the log (SelfTest.Result.summary) stays in English
        return Texts.format("check.checkSummary", pResult.passed, pResult.intercepted, pResult.failed,
                (pResult.notRun > 0) ? Texts.format("check.checkNotRunCount", pResult.notRun) : "");
    }

    /** The results in the window: the summary, then what did not pass. */
    private void showResults(String pSummary, SelfTest.Result pResult) {
        StringBuilder lText = new StringBuilder(pSummary);
        if (pResult != null) {
            for (String lLine : pResult.lines) {
                lText.append('\n').append(lLine.trim());
            }
        }
        SwingUtilities.invokeLater(() -> {
            mTextArea.setText(lText.toString());
            mTextArea.setCaretPosition(0);
            mProgressBar.setValue(100);
            mProgressText.setText((pResult != null && pResult.failed == 0 && pResult.notRun == 0)
                    ? Texts.get("check.doneOk") : Texts.get("check.done"));
        });
    }

    /**
     * Types one character of the map in the test area and reads it back: null if right,
     * else what went wrong (with the characters: test characters, see LogFile).
     */
    private String checkChar(int pChar, KeyboardActionSequence pSeq, int pKeybDelayMs, int pResultWaitMs)
            throws InterruptedException {
        int lLoopIdx;
        mTextArea.requestFocus();
        mTextArea.setText("");
        lLoopIdx = 0;
        while (lLoopIdx < 5) {
            if (mTextArea.getText().equals("")) {
                Thread.sleep(pKeybDelayMs);
                break;
            }
            Thread.sleep(pResultWaitMs);
            lLoopIdx++;
        }
        if (lLoopIdx > 4) {
            return "test area not cleaned before " + describeChar(pChar);
        }

        for (KeyboardAction lKeybActionFe : pSeq) {
            boolean lDown = lKeybActionFe.getSate() != KeyboardAction.State.Up;
            boolean lUp = lKeybActionFe.getSate() != KeyboardAction.State.Down;
            if (lDown) {
                try {
                    App.getInputSimulator().keyDown(lKeybActionFe.getCode());
                    Thread.sleep(16);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            if (lUp) {
                try {
                    App.getInputSimulator().keyUp(lKeybActionFe.getCode());
                    Thread.sleep(pKeybDelayMs);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }

        // a space after: it ends a dead key, and the area holds two characters
        try {
            App.getInputSimulator().keyDown(UInputEventCode.KEY_SPACE);
            Thread.sleep(16);
        } catch (Exception e) {
            e.printStackTrace();
        }
        try {
            App.getInputSimulator().keyUp(UInputEventCode.KEY_SPACE);
            Thread.sleep(pKeybDelayMs);
        } catch (Exception e) {
            e.printStackTrace();
        }

        lLoopIdx = 0;
        while (lLoopIdx < 5) {
            if (!mTextArea.getText().equals("")) {
                Thread.sleep(pKeybDelayMs);
                break;
            }
            Thread.sleep(pResultWaitMs);
            lLoopIdx++;
        }
        if (lLoopIdx > 4) {
            return "no char produced: expected " + describeChar(pChar);
        }

        String lCharSeq = mTextArea.getText();
        if (Character.codePointCount(lCharSeq, 0, lCharSeq.length()) != 2) {
            return "char length: expected " + describeChar(pChar) + ", read \"" + lCharSeq.trim() + "\"";
        }
        int lUnicodeChar = Character.codePointAt(lCharSeq, 0);
        if (lUnicodeChar != pChar) {
            return "char read <> char map: expected " + describeChar(pChar)
                    + ", read " + describeChar(lUnicodeChar);
        }
        return null;
    }

    /**
     * "U+00E9 é", for the map check errors. Characters may be logged during the check
     * only: they are test characters, not what the user types (see LogFile).
     */
    private static String describeChar(int pCodePoint) {
        String lText = String.format(Locale.ROOT, "U+%04X", pCodePoint);
        return Character.isISOControl(pCodePoint) || Character.isWhitespace(pCodePoint)
                ? lText : lText + " " + new String(Character.toChars(pCodePoint));
    }

    /** What each phase does, for the progress bar. */
    private static final String PHASE_CHARACTERS = Texts.get("check.phaseCharacters");
    private static final String PHASE_CHECK = Texts.get("check.phaseCheck");

    /** "Phase 1 / 2: checking the characters, 120 / 900 (13 %)" */
    private static String phaseText(int pPhaseIdx, String pName, int pDone, int pTotal) {
        int lPercent = (pTotal > 0) ? (int) (100L * pDone / pTotal) : 0;
        return Texts.format("check.phase", pPhaseIdx, PHASE_COUNT, pName, pDone, pTotal, lPercent);
    }

    /** All along the test: every key typed or click on the PC or the phone distorts it. */
    private static final String DO_NOT_TOUCH_MESSAGE = Texts.get("check.doNotTouch");

    private static String statusHtml(String pMessage) {
        return "<html><body style='width: 320px'>" + pMessage + "</body></html>";
    }

    private void showStatus(String pMessage) {
        SwingUtilities.invokeLater(() -> {
            // no resizing: the window was sized for the longest message
            mStatusLbl.setText((pMessage == null) ? " " : statusHtml(pMessage));
        });
    }
}
