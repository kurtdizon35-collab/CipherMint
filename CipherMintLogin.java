import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import javax.swing.text.AbstractDocument;
import java.awt.*;
import java.awt.event.ActionListener;
import java.util.Arrays;
import java.util.List;

/** Compact authentication view. Authentication callbacks and validation stay unchanged. */
public final class CipherMintLogin extends JPanel {

    public interface Actions {
        void login(String username, char[] password);
        void register(String username, String name, char[] password);
    }

    private static final Color ERROR = BankTheme.ERROR;
    private static final Color SOFT_MINT = BankTheme.ON_DARK;

    private final Actions actions;

    private final JTextField username = new JTextField();
    private final JTextField name = new JTextField();

    private final JPasswordField password = new JPasswordField();
    private final JPasswordField confirm = new JPasswordField();

    private JLabel status;
    private boolean registering;

    public CipherMintLogin(Actions actions) {
        this.actions = actions;

        setBackground(BankTheme.MINT);
        setLayout(new GridBagLayout());
        setBorder(new EmptyBorder(30, 30, 30, 30));

        showLogin();
    }

    public void showLogin() {
        build(false);
    }

    public void showRegister() {
        build(true);
    }

    public void clearSecrets() {
        password.setText("");
        confirm.setText("");
    }

    public void showError(String message) {
        clearSecrets();

        status.setForeground(ERROR);
        status.setText(
                message == null
                        ? "Unable to sign in. Please try again."
                        : message
        );
        status.setToolTipText(message);
    }

    // --------------------------------------------------
    // HELPERS
    // --------------------------------------------------

    private static JPanel column() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    private static void add(JPanel panel, Component component) {
        if (component instanceof JComponent j) {
            j.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        panel.add(component);
    }

    private static void gap(JPanel panel, int size) {
        panel.add(Box.createVerticalStrut(size));
    }

    /** Replaces any previous Enter handler so rebuilds don't stack listeners. */
    private static void onEnter(JTextField field, Runnable action) {
        for (ActionListener l : field.getActionListeners()) {
            field.removeActionListener(l);
        }
        field.addActionListener(e -> action.run());
    }

    private void field(JPanel panel,String label,JTextField input) {
        int height=registering?40:44;add(panel,BankTheme.text(label,12,true,BankTheme.TEXT));gap(panel,6);BankTheme.input(input);
        input.setPreferredSize(new Dimension(380,height));input.setMinimumSize(new Dimension(200,height));input.setMaximumSize(new Dimension(Integer.MAX_VALUE,height));add(panel,input);gap(panel,registering?10:14);
    }

    // --------------------------------------------------
    // BUILD LOGIN / REGISTRATION PAGE
    // --------------------------------------------------

    private void build(boolean register) {

        clearSecrets();
        registering = register;

        setBorder(new EmptyBorder(30, 30, 30, 30));

        // Remove old validation listeners
        for (JTextField input : List.of(username, name, password, confirm)) {
            AbstractDocument document = (AbstractDocument) input.getDocument();

            for (DocumentListener listener : document.getDocumentListeners()) {
                if (listener instanceof ValidationListener) {
                    document.removeDocumentListener(listener);
                }
            }
        }

        removeAll();

        JPanel shell=BankTheme.card();shell.setLayout(new GridLayout(1,2,35,0));shell.setBorder(new EmptyBorder(25,25,25,25));
        JPanel brand=new BrandPanel();brand.setBackground(BankTheme.FOREST);brand.setLayout(new BorderLayout(0,20));brand.setBorder(new EmptyBorder(30,30,30,30));brand.setPreferredSize(new Dimension(420,register?560:440));
        brand.add(BankTheme.text("CipherMint",46,true,Color.WHITE),BorderLayout.NORTH);
        JPanel words=column();words.add(Box.createVerticalGlue());add(words,BankTheme.text("Create.",36,true,Color.WHITE));add(words,BankTheme.text("Secure.",36,true,Color.WHITE));add(words,BankTheme.text("Simplify.",36,true,SOFT_MINT));gap(words,15);add(words,BankTheme.text("Your private teaching workspace.",13,false,SOFT_MINT));words.add(Box.createVerticalGlue());brand.add(words,BorderLayout.CENTER);brand.add(BankTheme.text("PRIVATE  •  SECURE",12,false,SOFT_MINT),BorderLayout.SOUTH);shell.add(brand);

        // ---------- RIGHT FORM (one single column) ----------
        JPanel form = column();

        add(form, BankTheme.text(
                register ? "Create Account" : "Welcome Back",
                28, true, BankTheme.FOREST
        ));
        gap(form, 6);

        add(form, BankTheme.text(
                register ? "Get started with CipherMint." : "Sign in to continue.",
                13, false, BankTheme.MUTED
        ));
        gap(form, register ? 16 : 24);

        if (register) {
            field(form, "Teacher display name", name);
        }

        field(form, "Username", username);

        field(form,
                register ? "Password (12-256 characters)" : "Password",
                password);

        if (register) {
            field(form, "Confirm password", confirm);
        }

        JCheckBox show=new JCheckBox("Show password");show.setOpaque(false);show.setFocusPainted(false);show.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));show.setFont(BankTheme.font(12,false));show.setForeground(BankTheme.MUTED);
        char echo='\u2022';password.setEchoChar(echo);confirm.setEchoChar(echo);show.addActionListener(e->{char selectedEcho=show.isSelected()?'\0':echo;password.setEchoChar(selectedEcho);confirm.setEchoChar(selectedEcho);});add(form,show);gap(form,8);
        status=BankTheme.text(register?"Username: 3-40 characters.":" ",11,false,BankTheme.MUTED);add(form,status);gap(form,14);

