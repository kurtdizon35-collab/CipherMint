import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;

/** Shared presentation components; no workspace or storage state. */
final class WorkspaceDesign {
    private WorkspaceDesign() {}

    static final class GradientPanel extends JPanel {
        GradientPanel() { super(new BorderLayout(16,16)); setOpaque(false); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0,0,Color.decode("#083F35"),getWidth(),getHeight(),Color.decode("#08664F")));
            g.fillRoundRect(0,0,getWidth(),getHeight(),22,22);
            g.clip(new java.awt.geom.RoundRectangle2D.Double(0,0,getWidth(),getHeight(),22,22));
            g.setColor(BankTheme.ORNAMENT);
            for(int r=80;r<360;r+=44) g.drawOval(getWidth()-r,getHeight()/2-r,2*r,2*r);
            g.dispose();
        }
    }

    static final class RevealPanel extends JPanel {
        private float progress=1;
        private final Timer timer;
        private long start;
        RevealPanel() {
            super(new BorderLayout(16,16)); setOpaque(false);
            timer=new Timer(16,e->{
                progress=Math.min(1,(System.nanoTime()-start)/220_000_000f);
                repaint(); if(progress>=1) ((Timer)e.getSource()).stop();
            });
        }
        @Override public void addNotify() {
            super.addNotify(); start=System.nanoTime(); progress=0; timer.start();
        }
        @Override public void removeNotify() { timer.stop(); super.removeNotify(); }
        @Override protected void paintChildren(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create();
            float eased=1-(1-progress)*(1-progress);
            g.setComposite(AlphaComposite.SrcOver.derive(eased));
            g.translate(0,Math.round(7*(1-eased))); super.paintChildren(g); g.dispose();
        }
    }

    static DefaultTableCellRenderer headerRenderer() {
        return new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t,Object value,boolean selected,boolean focus,int row,int col) {
                super.getTableCellRendererComponent(t,value,selected,focus,row,col);
                setFont(BankTheme.font(12,true)); setForeground(BankTheme.FOREST);
                setBackground(Color.decode("#EAF2EE")); setBorder(new EmptyBorder(12,14,12,14));
                if(t.getRowSorter()!=null && !t.getRowSorter().getSortKeys().isEmpty()) {
                    var key=t.getRowSorter().getSortKeys().get(0);
                    if(key.getColumn()==t.convertColumnIndexToModel(col)) setText(value+(key.getSortOrder()==SortOrder.ASCENDING?"  ↑":"  ↓"));
                }
                return this;
            }
        };
    }

    static JPanel listPanel(JTable table,String message) {
        JPanel panel=BankTheme.card(); panel.setLayout(new BorderLayout(0,0));
        panel.setBorder(new EmptyBorder(1,1,1,1));
        CardLayout cards=new CardLayout(); JPanel body=new JPanel(cards); body.setBackground(BankTheme.SURFACE);
        JScrollPane rows=new JScrollPane(table) {
            // The shared header belongs to the card, including its empty view.
            @Override public void setColumnHeaderView(Component view) {}
        }; rows.setBorder(null);
        rows.getViewport().setBackground(BankTheme.SURFACE); rows.getVerticalScrollBar().setUnitIncrement(20);
        // Keep the column headers visible for both populated and empty views.
        rows.setColumnHeaderView(null); panel.add(table.getTableHeader(),BorderLayout.NORTH);
        body.add(rows,"rows");
        JPanel empty=new JPanel(new GridBagLayout()); empty.setBackground(BankTheme.SURFACE);
        JPanel copy=new JPanel(); copy.setOpaque(false); copy.setLayout(new BoxLayout(copy,BoxLayout.Y_AXIS));
        JLabel symbol=BankTheme.text("+",44,false,BankTheme.EMERALD);
        JLabel title=BankTheme.text("A fresh space for your work",22,true,BankTheme.FOREST);
        
        JTextArea hint=new JTextArea(message); hint.setEditable(false); hint.setOpaque(false);
        hint.setFont(BankTheme.font(13,false)); hint.setForeground(BankTheme.MUTED);
        hint.setLineWrap(true); hint.setWrapStyleWord(true); hint.setMaximumSize(new Dimension(370,60));
        hint.setPreferredSize(new Dimension(370,60));
        for(JComponent c:new JComponent[]{symbol,title,hint}) { c.setAlignmentX(Component.CENTER_ALIGNMENT); copy.add(c); copy.add(Box.createVerticalStrut(12)); }
        empty.add(copy); body.add(empty,"empty"); panel.add(body);
        Runnable update=()->{
            boolean noRows=table.getRowCount()==0;
            hint.setText(table.getModel().getRowCount()>0?"No matching results. Try another search or filter.":message);
            cards.show(body,noRows?"empty":"rows");
        };
        table.getModel().addTableModelListener(e->update.run());
        if(table.getRowSorter()!=null) table.getRowSorter().addRowSorterListener(e->update.run());
        update.run(); return panel;
    }

}
