import java.awt.*;
import java.awt.event.*;
import java.util.Arrays;
import javax.swing.*;
import javax.swing.border.*;

public final class BankTheme {
    public static final Color FOREST=Color.decode("#064E3B"),EMERALD=Color.decode("#047857"),FRESH=Color.decode("#10B981"),MINT=Color.decode("#ECFDF5"),TEXT=Color.decode("#334155"),MUTED=Color.decode("#64746D"),LINE=Color.decode("#D6E9DF");
    public static final Color BACKGROUND=Color.decode("#F4F7F5"),SURFACE=Color.WHITE,ERROR=Color.decode("#A13E25"),WARNING=Color.decode("#9A5A21"),SUCCESS=EMERALD,ON_DARK=new Color(193,233,215),ORNAMENT=new Color(185,255,217,22),OVERLAY=new Color(243,246,250,225),SELECTED=new Color(222,241,238);
    private static final String FAMILY=Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()).contains("Segoe UI")?"Segoe UI":Font.SANS_SERIF;
    private BankTheme() {}
    public static Font font(int size,boolean bold){return new Font(FAMILY,bold?Font.BOLD:Font.PLAIN,size);}
    public static JLabel text(String s,int size,boolean bold,Color color){JLabel l=new JLabel(s);l.setFont(font(size,bold));l.setForeground(color);return l;}
    public static JPanel card(){JPanel p=new JPanel(new BorderLayout(16,16)){
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(getBackground());g.fillRoundRect(0,0,getWidth()-1,getHeight()-1,24,24);g.setColor(LINE);g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,24,24);g.dispose();}
    };p.setOpaque(false);p.setBackground(Color.WHITE);p.setBorder(new EmptyBorder(22,24,22,24));return p;}
    public static JButton button(String title,boolean primary,Runnable action){JButton b=new JButton(title){
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);boolean navigation=Boolean.TRUE.equals(getClientProperty("navigation"));Color base=getBackground();if(!isEnabled())base=new Color(220,230,224);else if(getModel().isPressed())base=base.darker();else if(getModel().isRollover())base=navigation?EMERALD:primary?FOREST:MINT;g.setColor(base);g.fillRoundRect(0,0,getWidth()-1,getHeight()-1,14,14);g.setColor(hasFocus()?FRESH:(primary||navigation)?base:LINE);g.setStroke(new BasicStroke(hasFocus()?2f:1f));g.drawRoundRect(1,1,getWidth()-3,getHeight()-3,14,14);g.dispose();super.paintComponent(graphics);}
    };b.setContentAreaFilled(false);b.setOpaque(false);b.setBorder(new EmptyBorder(12,18,12,18));b.setBackground(primary?EMERALD:Color.WHITE);b.setForeground(primary?Color.WHITE:TEXT);b.setFont(font(13,true));b.setFocusPainted(false);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));b.addActionListener(e->action.run());return b;}
    public static void input(JTextField field){field.setFont(font(14,false));field.setForeground(TEXT);field.setBackground(Color.WHITE);field.setPreferredSize(new Dimension(240,44));Runnable border=()->field.setBorder(new CompoundBorder(new LineBorder(field.hasFocus()?EMERALD:LINE,field.hasFocus()?2:1,true),new EmptyBorder(10,12,10,12)));border.run();if(field.getClientProperty("bankThemeFocus")==null){field.putClientProperty("bankThemeFocus",true);field.addFocusListener(new FocusAdapter(){public void focusGained(FocusEvent e){border.run();}public void focusLost(FocusEvent e){border.run();}});}}
}
