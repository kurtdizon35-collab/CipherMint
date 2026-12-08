//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by Fernflower decompiler)
//

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public final class BankHome extends JPanel {
    private final Actions actions;
    private final RecentBanks history;
    private final Path defaultFolder;
    private JPanel body;
    private final List<Path> discovered = new ArrayList<>();
    private final List<JPasswordField> secrets = new ArrayList<>();
    private String search = "";

    public BankHome(RecentBanks var1, Path var2, Actions var3) {
        this.history = var1;
        this.defaultFolder = var2;
        this.actions = var3;
        this.setLayout(new BorderLayout());
        this.setBackground(BankTheme.MINT);
        this.setBorder(new EmptyBorder(28, 36, 26, 36));
        JPanel var4 = new JPanel(new BorderLayout());
        var4.setOpaque(false);
        var4.add(BankTheme.text("CipherMint", 30, true, BankTheme.FOREST), "West");
        var4.add(BankTheme.text("YOUR PRIVATE TEACHING STUDIO   /   LOCAL & ENCRYPTED", 11, true, BankTheme.EMERALD), "East");
        var4.setBorder(new EmptyBorder(0, 0, 26, 0));
        this.add(var4, "North");
        this.showLibrary();
        
    }

    private static JPanel column() {
        return new Column();
    }

    private static void add(JPanel var0, Component var1) {
        if (var1 instanceof JComponent var2) {
            var2.setAlignmentX(0.0F);
        }

        var0.add(var1);
    }

    private static void gap(JPanel var0, int var1) {
        var0.add(Box.createVerticalStrut(var1));
    }

    private static JPanel flow(Component... var0) {
        JPanel var1 = new JPanel(new FlowLayout(0, 8, 0));
        var1.setOpaque(false);

        for(Component var5 : var0) {
            var1.add(var5);
        }

        return var1;
    }

    private static JTextArea copy(String var0, int var1) {
        JTextArea var2 = new JTextArea(var0, var1, 20);
        var2.setFont(BankTheme.font(13,false));
        var2.setForeground(BankTheme.MUTED);
        var2.setEditable(false);
        var2.setOpaque(false);
        var2.setLineWrap(true);
        var2.setWrapStyleWord(true);
        return var2;
    }

    private static void field(JPanel var0, String var1, JTextField var2) {
        add(var0, BankTheme.text(var1, 12, true, BankTheme.TEXT));
        gap(var0, 7);
        BankTheme.input(var2);
        var2.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        add(var0, var2);
        gap(var0, 16);
    }

    public void clearSecrets() {
        for(JPasswordField var2 : this.secrets) {
            var2.setText("");
        }

        this.secrets.clear();
    }

    private void body(JPanel var1) {
        this.clearSecrets();
        if (this.body != null) {
            this.remove(this.body);
        }

        this.body = var1;
        this.add(this.body, "Center");
        this.revalidate();
        this.repaint();
    }

    private static JScrollPane scrolling(Component var0) {
        JScrollPane var1 = new JScrollPane(var0);
        var1.setBorder((Border)null);
        var1.setOpaque(false);
        var1.getViewport().setOpaque(false);
        var1.getVerticalScrollBar().setUnitIncrement(20);
        var1.setHorizontalScrollBarPolicy(31);
        return var1;
    }

    private static JPanel banner() {
        JPanel var0 = BankTheme.card();
        var0.setBackground(BankTheme.FOREST);
        var0.setPreferredSize(new Dimension(500, 184));
        JPanel var1 = column();
        add(var1, BankTheme.text("LESS FRICTION. MORE FOCUS.", 11, true, BankTheme.ON_DARK));
        gap(var1, 10);
        add(var1, BankTheme.text("Good questions deserve", 30, true, BankTheme.SURFACE));
        add(var1, BankTheme.text("a better workspace.", 30, true, BankTheme.SURFACE));
        gap(var1, 12);
        add(var1, BankTheme.text("Build with clarity. Keep your answers private.", 14, false, BankTheme.ON_DARK));
        var0.add(var1);
        JPanel var2 = new JPanel() {
            protected void paintComponent(Graphics var1) {
                Graphics2D var2 = (Graphics2D)var1.create();
                var2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int var3 = this.getWidth() / 2;
                var2.setColor(BankTheme.ORNAMENT);
                var2.fillOval(var3 - 84, -15, 180, 180);
                var2.rotate(0.12, (double)var3, (double)75.0F);
                var2.setColor(BankTheme.FRESH);
                var2.fillRoundRect(var3 - 50, 17, 95, 122, 12, 12);
                var2.rotate(-0.24, (double)var3, (double)75.0F);
                var2.setColor(BankTheme.SURFACE);
                var2.fillRoundRect(var3 - 54, 10, 95, 122, 12, 12);
                var2.setColor(BankTheme.EMERALD);
                var2.setStroke(new BasicStroke(3.0F));

                for(int var4 = 0; var4 < 3; ++var4) {
                    int var5 = 40 + var4 * 25;
                    var2.drawRoundRect(var3 - 37, var5, 9, 9, 2, 2);
                    var2.drawLine(var3 - 18, var5 + 4, var3 + 21, var5 + 4);
                }

                var2.dispose();
            }
        };
        var2.setOpaque(false);
        var2.setPreferredSize(new Dimension(195, 140));
        var0.add(var2, "East");
        return var0;
    }

    public void showLibrary() {
        JPanel var1 = new JPanel(new BorderLayout(24, 24));
        var1.setOpaque(false);
        this.body(var1);
        var1.add(banner(), "North");
        JPanel var2 = new JPanel(new BorderLayout(24, 0));
        var2.setOpaque(false);
        var1.add(var2);
        JPanel var3 = BankTheme.card();
        JPanel var4 = column();
        add(var4, BankTheme.text("Pick up where you left off", 23, true, BankTheme.TEXT));
        gap(var4, 6);
        add(var4, BankTheme.text("Your bank files, with their locations in plain sight.", 13, false, BankTheme.MUTED));
        JTextField var5 = new JTextField(this.search);
        BankTheme.input(var5);
        var5.setToolTipText("Filter by bank filename or folder");
        JPanel var6 = new JPanel(new BorderLayout(12, 0));
        var6.setOpaque(false);
        var6.add(BankTheme.text("Find a bank", 12, true, BankTheme.MUTED), "West");
        var6.add(var5);
        gap(var4, 18);
        add(var4, var6);
        var3.add(var4, "North");
        JPanel var7 = column();
        Runnable var8 = () -> {
            var7.removeAll();
            List<Path> recentPaths = this.history.read();
            LinkedHashSet<Path> bankPaths = new LinkedHashSet<>(recentPaths);
            bankPaths.addAll(this.discovered);
            String var5x = var5.getText().strip().toLowerCase(Locale.ROOT);
            int matchCount = 0;

            for(Path bankPath : bankPaths) {
                if (bankPath.toString().toLowerCase(Locale.ROOT).contains(var5x)) {
                    ++matchCount;
                    boolean var9 = Files.isRegularFile(bankPath, new LinkOption[0]);
                    JPanel var10 = BankTheme.card();
                    var10.setBorder(new EmptyBorder(15, 17, 15, 17));
                    var10.setMaximumSize(new Dimension(Integer.MAX_VALUE, 122));
                    JPanel var11 = column();
                    add(var11, BankTheme.text(bankPath.getFileName().toString(), 16, true, BankTheme.FOREST));
                    gap(var11, 7);
                    JTextArea var12 = copy(bankPath.getParent().toString(), 2);
                    var12.setToolTipText(bankPath.toString());
                    add(var11, var12);
                    gap(var11, 5);
                    add(var11, BankTheme.text(var9 ? (recentPaths.contains(bankPath) ? "RECENTLY OPENED  ·  Password required" : "FOUND ON THIS COMPUTER") : "FILE MOVED OR UNAVAILABLE · Use Browse to locate it", 10, true, var9 ? BankTheme.EMERALD : BankTheme.WARNING));
                    var10.add(var11);
                    JButton var13 = BankTheme.button("Unlock  →", true, () -> this.showUnlock(bankPath));
                    var13.setEnabled(var9);
                    var10.add(var13, "East");
                    add(var7, var10);
                    gap(var7, 10);
                }
            }

            if (matchCount == 0) {
                JPanel var14 = column();
                var14.setBorder(new EmptyBorder(20, 0, 20, 0));
                add(var14, BankTheme.text(bankPaths.isEmpty() ? "Your library starts here." : "No matching banks.", 19, true, BankTheme.FOREST));
                gap(var14, 12);
                add(var14, copy(bankPaths.isEmpty() ? "Create your first bank, browse to a saved file, or find banks in your usual folders. Files you open will appear here next time." : "Try another filename or folder, or browse to the file directly.", 4));
                add(var7, var14);
            }

            var7.revalidate();
            var7.repaint();
        };
        var5.getDocument().addDocumentListener(listener(() -> {
            this.search = var5.getText();
            var8.run();
        }));
        var8.run();
        var3.add(scrolling(var7));
        JButton var9 = BankTheme.button("Find Banks on This Computer", false, () -> this.actions.discover((foundPaths) -> {
            this.discovered.clear();
            this.discovered.addAll(foundPaths);
            var8.run();
        }));
        JPanel var10 = column();
        Component[] var10001 = new Component[2];
        Actions var10006 = this.actions;
        Objects.requireNonNull(var10006);
        var10001[0] = BankTheme.button("Browse for a Bank…", false, var10006::browse);
        var10001[1] = var9;
        add(var10, flow(var10001));
        gap(var10, 10);
        add(var10, BankTheme.text("Recent locations are saved on this device. Passwords are never saved.", 11, false, BankTheme.MUTED));
        var3.add(var10, "South");
        var2.add(var3);
        JPanel var11 = column();
        var11.setPreferredSize(new Dimension(274, 400));
        JPanel var12 = BankTheme.card();
        JPanel var13 = column();
        add(var13, BankTheme.text("A FRESH START", 11, true, BankTheme.EMERALD));
        gap(var13, 14);
        add(var13, BankTheme.text("Make it yours.", 22, true, BankTheme.FOREST));
        gap(var13, 12);
        add(var13, copy("One private home for your subjects, questions, and exam papers.", 3));
        var12.add(var13);
        var12.add(BankTheme.button("+  Create a New Bank", true, this::showCreate), "South");
        var12.setPreferredSize(new Dimension(274, 235));
        var12.setMinimumSize(new Dimension(240, 235));
        var12.setMaximumSize(new Dimension(400, 235));
        add(var11, var12);
        gap(var11, 16);
        JPanel var14 = BankTheme.card();
        JPanel var15 = column();
        add(var15, BankTheme.text("A CLEAR PATH", 11, true, BankTheme.EMERALD));
        gap(var15, 18);

        for(String var17 : List.of("01   Collect your questions", "02   Build & review an exam", "03   Export the two copies")) {
            add(var15, BankTheme.text(var17, 13, false, BankTheme.TEXT));
            gap(var15, 14);
        }

        var14.add(var15);
        var14.setPreferredSize(new Dimension(274, 205));
        var14.setMinimumSize(new Dimension(240, 205));
        var14.setMaximumSize(new Dimension(400, 205));
        add(var11, var14);
        JScrollPane var18 = scrolling(var11);
        var18.setPreferredSize(new Dimension(274, 400));
        var2.add(var18, "East");
        
    }

    public void showCreate() {
        JPanel var1 = new JPanel(new BorderLayout(20, 20));
        var1.setOpaque(false);
        this.body(var1);
        JPanel var2 = column();
        add(var2, BankTheme.button("←  Back to Your Banks", false, this::showLibrary));
        gap(var2, 14);
        add(var2, BankTheme.text("A new bank. A clean slate.", 30, true, BankTheme.FOREST));
        gap(var2, 6);
        add(var2, BankTheme.text("Choose a name, set your password, and know exactly where it lives.", 14, false, BankTheme.MUTED));
        var1.add(var2, "North");
        JPanel var3 = BankTheme.card();
        JPanel var4 = column();
        JTextField var5 = new JTextField();
        JTextField var6 = new JTextField("My teaching bank");
        JPasswordField var7 = new JPasswordField();
        JPasswordField var8 = new JPasswordField();
        Path[] var9 = new Path[]{this.defaultFolder};
        JPanel var10 = new JPanel(new GridLayout(1, 2, 26, 0));
        var10.setOpaque(false);
        JPanel var11 = column();
        JPanel var12 = column();
        add(var11, BankTheme.text("01  YOUR WORKSPACE", 11, true, BankTheme.EMERALD));
        gap(var11, 18);
        field(var11, "Teacher display name", var5);
        field(var11, "Bank name", var6);
        add(var11, BankTheme.text("Saved as an encrypted .exambank file", 11, false, BankTheme.MUTED));
        gap(var11, 22);
        add(var11, BankTheme.text("02  SAVE LOCATION", 11, true, BankTheme.EMERALD));
        gap(var11, 14);
        JTextArea var13 = copy("", 3);
        var13.setForeground(BankTheme.TEXT);
        add(var11, var13);
        gap(var11, 10);
        add(var11, BankTheme.button("Choose Another Folder…", false, () -> {
            JFileChooser folderChooser = new JFileChooser(Files.isDirectory(var9[0], new LinkOption[0]) ? var9[0].toFile() : this.defaultFolder.getParent().toFile());
            folderChooser.setDialogTitle("Choose Where Your Bank Will Live");
            folderChooser.setFileSelectionMode(1);
            if (folderChooser.showOpenDialog(this) == 0) {
                var9[0] = folderChooser.getSelectedFile().toPath();
                var6.setText(var6.getText());
            }

        }));
        add(var12, BankTheme.text("03  KEEP IT PRIVATE", 11, true, BankTheme.EMERALD));
        gap(var12, 18);
        field(var12, "Master password · 12 characters minimum", var7);
        field(var12, "Confirm password", var8);
        JCheckBox var14 = new JCheckBox("Show passwords");
        var14.setOpaque(false);
        var14.setForeground(BankTheme.TEXT);
        char var15 = var7.getEchoChar();
        var14.addActionListener((var4x) -> {
            var7.setEchoChar(var14.isSelected() ? '\u0000' : var15);
            var8.setEchoChar(var14.isSelected() ? '\u0000' : var15);
        });
        add(var12, var14);
        gap(var12, 14);
        JLabel var16 = BankTheme.text("○  At least 12 characters", 12, false, BankTheme.MUTED);
        JLabel var17 = BankTheme.text("○  Passwords match", 12, false, BankTheme.MUTED);
        add(var12, var16);
        gap(var12, 7);
        add(var12, var17);
        gap(var12, 22);
        add(var12, copy("Keep this password somewhere safe. There is no password reset; your backups use the same password.", 3));
        var10.add(var11);
        var10.add(var12);
        add(var4, var10);
        var3.add(var4);
        JLabel var18 = BankTheme.text("Complete your name and password to continue.", 12, false, BankTheme.MUTED);
        JButton var19 = BankTheme.button("Create & Open Bank  →", true, () -> {
            try {
                Path var7x = RecentBanks.target(var9[0], var6.getText());
                if (Files.exists(var7x, new LinkOption[0])) {
                    throw new IllegalArgumentException("That bank already exists. Choose another name or open it from your library.");
                }

                char[] var8x = var7.getPassword();
                this.actions.create(var5.getText().strip(), var7x, var8x);
                var7.setText("");
                var8.setText("");
            } catch (IllegalArgumentException var9x) {
                var18.setText(var9x.getMessage());
            }

        });
        Runnable var20 = () -> {
            char[] passwordValue = var7.getPassword();
            char[] confirmationValue = var8.getPassword();
            boolean lengthValid = passwordValue.length >= 12;
            boolean var13x = passwordValue.length > 0 && Arrays.equals(passwordValue, confirmationValue);
            var16.setText((lengthValid ? "OK" : "○") + "  At least 12 characters");
            var16.setForeground(lengthValid ? BankTheme.EMERALD : BankTheme.MUTED);
            var17.setText((var13x ? "OK" : "○") + "  Passwords match");
            var17.setForeground(var13x ? BankTheme.EMERALD : BankTheme.MUTED);
            Arrays.fill(passwordValue, '\u0000');
            Arrays.fill(confirmationValue, '\u0000');
            boolean formValid = lengthValid && var13x && !var5.getText().isBlank() && var5.getText().strip().length() <= 100;

            try {
                Path targetPath = RecentBanks.target(var9[0], var6.getText());
                var13.setText(targetPath.toString());
                if (Files.exists(targetPath, new LinkOption[0])) {
                    formValid = false;
                    var18.setText("This filename already exists. Use a new name or open the existing bank.");
                } else {
                    var18.setText(formValid ? "Ready. Your bank will appear in Recent banks after creation." : "Enter your name and matching passwords of at least 12 characters.");
                }
            } catch (IllegalArgumentException var16x) {
                formValid = false;
                var13.setText(var9[0].toString());
                var18.setText("Choose a valid bank filename (up to 100 characters).");
            }

            var19.setEnabled(formValid);
        };

        for(JTextField var22 : List.of(var5, var6, var7, var8)) {
            var22.getDocument().addDocumentListener(listener(var20));
        }

        var3.remove(var4);
        var3.add(scrolling(var4));
        JPanel var23 = new JPanel(new BorderLayout(12, 12));
        var23.setOpaque(false);
        var23.add(var18, "North");
        var23.add(var19, "East");
        var3.add(var23, "South");
        var1.add(var3);
        
        this.secrets.add(var7);
        this.secrets.add(var8);
        var20.run();
        Objects.requireNonNull(var5);
        SwingUtilities.invokeLater(var5::requestFocusInWindow);
    }

    public void showUnlock(Path var1) {
        JPanel var2 = new JPanel(new BorderLayout(20, 20));
        var2.setOpaque(false);
        this.body(var2);
        var2.add(flow(BankTheme.button("←  Back to Your Banks", false, this::showLibrary)), "North");
        JPanel var3 = new JPanel(new GridBagLayout());
        var3.setOpaque(false);
        JPanel var4 = BankTheme.card();
        var4.setPreferredSize(new Dimension(590, 420));
        JPanel var5 = column();
        add(var5, BankTheme.text("WELCOME BACK", 11, true, BankTheme.EMERALD));
        gap(var5, 14);
        add(var5, BankTheme.text("Unlock your workspace", 28, true, BankTheme.FOREST));
        gap(var5, 18);
        add(var5, BankTheme.text(var1.getFileName().toString(), 17, true, BankTheme.TEXT));
        gap(var5, 6);
        add(var5, copy(var1.getParent().toString(), 2));
        gap(var5, 20);
        JPasswordField var6 = new JPasswordField();
        field(var5, "Master password", var6);
        JCheckBox var7 = new JCheckBox("Show password");
        var7.setOpaque(false);
        char var8 = var6.getEchoChar();
        var7.addActionListener((var3x) -> var6.setEchoChar(var7.isSelected() ? '\u0000' : var8));
        add(var5, var7);
        var4.add(var5);
        JButton var9 = BankTheme.button("Unlock Bank  →", true, () -> {
            char[] passwordValue = var6.getPassword();
            this.actions.unlock(var1, passwordValue);
            var6.setText("");
        });
        var9.setEnabled(false);
        var6.getDocument().addDocumentListener(listener(() -> {
            char[] validationPassword = var6.getPassword();
            var9.setEnabled(validationPassword.length > 0);
            Arrays.fill(validationPassword, '\u0000');
        }));
        var6.addActionListener((var1x) -> {
            if (var9.isEnabled()) {
                var9.doClick();
            }

        });
        var4.add(var9, "South");
        var3.add(var4);
        var2.add(var3);
        
        this.secrets.add(var6);
        Objects.requireNonNull(var6);
        SwingUtilities.invokeLater(var6::requestFocusInWindow);
    }

    private static DocumentListener listener(final Runnable var0) {
        return new DocumentListener() {
            public void insertUpdate(DocumentEvent var1) {
                var0.run();
            }

            public void removeUpdate(DocumentEvent var1) {
                var0.run();
            }

            public void changedUpdate(DocumentEvent var1) {
                var0.run();
            }
        };
    }

    private static final class Column extends JPanel implements Scrollable {
        Column() {
            this.setOpaque(false);
            this.setLayout(new BoxLayout(this, 1));
        }

        public Dimension getPreferredScrollableViewportSize() {
            return this.getPreferredSize();
        }

        public int getScrollableUnitIncrement(Rectangle var1, int var2, int var3) {
            return 20;
        }

        public int getScrollableBlockIncrement(Rectangle var1, int var2, int var3) {
            return Math.max(20, var1.height - 30);
        }

        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    public interface Actions {
        void browse();

        void create(String var1, Path var2, char[] var3);

        void unlock(Path var1, char[] var2);

        void discover(Consumer<List<Path>> var1);
    }
}