        // Primary button
        JButton submit = BankTheme.button(
                register ? "Create Account" : "Sign In",
                true,
                () -> {
                    char[] secret = password.getPassword();

                    String user = username.getText().strip();
                    String display = name.getText().strip();

                    clearSecrets();

                    if (registering) {
                        actions.register(user, display, secret);
                    } else {
                        actions.login(user, secret);
                    }
                }
        );
        submit.setPreferredSize(new Dimension(380, 44));
        submit.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        add(form, submit);
        gap(form, 10);

        // Secondary button
        JButton toggle = BankTheme.button(
                register ? "Back to Sign In" : "Create Account",
                false,
                () -> build(!registering)
        );
        toggle.setPreferredSize(new Dimension(380, 42));
        toggle.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        add(form, toggle);

        if (register) {
            gap(form, 12);
            add(form, BankTheme.text(
                    "No password recovery. Keep it safe.",
                    11, false, BankTheme.MUTED
            ));
        }

        // Centre the form vertically beside the brand panel
        JPanel holder = new JPanel(new GridBagLayout());
        holder.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.CENTER;
        holder.add(form, gbc);

        shell.add(holder);add(shell);

        // ---------- VALIDATION ----------
        Runnable validate = () -> {

            char[] p = password.getPassword();
            char[] c = confirm.getPassword();

            boolean valid =
                    !username.getText().isBlank()
                            && p.length > 0
                            && p.length <= 256;

            if (registering) {

                boolean userOk;

                try {
                    CipherMintStore.normalizeUsername(username.getText());
                    userOk = true;
                } catch (IllegalArgumentException e) {
                    userOk = false;
                }

                valid = valid
                        && userOk
                        && !name.getText().isBlank()
                        && name.getText().strip().length() <= 100
                        && p.length >= 12
                        && Arrays.equals(p, c);

                status.setForeground(BankTheme.MUTED);

                if (valid) {
                    status.setText("Ready to create account.");
                } else if (p.length > 0 && p.length < 12) {
                    status.setText("Password needs at least 12 characters.");
                } else if (c.length > 0 && !Arrays.equals(p, c)) {
                    status.setText("Passwords do not match.");
                } else {
                    status.setText("Username: 3-40 letters, numbers, . _ -");
                }
            }

            submit.setEnabled(valid);

            Arrays.fill(p, '\0');
            Arrays.fill(c, '\0');
        };

        for (JTextField input : List.of(username, name, password, confirm)) {
            input.getDocument().addDocumentListener(
                    new ValidationListener(validate)
            );
        }

        // ---------- ENTER KEY FLOW ----------
        Runnable trySubmit = () -> {
            if (submit.isEnabled()) {
                submit.doClick();
            }
        };

        if (register) {
            onEnter(name, username::requestFocusInWindow);
            onEnter(username, password::requestFocusInWindow);
            onEnter(password, confirm::requestFocusInWindow);
            onEnter(confirm, trySubmit);
        } else {
            onEnter(username, password::requestFocusInWindow);
            onEnter(password, trySubmit);
        }

        validate.run();

        revalidate();
        repaint();

        SwingUtilities.invokeLater(
                (register ? name : username)::requestFocusInWindow
        );
    }

    // --------------------------------------------------
    // DOCUMENT VALIDATION LISTENER
    // --------------------------------------------------

    private static final class BrandPanel extends JPanel {
        private final Timer animation;private long started;
        BrandPanel(){setOpaque(false);animation=new Timer(33,e->repaint());addHierarchyListener(e->{if(isShowing()){if(!animation.isRunning()){started=System.nanoTime();animation.start();}}else animation.stop();});}
        @Override public void removeNotify(){animation.stop();super.removeNotify();}
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);int w=getWidth(),h=getHeight();g.clip(new java.awt.geom.RoundRectangle2D.Double(0,0,w,h,24,24));g.setPaint(new GradientPaint(0,0,Color.decode("#063F35"),w,h,Color.decode("#08765B")));g.fillRect(0,0,w,h);double time=animation.isRunning()?(System.nanoTime()-started)/1e9:0,cx=w*.94,cy=h*.56;g.setStroke(new BasicStroke(1.2f));for(int i=0;i<4;i++){double radius=85+i*45+Math.sin(time*.45+i*.6)*7;g.setColor(new Color(174,255,218,27));g.draw(new java.awt.geom.Ellipse2D.Double(cx-radius,cy-radius,radius*2,radius*2));double angle=time*.12+i*1.7,x=cx+Math.cos(angle)*radius,y=cy+Math.sin(angle)*radius;g.setColor(new Color(174,255,218,85));g.fill(new java.awt.geom.Ellipse2D.Double(x-3,y-3,6,6));}g.setColor(new Color(183,255,221,150));g.fillRoundRect(30,100,48,3,3,3);g.dispose();}
    }

    private static final class ValidationListener implements DocumentListener {

        private final Runnable action;

        ValidationListener(Runnable action) {
            this.action = action;
        }

        @Override public void insertUpdate(DocumentEvent e)  { action.run(); }
        @Override public void removeUpdate(DocumentEvent e)  { action.run(); }
        @Override public void changedUpdate(DocumentEvent e) { action.run(); }
    }
}
